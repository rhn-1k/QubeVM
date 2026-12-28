#include <dlfcn.h>
#include <elf.h>
#include <fcntl.h>
#include <pthread.h>
#include <stdint.h>
#include <stdlib.h>
#include <string.h>
#include <unistd.h>
#include <sys/mman.h>
#include <sys/stat.h>
#include "qube_logutils.h"

// Minimal Android HAL structs to open Vulkan driver modules via HMI
typedef struct qube_hw_device qube_hw_device;

typedef struct {
    int (*open)(const void *module, const char *id, qube_hw_device **device);
} qube_hw_methods;

typedef struct {
    uint32_t tag;
    uint16_t module_api_version;
    uint16_t hal_api_version;
    const char *id;
    const char *name;
    const char *author;
    qube_hw_methods *methods;
    void *dso;
    uint64_t reserved[25];
} qube_hw_module;

// Vulkan HAL device layout (arm64); entry points follow close()
struct qube_hw_device {
    uint32_t tag;
    uint32_t version;
    qube_hw_module *module;
    uint64_t reserved[12];
    int (*close)(qube_hw_device *device);
    void *enumerate_instance_extension_properties;
    void *create_instance;
    void *get_instance_proc_addr;
};

// Cache the loaded driver so QEMU's probe and DXVK share one dlopen handle
static pthread_mutex_t vk_driver_lock = PTHREAD_MUTEX_INITIALIZER;
static void *vk_driver_handle = NULL;
static void *vk_driver_get_proc = NULL;
static char *vk_driver_path = NULL;

// QUBE: after a failed dlopen, log every missing library and symbol in one pass
static void
qube_loader_check (const char *path)
{
    int fd = open(path, O_RDONLY | O_CLOEXEC);
    if (fd < 0) return;
    struct stat st;
    if (fstat(fd, &st) != 0 || (size_t)st.st_size < sizeof(Elf64_Ehdr)) {
        close(fd);
        return;
    }
    size_t size = st.st_size;
    const char *base = mmap(NULL, size, PROT_READ, MAP_PRIVATE, fd, 0);
    close(fd);
    if (base == MAP_FAILED) return;

#define IN_FILE(off, len) ((off) <= size && (len) <= size - (off))
    const Elf64_Ehdr *eh = (const Elf64_Ehdr *)base;
    if (memcmp(eh->e_ident, ELFMAG, SELFMAG) != 0 || eh->e_ident[EI_CLASS] != ELFCLASS64 ||
        !IN_FILE(eh->e_shoff, (size_t)eh->e_shnum * sizeof(Elf64_Shdr))) {
        LOGE("qube_loader: %s is not a usable 64-bit ELF", path);
        munmap((void *)base, size);
        return;
    }
    const Elf64_Shdr *sh = (const Elf64_Shdr *)(base + eh->e_shoff);
    const Elf64_Shdr *dyn = NULL, *sym = NULL;
    for (int i = 0; i < eh->e_shnum; i++) {
        if (!IN_FILE(sh[i].sh_offset, sh[i].sh_size) || sh[i].sh_link >= eh->e_shnum) continue;
        if (sh[i].sh_type == SHT_DYNAMIC) dyn = &sh[i];
        if (sh[i].sh_type == SHT_DYNSYM) sym = &sh[i];
    }
    if (!dyn || !sym || !IN_FILE(sh[dyn->sh_link].sh_offset, sh[dyn->sh_link].sh_size) ||
        !IN_FILE(sh[sym->sh_link].sh_offset, sh[sym->sh_link].sh_size)) {
        munmap((void *)base, size);
        return;
    }

    void *libs[64];
    int nlibs = 0, missing_libs = 0, missing_syms = 0;
    const char *dstr = base + sh[dyn->sh_link].sh_offset;
    size_t dstr_size = sh[dyn->sh_link].sh_size;
    const Elf64_Dyn *d = (const Elf64_Dyn *)(base + dyn->sh_offset);
    for (size_t i = 0; i < dyn->sh_size / sizeof(*d) && d[i].d_tag != DT_NULL; i++) {
        if (d[i].d_tag != DT_NEEDED || d[i].d_un.d_val >= dstr_size) continue;
        const char *name = dstr + d[i].d_un.d_val;
        void *h = dlopen(name, RTLD_NOW | RTLD_LOCAL);
        if (!h) {
            LOGE("qube_loader: missing library %s", name);
            missing_libs++;
        } else if (nlibs < 64) {
            libs[nlibs++] = h;
        }
    }

    const char *sstr = base + sh[sym->sh_link].sh_offset;
    size_t sstr_size = sh[sym->sh_link].sh_size;
    const Elf64_Sym *s = (const Elf64_Sym *)(base + sym->sh_offset);
    for (size_t i = 1; i < sym->sh_size / sizeof(*s); i++) {
        // weak imports may stay unresolved, only strong ones block loading
        if (s[i].st_shndx != SHN_UNDEF || ELF64_ST_BIND(s[i].st_info) != STB_GLOBAL ||
            s[i].st_name >= sstr_size) continue;
        const char *name = sstr + s[i].st_name;
        int found = dlsym(RTLD_DEFAULT, name) != NULL;
        for (int j = 0; j < nlibs && !found; j++) {
            found = dlsym(libs[j], name) != NULL;
        }
        if (!found) {
            LOGE("qube_loader: missing symbol %s", name);
            missing_syms++;
        }
    }
    LOGE("qube_loader: %d libraries and %d symbols missing", missing_libs, missing_syms);

    for (int j = 0; j < nlibs; j++) dlclose(libs[j]);
    munmap((void *)base, size);
#undef IN_FILE
}

// Load a custom Vulkan HAL driver directly via HMI and return vkGetInstanceProcAddr
void *
qube_loader (const char *path)
{
    if (!path || path[0] == '\0') {
        return NULL;
    }

    pthread_mutex_lock(&vk_driver_lock);

    if (vk_driver_get_proc && vk_driver_path && strcmp(vk_driver_path, path) == 0) {
        void *cached = vk_driver_get_proc;
        pthread_mutex_unlock(&vk_driver_lock);
        return cached;
    }

    void *lib = dlopen(path, RTLD_NOW | RTLD_LOCAL);
    if (!lib) {
        LOGE("qube_loader: dlopen(%s) failed: %s", path, dlerror());
        qube_loader_check(path);
        pthread_mutex_unlock(&vk_driver_lock);
        return NULL;
    }

    // Android Vulkan drivers export their HAL module info as HMI
    qube_hw_module *module = (qube_hw_module *)dlsym(lib, "HMI");
    if (!module || !module->methods || !module->methods->open) {
        LOGE("qube_loader: HMI symbol missing or invalid in %s", path);
        dlclose(lib);
        pthread_mutex_unlock(&vk_driver_lock);
        return NULL;
    }

    // Open the "vk0" device to obtain get_instance_proc_addr directly from the driver
    qube_hw_device *device = NULL;
    int rc = module->methods->open(module, "vk0", &device);
    if (rc != 0 || !device || !device->get_instance_proc_addr) {
        LOGE("qube_loader: HMI open(vk0) failed for %s (rc=%d)", path, rc);
        dlclose(lib);
        pthread_mutex_unlock(&vk_driver_lock);
        return NULL;
    }

    vk_driver_handle = lib;
    vk_driver_get_proc = device->get_instance_proc_addr;
    free(vk_driver_path);
    vk_driver_path = strdup(path);
    LOGI("qube_loader: loaded custom Vulkan driver %s (get_proc=%p)", path, vk_driver_get_proc);

    void *result = vk_driver_get_proc;
    pthread_mutex_unlock(&vk_driver_lock);
    return result;
}

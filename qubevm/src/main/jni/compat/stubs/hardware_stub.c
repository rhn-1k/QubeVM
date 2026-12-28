// QUBE: Android hides libhardware.so from apps. HAL Vulkan drivers only import
// hw_get_module (to find gralloc), so report "no module" and let Mesa fall back
#include <errno.h>

__attribute__((visibility("default")))
int hw_get_module(const char *id, const void **module)
{
    (void)id;
    if (module) *module = 0;
    return -ENOENT;
}

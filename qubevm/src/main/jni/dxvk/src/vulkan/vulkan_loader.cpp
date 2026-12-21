/*
Copyright (C) Rhn 2026
*/

#include <cstring>
#include <cstdlib>
#include <tuple>

#include "vulkan_loader.h"

#include "../util/log/log.h"

#include "../util/util_string.h"
#include "../util/util_win32_compat.h"

namespace dxvk::vk {

// vortek: in-process Android/Adreno Vulkan extension & feature filter
#if defined(__ANDROID__)
  namespace vortek {
    static PFN_vkGetInstanceProcAddr                  g_real_vkGetInstanceProcAddr = nullptr;
    static PFN_vkEnumerateDeviceExtensionProperties   g_real_EnumDevExt            = nullptr;
    static PFN_vkGetPhysicalDeviceProperties2         g_real_GetPhysDevProps2      = nullptr;
    static PFN_vkGetPhysicalDeviceFeatures            g_real_GetPhysDevFeats       = nullptr;
    static PFN_vkGetPhysicalDeviceFeatures2           g_real_GetPhysDevFeats2      = nullptr;
    static PFN_vkCreateDevice                         g_real_CreateDevice          = nullptr;
    static uint32_t                                   g_vendor_id                  = 0;

    static const char* kCommonDisabledExtensions[] = {
      "VK_EXT_hdr_metadata",
      "VK_EXT_swapchain_maintenance1",
      "VK_EXT_graphics_pipeline_library",
    };

    static const char* kAdrenoDisabledExtensions[] = {
      "VK_KHR_shader_float_controls",
    };

    static bool isExtensionDisabled(const char* name) {
      if (!name)
        return false;

      for (const char* ext : kCommonDisabledExtensions) {
        if (std::strcmp(name, ext) == 0)
          return true;
      }

      if (g_vendor_id == 0x5143) { // Qualcomm Adreno
        for (const char* ext : kAdrenoDisabledExtensions) {
          if (std::strcmp(name, ext) == 0)
            return true;
        }
      }

      return false;
    }

    static void detectVendor(VkPhysicalDevice physicalDevice) {
      if (g_vendor_id != 0 || !g_real_GetPhysDevProps2)
        return;

      VkPhysicalDeviceProperties2 props2 = { VK_STRUCTURE_TYPE_PHYSICAL_DEVICE_PROPERTIES_2 };
      g_real_GetPhysDevProps2(physicalDevice, &props2);
      g_vendor_id = props2.properties.vendorID;
      Logger::info(str::format("vortek: Detected GPU vendorID=0x", std::hex, g_vendor_id,
                               " deviceName=", props2.properties.deviceName));
    }

    static VKAPI_ATTR VkResult VKAPI_CALL enumerateDeviceExtensionProperties(
        VkPhysicalDevice       physicalDevice,
        const char*            pLayerName,
        uint32_t*              pPropertyCount,
        VkExtensionProperties* pProperties) {
      detectVendor(physicalDevice);

      uint32_t realCount = 0;
      VkResult res = g_real_EnumDevExt(physicalDevice, pLayerName, &realCount, nullptr);
      if (res != VK_SUCCESS)
        return res;

      auto* all = static_cast<VkExtensionProperties*>(
          std::calloc(realCount, sizeof(VkExtensionProperties)));
      if (!all)
        return VK_ERROR_OUT_OF_HOST_MEMORY;

      res = g_real_EnumDevExt(physicalDevice, pLayerName, &realCount, all);
      if (res != VK_SUCCESS && res != VK_INCOMPLETE) {
        std::free(all);
        return res;
      }

      uint32_t filteredCount = 0;
      for (uint32_t i = 0; i < realCount; i++) {
        if (!isExtensionDisabled(all[i].extensionName)) {
          if (pProperties && filteredCount < *pPropertyCount)
            pProperties[filteredCount] = all[i];
          filteredCount++;
        }
      }

      std::free(all);
      if (!pProperties) {
        *pPropertyCount = filteredCount;
        return VK_SUCCESS;
      }

      VkResult outRes = (*pPropertyCount < filteredCount) ? VK_INCOMPLETE : VK_SUCCESS;
      if (*pPropertyCount > filteredCount)
        *pPropertyCount = filteredCount;
      return outRes;
    }

    static void maskUnsupportedFeatures(VkPhysicalDeviceFeatures*       requested,
                                        const VkPhysicalDeviceFeatures* supported) {
      if (!requested || !supported)
        return;

      auto* req = reinterpret_cast<VkBool32*>(requested);
      const auto* sup = reinterpret_cast<const VkBool32*>(supported);
      size_t count = sizeof(VkPhysicalDeviceFeatures) / sizeof(VkBool32);
      for (size_t i = 0; i < count; i++) {
        if (req[i] && !sup[i])
          req[i] = VK_FALSE;
      }
    }

    template <typename T>
    static void maskFeatureStruct(T* requested, const T* supported) {
      auto* req = reinterpret_cast<VkBool32*>(
          reinterpret_cast<char*>(requested) + sizeof(VkBaseOutStructure));
      const auto* sup = reinterpret_cast<const VkBool32*>(
          reinterpret_cast<const char*>(supported) + sizeof(VkBaseOutStructure));
      size_t count = (sizeof(T) - sizeof(VkBaseOutStructure)) / sizeof(VkBool32);
      for (size_t i = 0; i < count; i++) {
        if (req[i] && !sup[i])
          req[i] = VK_FALSE;
      }
    }

    static VKAPI_ATTR VkResult VKAPI_CALL createDevice(
        VkPhysicalDevice             physicalDevice,
        const VkDeviceCreateInfo*    pCreateInfo,
        const VkAllocationCallbacks* pAllocator,
        VkDevice*                    pDevice) {
      detectVendor(physicalDevice);

      VkDeviceCreateInfo modInfo = *pCreateInfo;

      const char** filteredExts = nullptr;
      uint32_t filteredExtCount = 0;
      if (pCreateInfo->enabledExtensionCount > 0 && pCreateInfo->ppEnabledExtensionNames) {
        filteredExts = static_cast<const char**>(
            std::calloc(pCreateInfo->enabledExtensionCount, sizeof(char*)));
        if (filteredExts) {
          for (uint32_t i = 0; i < pCreateInfo->enabledExtensionCount; i++) {
            const char* ext = pCreateInfo->ppEnabledExtensionNames[i];
            if (!isExtensionDisabled(ext))
              filteredExts[filteredExtCount++] = ext;
          }
          modInfo.enabledExtensionCount = filteredExtCount;
          modInfo.ppEnabledExtensionNames = filteredExts;
        }
      }

      VkPhysicalDeviceRobustness2FeaturesEXT supRob2 = { VK_STRUCTURE_TYPE_PHYSICAL_DEVICE_ROBUSTNESS_2_FEATURES_EXT };
      VkPhysicalDeviceVulkan13Features       supVk13 = { VK_STRUCTURE_TYPE_PHYSICAL_DEVICE_VULKAN_1_3_FEATURES, &supRob2 };
      VkPhysicalDeviceVulkan12Features       supVk12 = { VK_STRUCTURE_TYPE_PHYSICAL_DEVICE_VULKAN_1_2_FEATURES, &supVk13 };
      VkPhysicalDeviceVulkan11Features       supVk11 = { VK_STRUCTURE_TYPE_PHYSICAL_DEVICE_VULKAN_1_1_FEATURES, &supVk12 };
      VkPhysicalDeviceFeatures2              supFeats2 = { VK_STRUCTURE_TYPE_PHYSICAL_DEVICE_FEATURES_2, &supVk11 };

      bool hasFeats2 = false;
      if (g_real_GetPhysDevFeats2) {
        g_real_GetPhysDevFeats2(physicalDevice, &supFeats2);
        hasFeats2 = true;
      } else if (g_real_GetPhysDevFeats) {
        g_real_GetPhysDevFeats(physicalDevice, &supFeats2.features);
      }

      VkPhysicalDeviceFeatures maskedFeats = { };
      if (pCreateInfo->pEnabledFeatures && (hasFeats2 || g_real_GetPhysDevFeats)) {
        maskedFeats = *pCreateInfo->pEnabledFeatures;
        maskUnsupportedFeatures(&maskedFeats, &supFeats2.features);
        modInfo.pEnabledFeatures = &maskedFeats;
      }

      auto* next = reinterpret_cast<VkBaseOutStructure*>(const_cast<void*>(modInfo.pNext));
      while (next) {
        if (next->sType == VK_STRUCTURE_TYPE_PHYSICAL_DEVICE_FEATURES_2 && (hasFeats2 || g_real_GetPhysDevFeats)) {
          auto* f2 = reinterpret_cast<VkPhysicalDeviceFeatures2*>(next);
          maskUnsupportedFeatures(&f2->features, &supFeats2.features);
        } else if (hasFeats2 && next->sType == VK_STRUCTURE_TYPE_PHYSICAL_DEVICE_VULKAN_1_1_FEATURES) {
          maskFeatureStruct(reinterpret_cast<VkPhysicalDeviceVulkan11Features*>(next), &supVk11);
        } else if (hasFeats2 && next->sType == VK_STRUCTURE_TYPE_PHYSICAL_DEVICE_VULKAN_1_2_FEATURES) {
          maskFeatureStruct(reinterpret_cast<VkPhysicalDeviceVulkan12Features*>(next), &supVk12);
        } else if (hasFeats2 && next->sType == VK_STRUCTURE_TYPE_PHYSICAL_DEVICE_VULKAN_1_3_FEATURES) {
          maskFeatureStruct(reinterpret_cast<VkPhysicalDeviceVulkan13Features*>(next), &supVk13);
        } else if (hasFeats2 && next->sType == VK_STRUCTURE_TYPE_PHYSICAL_DEVICE_ROBUSTNESS_2_FEATURES_EXT) {
          maskFeatureStruct(reinterpret_cast<VkPhysicalDeviceRobustness2FeaturesEXT*>(next), &supRob2);
        }
        next = next->pNext;
      }

      VkResult res = g_real_CreateDevice(physicalDevice, &modInfo, pAllocator, pDevice);
      if (res != VK_SUCCESS)
        Logger::err(str::format("vortek: vkCreateDevice failed (VkResult=", res, ")"));
      std::free(filteredExts);
      return res;
    }

    static VKAPI_ATTR PFN_vkVoidFunction VKAPI_CALL getInstanceProcAddr(
        VkInstance  instance,
        const char* pName) {
      if (!g_real_vkGetInstanceProcAddr || !pName)
        return nullptr;

      if (instance) {
        if (!g_real_EnumDevExt)
          g_real_EnumDevExt = reinterpret_cast<PFN_vkEnumerateDeviceExtensionProperties>(
              g_real_vkGetInstanceProcAddr(instance, "vkEnumerateDeviceExtensionProperties"));
        if (!g_real_GetPhysDevProps2)
          g_real_GetPhysDevProps2 = reinterpret_cast<PFN_vkGetPhysicalDeviceProperties2>(
              g_real_vkGetInstanceProcAddr(instance, "vkGetPhysicalDeviceProperties2"));
        if (!g_real_GetPhysDevFeats)
          g_real_GetPhysDevFeats = reinterpret_cast<PFN_vkGetPhysicalDeviceFeatures>(
              g_real_vkGetInstanceProcAddr(instance, "vkGetPhysicalDeviceFeatures"));
        if (!g_real_GetPhysDevFeats2)
          g_real_GetPhysDevFeats2 = reinterpret_cast<PFN_vkGetPhysicalDeviceFeatures2>(
              g_real_vkGetInstanceProcAddr(instance, "vkGetPhysicalDeviceFeatures2"));
        if (!g_real_CreateDevice)
          g_real_CreateDevice = reinterpret_cast<PFN_vkCreateDevice>(
              g_real_vkGetInstanceProcAddr(instance, "vkCreateDevice"));

        if (std::strcmp(pName, "vkEnumerateDeviceExtensionProperties") == 0 && g_real_EnumDevExt)
          return reinterpret_cast<PFN_vkVoidFunction>(enumerateDeviceExtensionProperties);
        if (std::strcmp(pName, "vkCreateDevice") == 0 && g_real_CreateDevice)
          return reinterpret_cast<PFN_vkVoidFunction>(createDevice);
      }

      if (std::strcmp(pName, "vkGetInstanceProcAddr") == 0)
        return reinterpret_cast<PFN_vkVoidFunction>(getInstanceProcAddr);

      return g_real_vkGetInstanceProcAddr(instance, pName);
    }
  }
#endif

  static std::pair<HMODULE, PFN_vkGetInstanceProcAddr> loadVulkanLibrary() {
    static const std::array<const char*, 2> dllNames = {{
#ifdef _WIN32
      "winevulkan.dll",
      "vulkan-1.dll",
// vortek: load Android system libvulkan.so directly
#elif defined(__ANDROID__)
      "/system/lib64/libvulkan.so",
      "libvulkan.so",
#else
      "libvulkan.so",
      "libvulkan.so.1",
#endif
    }};

    for (auto dllName : dllNames) {
      HMODULE library = LoadLibraryA(dllName);

      if (!library)
        continue;

      auto proc = GetProcAddress(library, "vkGetInstanceProcAddr");

      if (!proc) {
        FreeLibrary(library);
        continue;
      }

      Logger::info(str::format("Vulkan: Found vkGetInstanceProcAddr in ", dllName, " @ 0x", std::hex, reinterpret_cast<uintptr_t>(proc)));
#if defined(__ANDROID__)
      // vortek: wrap vkGetInstanceProcAddr in-process
      vortek::g_real_vkGetInstanceProcAddr = reinterpret_cast<PFN_vkGetInstanceProcAddr>(proc);
      vortek::g_real_EnumDevExt            = nullptr;
      vortek::g_real_GetPhysDevProps2      = nullptr;
      vortek::g_real_GetPhysDevFeats       = nullptr;
      vortek::g_real_GetPhysDevFeats2      = nullptr;
      vortek::g_real_CreateDevice          = nullptr;
      vortek::g_vendor_id                  = 0;
      return std::make_pair(library, vortek::getInstanceProcAddr);
#else
      return std::make_pair(library, reinterpret_cast<PFN_vkGetInstanceProcAddr>(proc));
#endif
    }

    Logger::err("Vulkan: vkGetInstanceProcAddr not found");
    return { };
  }

  LibraryLoader::LibraryLoader() {
    std::tie(m_library, m_getInstanceProcAddr) = loadVulkanLibrary();
  }

  LibraryLoader::LibraryLoader(PFN_vkGetInstanceProcAddr loaderProc) {
    m_getInstanceProcAddr = loaderProc;
  }

  LibraryLoader::~LibraryLoader() {
    if (m_library)
      FreeLibrary(m_library);
  }

  PFN_vkVoidFunction LibraryLoader::sym(VkInstance instance, const char* name) const {
    return m_getInstanceProcAddr(instance, name);
  }

  PFN_vkVoidFunction LibraryLoader::sym(const char* name) const {
    return sym(nullptr, name);
  }

  bool LibraryLoader::valid() const {
    return m_getInstanceProcAddr != nullptr;
  }
  
  
  InstanceLoader::InstanceLoader(const Rc<LibraryLoader>& library, bool owned, VkInstance instance)
  : m_library(library), m_instance(instance), m_owned(owned) { }
  
  
  PFN_vkVoidFunction InstanceLoader::sym(const char* name) const {
    return m_library->sym(m_instance, name);
  }
  
  
  DeviceLoader::DeviceLoader(const Rc<InstanceLoader>& library, bool owned, VkDevice device)
  : m_library(library)
  , m_getDeviceProcAddr(reinterpret_cast<PFN_vkGetDeviceProcAddr>(
      m_library->sym("vkGetDeviceProcAddr"))),
    m_device(device), m_owned(owned) { }
  
  
  PFN_vkVoidFunction DeviceLoader::sym(const char* name) const {
    return m_getDeviceProcAddr(m_device, name);
  }
  
  
  LibraryFn::LibraryFn() { }
  LibraryFn::LibraryFn(PFN_vkGetInstanceProcAddr loaderProc)
  : LibraryLoader(loaderProc) { }
  LibraryFn::~LibraryFn() { }
  
  
  InstanceFn::InstanceFn(const Rc<LibraryLoader>& library, bool owned, VkInstance instance)
  : InstanceLoader(library, owned, instance) { }
  InstanceFn::~InstanceFn() {
    if (m_owned)
      this->vkDestroyInstance(m_instance, nullptr);
  }
  
  
  DeviceFn::DeviceFn(const Rc<InstanceLoader>& library, bool owned, VkDevice device)
  : DeviceLoader(library, owned, device) { }
  DeviceFn::~DeviceFn() {
    if (m_owned)
      this->vkDestroyDevice(m_device, nullptr);
  }
  
}

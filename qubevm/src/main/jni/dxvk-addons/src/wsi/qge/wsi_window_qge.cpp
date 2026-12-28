// QUBE: Qge wsi backend for dxvk native
#if defined(DXVK_WSI_QGE)

#include "wsi_platform_qge.h"
#include "../wsi_window.h"

namespace dxvk::wsi {

  void QgeWsiDriver::getWindowSize(HWND hWindow, uint32_t* pWidth, uint32_t* pHeight) {
    if (pWidth) *pWidth = 640;
    if (pHeight) *pHeight = 480;
  }

  void QgeWsiDriver::resizeWindow(HWND hWindow, DxvkWindowState* pState, uint32_t width, uint32_t height) {
  }

  void QgeWsiDriver::saveWindowState(HWND hWindow, DxvkWindowState* pState, bool saveStyle) {
  }

  void QgeWsiDriver::restoreWindowState(HWND hWindow, DxvkWindowState* pState, bool restoreCoordinates) {
  }

  bool QgeWsiDriver::setWindowMode(HMONITOR hMonitor, HWND hWindow, DxvkWindowState* pState, const WsiMode& mode) {
    return true;
  }

  bool QgeWsiDriver::enterFullscreenMode(HMONITOR hMonitor, HWND hWindow, DxvkWindowState* pState, bool modeSwitch) {
    return true;
  }

  bool QgeWsiDriver::leaveFullscreenMode(HWND hWindow, DxvkWindowState* pState) {
    return true;
  }

  bool QgeWsiDriver::restoreDisplayMode() {
    return true;
  }

  HMONITOR QgeWsiDriver::getWindowMonitor(HWND hWindow) {
    return getDefaultMonitor();
  }

  bool QgeWsiDriver::isWindow(HWND hWindow) {
    return true;
  }

  bool QgeWsiDriver::isMinimized(HWND hWindow) {
    return false;
  }

  bool QgeWsiDriver::isOccluded(HWND hWindow) {
    return false;
  }

  void QgeWsiDriver::updateFullscreenWindow(HMONITOR hMonitor, HWND hWindow, bool forceTopmost) {
  }

  VkResult QgeWsiDriver::createSurface(HWND hWindow, PFN_vkGetInstanceProcAddr pfnVkGetInstanceProcAddr, VkInstance instance, VkSurfaceKHR* pSurface) {
    return VK_ERROR_EXTENSION_NOT_PRESENT;
  }

}

#endif

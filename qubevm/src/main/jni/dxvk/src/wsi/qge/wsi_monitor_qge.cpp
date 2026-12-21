// qube: qge wsi backend for dxvk native
#if defined(DXVK_WSI_QGE)

#include "wsi_platform_qge.h"
#include "../wsi_monitor.h"

namespace dxvk::wsi {

  HMONITOR QgeWsiDriver::getDefaultMonitor() {
    return reinterpret_cast<HMONITOR>(1);
  }

  HMONITOR QgeWsiDriver::enumMonitors(uint32_t index) {
    return index == 0 ? getDefaultMonitor() : nullptr;
  }

  HMONITOR QgeWsiDriver::enumMonitors(const LUID *adapterLUID[], uint32_t numLUIDs, uint32_t index) {
    return enumMonitors(index);
  }

  bool QgeWsiDriver::getDisplayName(HMONITOR hMonitor, WCHAR (&Name)[32]) {
    if (!hMonitor)
      return false;
    const char* name = "\\\\.\\DISPLAY1";
    for (size_t i = 0; i < 31 && name[i]; i++)
      Name[i] = static_cast<WCHAR>(name[i]);
    Name[12] = 0;
    return true;
  }

  bool QgeWsiDriver::getDesktopCoordinates(HMONITOR hMonitor, RECT* pRect) {
    if (!hMonitor || !pRect)
      return false;
    pRect->left = 0;
    pRect->top = 0;
    pRect->right = 640;
    pRect->bottom = 480;
    return true;
  }

  static void fillDefaultMode(WsiMode* pMode) {
    pMode->width = 640;
    pMode->height = 480;
    pMode->refreshRate = WsiRational{ 60, 1 };
    pMode->bitsPerPixel = 32;
    pMode->interlaced = false;
  }

  bool QgeWsiDriver::getDisplayMode(HMONITOR hMonitor, uint32_t modeNumber, WsiMode* pMode) {
    if (!hMonitor || !pMode || modeNumber > 0)
      return false;
    fillDefaultMode(pMode);
    return true;
  }

  bool QgeWsiDriver::getCurrentDisplayMode(HMONITOR hMonitor, WsiMode* pMode) {
    if (!hMonitor || !pMode)
      return false;
    fillDefaultMode(pMode);
    return true;
  }

  bool QgeWsiDriver::getDesktopDisplayMode(HMONITOR hMonitor, WsiMode* pMode) {
    return getCurrentDisplayMode(hMonitor, pMode);
  }

  WsiEdidData QgeWsiDriver::getMonitorEdid(HMONITOR hMonitor) {
    return {};
  }

}

#endif

// qube: qge wsi backend for dxvk native
#if defined(DXVK_WSI_QGE)

#include "wsi_platform_qge.h"

namespace dxvk::wsi {

  std::vector<const char *> QgeWsiDriver::getInstanceExtensions() {
    return {};
  }

  static bool createQgeWsiDriver(WsiDriver **driver) {
    *driver = new QgeWsiDriver();
    return true;
  }

  WsiBootstrap QgeWSI = {
    "QGE",
    createQgeWsiDriver
  };

}

#endif

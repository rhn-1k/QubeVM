/*

 QEMU VMware Super Video Graphics Array 2 [SVGA-II]

 Copyright (c) 2026 QEMU VMVGA (https://github.com/qemus/qemu-vmvga)

 Permission is hereby granted, free of charge, to any person obtaining a copy
 of this software and associated documentation files (the "Software"), to deal
 in the Software without restriction, including without limitation the rights
 to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 copies of the Software, and to permit persons to whom the Software is
 furnished to do so, subject to the following conditions:

 The above copyright notice and this permission notice shall be included in
 all copies or substantial portions of the Software.

 THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL
 THE AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN
 THE SOFTWARE.

*/

#include "qemu/osdep.h"
#include "qapi/error.h"

#include "include/vmware_vga_dxvk_wsi.h"

struct vmsvga3d_dxvk_wsi_s {
    uint32_t magic;
    uint32_t width;
    uint32_t height;
};

#define VMSVGA3D_DXVK_WSI_MAGIC 0x56575349u
#define VMSVGA3D_DXVK_DEFAULT_WIDTH 640
#define VMSVGA3D_DXVK_DEFAULT_HEIGHT 480

VMSVGA3DDxvkWsi *vmsvga3d_dxvk_wsi_create(uint32_t width, uint32_t height,
                                            Error **errp)
{
    VMSVGA3DDxvkWsi *wsi = g_try_new0(VMSVGA3DDxvkWsi, 1);
    if (wsi == NULL) {
        error_setg(errp, "failed to allocate DXVK QGE WSI state");
        return NULL;
    }

    wsi->magic = VMSVGA3D_DXVK_WSI_MAGIC;
    vmsvga3d_dxvk_wsi_resize(wsi, width, height);

    return wsi;
}

void vmsvga3d_dxvk_wsi_destroy(VMSVGA3DDxvkWsi *wsi)
{
    if (wsi == NULL) {
        return;
    }

    wsi->magic = 0;
    g_free(wsi);
}

void vmsvga3d_dxvk_wsi_resize(VMSVGA3DDxvkWsi *wsi, uint32_t width,
                               uint32_t height)
{
    if (wsi == NULL) {
        return;
    }

    wsi->width = width != 0 ? width : VMSVGA3D_DXVK_DEFAULT_WIDTH;
    wsi->height = height != 0 ? height : VMSVGA3D_DXVK_DEFAULT_HEIGHT;
}

void *vmsvga3d_dxvk_wsi_window(VMSVGA3DDxvkWsi *wsi)
{
    return wsi;
}

/*

 QEMU VMware Super Video Graphics Array 2 [SVGA-II]

 Copyright (c) 2026 QEMU VMVGA (https://github.com/qemus/qemu-vmvga)

 Copyright (c) 2026 Rhn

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

#ifndef QEMU_VMVGA_COMPAT_H
#define QEMU_VMVGA_COMPAT_H

#include "hw/pci/pci.h"
#include "hw/qdev-properties.h"
#include "exec/cpu-common.h"
#include "exec/address-spaces.h"
// qube: Use exec/memory.h instead of exec/ram_addr.h in QEMU 7.2.22
#include "exec/memory.h"
#include "qemu/module.h"
#include "qom/object.h"
#include "ui/console.h"

static inline void vmvga_console_mouse_set(QemuConsole *con, int x, int y,
                                            bool on)
{
      dpy_mouse_set(con, x, y, on);
}

static inline void vmvga_console_update(QemuConsole *con, int x, int y,
                                        int w, int h)
{
      dpy_gfx_update(con, x, y, w, h);
}

static inline void vmvga_console_set_cursor(QemuConsole *con,
                                            QEMUCursor *cursor)
{
      dpy_cursor_define(con, cursor);
}

static inline void vmvga_console_set_surface(QemuConsole *con,
                                             DisplaySurface *surface)
{
      dpy_gfx_replace_surface(con, surface);
}

static inline QemuConsole *vmvga_graphic_console_create(
    DeviceState *dev, uint32_t head, const GraphicHwOps *ops, void *opaque)
{
      return graphic_console_init(dev, head, ops, opaque);
}

static inline void vmvga_cursor_unref(QEMUCursor *cursor)
{
      cursor_put(cursor);
}

static inline void vmvga_ram_set_migration_id(MemoryRegion *mr,
                                               DeviceState *dev,
                                               const char *name)
{
      qemu_ram_unset_idstr(mr->ram_block);
      qemu_ram_set_idstr(mr->ram_block, name, dev);
}

// qube: Use memory_region_set_dirty() in QEMU 7.2.22 to avoid target dependent headers
static inline void vmvga_memory_region_set_dirty_mask(MemoryRegion *mr,
                                                       hwaddr addr,
                                                       hwaddr size,
                                                       uint8_t mask)
{
      if (mask == 0 || size == 0) {
            return;
      }

      memory_region_set_dirty(mr, addr, size);
}

#define VMVGA_SET_LEGACY_RESET(_dc, _reset) ((_dc)->reset = (_reset))
#define VMVGA_PROPERTY_QUALIFIER
#define VMVGA_PROPERTY_END DEFINE_PROP_END_OF_LIST(),
#define VMVGA_CLASS_INIT_DATA void *
#define VMVGA_GLOBAL_VMSTATE_PROPERTY(_state, _field) \
    DEFINE_PROP_BOOL("global-vmstate", _state, _field, false),
#define VMVGA_GFX_UPDATE_RET void
#define VMVGA_GFX_UPDATE_FALLBACK(_s) \
    do { \
          (_s)->vga.hw_ops->gfx_update(&(_s)->vga); \
          return; \
    } while (0)
#define VMVGA_GFX_UPDATE_DONE() return

#endif

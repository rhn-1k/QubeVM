/*
Copyright (C) Rhn 2026
 */
package com.max2idea.android.qube.machine;

public final class GraphicsCapabilities {
    // Some variants gets -device instead of -vga, see VMExecutor.java
    // x86
    public static final String VIRTIO = "virtio";
    public static final String VIRTIO_VGA = "virtio-vga";
    public static final String VIRTIO_VGA_GL = "virtio-vga-gl";
    public static final String VMVGA = "vmvga";
    public static final String VMVGA_9 = "vmvga,vgpu=9";
    public static final String VMVGA_10 = "vmvga,vgpu=10";
    public static final String VMVGA_11 = "vmvga,vgpu=11";
    public static final String VMVGA_DEBUG = "vmvga,debug=on";
    public static final String VMVGA_9_DEBUG = "vmvga,vgpu=9,debug=on";
    public static final String VMVGA_10_DEBUG = "vmvga,vgpu=10,debug=on";
    public static final String VMVGA_11_DEBUG = "vmvga,vgpu=11,debug=on";

    public static final String VMVGA_9_LABEL = "vmvga (9.0c)";
    public static final String VMVGA_10_LABEL = "vmvga (10)";
    public static final String VMVGA_11_LABEL = "vmvga (11)";
    public static final String VMVGA_9_DEBUG_LABEL = "vmvga (9.0c, debug)";
    public static final String VMVGA_10_DEBUG_LABEL = "vmvga (10, debug)";
    public static final String VMVGA_11_DEBUG_LABEL = "vmvga (11, debug)";
    // Arm
    public static final String VIRTIO_GPU_GL_DEVICE = "virtio-gpu-gl-device";
    public static final String VIRTIO_GPU_GL_PCI = "virtio-gpu-gl-pci";

    public static boolean isDeviceBackedGpu(String vga) {
        return vga != null && (
                vga.startsWith("virtio-gpu") ||
                vga.startsWith("virtio-vga") ||
                vga.equals("ati-vga") ||
                vga.equals("cirrus-vga") ||
                vga.equals("isa-cirrus-vga") ||
                vga.equals("bochs-display") ||
                vga.equals("ramfb") ||
                vga.startsWith(VMVGA)
        );
    }

    //video memory
    public static boolean supportsVideoMemory(String vga) {
        return vga != null && (
                vga.equals("std") ||
                vga.equals("vmware") ||
                vga.startsWith(VMVGA) ||
                vga.equals("ati-vga") ||
                vga.equals("bochs-display") ||
                vga.equals("qxl")
        );
    }

    public static boolean isVirglGpu(String vga) {
        return vga != null && vga.contains("-gl");
    }

    public static boolean requiresGlDisplay(String vga) {
        return isVirglGpu(vga);
    }

    // Venus needs host blob resources, only works for the wired virtio devices, other virgl entries aren't
    // Venus validated, so the accelerator switch is only offered there
    public static boolean supportsVenus(String vga) {
        return VIRTIO_VGA_GL.equals(vga) || VIRTIO_GPU_GL_DEVICE.equals(vga) || VIRTIO_GPU_GL_PCI.equals(vga);
    }

    public static boolean supportsCustomVkDriver(String vga) {
        return vga != null && vga.startsWith(VMVGA);
    }

    public static String getDisplayBackend(String vga) {
        if (requiresGlDisplay(vga)) {
            // qube-qge is our own -display type
            // it's more optimized because receives frames directly from qemu
            return "qube-qge,gl=on";
        } else {
            return null;
        }
    }

    public static String getVgaDisplayName(String vga) {
        if (VMVGA_9.equals(vga)) {
            return VMVGA_9_LABEL;
        }
        if (VMVGA_10.equals(vga)) {
            return VMVGA_10_LABEL;
        }
        if (VMVGA_11.equals(vga)) {
            return VMVGA_11_LABEL;
        }
        if (VMVGA_9_DEBUG.equals(vga)) {
            return VMVGA_9_DEBUG_LABEL;
        }
        if (VMVGA_10_DEBUG.equals(vga)) {
            return VMVGA_10_DEBUG_LABEL;
        }
        if (VMVGA_11_DEBUG.equals(vga)) {
            return VMVGA_11_DEBUG_LABEL;
        }
        return vga;
    }

    public static String getVgaFromDisplayName(String display) {
        if (VMVGA_9_LABEL.equals(display)) {
            return VMVGA_9;
        }
        if (VMVGA_10_LABEL.equals(display)) {
            return VMVGA_10;
        }
        if (VMVGA_11_LABEL.equals(display)) {
            return VMVGA_11;
        }
        if (VMVGA_9_DEBUG_LABEL.equals(display)) {
            return VMVGA_9_DEBUG;
        }
        if (VMVGA_10_DEBUG_LABEL.equals(display)) {
            return VMVGA_10_DEBUG;
        }
        if (VMVGA_11_DEBUG_LABEL.equals(display)) {
            return VMVGA_11_DEBUG;
        }
        return display;
    }
}

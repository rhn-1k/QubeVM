/*
Copyright (C) Max Kastanas 2012
Copyright (C) Rhn 2026
 */
package com.max2idea.android.qube.machine;

import android.content.Context;

import com.qube.emu.lib.R;
import com.max2idea.android.qube.install.Installer;
import com.max2idea.android.qube.main.Config;
import com.max2idea.android.qube.main.QubeApplication;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;

/**
 * A simple utility class to retrieved often long architecture attribute lists
 */
public class ArchDefinitions {
    private static String TAG = "ArchDefinitions";

    public static ArrayList<String> getSoundcards(Context context) {
        ArrayList<String> commonSoundcards = new ArrayList<>();
        commonSoundcards.addAll(Arrays.asList(Installer.getAttrs(context, R.raw.common_soundcards)));
        return commonSoundcards;
    }

    public static ArrayList<String> getNetworkDevices(Context context) {
        ArrayList<String> commonNetworkCards = new ArrayList<>();
        commonNetworkCards.addAll(Arrays.asList(Installer.getAttrs(context, R.raw.common_nic_cards)));

        ArrayList<String> networkCards = new ArrayList<>();
        switch (QubeApplication.arch) {
            case x86:
            case x86_64:
                networkCards.addAll(commonNetworkCards);
                networkCards.add("e1000e");
                networkCards.add("ne2k_isa");
                break;
            case arm:
            case aarch64:
                networkCards.addAll(commonNetworkCards);
                networkCards.addAll(Arrays.asList(Installer.getAttrs(context, R.raw.arm_nic_cards)));
                break;
            case ppc:
            case ppc64:
                networkCards.addAll(commonNetworkCards);
                break;
            case sparc:
                networkCards.addAll(Arrays.asList(Installer.getAttrs(context, R.raw.sparc_nic_cards)));
                break;
            case m68k:
                networkCards.addAll(Arrays.asList(Installer.getAttrs(context, R.raw.m68k_nic_cards)));
                break;
            case hppa:
                networkCards.addAll(Arrays.asList(Installer.getAttrs(context, R.raw.hppa_nic_cards)));
                break;
        }
        return networkCards;
    }

    public static ArrayList<String> getVGAValues(Context context) {
        ArrayList<String> vgaValues = new ArrayList<>();
        if (QubeApplication.arch == Config.Arch.x86 || QubeApplication.arch == Config.Arch.x86_64
                || QubeApplication.arch == Config.Arch.arm || QubeApplication.arch == Config.Arch.aarch64
                || QubeApplication.arch == Config.Arch.ppc || QubeApplication.arch == Config.Arch.ppc64) {
            vgaValues.add("std");
        }

        if (QubeApplication.arch == Config.Arch.x86 || QubeApplication.arch == Config.Arch.x86_64) {
            vgaValues.add("cirrus");
            vgaValues.add("vmware");
            vgaValues.add("ati-vga");
            vgaValues.add("bochs-display");
            vgaValues.add("isa-cirrus-vga");
            vgaValues.add("virtio-gpu-pci");
            vgaValues.add(GraphicsCapabilities.VIRTIO);
            vgaValues.add(GraphicsCapabilities.VIRTIO_GPU_GL_PCI);
            vgaValues.add(GraphicsCapabilities.VIRTIO_VGA);
            vgaValues.add(GraphicsCapabilities.VIRTIO_VGA_GL);
        }

        if (QubeApplication.arch == Config.Arch.arm || QubeApplication.arch == Config.Arch.aarch64) {
            vgaValues.add("ramfb");
            vgaValues.add("virtio-gpu-pci");
            vgaValues.add(GraphicsCapabilities.VIRTIO_GPU_GL_DEVICE);
            vgaValues.add(GraphicsCapabilities.VIRTIO_GPU_GL_PCI);
        }

        if (QubeApplication.arch == Config.Arch.ppc || QubeApplication.arch == Config.Arch.ppc64) {
            vgaValues.add("ati-vga");
            vgaValues.add("cirrus-vga");
            vgaValues.add("bochs-display");
            vgaValues.add("virtio-gpu-pci");
            vgaValues.add(GraphicsCapabilities.VIRTIO_VGA);
            vgaValues.add(GraphicsCapabilities.VIRTIO_GPU_GL_PCI);
            vgaValues.add(GraphicsCapabilities.VIRTIO_VGA_GL);
        }

        if (QubeApplication.arch == Config.Arch.sparc) {
            vgaValues.add("tcx");
            vgaValues.add("cg3");
        }

        // nographic for headless runs
        vgaValues.add("nographic");
        return vgaValues;
    }

    public static ArrayList<String> getKeyboardValues(Context context) {
        ArrayList<String> arrList = new ArrayList<>();
        // same assets the installer copies to the base dir, read from here
        // since the spinner is filled before the first launch install runs
        try {
            for (String name : context.getAssets().list("roms/keymaps")) {
                // meson.build is copied along with the keymaps
                // we don't need it
                if (!name.equals("meson.build"))
                    arrList.add(name);
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        Collections.sort(arrList);
        // default layout first so the spinner starts on it
        if (arrList.remove(Config.defaultKeyboardLayout))
            arrList.add(0, Config.defaultKeyboardLayout);
        return arrList;
    }

    public static ArrayList<String> getMouseValues(Context context) {
        ArrayList<String> arrList = new ArrayList<>();

        // Some architectures use their own models, so no mouse values for them
        if (QubeApplication.arch == Config.Arch.sparc || QubeApplication.arch == Config.Arch.m68k || QubeApplication.arch == Config.Arch.hppa)
            return arrList;

        arrList.add("ps2");
        arrList.add("usb-mouse");
        arrList.add("usb-tablet");

        if (QubeApplication.arch == Config.Arch.x86 || QubeApplication.arch == Config.Arch.x86_64 || QubeApplication.arch == Config.Arch.arm || QubeApplication.arch == Config.Arch.aarch64 || QubeApplication.arch == Config.Arch.ppc || QubeApplication.arch == Config.Arch.ppc64) {
            arrList.add("virtio-mouse-pci");
            arrList.add("virtio-tablet-pci");
        }

        if (QubeApplication.arch == Config.Arch.arm || QubeApplication.arch == Config.Arch.aarch64) {
            arrList.add("virtio-mouse-device");
            arrList.add("virtio-tablet-device");
        }

        return arrList;
    }

    public static ArrayList<String> getUIValues() {
        ArrayList<String> arrList = new ArrayList<>();
        arrList.add("QGE");
        arrList.add("VNC");
        return arrList;
    }

    public static Config.Arch parseStoredArch(String stored) {
        if (stored == null) {
            return null;
        }
        switch (stored) {
            case "x86":
                return Config.Arch.x86_64;
            case "ARM":
            case "arm":
            case "arm64":
            case "aarch64":
                return Config.Arch.aarch64;
            case "PPC":
            case "ppc":
                return Config.Arch.ppc64;
            case "SPARC":
                return Config.Arch.sparc;
            default:
                try {
                    return Config.Arch.valueOf(stored);
                } catch (IllegalArgumentException ex) {
                    return null;
                }
        }
    }

    public static ArrayList<String> getArchitectureValues(Context context) {
        ArrayList<String> arrList = new ArrayList<>();
        dalvik.system.BaseDexClassLoader loader = (dalvik.system.BaseDexClassLoader) context.getClassLoader();

        // Load the QEMU guest architectures based on the libs directory
        // because it's more solid
        for (Config.Arch arch : Config.Arch.values()) {
            if (loader.findLibrary("qemu-system-" + arch.name()) != null)
                arrList.add(arch.name());
        }
        return arrList;
    }

    public static ArrayList<String> getMachineValues(Context context) {
        ArrayList<String> machinesList = new ArrayList<>();
        machinesList.add(context.getString(R.string.none));
        machinesList.add("New");
        return machinesList;
    }

    public static ArrayList<String> getCpuValues(Context context) {
        ArrayList<String> arrList = new ArrayList<>();
        switch (QubeApplication.arch) {
            case x86:
            case x86_64:
                arrList.add(context.getString(R.string.default_option));
                arrList.addAll(Arrays.asList(Installer.getAttrs(context, R.raw.x86_cpu)));
                break;
            case arm:
            case aarch64:
                arrList.add(context.getString(R.string.default_option));
                arrList.addAll(Arrays.asList(Installer.getAttrs(context, R.raw.arm_cpu)));
                break;
            case ppc:
            case ppc64:
                arrList.add(context.getString(R.string.default_option));
                arrList.addAll(Arrays.asList(Installer.getAttrs(context, R.raw.ppc_cpu)));
                break;
            case sparc:
                arrList.add(context.getString(R.string.default_option));
                arrList.addAll(Arrays.asList(Installer.getAttrs(context, R.raw.sparc_cpu)));
                break;
            case m68k:
                arrList.add(context.getString(R.string.default_option));
                arrList.addAll(Arrays.asList(Installer.getAttrs(context, R.raw.m68k_cpu)));
                break;
            case hppa:
                arrList.add(context.getString(R.string.default_option));
                arrList.addAll(Arrays.asList(Installer.getAttrs(context, R.raw.hppa_cpu)));
                break;
        }

        if (QubeApplication.arch == Config.Arch.x86 || QubeApplication.arch == Config.Arch.x86_64 || QubeApplication.arch == Config.Arch.arm || QubeApplication.arch == Config.Arch.aarch64)
            arrList.add("host");
        return arrList;
    }

    public static ArrayList<String> getMachineTypeValues(Context context) {
        ArrayList<String> arrList = new ArrayList<>();
        switch (QubeApplication.arch) {
            case x86:
            case x86_64:
                arrList.add(context.getString(R.string.default_option));
                arrList.addAll(Arrays.asList(Installer.getAttrs(context, R.raw.x86_machine_types)));
                break;
            case arm:
            case aarch64:
                arrList.addAll(Arrays.asList(Installer.getAttrs(context, R.raw.arm_machine_types)));
                break;
            case ppc:
            case ppc64:
                arrList.add(context.getString(R.string.default_option));
                arrList.addAll(Arrays.asList(Installer.getAttrs(context, R.raw.ppc_machine_types)));
                break;
            case sparc:
                arrList.add(context.getString(R.string.default_option));
                arrList.addAll(Arrays.asList(Installer.getAttrs(context, R.raw.sparc_machine_types)));
                break;
            case m68k:
                arrList.add(context.getString(R.string.default_option));
                arrList.addAll(Arrays.asList(Installer.getAttrs(context, R.raw.m68k_machine_types)));
                break;
            case hppa:
                arrList.add(context.getString(R.string.default_option));
                arrList.addAll(Arrays.asList(Installer.getAttrs(context, R.raw.hppa_machine_types)));
                break;
        }
        return arrList;
    }
}

/*
Copyright (C) Max Kastanas 2012
Copyright (C) Rhn 2026
 */
package com.max2idea.android.qube.jni;

import com.max2idea.android.qube.files.VkDrivers;
import android.content.Context;
import android.content.Intent;
import android.system.ErrnoException;
import android.system.Os;
import android.util.Log;
import android.view.Gravity;

import com.qube.emu.lib.BuildConfig;
import com.qube.emu.lib.R;
import com.max2idea.android.qube.files.FileUtils;
import com.max2idea.android.qube.machine.GraphicsCapabilities;
import com.max2idea.android.qube.machine.Machine;
import com.max2idea.android.qube.machine.MachineController;
import com.max2idea.android.qube.machine.MachineService;
import com.max2idea.android.qube.machine.MachineExecutor;
import com.max2idea.android.qube.serial.SerialPortConfig;
import com.max2idea.android.qube.machine.StorageDeviceConfig;
import com.max2idea.android.qube.main.Config;
import com.max2idea.android.qube.main.QubeApplication;
import com.max2idea.android.qube.main.QubeSettingsManager;
import com.max2idea.android.qube.qmp.QmpClient;
import com.max2idea.android.qube.toast.ToastUtils;


import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Arrays;


/**
 * Class is used to start and stop the qemu process and communicate file descriptions, mouse,
 * and keyboard events.
 */
class VMExecutor extends MachineExecutor {
    private static final String TAG = "VMExecutor";

    //TODO: make this a proper singleton but the views should not be able to access it
    private static VMExecutor mInstance;

    VMExecutor(MachineController machineController) {
        super(machineController);
        mInstance = this;
    }

    //JNI Methods
    private native String start(String storage_dir, String base_dir,
                                String lib_filename, String lib_path,
                                Object[] params);

    private native String stop(int restart);

    public native void nativeRefreshScreen(int value);

    /**
     * Prints parameters in qemu format
     *
     * @param params Parameters to be printed
     */
    public void printParams(String[] params) {
        Log.d(TAG, "Params:");
        for (int i = 0; i < params.length; i++) {
            Log.d(TAG, i + ": " + params[i]);
        }
    }

    // Translate to QEMU format
    private String getSoundCard() {
        if (Config.enableQGESound && getMachine().getSoundCard() != null && !getMachine().getSoundCard().equalsIgnoreCase(Config.NONE))
            return getMachine().getSoundCard();
        return null;
    }

    private String getQemuLibrary() {
        switch (QubeApplication.arch) {
            case x86:
                return "libqemu-system-i386.so";
            case x86_64:
                return "libqemu-system-x86_64.so";
            case arm:
                return "libqemu-system-arm.so";
            case aarch64:
                return "libqemu-system-aarch64.so";
            case ppc:
                return "libqemu-system-ppc.so";
            case ppc64:
                return "libqemu-system-ppc64.so";
            case sparc:
                return "libqemu-system-sparc.so";
            case m68k:
                return "libqemu-system-m68k.so";
            default:
                throw new IllegalStateException("Unexpected value: " + QubeApplication.arch);
        }
    }

    private String[] prepareParams(Context context) throws Exception {
        ArrayList<String> paramsList = new ArrayList<>();
        paramsList.add(getQemuLibrary());
        addUIOptions(context, paramsList);
        addCpuBoardOptions(paramsList);
        addDrives(paramsList);
        addBootOptions(paramsList);
        addGraphicsOptions(context, paramsList);
        addAudioOptions(paramsList);
        addNetworkOptions(paramsList);
        addSerialOptions(paramsList);
        addGenericOptions(context, paramsList);
        addAdvancedOptions(paramsList);
        addAccelerationOptions(paramsList);
        return paramsList.toArray(new String[0]);
    }

    private void addUIOptions(Context context, ArrayList<String> paramsList) {
        boolean headless = Machine.isNoGraphic(getMachine().getVga());
        if (headless) {
            // Headless, no display backend and no VNC server to open
        } else if (getMachine().getRenderer() == 1) {
            paramsList.add("-vnc");
            String vncHost = Config.defaultVNCHost;
            if (QubeSettingsManager.getEnableExternalVNC(context)) {
                // Allow connections from outside localhost
                vncHost = "0.0.0.0";
            }
            paramsList.add(vncHost + ":" + Config.defaultVNCPort);
        } else {
            // Using our own wrapper
            paramsList.add("-display");
            paramsList.add("qube-qge");
        }

        // The keyboard layout only matters with a display
        if (!headless && getMachine().getKeyboard() != null) {
            paramsList.add("-k");
            paramsList.add(getMachine().getKeyboard());
        }

        String mouse = getMachine().getMouse();
        // Arm has no ps2 keyboard, so it needs usb-kbd, which in turn needs a usb controller
        if (QubeApplication.arch == Config.Arch.arm || QubeApplication.arch == Config.Arch.aarch64) {
            paramsList.add("-device");
            paramsList.add("qemu-xhci");
            paramsList.add("-usb");
            paramsList.add("-device");
            paramsList.add("usb-kbd");
        } else if (mouse != null && mouse.startsWith("usb-")) {
            paramsList.add("-usb");
        }

        if (mouse != null && !mouse.equals("ps2")) {
            // virtio input devices don't need the USB controller
            paramsList.add("-device");
            paramsList.add(mouse);
        }
    }

    private void addAdvancedOptions(ArrayList<String> paramsList) {

        if (getMachine().getExtraParams() != null && !getMachine().getExtraParams().trim().equals("")) {
            String[] paramsTmp = getMachine().getExtraParams().split(" ");
            paramsList.addAll(Arrays.asList(paramsTmp));
        }
    }

    private void addAudioOptions(ArrayList<String> paramsList) {
        // Native AAudio path via qube-audio
        String soundCard = getSoundCard();
        if (soundCard == null) {
            return;
        }
        paramsList.add("-audiodev");
        paramsList.add("qube,id=audio_out");

        if (soundCard.toLowerCase().endsWith("intel-hda")) {
            // intel-hda and ich9-intel-hda are only controllers, they need a codec
            // Use hda-output (not duplex/micro) since our audiodev is output only
            paramsList.add("-device");
            paramsList.add(soundCard);
            paramsList.add("-device");
            paramsList.add("hda-output,audiodev=audio_out");
        } else {
            paramsList.add("-device");
            paramsList.add(soundCard + ",audiodev=audio_out");
        }
    }

    private void addGenericOptions(Context context, ArrayList<String> paramsList) {
        paramsList.add("-L");
        paramsList.add(QubeApplication.getBasefileDir());
        if (QubeSettingsManager.getEnableQmp(context)) {
            paramsList.add("-qmp");
            if (getQMPAllowExternal()) {
                String qmpParams = "tcp:";
                qmpParams += (":" + Config.QMPPort);
                qmpParams += ",server,nowait";
                paramsList.add(qmpParams);
            } else {
                //Specify a unix local domain as localhost to limit to local connections only
                String qmpParams = "unix:";
                qmpParams += QubeApplication.getLocalQMPSocketPath();
                qmpParams += ",server,nowait";
                paramsList.add(qmpParams);
            }
        }

        //Enable Tracing log
        if (Config.enableTracingLog) {
            paramsList.add("-D");
            paramsList.add(Config.traceLogFile);
            paramsList.add("--trace");
            paramsList.add("events=" + Config.traceEventsFile);
            paramsList.add("--trace");
            paramsList.add("file=" + Config.traceDir);
        }

        paramsList.add("-overcommit");
        paramsList.add("mem-lock=off");

        paramsList.add("-rtc");
        paramsList.add("base=localtime");

    }

    private void addCpuBoardOptions(ArrayList<String> paramsList) {

        // XXX: SMP is not working correctly for some guest OSes
        // so we enable multi core only under KVM
        if (getMachine().getCpuNum() > 1) {
            paramsList.add("-smp");
            paramsList.add(getMachine().getCpuNum() + "");
        }

        StringBuilder machineOpt = new StringBuilder();
        if (getMachineType() != null && !getMachineType().equals(Config.DEFAULT)) {
            machineOpt.append(getMachineType());
        }
        if (getMachine().getDisableAcpi() != 0) {
            if (machineOpt.length() > 0) machineOpt.append(",");
            machineOpt.append("acpi=off"); //disable ACPI
        }
        if (getMachine().getDisableHPET() != 0) {
            if (machineOpt.length() > 0) machineOpt.append(",");
            machineOpt.append("hpet=off"); //disable HPET
        }
        if (getMachine().getVga() != null && getMachine().getVga().startsWith(GraphicsCapabilities.VMVGA)) {
            if (machineOpt.length() > 0) machineOpt.append(",");
            machineOpt.append("vmport=on");
        }
        if (machineOpt.length() > 0) {
            paramsList.add("-M");
            paramsList.add(machineOpt.toString());
        }

        // XXX: QEMU 7.x has spaces between SPARC cpu names
        // we add them inside a quote to prevent crash
        String cpu = getMachine().getCpu();
        if (getMachine().getCpu() != null && getMachine().getCpu().contains(" "))
            cpu = "'" + getMachine().getCpu() + "'";

        //XXX: we disable tsc feature for x86 since some guests are kernel panicking
        // if the cpu has not specified by user we use the internal qemu32/64
        if (getMachine().getDisableTSC() == 1 && (QubeApplication.arch == Config.Arch.x86 || QubeApplication.arch == Config.Arch.x86_64)) {
            if (cpu == null || cpu.equals(Config.DEFAULT)) {
                if (QubeApplication.arch == Config.Arch.x86)
                    cpu = "qemu32";
                else if (QubeApplication.arch == Config.Arch.x86_64)
                    cpu = "qemu64";
            }
            cpu += ",-tsc";
        }

        if (cpu != null && !cpu.equals(Config.DEFAULT)) {
            paramsList.add("-cpu");
            paramsList.add(cpu);
        }

        paramsList.add("-m");
        paramsList.add(getMachine().getMemory() + "");
    }


    private void addAccelerationOptions(ArrayList<String> paramsList) {

        // XXX: we add the acceleration options after the extra params
        // this is due to QEMU applying the first instance of this option
        // so the extra params cannot override it
        if (getMachine().getEnableKVM() != 0) {
            paramsList.add("-accel");
            paramsList.add("kvm");
        } else {
            paramsList.add("-accel");
            String tcgParams = "tcg";
            if (getMachine().getEnableMTTCG() != 0) {
                tcgParams += ",thread=multi";
            } else {
                tcgParams += ",thread=single";
            }
            if (getMachine().getTcgBuffer() > 0) {
                tcgParams += ",tb-size=" + getMachine().getTcgBuffer();
            }
            paramsList.add(tcgParams);
        }
    }

    private String getMachineType() {
        return getMachine().getMachineType();
    }

    private void addNetworkOptions(ArrayList<String> paramsList) throws Exception {

        String network = getNetCfg();
        String networkCard = getNicCard();

        if (network == null || network.equals("none")) {
            paramsList.add("-net");
            paramsList.add("none");
            return;
        }

        // User config
        if (network.equals("user")) {
            String netdevParams = "user,id=net0";
            String hostFwd = getHostFwd();
            if (hostFwd != null) {

                //hostfwd=[tcp|udp]:[hostaddr]:hostport-[guestaddr]:guestport{,hostfwd=...}
                // example forward ssh from guest port 2222 to guest port 22:
                // hostfwd=tcp::2222-:22
                if (hostFwd.startsWith("hostfwd")) {
                    throw new Exception("Invalid format for Host Forward, should be: tcp:hostport1:guestport1,udp:hostport2:questport2,...");
                }
                String[] hostFwdParams = hostFwd.split(",");
                for (int i = 0; i < hostFwdParams.length; i++) {
                    String[] hostfwdparam = hostFwdParams[i].split(":");
                    netdevParams += (",hostfwd=" + hostfwdparam[0] + "::" + hostfwdparam[1] + "-:" + hostfwdparam[2]);
                }
            }
            // XXX: Some network cards are created by the board itself,
            // So we attach the backend with nic instead
            if (networkCard != null && (networkCard.equals("lance")
                    || networkCard.equals("dp8393x")
                    || networkCard.equals("mcf_fec"))) {
                paramsList.add("-nic");
                paramsList.add(netdevParams.replace("user,id=net0", "user") + ",model=" + networkCard);
                return;
            }

            paramsList.add("-netdev");
            paramsList.add(netdevParams);
        }

        paramsList.add("-device");
        paramsList.add(networkCard + ",netdev=net0");
    }

    private String getHostFwd() {
        if (getMachine().getNetwork().equals(Config.USER)) {
            if (getMachine().getHostFwd() != null && !getMachine().getHostFwd().equals(""))
                return getMachine().getHostFwd();
        }
        return null;
    }

    private String getNicCard() {
        if (getMachine().getNetwork() == null || getMachine().getNetwork().equals(Config.NONE)) {
            return null;
        } else if (getMachine().getNetwork().equals(Config.USER)) {
            return getMachine().getNetworkCard();
        }
        return null;
    }

    private String getNetCfg() {
        if (getMachine().getNetwork() == null || getMachine().getNetwork().equals(Config.NONE)) {
            return "none";
        } else if (getMachine().getNetwork().equals(Config.USER)) {
            return "user";
        }
        return null;
    }

    private void addGraphicsOptions(Context context, ArrayList<String> paramsList) {
        // No vga for m68k
        if (QubeApplication.arch == Config.Arch.m68k) {
            return;
        }
        String vga = getMachine().getVga();
        if (vga != null) {
            if (vga.equals(Config.DEFAULT)) {
                //do nothing
            } else if (vga.equals("nographic")) {
                paramsList.add("-nographic");
            } else if (GraphicsCapabilities.isDeviceBackedGpu(vga)) {
                // q35 machine adds default VGA, stealing it from our GL device
                // so we set -vga none to prevent it from choosing
                paramsList.add("-vga");
                paramsList.add("none");

                String deviceStr = vga;

                boolean venus = BuildConfig.USE_VENUS && GraphicsCapabilities.supportsVenus(vga) && getMachine().getEnableVenus() == 1;
                if (venus) {
                    // Venus needs QEMU's blob-resource machinery
                    // a "hostmem" window on the device plus a shared
                    // host-visible memory-backend for the whole VM
                    paramsList.add("-object");
                    paramsList.add("memory-backend-memfd,id=venusmem,size=" + getMachine().getMemory() + "M");
                    paramsList.add("-machine");
                    paramsList.add("memory-backend=venusmem");
                    deviceStr += ",blob=on,venus=on";
                    if (getMachine().getVenusHostMem() > 0) {
                        deviceStr += ",hostmem=" + getMachine().getVenusHostMem() + "M";
                    }
                } else if (GraphicsCapabilities.supportsVideoMemory(vga) && getMachine().getVideoMemory() > 0) {
                    if (vga.equals("bochs-display")) {
                        deviceStr += ",vgamem=" + getMachine().getVideoMemory() + "M";
                    } else {
                        deviceStr += ",vgamem_mb=" + getMachine().getVideoMemory();
                    }
                }

                paramsList.add("-device");
                paramsList.add(deviceStr);

                // gl devices need a display backend with its own GL context
                // qube-qge is that backend, see qge.c
                String displayBackend = GraphicsCapabilities.getDisplayBackend(vga);
                if (displayBackend != null) {
                    paramsList.add("-display");
                    paramsList.add(displayBackend);
                }
            } else {
                paramsList.add("-vga");
                paramsList.add(vga);

                if (GraphicsCapabilities.supportsVideoMemory(vga) && getMachine().getVideoMemory() > 0) {
                    // VGA class for each video card
                    String vgaClass;
                    if (vga.equals("std")) {
                        vgaClass = "VGA";
                    } else if (vga.equals("cirrus")) {
                        vgaClass = "cirrus-vga";
                    } else {
                        vgaClass = "vmware-svga";
                    }
                    paramsList.add("-global");
                    paramsList.add(vgaClass + ".vgamem_mb=" + getMachine().getVideoMemory());
                }
            }
        }
    }

    private void addBootOptions(ArrayList<String> paramsList) {
        if ("UEFI".equalsIgnoreCase(getMachine().getBiosType())) {
            addUefiFirmware(paramsList);
        } else {
            String bios = getDriveFilePath(getMachine().getBios());
            if (bios != null && !bios.equals(Config.NONE)) {
                paramsList.add("-bios");
                paramsList.add(bios);
            }
            addBiosCmos(paramsList);
        }

        String bootDevice = getBootDevice();
        boolean bootMenu = getMachine().getBootMenu() != 0;
        if (bootDevice != null || bootMenu) {
            StringBuilder bootParams = new StringBuilder();
            if (bootDevice != null) {
                bootParams.append("order=").append(bootDevice);
            }
            if (bootMenu) {
                if (bootParams.length() > 0) {
                    bootParams.append(",");
                }
                bootParams.append("menu=on");
            }
            paramsList.add("-boot");
            paramsList.add(bootParams.toString());
        }

        String kernel = getKernel();
        if (kernel != null && !kernel.equals("")) {
            paramsList.add("-kernel");
            paramsList.add(kernel);
        }

        String initrd = getInitRd();
        if (initrd != null && !initrd.equals("")) {
            paramsList.add("-initrd");
            paramsList.add(initrd);
        }

        String dtb = getDtb();
        if (dtb != null && !dtb.equals("")) {
            paramsList.add("-dtb");
            paramsList.add(dtb);
        }

        if (getMachine().getAppend() != null && !getMachine().getAppend().equals("")) {
            paramsList.add("-append");
            paramsList.add(getMachine().getAppend());
        }
    }

    // Bundled qube bios runs only when bios type is default and no bios file is selected
    private boolean isDefaultBios() {
        if (QubeApplication.arch != Config.Arch.x86 && QubeApplication.arch != Config.Arch.x86_64) {
            return false;
        }
        String biosType = getMachine().getBiosType();
        if (biosType != null && !biosType.trim().isEmpty() && !Config.DEFAULT.equalsIgnoreCase(biosType.trim())) {
            return false;
        }
        String bios = getMachine().getBios();
        if (bios == null || bios.trim().isEmpty()) {
            return true;
        }
        return Config.NONE.equalsIgnoreCase(bios.trim()) || Config.DEFAULT.equalsIgnoreCase(bios.trim());
    }

    // Keep the bios setup settings of the default bios in one shared file so they survive a shutdown
    private void addBiosCmos(ArrayList<String> paramsList) {
        if (!isDefaultBios()) {
            return;
        }
        File cmos = new File(QubeApplication.getInstance().getFilesDir(), "bios.cmos");
        paramsList.add("-global");
        paramsList.add("mc146818rtc.cmos-file=" + cmos.getAbsolutePath());
    }

    private void addUefiFirmware(ArrayList<String> paramsList) {
        String vars = resolveUefiFirmware(getMachine().getBiosVars(), true);
        if (vars == null) {
            throw new IllegalStateException("UEFI vars firmware is unavailable");
        }

        String code = resolveUefiFirmware(getMachine().getBiosCode(), false);
        if (code != null) {
            paramsList.add("-drive");
            paramsList.add("if=pflash,unit=0,format=raw,readonly=on,file=" + qemuOpt(code));
        }
        paramsList.add("-drive");
        paramsList.add("if=pflash,unit=1,format=raw,file=" + qemuOpt(vars));
    }

    // Resolve Default UEFI settings to the shared bundled Code/Vars files
    private String resolveUefiFirmware(String configuredPath, boolean vars) {
        if (configuredPath == null || configuredPath.trim().isEmpty()
                || Config.DEFAULT.equalsIgnoreCase(configuredPath.trim())) {
            String bundledFilename = getBundledUefiFilename(vars);
            File bundledFile = new File(QubeApplication.getBasefileDir(), bundledFilename);
            if (vars) {
                return getUefiVars(bundledFile, bundledFilename).getAbsolutePath();
            }
            return bundledFile.getAbsolutePath();
        }
        return getDriveFilePath(configuredPath);
    }

    // keep the default UEFI vars file in filesDir so cache clears
    // and installer updates to the bundled EFI/template files don't wipe saved settings
    private File getUefiVars(File templateFile, String filename) {
        File vars = new File(QubeApplication.getInstance().getFilesDir(), filename);
        if (!vars.exists()) {
            try (InputStream in = new FileInputStream(templateFile);
                 OutputStream out = new FileOutputStream(vars)) {
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) {
                    out.write(buf, 0, n);
                }
            } catch (IOException e) {
                vars.delete();
                throw new IllegalStateException("Failed to copy UEFI vars: " + e.getMessage(), e);
            }
        }
        return vars;
    }

    // Select the bundled UEFI filename for the active architecture
    private String getBundledUefiFilename(boolean vars) {
        switch (QubeApplication.arch) {
            case x86:
            case x86_64:
                return vars ? Config.UEFI_X86_VARS : Config.UEFI_X86_CODE;
            case arm:
            case aarch64:
                return vars ? Config.UEFI_ARM_VARS : Config.UEFI_ARM_CODE;
            default:
                throw new IllegalStateException("Bundled UEFI is unavailable for architecture: "
                        + QubeApplication.arch);
        }
    }

    private String getBootDevice() {

        if (QubeApplication.arch == Config.Arch.arm || QubeApplication.arch == Config.Arch.aarch64) {
            return null;
        } else if (getMachine().getBootDevice().equals(Config.DEFAULT)) {
            return null;
        } else if (getMachine().getBootDevice().equals(Config.CDROM)) {
            return "d";
        } else if (getMachine().getBootDevice().equals(Config.FLOPPY)) {
            return "a";
        } else if (getMachine().getBootDevice().equals(Config.HARD_DISK)) {
            return "c";
        }
        return null;
    }

    private String getInitRd() {
        return getDriveFilePath(getMachine().getInitRd());
    }

    private String getKernel() {
        return getDriveFilePath(getMachine().getKernel());
    }

    private String getDtb() {
        return getDriveFilePath(getMachine().getDtb());
    }

    // QEMU splits option strings on ',' so a literal comma must be ",,"
    // only for -drive/-fsdev values
    private static String qemuOpt(String path) {
        return path == null ? null : path.replace(",", ",,");
    }

    public String getDriveFilePath(String driveFilePath) {
        if (driveFilePath == null || driveFilePath.trim().isEmpty()
                || driveFilePath.equals(Config.NONE))
            return null;

        String realPath = FileUtils.getRealPathForFile(QubeApplication.getInstance(), driveFilePath);
        if (realPath != null) {
            Log.d(TAG, "getDriveFilePath: resolved to real path: " + realPath);
            return realPath;
        }

        return FileUtils.getQemuFilePath(driveFilePath);
    }

    public void addDrives(ArrayList<String> paramsList) {
        ArrayList<StorageDeviceConfig> devices = getMachine().getStorageDevices();
        int nvmeIndex = 0;
        int sataIndex = 0;
        int scsiIndex = 0;
        int lsiIndex = 0;
        int espIndex = 0;
        int floppyIndex = 0;
        int ideIndex = 0;
        int virtio9pIndex = 1;
        int vvfatIndex = 1;
        int maxVvfat = StorageDeviceConfig.getMaxDevices(StorageDeviceConfig.TYPE_SHARED, StorageDeviceConfig.IFACE_VVFAT);
        for (int i = 0; i < devices.size(); i++) {
            StorageDeviceConfig dev = devices.get(i);
            if (StorageDeviceConfig.TYPE_SHARED.equals(dev.getDeviceType())) {
                if (!Config.enableSharedFolder || dev.getPath() == null || dev.getPath().trim().isEmpty()) {
                    continue;
                }
                String realPath = FileUtils.getRealPathForSharedFolder(QubeApplication.getInstance(), dev.getPath());
                if (realPath == null) {
                    Log.w(TAG, "Shared folder could not be resolved to a real path, skipping: " + dev.getPath());
                    ToastUtils.toastLong(QubeApplication.getInstance(),
                            QubeApplication.getInstance().getString(R.string.SharedFolderNotSupported));
                    continue;
                }
                // Use unique virtio9p_N or vvfat_N ids so multiple shared folders do not collide in QEMU
                if (StorageDeviceConfig.IFACE_VIRTIO9P.equals(dev.getInterfaceType())) {
                    String fsId = "virtio9p_" + virtio9pIndex;
                    paramsList.add("-fsdev");
                    paramsList.add("local,id=" + fsId + ",path=" + qemuOpt(realPath) + ",security_model=mapped-file");
                    paramsList.add("-device");
                    paramsList.add("virtio-9p-pci,fsdev=" + fsId + ",mount_tag=" + fsId);
                    virtio9pIndex++;
                } else {
                    if (maxVvfat >= 0 && vvfatIndex > maxVvfat) {
                        continue;
                    }
                    String vvfatId = "vvfat_" + vvfatIndex;
                    paramsList.add("-drive");
                    paramsList.add("id=" + vvfatId + ",index=" + ideIndex + ",if=ide,media=disk,format=raw,file=fat:rw:" + qemuOpt(realPath));
                    ideIndex++;
                    vvfatIndex++;
                }
                continue;
            }
            String imagePath = getDriveFilePath(dev.getPath());
            String driveId = dev.getId();
            String devType = dev.getDeviceType();
            if (imagePath == null || imagePath.trim().isEmpty()) {
                if (!StorageDeviceConfig.TYPE_CDROM.equals(devType)
                        && !StorageDeviceConfig.TYPE_USB.equals(devType)) {
                    continue;
                }
                imagePath = "";
            }
            String iface = dev.getInterfaceType();
            String media = StorageDeviceConfig.TYPE_CDROM.equals(devType) ? "cdrom" : "disk";
            // Disk cache setting only applies to hard disks
            String cache = null;
            if (StorageDeviceConfig.TYPE_DISK.equals(devType)) {
                cache = dev.getCache();
            }
            String bootOpt = dev.getBootIndex() >= 0 ? (",bootindex=" + dev.getBootIndex()) : "";

            if (StorageDeviceConfig.TYPE_FLOPPY.equals(devType)) {
                // QEMU limits floppy controller to 2 drives, index 0 and 1
                int maxFloppy = StorageDeviceConfig.getMaxDevices(StorageDeviceConfig.TYPE_FLOPPY);
                if (Config.enableEmulatedFloppy && !imagePath.isEmpty() && (maxFloppy < 0 || floppyIndex < maxFloppy)) {
                    paramsList.add("-drive");
                    paramsList.add("id=" + driveId + ",index=" + floppyIndex + ",if=floppy,file=" + qemuOpt(imagePath));
                    floppyIndex++;
                }
                continue;
            }

            // USB drive is a removable usb-storage disk, so it can be empty and swapped over QMP
            if (StorageDeviceConfig.TYPE_USB.equals(devType) || StorageDeviceConfig.IFACE_USB.equals(iface)) {
                addNoneDrive(paramsList, driveId, media, imagePath, cache, dev.isReadOnly());
                addUsbController(paramsList);
                String usbDev = "usb-storage,drive=" + driveId + ",bus=" + USB_ID + ".0"
                        + (dev.isRemovable() ? ",removable=on" : "") + bootOpt;
                paramsList.add("-device");
                paramsList.add(usbDev);
                continue;
            }

            if (StorageDeviceConfig.IFACE_AHCI.equals(iface)) {
                // ich9-ahci has 6 ports per controller, spin up extra controllers if needed
                int ctrlIdx = sataIndex / 6;
                int portIdx = sataIndex % 6;
                String ahciId = ctrlIdx == 0 ? AHCI_ID : (AHCI_ID + ctrlIdx);
                addAhciControllerWithId(paramsList, ahciId);
                addNoneDrive(paramsList, driveId, media, imagePath, cache, dev.isReadOnly());
                String qDev = StorageDeviceConfig.TYPE_CDROM.equals(devType) ? "ide-cd" : "ide-hd";
                paramsList.add("-device");
                paramsList.add(qDev + ",drive=" + driveId + ",bus=" + ahciId + "." + portIdx + bootOpt);
                sataIndex++;
                continue;
            }

            if (StorageDeviceConfig.IFACE_VIRTIO_SCSI.equals(iface)) {
                addScsiController(paramsList);
                addNoneDrive(paramsList, driveId, media, imagePath, cache, dev.isReadOnly());
                String qDev = StorageDeviceConfig.TYPE_CDROM.equals(devType) ? "scsi-cd" : "scsi-hd";
                paramsList.add("-device");
                paramsList.add(qDev + ",drive=" + driveId + ",bus=" + VIRTIO_SCSI_ID + ".0,scsi-id=" + (scsiIndex + 1) + bootOpt);
                scsiIndex++;
                continue;
            }

            if (StorageDeviceConfig.IFACE_LSI_SCSI.equals(iface)) {
                addLsiScsiController(paramsList);
                addNoneDrive(paramsList, driveId, media, imagePath, cache, dev.isReadOnly());
                String qDev = StorageDeviceConfig.TYPE_CDROM.equals(devType) ? "scsi-cd" : "scsi-hd";
                paramsList.add("-device");
                paramsList.add(qDev + ",drive=" + driveId + ",bus=" + LSI_SCSI_ID + ".0,scsi-id=" + (lsiIndex + 1) + bootOpt);
                lsiIndex++;
                continue;
            }

            if (StorageDeviceConfig.IFACE_ESP.equals(iface)) {
                addNoneDrive(paramsList, driveId, media, imagePath, cache, dev.isReadOnly());
                String qDev = StorageDeviceConfig.TYPE_CDROM.equals(devType) ? "scsi-cd" : "scsi-hd";
                paramsList.add("-device");
                paramsList.add(qDev + ",drive=" + driveId + espBusOpt() + ",scsi-id=" + (espIndex + 1) + bootOpt);
                espIndex++;
                continue;
            }

            if (StorageDeviceConfig.IFACE_NVME.equals(iface)) {
                addNoneDrive(paramsList, driveId, media, imagePath, cache, dev.isReadOnly());
                paramsList.add("-device");
                paramsList.add("nvme,drive=" + driveId + ",serial=nvme_" + nvmeIndex + bootOpt);
                nvmeIndex++;
                continue;
            }

            if (StorageDeviceConfig.IFACE_VIRTIO.equals(iface)) {
                addNoneDrive(paramsList, driveId, media, imagePath, cache, dev.isReadOnly());
                paramsList.add("-device");
                paramsList.add("virtio-blk-pci,drive=" + driveId + bootOpt);
                continue;
            }

            if (StorageDeviceConfig.IFACE_PIIX3_IDE.equals(iface) || StorageDeviceConfig.IFACE_PIIX4_IDE.equals(iface)) {
                String ctrlId = iface.replace("-", "_");
                if (!paramsList.contains(iface + ",id=" + ctrlId)) {
                    paramsList.add("-device");
                    paramsList.add(iface + ",id=" + ctrlId);
                }
                addNoneDrive(paramsList, driveId, media, imagePath, cache, dev.isReadOnly());
                String qDev = StorageDeviceConfig.TYPE_CDROM.equals(devType) ? "ide-cd" : "ide-hd";
                paramsList.add("-device");
                paramsList.add(qDev + ",drive=" + driveId + ",bus=" + ctrlId + "." + (ideIndex / 2) + ",unit=" + (ideIndex % 2) + bootOpt);
                ideIndex++;
                continue;
            }

            paramsList.add("-drive");
            // Include driveId so QMP eject and blockdev-change-medium can target IDE drives
            String param = "id=" + driveId + ",index=" + ideIndex + ",if=ide,media=" + media;
            if (!imagePath.isEmpty()) {
                param += ",file=" + qemuOpt(imagePath);
            }
            if (cache != null && !cache.equals("default")) {
                param += ",cache=" + cache;
            }
            if (dev.isReadOnly()) {
                param += ",readonly=on";
            }
            paramsList.add(param);
            ideIndex++;
        }
    }

    // Only q800 (m68k) names its on board SCSI bus esp.0 On SPARC,
    // omit bus= so QEMU attaches to the machine only SCSI bus (scsi.0)
    private static String espBusOpt() {
        return QubeApplication.arch == Config.Arch.sparc ? "" : ",bus=esp.0";
    }

    private static final String AHCI_ID = "ahci";

    private static final String VIRTIO_SCSI_ID = "virtio_scsi";
    private static final String LSI_SCSI_ID = "lsi";

    private void addScsiController(ArrayList<String> paramsList) {
        String dev = "virtio-scsi-pci,id=" + VIRTIO_SCSI_ID;
        if (!paramsList.contains(dev)) {
            paramsList.add("-device");
            paramsList.add(dev);
        }
    }

    private void addLsiScsiController(ArrayList<String> paramsList) {
        String dev = "lsi53c895a,id=" + LSI_SCSI_ID;
        if (!paramsList.contains(dev)) {
            paramsList.add("-device");
            paramsList.add(dev);
        }
    }

    private void addAhciControllerWithId(ArrayList<String> paramsList, String id) {
        String dev = "ich9-ahci,id=" + id;
        if (!paramsList.contains(dev)) {
            paramsList.add("-device");
            paramsList.add(dev);
        }
    }

    private static final String USB_ID = "usb";

    private void addUsbController(ArrayList<String> paramsList) {
        String dev = "qemu-xhci,id=" + USB_ID;
        if (!paramsList.contains(dev)) {
            paramsList.add("-device");
            paramsList.add(dev);
        }
    }

    // Backend only, the caller attaches it to a device
    private void addNoneDrive(ArrayList<String> paramsList, String id, String media, String imagePath, String cache, boolean readOnly) {
        String param = "if=none,id=" + id + ",media=" + media;
        if (imagePath != null && !imagePath.equals(""))
            param += ",file=" + qemuOpt(imagePath);
        if (cache != null && !cache.equals("default"))
            param += ",cache=" + cache;
        if (readOnly && imagePath != null && !imagePath.equals(""))
            param += ",readonly=on";
        paramsList.add("-drive");
        paramsList.add(param);
    }

    private static final String VIRTIO_SERIAL_ID = "virtio_serial";

    private void addVirtioSerialController(ArrayList<String> paramsList) {
        String dev = "virtio-serial-pci,id=" + VIRTIO_SERIAL_ID;
        if (!paramsList.contains(dev)) {
            paramsList.add("-device");
            paramsList.add(dev);
        }
    }

    private void addSerialOptions(ArrayList<String> paramsList) {
        ArrayList<SerialPortConfig> ports = getMachine().getSerialPorts();
        if (ports == null || ports.isEmpty()) {
            return;
        }
        int virtPortIndex = 0;
        for (int i = 0; i < ports.size(); i++) {
            SerialPortConfig port = ports.get(i);
            if (!port.isEnabled()) {
                continue;
            }
            String chardevId = "ser_" + i;
            String backend = port.getBackend();
            if (SerialPortConfig.BACKEND_TERMINAL.equals(backend)) {
                // Terminal backend connects to QEMU via a local Unix domain socket
                String sockPath = QubeApplication.getLocalSerialSocketPath(port.getId());
                File sockFile = new File(sockPath);
                if (sockFile.exists()) {
                    sockFile.delete();
                }
                paramsList.add("-chardev");
                paramsList.add("socket,id=" + chardevId + ",path=" + qemuOpt(sockPath) + ",server=on,wait=off");
            } else {
                paramsList.add("-chardev");
                paramsList.add("socket,id=" + chardevId + ",host=127.0.0.1,port=" + port.getTcpPort() + ",server=on,wait=off");
            }

            String type = port.getType();
            if (SerialPortConfig.TYPE_HVC.equals(type)) {
                addVirtioSerialController(paramsList);
                paramsList.add("-device");
                paramsList.add("virtconsole,chardev=" + chardevId);
            } else if (SerialPortConfig.TYPE_VIRTIO_SERIAL.equals(type)) {
                addVirtioSerialController(paramsList);
                paramsList.add("-device");
                paramsList.add("virtserialport,chardev=" + chardevId + ",name=port_" + virtPortIndex);
                virtPortIndex++;
            } else if (SerialPortConfig.TYPE_ISA_SERIAL.equals(type)) {
                paramsList.add("-device");
                paramsList.add("isa-serial,chardev=" + chardevId);
            } else if (SerialPortConfig.TYPE_PCI_SERIAL.equals(type)) {
                paramsList.add("-device");
                paramsList.add("pci-serial,chardev=" + chardevId);
            } else {
                paramsList.add("-serial");
                paramsList.add("chardev:" + chardevId);
            }
        }
    }

    protected String changedev(String dev, String value) {
        String response = QmpClient.sendCommand(QmpClient.getChangeDeviceCommand(dev, value));
        String displayDevValue = FileUtils.getFullPathFromDocumentFilePath(value);
        if (Config.debug)
            ToastUtils.toastLong(QubeApplication.getInstance(), Gravity.BOTTOM,
                    QubeApplication.getInstance().getString(R.string.ChangedDevice) + ": "
                            + dev + ": " + displayDevValue);
        return response;
    }

    protected String ejectdev(String dev) {
        String response = QmpClient.sendCommand(QmpClient.getEjectDeviceCommand(dev));
        if (Config.debug)
            ToastUtils.toastLong(QubeApplication.getInstance(), Gravity.BOTTOM,
                    QubeApplication.getInstance().getString(R.string.EjectedDevice) + ": " + dev);
        return response;
    }

    /**
     * Starts the service that will later start the qemu process
     */
    public void startService() {
        Intent i = new Intent(Config.ACTION_START, null, QubeApplication.getInstance(),
                MachineController.getInstance().getServiceClass());
        // pass machine name and arch so the vm process can load them
        Machine machine = MachineController.getInstance().getMachine();
        if (machine != null) {
            i.putExtra(Config.EXTRA_MACHINE_NAME, machine.getName());
        }
        i.putExtra(Config.EXTRA_ARCH, QubeApplication.arch.name());
        Log.d(TAG, "Starting VM service");
        QubeApplication.getInstance().startService(i);
    }

    /**
     * Starts the native process. This should be called from a background thread from a
     * foreground service in order to prevent the process from being killed
     *
     * @return String from the native code vm-executor-jni.cpp
     */
    // Resolves the picked custom Vulkan driver for QUBE_VK_DRIVER
    private String prepareVkDriver() throws IOException {
        Machine machine = getMachine();
        if (machine == null || !GraphicsCapabilities.supportsCustomVkDriver(machine.getVga())) {
            return null;
        }
        String picked = machine.getVkDriver();
        if (picked == null || picked.trim().isEmpty()) {
            return null;
        }

        // imported drivers are used in place without copying
        String decoded = FileUtils.decodeDocumentFilePath(picked);
        if (VkDrivers.isImported(decoded)) {
            if (!new File(decoded).exists()) {
                throw new IOException("Vulkan driver was removed: " + decoded);
            }
            return decoded;
        }

        // machines saved before importing existed get imported on first start
        File target = VkDrivers.getTarget(QubeApplication.getInstance(), picked);
        if (target.exists()) {
            return target.getAbsolutePath();
        }
        return VkDrivers.importDriver(QubeApplication.getInstance(), picked);
    }

    public String start() {
        String res = null;
        try {
            String[] params = prepareParams(QubeApplication.getInstance());
            printParams(params);

            String vkDriverPath;
            try {
                vkDriverPath = prepareVkDriver();
            } catch (IOException e) {
                Log.e(TAG, "Failed to prepare custom Vulkan driver: " + e.getMessage(), e);
                ToastUtils.toastLong(QubeApplication.getInstance(),
                        QubeApplication.getInstance().getString(R.string.vk_driver_corrupt));
                return res;
            }
            try {
                if (vkDriverPath != null) {
                    Os.setenv("QUBE_VK_DRIVER", vkDriverPath, true);
                } else {
                    Os.unsetenv("QUBE_VK_DRIVER");
                }
            } catch (ErrnoException e) {
                Log.w(TAG, "Failed to update QUBE_VK_DRIVER: " + e.getMessage());
            }

            QmpClient.setExternal(QubeSettingsManager.getEnableExternalQMP(QubeApplication.getInstance()));
            String libFilename = getQemuLibrary();
            res = start(Config.storagedir, QubeApplication.getBasefileDir(),
                    libFilename, FileUtils.getNativeLibDir(QubeApplication.getInstance()) + "/" + libFilename,
                    params);
        } catch (Exception ex) {
            ToastUtils.toastLong(QubeApplication.getInstance(), ex.getMessage());
            return res;
        }
        return res;
    }

    public void stopvm(final int restart) {
        // forward stop and reset to the vm process from the main process
        if (MachineService.getService() == null) {
            String action = Config.ACTION_STOP;
            if (restart != 0) {
                action = Config.ACTION_RESET;
            }
            Intent i = new Intent(action, null, QubeApplication.getInstance(),
                    MachineController.getInstance().getServiceClass());
            QubeApplication.getInstance().startService(i);
            return;
        }
        new Thread(new Runnable() {
            @Override
            public void run() {
                if (restart != 0) {
                    QmpClient.sendCommand(QmpClient.getResetCommand());
                } else {
                    //XXX: Qmp command only halts the VM but doesn't exit so we use force close
//            QmpClient.sendCommand(QmpClient.powerDown());
                    stop(restart);
                }
            }
        }).start();
    }

    // Eject or swap media on a StorageDeviceConfig drive via QMP using its drive_x id
    @Override
    public boolean changeRemovableStorageDevice(final StorageDeviceConfig dev, final String imagePath) {
        if (dev == null) {
            return false;
        }
        if (!QubeSettingsManager.getEnableQmp(QubeApplication.getInstance())) {
            ToastUtils.toastShort(QubeApplication.getInstance(), QubeApplication.getInstance().getString(R.string.EnableQMPForChangingDrives));
            return false;
        }
        String driveId = dev.getId();
        String ejectResp = ejectdev(driveId);
        if (imagePath == null || imagePath.trim().equals("")) {
            return ejectResp != null && !ejectResp.contains("\"error\"");
        }
        String imagePathConverted = getDriveFilePath(imagePath);
        if (!FileUtils.fileValid(imagePathConverted)) {
            String msg = QubeApplication.getInstance().getString(R.string.CouldNotOpenDocFile) + " "
                    + FileUtils.getFullPathFromDocumentFilePath(imagePathConverted)
                    + "\n" + QubeApplication.getInstance().getString(R.string.PleaseReassingYourDiskFiles);
            ToastUtils.toastLong(QubeApplication.getInstance(), msg);
            return false;
        }
        String response = changedev(driveId, imagePathConverted);
        return response != null && !response.contains("\"error\"");
    }

    /**
     * Fuction is a pass thru from the c get_fd() function called from native code
     * This is bridged to the java code because it's the only way to open a file descriptor
     * from the native code
     *
     * @param path File path
     * @return Return value of FileUtils.get_fd()
     */
    public int get_fd(String path) {
        return FileUtils.get_fd(path);
    }

    /**
     * Fuction is a pass thru from the c close_fd() function called from native code
     * This is similar to the above get_fd but perhaps not needed.
     *
     * @param fd File Descriptor to be closed
     * @return Return value of FileUtils.close_fd()
     */
    public int close_fd(int fd) {
        return FileUtils.close_fd(fd);
    }

    public boolean getQMPAllowExternal() {
        return QubeSettingsManager.getEnableExternalQMP(QubeApplication.getInstance());
    }
}

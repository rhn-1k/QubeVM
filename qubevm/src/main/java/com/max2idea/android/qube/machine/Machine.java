/*
Copyright (C) Max Kastanas 2012
Copyright (C) Rhn 2026
 */
package com.max2idea.android.qube.machine;

import com.max2idea.android.qube.main.Config;
import com.max2idea.android.qube.main.QubeApplication;
import com.max2idea.android.qube.serial.SerialPortConfig;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Class holds the machine properties and notifies registered change listeners.
 */
public class Machine {
    private static String TAG = "Machine";
    public static final Config.Arch DefaultArchType = Config.Arch.x86_64;
    private final Set<ChangeListener> changeListeners = new HashSet<>();

    private String name;
    // System / Board
    private String arch;
    private String machineType;
    private String cpu = Config.DEFAULT;
    private int cpuNum = 1;
    private int memory = 64;
    private int tcgBuffer = 0; // qemu decides value if 0
    private int enableMTTCG;
    private int enableKVM;
    private int prio;
    private int disableACPI = 0;
    private int disableHPET = 0;
    private int disableFdBootChk = 0;
    private int disableTSC = 0; //TSC left enabled by default (not recommended to disable on modern guests)
    // Input
    private String keyboard = Config.defaultKeyboardLayout;
    private String mouse = "ps2";
    // Storage
    private String defaultDiskCache = "default";
    private String defaultInterfaceType = "ide";
    private String storageDevicesJson;
    // Serial
    private String defaultSerialLabel = "Serial";
    private String defaultSerialType = SerialPortConfig.TYPE_SERIAL;
    private String defaultSerialBackend = SerialPortConfig.BACKEND_TERMINAL;
    private int defaultSerialTcpPort = 4444;
    private String serialPortsJson;
    // Default Settings
    private String bootDevice = Config.DEFAULT;
    private int bootMenu;
    private String bios;
    private String vkDriver;
    private String biosType = Config.DEFAULT;
    private String biosCode;
    private String biosVars;
    private String kernel;
    private String initRd;
    private String dtb;
    private String append;
    // net
    private String network = null;
    private String networkCard = "e1000";
    private String dns = Config.defaultDNSServer;
    private String guestFwd;
    private String hostFwd;
    //display
    private int enableVNC;
    private int renderer;
    private String vga = "std";
    private int videoMemory = 0; // qemu decides value if 0
    private int enableVenus = 0;
    private int venusHostMem = Config.VENUS_HOST_MEMORY_STEP; // venus host memory can't be 0, we select 32mb as default
    //sound
    private String soundCard = null;
    //extra qemu params
    private String extraParams;

    public Machine(String name, boolean loadDefaults) {
        this.name = name;
        if (loadDefaults) {
            setDefaults();
        }
    }

    public String getName() {
        return name;
    }

    void setName(String name) {
        this.name = name;
    }

    public int getEnableVNC() {
        return enableVNC;
    }

    void setEnableVNC(int enableVNC) {
        if (this.enableVNC != enableVNC) {
            this.enableVNC = enableVNC;
        }
    }

    public int getRenderer() {
        return renderer;
    }

    void setRenderer(int renderer) {
        if (this.renderer != renderer) {
            this.renderer = renderer;
            notifyChanged(MachineProperty.UI, renderer);
        }
    }

    public String getArch() {
        return arch;
    }

    public void setArch(String arch) {
        if (this.arch == null || !this.arch.equals(arch)) {
            this.arch = arch;
            notifyChanged(MachineProperty.ARCH, arch);
        }
    }

    public void setArch(Config.Arch arch) {
        setArch(arch.name());
    }

    public String getMachineType() {
        return machineType;
    }

    void setMachineType(String machineType) {
        if (this.machineType == null || !this.machineType.equals(machineType)) {
            this.machineType = machineType;
            notifyChanged(MachineProperty.MACHINETYPE, machineType);
        }
    }

    public String getCpu() {
        return cpu;
    }

    void setCpu(String cpu) {
        if (!this.cpu.equals(cpu)) {
            this.cpu = cpu;
            notifyChanged(MachineProperty.CPU, cpu);
        }
    }

    public int getCpuNum() {
        return cpuNum;
    }

    void setCpuNum(int cpuNum) {
        if (this.cpuNum != cpuNum) {
            this.cpuNum = cpuNum;
            notifyChanged(MachineProperty.CPUNUM, cpuNum);
        }
    }

    public int getMemory() {
        return memory;
    }

    void setMemory(int memory) {
        if (this.memory != memory) {
            this.memory = memory;
            notifyChanged(MachineProperty.MEMORY, memory);
        }
    }

    public int getTcgBuffer() {
        return tcgBuffer;
    }

    void setTcgBuffer(int tcgBuffer) {
        if (this.tcgBuffer != tcgBuffer) {
            this.tcgBuffer = tcgBuffer;
            notifyChanged(MachineProperty.TCG_BUFFER, tcgBuffer);
        }
    }

    public int getEnableMTTCG() {
        return enableMTTCG;
    }

    void setEnableMTTCG(int enableMTTCG) {
        if (this.enableMTTCG != enableMTTCG) {
            this.enableMTTCG = enableMTTCG;
            notifyChanged(MachineProperty.ENABLE_MTTCG, enableMTTCG);
        }
    }

    public int getEnableKVM() {
        return enableKVM;
    }

    void setEnableKVM(int enableKVM) {
        if (this.enableKVM != enableKVM) {
            this.enableKVM = enableKVM;
            notifyChanged(MachineProperty.ENABLE_KVM, enableKVM);
        }
    }

    public int getPrio() {
        return prio;
    }

    void setPrio(int prio) {
        if (this.prio != prio) {
            this.prio = prio;
            notifyChanged(MachineProperty.PRIO, prio);
        }
    }

    public int getBootMenu() {
        return bootMenu;
    }

    void setBootMenu(int bootMenu) {
        if (this.bootMenu != bootMenu) {
            this.bootMenu = bootMenu;
            notifyChanged(MachineProperty.BOOT_MENU, bootMenu);
        }
    }

    public int getDisableACPI() {
        return disableACPI;
    }

    void setDisableACPI(int disableACPI) {
        if (this.disableACPI != disableACPI) {
            this.disableACPI = disableACPI;
            notifyChanged(MachineProperty.DISABLE_ACPI, disableACPI);
        }

    }

    public int getDisableFdBootChk() {
        return disableFdBootChk;
    }

    void setDisableFdBootChk(int disableFdBootChk) {
        if (this.disableFdBootChk != disableFdBootChk) {
            this.disableFdBootChk = disableFdBootChk;
            notifyChanged(MachineProperty.DISABLE_FD_BOOT_CHK, disableFdBootChk);
        }

    }

    public int getDisableTSC() {
        return disableTSC;
    }

    void setDisableTSC(int disableTSC) {
        if (this.disableTSC != disableTSC) {
            this.disableTSC = disableTSC;
            notifyChanged(MachineProperty.DISABLE_TSC, disableTSC);
        }

    }

    public String getDefaultInterfaceType() {
        return defaultInterfaceType;
    }

    void setDefaultInterfaceType(String defaultInterfaceType) {
        this.defaultInterfaceType = defaultInterfaceType;
    }

    public String getBootDevice() {
        return bootDevice;
    }

    void setBootDevice(String bootDevice) {
        if (this.bootDevice == null || !this.bootDevice.equals(bootDevice)) {
            this.bootDevice = bootDevice;
            notifyChanged(MachineProperty.BOOT_CONFIG, bootDevice);
        }
    }

    public String getBios() {
        return bios;
    }

    void setBios(String bios) {
        if (this.bios == null || !this.bios.equals(bios)) {
            this.bios = bios;
            notifyChanged(MachineProperty.BIOS, bios);
        }
    }

    public String getVkDriver() {
        return vkDriver;
    }

    void setVkDriver(String vkDriver) {
        if (this.vkDriver == null || !this.vkDriver.equals(vkDriver)) {
            this.vkDriver = vkDriver;
            notifyChanged(MachineProperty.VK_DRIVER, vkDriver);
        }
    }

    public String getBiosType() {
        return biosType;
    }

    void setBiosType(String biosType) {
        if (this.biosType == null || !this.biosType.equals(biosType)) {
            this.biosType = biosType;
            notifyChanged(MachineProperty.BIOS_TYPE, biosType);
        }
    }

    public String getBiosCode() {
        return biosCode;
    }

    void setBiosCode(String biosCode) {
        if (this.biosCode == null || !this.biosCode.equals(biosCode)) {
            this.biosCode = biosCode;
            notifyChanged(MachineProperty.BIOS_CODE, biosCode);
        }
    }

    public String getBiosVars() {
        return biosVars;
    }

    void setBiosVars(String biosVars) {
        if (this.biosVars == null || !this.biosVars.equals(biosVars)) {
            this.biosVars = biosVars;
            notifyChanged(MachineProperty.BIOS_VARS, biosVars);
        }
    }

    public String getKernel() {
        return kernel;
    }

    void setKernel(String kernel) {
        if (this.kernel == null || !this.kernel.equals(kernel)) {
            this.kernel = kernel;
            notifyChanged(MachineProperty.KERNEL, kernel);
        }

    }

    public String getInitRd() {
        return initRd;
    }

    void setInitRd(String initRd) {
        if (this.initRd == null || !this.initRd.equals(initRd)) {
            this.initRd = initRd;
            notifyChanged(MachineProperty.INITRD, initRd);
        }

    }

    public String getDtb() {
        return dtb;
    }

    void setDtb(String dtb) {
        if (this.dtb == null || !this.dtb.equals(dtb)) {
            this.dtb = dtb;
            notifyChanged(MachineProperty.DTB, dtb);
        }

    }

    public String getAppend() {
        return append;
    }

    void setAppend(String append) {
        if (this.append == null || !this.append.equals(append)) {
            this.append = append;
            notifyChanged(MachineProperty.APPEND, append);
        }

    }

    public String getNetwork() {
        return network;
    }

    void setNetwork(String network) {
        if (this.network == null || !this.network.equals(network)) {
            this.network = network;
            notifyChanged(MachineProperty.NETCONFIG, network);
        }

    }

    public String getNetworkCard() {
        return networkCard;
    }

    void setNetworkCard(String networkCard) {
        if (this.networkCard == null || !this.networkCard.equals(networkCard)) {
            this.networkCard = networkCard;
            notifyChanged(MachineProperty.NICCONFIG, networkCard);
        }

    }

    public String getGuestFwd() {
        return guestFwd;
    }

    void setGuestFwd(String guestFwd) {
        if (this.guestFwd == null || !this.guestFwd.equals(guestFwd)) {
            this.guestFwd = guestFwd;
            notifyChanged(MachineProperty.GUESTFWD, guestFwd);
        }

    }

    public String getHostFwd() {
        return hostFwd;
    }

    void setHostFwd(String hostFwd) {
        if (this.hostFwd == null || !this.hostFwd.equals(hostFwd)) {
            this.hostFwd = hostFwd;
            notifyChanged(MachineProperty.HOSTFWD, hostFwd);
        }

    }

    public String getVga() {
        return vga;
    }

    void setVga(String vga) {
        if (this.vga == null || !this.vga.equals(vga)) {
            this.vga = vga;
            notifyChanged(MachineProperty.VGA, vga);
        }

    }

    public int getVideoMemory() {
        return videoMemory;
    }

    void setVideoMemory(int videoMemory) {
        if (this.videoMemory != videoMemory) {
            this.videoMemory = videoMemory;
            notifyChanged(MachineProperty.VIDEO_MEMORY, videoMemory);
        }
    }

    public String getExtraParams() {
        return extraParams;
    }

    void setExtraParams(String extraParams) {
        if (this.extraParams == null || !this.extraParams.equals(extraParams)) {
            this.extraParams = extraParams;
            notifyChanged(MachineProperty.EXTRA_PARAMS, extraParams);
        }

    }

    public String getDefaultDiskCache() {
        return defaultDiskCache;
    }

    public String getDefaultSerialLabel() {
        return defaultSerialLabel;
    }

    public String getDefaultSerialType() {
        return defaultSerialType;
    }

    public String getDefaultSerialBackend() {
        return defaultSerialBackend;
    }

    public int getDefaultSerialTcpPort() {
        return defaultSerialTcpPort;
    }

    public String getStorageDevicesJson() {
        return storageDevicesJson;
    }

    public void setStorageDevicesJson(String storageDevicesJson) {
        if ((this.storageDevicesJson == null && storageDevicesJson != null)
                || (this.storageDevicesJson != null && !this.storageDevicesJson.equals(storageDevicesJson))) {
            this.storageDevicesJson = storageDevicesJson;
            notifyChanged(MachineProperty.STORAGE_DEVICES, storageDevicesJson);
        }
    }

    public ArrayList<StorageDeviceConfig> getStorageDevices() {
        return StorageDeviceConfig.fromJsonList(storageDevicesJson);
    }

    public void setStorageDevices(List<StorageDeviceConfig> devices) {
        setStorageDevicesJson(StorageDeviceConfig.toJsonList(devices));
    }

    public String getSerialPortsJson() {
        return serialPortsJson;
    }

    public void setSerialPortsJson(String serialPortsJson) {
        if ((this.serialPortsJson == null && serialPortsJson != null)
                || (this.serialPortsJson != null && !this.serialPortsJson.equals(serialPortsJson))) {
            this.serialPortsJson = serialPortsJson;
            notifyChanged(MachineProperty.SERIAL_PORTS, serialPortsJson);
        }
    }

    public ArrayList<SerialPortConfig> getSerialPorts() {
        return SerialPortConfig.fromJsonList(serialPortsJson);
    }

    public void setSerialPorts(List<SerialPortConfig> ports) {
        setSerialPortsJson(SerialPortConfig.toJsonList(ports));
    }

    public boolean hasRemovableDevices() {
        for (StorageDeviceConfig dev : getStorageDevices()) {
            if (dev.isRemovable()) {
                return true;
            }
        }
        return false;
    }

    // nographic means headless, so no display, no QGE and no VNC
    // m68k ignores the vga option so we ignore it
    public static boolean isNoGraphic(String vga) {
        return "nographic".equals(vga) && QubeApplication.arch != Config.Arch.m68k;
    }

    // the default arch may not be compiled into this build, so fall back to one that is
    public static void selectAvailableArch() {
        ArrayList<String> available = ArchDefinitions.getArchitectureValues(QubeApplication.getInstance());
        if (!available.isEmpty() && !available.contains(QubeApplication.arch.name())) {
            Config.Arch first = ArchDefinitions.parseStoredArch(available.get(0));
            if (first != null) {
                QubeApplication.arch = first;
            }
        }
    }

    void setDefaults() {
        selectAvailableArch();
        resetBoardDefaultsForArchChange();
    }

    public void resetBoardDefaultsForArchChange() {
        setArch(QubeApplication.arch);
        String machineType = Config.DEFAULT;
        String cpu = Config.DEFAULT;
        String interfaceType;
        String vga;
        String biosType = Config.DEFAULT;
        String mouse;
        if (QubeApplication.arch == Config.Arch.x86_64) {
            interfaceType = "ide";
            vga = "std";
            mouse = "ps2";
        } else if (QubeApplication.arch == Config.Arch.aarch64) {
            machineType = "virt";
            cpu = "cortex-a76";
            interfaceType = "virtio";
            vga = "ramfb";
            biosType = "UEFI";
            mouse = "usb-mouse";
        } else if (QubeApplication.arch == Config.Arch.ppc64) {
            interfaceType = "ide";
            vga = "std";
            mouse = "ps2";
        } else if (QubeApplication.arch == Config.Arch.sparc) {
            interfaceType = "esp";
            vga = "tcx";
            mouse = null;
        } else if (QubeApplication.arch == Config.Arch.m68k) {
            interfaceType = "esp";
            vga = "macfb";
            mouse = null;

        } else {
            throw new IllegalStateException("Unsupported guest architecture: " + QubeApplication.arch);
        }
        setMachineType(machineType);
        setCpu(cpu);
        setBiosType(biosType);
        setVga(vga);
        setMouse(mouse);
        // Overriding interfaces because we change that in setDefaults
        setDefaultInterfaceType(interfaceType);
    }

    public String getSoundCard() {
        return soundCard;
    }

    void setSoundCard(String soundCard) {
        if (this.soundCard == null || !this.soundCard.equals(soundCard)) {
            this.soundCard = soundCard;
            notifyChanged(MachineProperty.SOUNDCARD, soundCard);
        }
    }

    public String getKeyboard() {
        return keyboard;
    }

    void setKeyboard(String keyboard) {
        if (this.keyboard == null || !this.keyboard.equals(keyboard)) {
            this.keyboard = keyboard;
            notifyChanged(MachineProperty.KEYBOARD, keyboard);
        }
    }

    public String getMouse() {
        return mouse;
    }

    void setMouse(String mouse) {
        if (this.keyboard == null || this.mouse != mouse) {
            this.mouse = mouse;
            notifyChanged(MachineProperty.MOUSE, mouse);
        }
    }

    public String getDns() {
        return dns;
    }

    void setDns(String dns) {
        if (this.dns == null || !this.dns.equals(dns)) {
            this.dns = dns;
            notifyChanged(MachineProperty.DNS, dns);
        }
    }

    public int getDisableAcpi() {
        return disableACPI;
    }

    public int getDisableHPET() {
        return disableHPET;
    }

    void setDisableHPET(int disableHPET) {
        if (this.disableHPET != disableHPET) {
            this.disableHPET = disableHPET;
            notifyChanged(MachineProperty.DISABLE_HPET, disableHPET);
        }

    }

    public int getEnableVenus() {
        return enableVenus;
    }

    void setEnableVenus(int enableVenus) {
        if (this.enableVenus != enableVenus) {
            this.enableVenus = enableVenus;
            notifyChanged(MachineProperty.ENABLE_VENUS, enableVenus);
        }
    }

    public int getVenusHostMem() {
        return venusHostMem;
    }

    void setVenusHostMem(int venusHostMem) {
        if (this.venusHostMem != venusHostMem) {
            this.venusHostMem = venusHostMem;
            notifyChanged(MachineProperty.VENUS_HOST_MEM, venusHostMem);
        }
    }

    public void addChangeListener(ChangeListener listener) {
        changeListeners.add(listener);
    }

    public void removeChangeListener(ChangeListener listener) {
        changeListeners.remove(listener);
    }

    private void notifyChanged(MachineProperty property, Object value) {
        for (ChangeListener listener : new HashSet<>(changeListeners)) {
            listener.onMachineChanged(this, property, value);
        }
    }

    public interface ChangeListener {
        void onMachineChanged(Machine machine, MachineProperty property, Object value);
    }

    public enum FileType {
        CDROM, FDA, FDB, USB,
        HDA, HDB, HDC, HDD, SHARED_DIR,
        KERNEL, INITRD, DTB, BIOS, BIOS_CODE, BIOS_VARS, VK_DRIVER,
        IMAGE_DIR, LOG_DIR
    }

}

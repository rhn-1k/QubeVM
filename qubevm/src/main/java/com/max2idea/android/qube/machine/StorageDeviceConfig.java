/*
Copyright (C) Rhn 2026
 */
package com.max2idea.android.qube.machine;

import android.util.Log;

import com.max2idea.android.qube.main.Config;
import com.max2idea.android.qube.main.QubeApplication;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * A handler for the drives and their interfaces
 */
public class StorageDeviceConfig {
    private static final String TAG = "StorageDeviceConfig";

    public static final String TYPE_DISK = "disk";
    public static final String TYPE_CDROM = "cdrom";
    public static final String TYPE_USB = "usb";
    public static final String TYPE_FLOPPY = "floppy";
    public static final String TYPE_SHARED = "shared";

    public static final String IFACE_VIRTIO = "virtio";
    public static final String IFACE_AHCI = "ahci";
    public static final String IFACE_IDE = "ide";
    public static final String IFACE_VIRTIO_SCSI = "virtio-scsi-pci";
    public static final String IFACE_USB = "usb";
    public static final String IFACE_NVME = "nvme";
    public static final String IFACE_LSI_SCSI = "lsi53c895a";
    public static final String IFACE_PIIX3_IDE = "piix3-ide";
    public static final String IFACE_PIIX4_IDE = "piix4-ide";
    public static final String IFACE_ESP = "esp";
    public static final String IFACE_VVFAT = "vvfat";
    public static final String IFACE_VIRTIO9P = "virtio9p";

    private String id;
    private String deviceType;
    private String interfaceType;
    private String path;
    private String cache = "default";
    private boolean readOnly;
    private int bootIndex = -1;

    public StorageDeviceConfig() {
        this.id = "drive_0";
    }

    public StorageDeviceConfig(String id, String deviceType, String interfaceType, String path, boolean readOnly, int bootIndex) {
        this(id, deviceType, interfaceType, path, "default", readOnly, bootIndex);
    }

    public StorageDeviceConfig(String id, String deviceType, String interfaceType, String path, String cache, boolean readOnly, int bootIndex) {
        if (id != null && !id.isEmpty()) {
            this.id = id;
        } else {
            this.id = "drive_0";
        }
        if (deviceType != null) {
            this.deviceType = deviceType;
        } else {
            this.deviceType = TYPE_DISK;
        }
        if (!hasInterface(this.deviceType)) {
            this.interfaceType = "";
        } else if (interfaceType != null) {
            this.interfaceType = interfaceType;
        } else {
            this.interfaceType = IFACE_IDE;
        }
        if (path != null) {
            this.path = path;
        } else {
            this.path = "";
        }
        if (cache != null && !cache.isEmpty()) {
            this.cache = cache;
        } else {
            this.cache = "default";
        }
        this.readOnly = readOnly;
        this.bootIndex = bootIndex;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getDeviceType() {
        return deviceType;
    }

    public void setDeviceType(String deviceType) {
        this.deviceType = deviceType;
        if (!hasInterface(deviceType)) {
            this.interfaceType = "";
        }
    }

    public String getInterfaceType() {
        return interfaceType;
    }

    public void setInterfaceType(String interfaceType) {
        this.interfaceType = interfaceType;
    }

    public String getPath() {
        return path;
    }

    public void setPath(String path) {
        this.path = path;
    }

    public String getCache() {
        return cache;
    }

    public void setCache(String cache) {
        if (cache != null && !cache.isEmpty()) {
            this.cache = cache;
        } else {
            this.cache = "default";
        }
    }

    public boolean isReadOnly() {
        return readOnly;
    }

    public void setReadOnly(boolean readOnly) {
        this.readOnly = readOnly;
    }

    public int getBootIndex() {
        return bootIndex;
    }

    public void setBootIndex(int bootIndex) {
        this.bootIndex = bootIndex;
    }

    public boolean isRemovable() {
        return TYPE_CDROM.equals(deviceType) || TYPE_USB.equals(deviceType) || TYPE_FLOPPY.equals(deviceType);
    }

    // Some drives has no interface so their interface is kept empty
    public static boolean hasInterface(String deviceType) {
        return !TYPE_USB.equals(deviceType) && !TYPE_FLOPPY.equals(deviceType);
    }

    // QEMU limits floppy and vvfat controllers to a fixed amount
    public static int getMaxDevices(String deviceType) {
        return getMaxDevices(deviceType, null);
    }

    // No fixed controller limit enforced for other types
    public static int getMaxDevices(String deviceType, String interfaceType) {
        if (TYPE_FLOPPY.equals(deviceType)) {
            return 2;
        }
        if (TYPE_CDROM.equals(deviceType) && QubeApplication.arch == Config.Arch.sparc) {
            return 1;
        }
        if (TYPE_SHARED.equals(deviceType) && IFACE_VVFAT.equals(interfaceType)) {
            return 4;
        }
        return -1;
    }

    // Check if adding or converting to deviceType exceeds the controller limit
    public static boolean isDeviceLimitReached(List<StorageDeviceConfig> devices, String deviceType, String interfaceType, int excludeIndex) {
        int max = getMaxDevices(deviceType, interfaceType);
        if (max < 0 || devices == null) {
            return false;
        }
        int count = 0;
        for (int i = 0; i < devices.size(); i++) {
            // Exclude edited item index so saving an existing device doesn't count itself
            if (i == excludeIndex) {
                continue;
            }
            StorageDeviceConfig item = devices.get(i);
            if (!deviceType.equals(item.getDeviceType())) {
                continue;
            }
            if (TYPE_SHARED.equals(deviceType) && interfaceType != null && !interfaceType.equals(item.getInterfaceType())) {
                continue;
            }
            count++;
        }
        return count >= max;
    }

    public static String[] getAvailableInterfaces(Config.Arch arch, String deviceType) {
        if (!hasInterface(deviceType)) {
            return new String[0];
        }
        if (TYPE_SHARED.equals(deviceType)) {
            if (arch == Config.Arch.m68k || arch == Config.Arch.sparc) {
                return new String[]{IFACE_VVFAT};
            }
            return new String[]{IFACE_VVFAT, IFACE_VIRTIO9P};
        }
        // CDROM has problems with nvme, using this to guard it
        boolean isCdrom = TYPE_CDROM.equals(deviceType);
        switch (arch) {
            // x86
            case x86:
            case x86_64:
                if (isCdrom) {
                    return new String[]{IFACE_IDE, IFACE_VIRTIO, IFACE_AHCI, IFACE_VIRTIO_SCSI, IFACE_USB, IFACE_LSI_SCSI, IFACE_PIIX3_IDE, IFACE_PIIX4_IDE};
                }
                return new String[]{IFACE_IDE, IFACE_VIRTIO, IFACE_AHCI, IFACE_NVME, IFACE_VIRTIO_SCSI, IFACE_USB, IFACE_LSI_SCSI, IFACE_PIIX3_IDE, IFACE_PIIX4_IDE};
            case arm:
            case aarch64:
                if (isCdrom) {
                    return new String[]{IFACE_VIRTIO, IFACE_AHCI, IFACE_VIRTIO_SCSI, IFACE_USB};
                }
                return new String[]{IFACE_VIRTIO, IFACE_AHCI, IFACE_NVME, IFACE_VIRTIO_SCSI, IFACE_USB};
            case ppc:
            case ppc64:
                return new String[]{IFACE_IDE, IFACE_VIRTIO, IFACE_VIRTIO_SCSI, IFACE_USB, IFACE_LSI_SCSI};
            case m68k:
            case sparc:
                return new String[]{IFACE_ESP};
            default:
                throw new IllegalStateException("Unsupported guest architecture: " + arch);
        }
    }

    public static String getDefaultInterface(Config.Arch arch, String deviceType) {
        if (!hasInterface(deviceType)) {
            return "";
        }
        if (TYPE_SHARED.equals(deviceType)) {
            return IFACE_VVFAT;
        }
        if (arch == Config.Arch.arm || arch == Config.Arch.aarch64) {
            // virtio scsi supports changing for cdrom, select it as default option
            if (TYPE_CDROM.equals(deviceType)) {
                return IFACE_VIRTIO_SCSI;
            }
            return IFACE_VIRTIO;
        }
        if (arch == Config.Arch.m68k || arch == Config.Arch.sparc) {
            return IFACE_ESP;
        }
        return IFACE_IDE;
    }

    public JSONObject toJson() throws JSONException {
        JSONObject obj = new JSONObject();
        obj.put("id", id);
        obj.put("deviceType", deviceType);
        obj.put("interfaceType", interfaceType);
        if (path != null) {
            obj.put("path", path);
        } else {
            obj.put("path", "");
        }
        if (cache != null) {
            obj.put("cache", cache);
        } else {
            obj.put("cache", "default");
        }
        obj.put("readOnly", readOnly);
        obj.put("bootIndex", bootIndex);
        return obj;
    }

    // Pick lowest unused sequential drive_x id for new devices
    public static String nextDriveId(List<StorageDeviceConfig> devices) {
        int idx = 0;
        while (true) {
            String candidate = "drive_" + idx;
            boolean used = false;
            if (devices != null) {
                for (int i = 0; i < devices.size(); i++) {
                    if (candidate.equals(devices.get(i).getId())) {
                        used = true;
                        break;
                    }
                }
            }
            if (!used) {
                return candidate;
            }
            idx++;
        }
    }

    public static StorageDeviceConfig fromJson(JSONObject obj) {
        if (obj == null) {
            return null;
        }
        return new StorageDeviceConfig(
                obj.optString("id", ""),
                obj.optString("deviceType", TYPE_DISK),
                obj.optString("interfaceType", IFACE_IDE),
                obj.optString("path", ""),
                obj.optString("cache", "default"),
                obj.optBoolean("readOnly", false),
                obj.optInt("bootIndex", -1)
        );
    }

    public static String toJsonList(List<StorageDeviceConfig> list) {
        JSONArray arr = new JSONArray();
        if (list != null) {
            for (int i = 0; i < list.size(); i++) {
                try {
                    arr.put(list.get(i).toJson());
                } catch (JSONException e) {
                    Log.e(TAG, "Failed to serialize storage device", e);
                }
            }
        }
        return arr.toString();
    }

    public static ArrayList<StorageDeviceConfig> fromJsonList(String json) {
        ArrayList<StorageDeviceConfig> list = new ArrayList<>();
        if (json == null || json.trim().isEmpty()) {
            return list;
        }
        try {
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                StorageDeviceConfig dev = fromJson(arr.optJSONObject(i));
                if (dev != null) {
                    list.add(dev);
                }
            }
        } catch (JSONException e) {
            Log.e(TAG, "Failed to parse storage devices", e);
        }
        return list;
    }
}

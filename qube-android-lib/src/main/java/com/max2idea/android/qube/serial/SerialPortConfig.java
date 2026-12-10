/*
Copyright (C) Rhn 2026
 */
package com.max2idea.android.qube.serial;

import com.max2idea.android.qube.main.Config;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Represents a serial port configuration using QEMU device codenames
 * (serial, hvc, virtserialport, isa-serial, pci-serial) and backends (Terminal, TCP).
 */
public class SerialPortConfig {
    public static final String TYPE_SERIAL = "serial";
    public static final String TYPE_HVC = "hvc";
    public static final String TYPE_VIRTIO_SERIAL = "virtserialport";
    public static final String TYPE_ISA_SERIAL = "isa-serial";
    public static final String TYPE_PCI_SERIAL = "pci-serial";

    public static final String BACKEND_TERMINAL = "terminal";
    public static final String BACKEND_TCP = "tcp";

    private String id;
    private String label;
    private String type;
    private String backend;
    private int tcpPort;
    private boolean enabled = true;

    public SerialPortConfig() {
        this.id = "ser_" + UUID.randomUUID().toString().substring(0, 8);
    }

    public SerialPortConfig(String id, String label, String type, String backend, int tcpPort, boolean enabled) {
        this.id = (id != null && !id.isEmpty()) ? id : ("ser_" + UUID.randomUUID().toString().substring(0, 8));
        this.label = label != null ? label : "Serial Port";
        this.type = type != null ? type : TYPE_SERIAL;
        // anything unknown, such as a backend saved by an older version, becomes Terminal
        this.backend = BACKEND_TCP.equals(backend) ? BACKEND_TCP : BACKEND_TERMINAL;
        this.tcpPort = tcpPort;
        this.enabled = enabled;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getLabel() {
        return label;
    }

    public void setLabel(String label) {
        this.label = label;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getBackend() {
        return backend;
    }

    public void setBackend(String backend) {
        this.backend = backend;
    }

    public int getTcpPort() {
        return tcpPort;
    }

    public void setTcpPort(int tcpPort) {
        this.tcpPort = tcpPort;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    // Return supported QEMU serial device types for the selected guest architecture
    public static String[] getAvailableTypes(Config.Arch arch) {
        if (arch == Config.Arch.x86 || arch == Config.Arch.x86_64) {
            return new String[]{TYPE_SERIAL, TYPE_HVC, TYPE_VIRTIO_SERIAL, TYPE_ISA_SERIAL, TYPE_PCI_SERIAL};
        }
        if (arch == Config.Arch.arm || arch == Config.Arch.aarch64) {
            return new String[]{TYPE_SERIAL, TYPE_HVC, TYPE_VIRTIO_SERIAL, TYPE_PCI_SERIAL};
        }
        if (arch == Config.Arch.ppc || arch == Config.Arch.ppc64) {
            return new String[]{TYPE_SERIAL, TYPE_HVC, TYPE_VIRTIO_SERIAL, TYPE_PCI_SERIAL};
        }
        throw new IllegalStateException("Unsupported guest architecture: " + arch);
    }

    public static String[] getAvailableBackends() {
        return new String[]{BACKEND_TERMINAL, BACKEND_TCP};
    }

    public JSONObject toJson() throws JSONException {
        JSONObject obj = new JSONObject();
        obj.put("id", id);
        obj.put("label", label != null ? label : "");
        obj.put("type", type);
        obj.put("backend", backend);
        obj.put("tcpPort", tcpPort);
        obj.put("enabled", enabled);
        return obj;
    }

    public static SerialPortConfig fromJson(JSONObject obj) {
        if (obj == null) return null;
        return new SerialPortConfig(
                obj.optString("id", ""),
                obj.optString("label"),
                obj.optString("type"),
                obj.optString("backend"),
                obj.optInt("tcpPort"),
                obj.optBoolean("enabled", true)
        );
    }

    public static String toJsonList(List<SerialPortConfig> list) {
        JSONArray arr = new JSONArray();
        if (list != null) {
            for (SerialPortConfig port : list) {
                try {
                    arr.put(port.toJson());
                } catch (JSONException ignored) {
                }
            }
        }
        return arr.toString();
    }

    public static ArrayList<SerialPortConfig> fromJsonList(String json) {
        ArrayList<SerialPortConfig> list = new ArrayList<>();
        if (json == null || json.trim().isEmpty()) {
            return list;
        }
        try {
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                SerialPortConfig port = fromJson(arr.optJSONObject(i));
                if (port != null) {
                    list.add(port);
                }
            }
        } catch (JSONException ignored) {
        }
        return list;
    }
}

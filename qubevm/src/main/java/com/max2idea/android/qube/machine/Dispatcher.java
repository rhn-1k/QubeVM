/*
Copyright (C) Max Kastanas 2012
Copyright (C) Rhn 2026
 */
package com.max2idea.android.qube.machine;

import android.net.Uri;

import com.max2idea.android.qube.main.ViewListener;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Dispatcher is responsible for routing user actions and field changes to the backend machine
 * controller preventing direct write access to the model. The Activities can be notified directly by
 * the model and update their views directly.
 */
public final class Dispatcher implements ViewListener {
    private static final Dispatcher INSTANCE = new Dispatcher();
    private final ExecutorService dispatcher = Executors.newFixedThreadPool(1);

    private Dispatcher() {
    }

    public static synchronized Dispatcher getInstance() {
        return INSTANCE;
    }

    @Override
    public void onFieldChange(final MachineProperty property, final Object value) {
        dispatcher.submit(() -> requestFieldChange(property, value));
    }

    private void requestFieldChange(MachineProperty property, Object value) {
        Machine machine = getMachine();
        if (machine == null) {
            return;
        }
        switch (property) {
            case SOUNDCARD:
                machine.setSoundCard(convertString(property, value));
                break;
            case ENABLE_VENUS:
                machine.setEnableVenus(convertBoolean(property, value) ? 1 : 0);
                break;
            case ARCH:
                machine.setArch(convertString(property, value));
                break;
            case CPU:
                machine.setCpu(convertString(property, value));
                break;
            case MEMORY:
                machine.setMemory(convertInt(property, value));
                break;
            case TCG_BUFFER:
                machine.setTcgBuffer(convertInt(property, value));
                break;
            case VIDEO_MEMORY:
                machine.setVideoMemory(convertInt(property, value));
                break;
            case VENUS_HOST_MEM:
                machine.setVenusHostMem(convertInt(property, value));
                break;
            case CPUNUM:
                machine.setCpuNum(convertInt(property, value));
                break;
            case KERNEL:
                machine.setKernel(convertString(property, value));
                break;
            case INITRD:
                machine.setInitRd(convertString(property, value));
                break;
            case DTB:
                machine.setDtb(convertString(property, value));
                break;
            case BIOS:
                machine.setBios(convertString(property, value));
                break;
            case BIOS_TYPE:
                machine.setBiosType(convertString(property, value));
                break;
            case BIOS_CODE:
                machine.setBiosCode(convertString(property, value));
                break;
            case BIOS_VARS:
                machine.setBiosVars(convertString(property, value));
                break;
            case VK_DRIVER:
                machine.setVkDriver(convertString(property, value));
                break;
            case APPEND:
                machine.setAppend(convertString(property, value));
                break;
            case BOOT_CONFIG:
                machine.setBootDevice(convertString(property, value));
                break;
            case NETCONFIG:
                machine.setNetwork(convertString(property, value));
                break;
            case NICCONFIG:
                machine.setNetworkCard(convertString(property, value));
                break;
            case DISABLE_HPET:
                machine.setDisableHPET(convertBoolean(property, value) ? 1 : 0);
                break;
            case DISABLE_TSC:
                machine.setDisableTSC(convertBoolean(property, value) ? 1 : 0);
                break;
            case VGA:
                machine.setVga(convertString(property, value));
                break;
            case DISABLE_ACPI:
                machine.setDisableACPI(convertBoolean(property, value) ? 1 : 0);;
                break;
            case ENABLE_KVM:
                machine.setEnableKVM(convertBoolean(property, value) ? 1 : 0);
                break;
            case ENABLE_MTTCG:
                machine.setEnableMTTCG(convertBoolean(property, value) ? 1 : 0);
                break;
            case PRIO:
                machine.setPrio(convertBoolean(property, value) ? 1 : 0);
                break;
            case BOOT_MENU:
                machine.setBootMenu(convertBoolean(property, value) ? 1 : 0);
                break;
            case HOSTFWD:
                machine.setHostFwd(convertString(property, value));
                break;
            case DNS:
                machine.setDns(convertString(property, value));
                break;
            case MOUSE:
                changeMouse(convertString(property, value));
                break;
            case UI:
                changeUi(convertString(property, value));
                break;
            case KEYBOARD:
                machine.setKeyboard(convertString(property, value));
                break;
            case MACHINETYPE:
                machine.setMachineType(convertString(property, value));
                break;
            case EXTRA_PARAMS:
                machine.setExtraParams(convertString(property, value));
                break;
            case STORAGE_DEVICES:
                machine.setStorageDevicesJson(convertString(property, value));
                break;
            case SERIAL_PORTS:
                machine.setSerialPortsJson(convertString(property, value));
                break;
            default:
                throw new RuntimeException("Unmapped UI field: " + property);
        }
    }

    private void changeMouse(String mouseCfg) {
        String[] values = mouseCfg.split(" ");
        getMachine().setMouse(values[0]);
    }

    private void changeUi(String ui) {
        Machine machine = getMachine();
        if (machine == null) {
            return;
        }
        if ("VNC".equals(ui)) {
            machine.setRenderer(1);
            machine.setEnableVNC(1);
        } else if ("QGE".equals(ui)) {
            machine.setRenderer(0);
            machine.setEnableVNC(0);
        }
    }

    @Override
    public void onAction(final MachineAction action, final Object value) {
        dispatcher.submit(() -> requestAction(action, value));
    }

    private void requestAction(MachineAction action, Object value) {
        switch (action) {
            case DELETE_VM:
                deleteVM((Machine) value);
                break;
            case CREATE_VM:
                createVM(convertString(action, value));
                break;
            case STOP_VM:
                MachineController.getInstance().stopvm();
                break;
            case START_VM:
                MachineController.getInstance().startvm();
                break;
            case RESET_VM:
                MachineController.getInstance().restartvm();
                break;
            case LOAD_VM:
                MachineController.getInstance().setStoredMachine((String) value);
                break;
            case IMPORT_VMS:
                MachineController.getInstance().importMachines((Uri) value);
                break;
            case INSERT_FAV:
                addDriveToList(value);
                break;
            case UPDATE_NOTIFICATION:
                Machine machine = MachineController.getInstance().getMachine();
                MachineService service = MachineService.getService();
                if (machine != null && service != null) {
                    service.updateServiceNotification(machine.getName() + ": " + (String) value);
                }
                break;
            case FULLSCREEN:
                MachineController.getInstance().setFullscreen();
                break;
            default:
                break;
        }
    }

    private void addDriveToList(Object value) {
        Object[] params = (Object[]) value;
        Machine.FileType fileType = (Machine.FileType) params[0];
        String filePath = (String) params[1];
        MachineFilePaths.insertRecentFilePath(fileType, filePath);
    }

    private boolean deleteVM(Machine machine) {
        return MachineController.getInstance().deleteMachine(machine);
    }

    private boolean createVM(String machineName) {
        return MachineController.getInstance().createVM(machineName);
    }

    private Machine getMachine() {
        return MachineController.getInstance().getMachine();
    }

    private String convertString(MachineProperty property, Object value) {
        if (value instanceof String) {
            return (String) value;
        }
        throw new RuntimeException("Unknown property value: " + value + " for: " + property);
    }

    private String convertString(MachineAction action, Object value) {
        if (value == null || value instanceof String) {
            return (String) value;
        }
        throw new RuntimeException("Unknown action value: " + value + " for: " + action);
    }

    private int convertInt(MachineProperty property, Object value) {
        if (value instanceof String) {
            return Integer.parseInt((String) value);
        }
        if (value instanceof Number) {
            return ((Number) value).intValue();
        }
        throw new RuntimeException("Unknown property value: " + value + " for: " + property);
    }

    private boolean convertBoolean(MachineProperty property, Object value) {
        if (value instanceof Boolean) {
            return (Boolean) value;
        }
        throw new RuntimeException("Unknown property value: " + value + " for: " + property);
    }
}

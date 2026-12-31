/*
Copyright (C) Max Kastanas 2012
Copyright (C) Rhn 2026
 */
package com.max2idea.android.qube.machine;

import android.net.Uri;
import android.util.Log;

import com.qube.emu.lib.R;
import com.max2idea.android.qube.jni.MachineExecutorFactory;
import com.max2idea.android.qube.main.QubeApplication;

import java.util.ArrayList;
import java.util.HashSet;

/**
 * Class communicates to the qemu process via the jni bridge MachineExecutor. It is responsible for
 * starting, stopping, and retrieving he status of the virtual machine.
 */
public class MachineController {
    private static final String TAG = "MachineController";
    private static MachineController mSingleton;
    private final MachineExecutor machineExecutor;
    private final HashSet<OnMachineStatusChangeListener> onMachineStatusChangeListeners = new HashSet<>();
    private final HashSet<OnEventListener> onEventListeners = new HashSet<>();
    private final Class<MachineService> serviceClass;
    private final IMachineDatabase machineDatabase;
    private Machine machine;
    // tracks vm process state in the main process
    private volatile MachineStatus remoteStatus = MachineStatus.Unknown;

    private MachineController() {
        machineExecutor = MachineExecutorFactory.createMachineExecutor(this, MachineExecutorFactory.MachineExecutorType.QEMU);
        machineDatabase = MachineOpenHelper.getInstance();
        serviceClass = MachineService.class;
    }

    public static MachineController getInstance() {
        if (mSingleton == null) {
            mSingleton = new MachineController();
        }
        return mSingleton;
    }


    public void setRemoteStatus(MachineStatus status) {
        this.remoteStatus = status;
    }

    public MachineStatus getCurrStatus() {
        if (getMachine() == null)
            return MachineStatus.Stopped;
        // inside the vm process, check the live thread directly
        else if (MachineService.getService() != null) {
            if (MachineService.getService().qubeThread != null) {
                return MachineController.MachineStatus.Running;
            }
            return MachineController.MachineStatus.Stopped;
        }
        // in the main process, verify the vm process is still alive when running
        else if (remoteStatus == MachineStatus.Ready || remoteStatus == MachineStatus.Stopped)
            return MachineController.MachineStatus.Ready;
        else if (MachineService.isProcessRunning(QubeApplication.getInstance()))
            return MachineController.MachineStatus.Running;
        else {
            remoteStatus = MachineStatus.Ready;
            return MachineController.MachineStatus.Ready;
        }
    }

    public void addOnStatusChangeListener(OnMachineStatusChangeListener listener) {
        onMachineStatusChangeListeners.add(listener);
    }

    public void removeOnStatusChangeListener(OnMachineStatusChangeListener listener) {
        onMachineStatusChangeListeners.remove(listener);
    }

    void removeOnStatusChangeListeners() {
        onMachineStatusChangeListeners.clear();
    }

    public void addOnEventListener(OnEventListener listener) {
        onEventListeners.add(listener);
    }

    public void removeOnEventListener(OnEventListener listener) {
        onEventListeners.remove(listener);
    }

    void removeOnEventListeners() {
        onEventListeners.clear();
    }

    void stopvm() {
        machineExecutor.stopvm(0);
    }

    private void notifyMachineStatusChangeListeners(Machine machine, MachineStatus status, Object o) {
        for (OnMachineStatusChangeListener listener : onMachineStatusChangeListeners)
            listener.onMachineStatusChanged(machine, status, o);
    }

    private void notifyEventListeners(Event status, Object o) {
        for (OnEventListener listener : onEventListeners)
            listener.onEvent(machine, status, o);
    }

    void startvm() {
        machineExecutor.startService();
    }

    void restartvm() {
        new Thread(new Runnable() {
            public void run() {
                if (machineExecutor != null) {
                    Log.d(TAG, "Restarting the VM...");
                    machineExecutor.stopvm(1);
                }
            }
        }).start();
    }

    private MachineExecutor getMachineExecutor() {
        return machineExecutor;
    }

    public String getMachineSaveDir() {
        return QubeApplication.getMachineDir() + machineExecutor.getMachine().getName();
    }

    // Send QMP swap when VM runs, then persist updated path on matching StorageDeviceConfig
    public boolean changeRemovableStorageDevice(StorageDeviceConfig dev, String value) {
        if (dev == null) {
            return false;
        }
        boolean res = true;
        if (isRunning()) {
            res = getMachineExecutor().changeRemovableStorageDevice(dev, value);
        }
        if (res) {
            ArrayList<StorageDeviceConfig> list = getMachine().getStorageDevices();
            for (int i = 0; i < list.size(); i++) {
                if (dev.getId().equals(list.get(i).getId())) {
                    list.get(i).setPath(value);
                    break;
                }
            }
            getMachine().setStorageDevices(list);
        }
        return res;
    }

    public boolean isRunning() {
        return getCurrStatus() == MachineStatus.Running;
    }

    public String getMachineName() {
        return machineExecutor.getMachine().getName();
    }

    public boolean isVNCEnabled() {
        Machine m = getMachineExecutor().getMachine();
        // Headless never opens a VNC server, whatever the saved UI is
        return m.getEnableVNC() == 1 && !Machine.isNoGraphic(m.getVga());
    }

    String start() {
        return machineExecutor.start();
    }

    public Machine getMachine() {
        return machine;
    }

    void setMachine(Machine machine) {
        if (this.machine != machine) {
            if (this.machine != null) {
                this.machine.removeChangeListener(machineDatabase);
            }
            this.machine = machine;
            if (this.machine != null)
                this.machine.addChangeListener(machineDatabase);
            notifyEventListeners(Event.MachineLoaded, machine);
        }
    }

    public void setStoredMachine(String value) {
        setMachine(machineDatabase.getMachine(value));
    }

    boolean createVM(String machineName) {
        if (machineDatabase.getMachine(machineName) != null) {
            notifyEventListeners(Event.MachineCreateFailed, (Integer) R.string.VMNameExistsChooseAnother);
            return false;
        }
        Machine machine = new Machine(machineName, true);
        // Insert before notifying, avoids a race where the UI repopulates the
        // chooser from the DB before this machine is actually in it
        machineDatabase.insertMachine(machine);
        MachineController.getInstance().setMachine(machine);
        notifyEventListeners(Event.MachineCreated, machineName);
        notifyMachineStatusChangeListeners(machine, MachineStatus.Ready, null);
        return true;
    }

    protected void importMachines(Uri importUri) {
        setMachine(null);
        ArrayList<Machine> machines = MachineImporter.importMachines(QubeApplication.getInstance(), importUri);
        notifyEventListeners(Event.MachinesImported, machines);
    }

    public ArrayList<String> getStoredMachines() {
        return machineDatabase.getMachineNames();
    }

    protected boolean deleteMachine(Machine machine) {
        return machineDatabase.deleteMachine(machine);
    }

    public boolean renameMachine(Machine machine, String newName) {
        return machineDatabase.renameMachine(machine, newName);
    }

    public Class<?> getServiceClass() {
        return serviceClass;
    }

    protected void onServiceStarted() {
        notifyMachineStatusChangeListeners(machine, getCurrStatus(), null);
    }

    protected void onServiceStopped() {
        notifyMachineStatusChangeListeners(machine, MachineStatus.Stopped, null);
    }

    public void setFullscreen() {
        notifyEventListeners(Event.MachineFullscreen, null);
    }

    public enum MachineStatus {
        Ready, Stopped, Unknown, Running
    }

    public enum Event {
        MachineCreated, MachineCreateFailed, MachineLoaded, MachineFullscreen, MachinesImported
    }

    public interface OnMachineStatusChangeListener {
        void onMachineStatusChanged(Machine machine, MachineStatus status, Object o);
    }

    public interface OnEventListener {
        void onEvent(Machine machine, Event event, Object o);
    }

}

/*
Copyright (C) Max Kastanas 2012
Copyright (C) Rhn 2026
 */
package com.max2idea.android.qube.machine;

import android.app.Activity;
import android.content.Context;
import android.content.DialogInterface;
import android.net.Uri;
import android.util.Log;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.qube.emu.lib.R;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Iterator;

public class MachineImporter {
    private static final String TAG = "MachineImporter";

    // tolerate numbers or strings here, just fall back to 0 if it's bad
    private static int parseIntSafe(Object value) {
        if (value == null || value == JSONObject.NULL) {
            return 0;
        }
        if (value instanceof Number) {
            return ((Number) value).intValue();
        }
        String str = value.toString().trim();
        if (str.isEmpty()) {
            return 0;
        }
        try {
            return Integer.parseInt(str);
        } catch (NumberFormatException e) {
            Log.w(TAG, "Invalid integer value in import JSON: " + str);
            return 0;
        }
    }

    // accept either a nested json array or a plain string for list fields
    private static String getJsonArrayAsString(JSONObject obj, String key) {
        Object val = obj.opt(key);
        if (val == null || val == JSONObject.NULL) {
            return null;
        }
        return val.toString();
    }

    private static Machine machineFromJson(JSONObject obj) {
        String name = obj.optString("MACHINE_NAME", "").trim();
        if (name.isEmpty()) {
            return null;
        }
        Machine mach = new Machine(name, false);
        Iterator<String> keys = obj.keys();
        while (keys.hasNext()) {
            String key = keys.next();
            if (obj.isNull(key)) {
                continue;
            }
            switch (key) {
                case "MACHINE_NAME":
                    mach.setName(obj.optString(key, name));
                    break;
                case "UI":
                    String ui = obj.optString(key, "");
                    if (ui.equals("VNC")) {
                        mach.setEnableVNC(1);
                        mach.setRenderer(1);
                    } else {
                        mach.setEnableVNC(0);
                        mach.setRenderer(0);
                    }
                    break;
                // Arch
                case "ARCH":
                    mach.setArch(obj.optString(key, null));
                    break;
                case "MACHINETYPE":
                    mach.setMachineType(obj.optString(key, null));
                    break;
                case "CPU":
                    mach.setCpu(obj.optString(key, null));
                    break;
                case "CPUNUM":
                    mach.setCpuNum(parseIntSafe(obj.opt(key)));
                    break;
                case "MEMORY":
                    mach.setMemory(parseIntSafe(obj.opt(key)));
                    break;
                case "TCG_BUFFER":
                    mach.setTcgBuffer(parseIntSafe(obj.opt(key)));
                    break;

                // Storage
                case "STORAGE_DEVICES":
                    mach.setStorageDevicesJson(getJsonArrayAsString(obj, key));
                    break;

                // Serial Ports
                case "SERIAL_PORTS":
                    mach.setSerialPortsJson(getJsonArrayAsString(obj, key));
                    break;

                // Misc
                case "VGA":
                    mach.setVga(obj.optString(key, null));
                    break;
                case "VIDEO_MEMORY":
                    mach.setVideoMemory(parseIntSafe(obj.opt(key)));
                    break;
                case "VK_DRIVER":
                    mach.setVkDriver(obj.optString(key, null));
                    break;
                case "SOUNDCARD":
                    mach.setSoundCard(obj.optString(key, null));
                    break;
                case "NETCONFIG":
                    mach.setNetwork(obj.optString(key, null));
                    break;
                case "NICCONFIG":
                    mach.setNetworkCard(obj.optString(key, null));
                    break;
                case "HOSTFWD":
                    mach.setHostFwd(obj.optString(key, null));
                    break;
                case "GUESTFWD":
                    mach.setGuestFwd(obj.optString(key, null));
                    break;
                case "DNS":
                    mach.setDns(obj.optString(key, null));
                    break;

                // Other
                case "DISABLE_ACPI":
                    mach.setDisableACPI(parseIntSafe(obj.opt(key)));
                    break;
                case "DISABLE_HPET":
                    mach.setDisableHPET(parseIntSafe(obj.opt(key)));
                    break;
                case "DISABLE_TSC":
                    mach.setDisableTSC(parseIntSafe(obj.opt(key)));
                    break;
                case "PRIO":
                    mach.setPrio(parseIntSafe(obj.opt(key)));
                    break;
                case "ENABLE_VENUS":
                    mach.setEnableVenus(parseIntSafe(obj.opt(key)));
                    break;
                case "VENUS_HOST_MEM":
                    mach.setVenusHostMem(parseIntSafe(obj.opt(key)));
                    break;

                // Boot Settings
                case "BOOT_CONFIG":
                    mach.setBootDevice(obj.optString(key, null));
                    break;
                case "BOOT_MENU":
                    mach.setBootMenu(parseIntSafe(obj.opt(key)));
                    break;
                case "BIOS":
                    mach.setBios(obj.optString(key, null));
                    break;
                case "BIOS_TYPE":
                    mach.setBiosType(obj.optString(key, null));
                    break;
                case "BIOS_CODE":
                    mach.setBiosCode(obj.optString(key, null));
                    break;
                case "BIOS_VARS":
                    mach.setBiosVars(obj.optString(key, null));
                    break;
                case "KERNEL":
                    mach.setKernel(obj.optString(key, null));
                    break;
                case "INITRD":
                    mach.setInitRd(obj.optString(key, null));
                    break;
                case "DTB":
                    mach.setDtb(obj.optString(key, null));
                    break;
                case "APPEND":
                    mach.setAppend(obj.optString(key, null));
                    break;

                // Extra Params
                case "EXTRA_PARAMS":
                    mach.setExtraParams(obj.optString(key, null));
                    break;

                // Peripherals
                case "MOUSE":
                    mach.setMouse(obj.optString(key, null));
                    break;
                case "KEYBOARD":
                    mach.setKeyboard(obj.optString(key, null));
                    break;
                case "ENABLE_MTTCG":
                    mach.setEnableMTTCG(parseIntSafe(obj.opt(key)));
                    break;
                case "ENABLE_KVM":
                    mach.setEnableKVM(parseIntSafe(obj.opt(key)));
                    break;
            }
        }
        return mach;
    }

    // reads machines from a json file picked via saf, supports wrapper, array, or single object
    public static ArrayList<Machine> getVMsFromUri(Context context, Uri sourceUri) {
        ArrayList<Machine> machines = new ArrayList<>();
        try (InputStream in = context.getContentResolver().openInputStream(sourceUri)) {
            if (in == null) {
                return machines;
            }
            BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line).append('\n');
            }
            String raw = sb.toString().trim();
            if (raw.isEmpty()) {
                return machines;
            }
            JSONArray arr;
            if (raw.startsWith("[")) {
                arr = new JSONArray(raw);
            } else {
                JSONObject root = new JSONObject(raw);
                if (root.has("machines")) {
                    arr = root.getJSONArray("machines");
                } else {
                    arr = new JSONArray();
                    arr.put(root);
                }
            }
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.optJSONObject(i);
                if (obj == null) {
                    continue;
                }
                Machine mach = machineFromJson(obj);
                if (mach != null) {
                    Log.d(TAG, "Adding Machine: " + mach.getName());
                    machines.add(mach);
                }
            }
        } catch (Exception ex) {
            ex.printStackTrace();
        }
        return machines;
    }

    public static void promptImportMachines(final Activity activity, final Runnable onConfirm) {
        final AlertDialog alertDialog;
        alertDialog = new MaterialAlertDialogBuilder(activity).create();
        alertDialog.setTitle(activity.getString(R.string.ImportMachines));
        alertDialog.setIcon(R.drawable.folder_24px);

        LinearLayout mLayout = new LinearLayout(activity);
        mLayout.setOrientation(LinearLayout.VERTICAL);
        mLayout.setPadding(24, 24, 24, 24);

        TextView imageNameView = new TextView(activity);
        imageNameView.setVisibility(View.VISIBLE);
        imageNameView.setText(activity.getResources().getString(R.string.importInstructions));

        LinearLayout.LayoutParams searchViewParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        mLayout.addView(imageNameView, searchViewParams);
        alertDialog.setView(mLayout);

        alertDialog.setButton(DialogInterface.BUTTON_POSITIVE, activity.getString(R.string.Ok),
                new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface dialog, int which) {
                        if (onConfirm != null) {
                            onConfirm.run();
                        }
                    }
                });
        alertDialog.setButton(DialogInterface.BUTTON_NEGATIVE, activity.getString(R.string.Cancel),
                new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface dialog, int which) {
                        alertDialog.dismiss();
                    }
                });
        alertDialog.setOnCancelListener(new DialogInterface.OnCancelListener() {
            @Override
            public void onCancel(DialogInterface dialog) {
                alertDialog.dismiss();
            }
        });
        alertDialog.setCanceledOnTouchOutside(false);
        alertDialog.show();
    }

    public static ArrayList<Machine> importMachines(Context context, Uri sourceUri) {
        ArrayList<Machine> machines = MachineImporter.getVMsFromUri(context, sourceUri);
        for (Machine machine : machines) {
            if (MachineOpenHelper.getInstance().getMachine(machine.getName()) != null) {
                MachineOpenHelper.getInstance().deleteMachine(machine);
            }
            MachineOpenHelper.getInstance().insertMachine(machine);
        }
        return machines;
    }

}

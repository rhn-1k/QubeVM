/*
Copyright (C) Max Kastanas 2012
Copyright (C) Rhn 2026
 */
package com.max2idea.android.qube.main;

import android.app.Activity;
import androidx.appcompat.app.AlertDialog;
import android.content.DialogInterface;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ImageView;
import android.widget.AdapterView.OnItemSelectedListener;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.Spinner;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import com.qube.emu.lib.R;
import com.max2idea.android.qube.machine.Machine;
import com.max2idea.android.qube.machine.Machine.FileType;
import com.max2idea.android.qube.machine.MachineAction;
import com.max2idea.android.qube.machine.MachineController;
import com.max2idea.android.qube.machine.MachineFilePaths;
import com.max2idea.android.qube.machine.StorageDeviceConfig;
import com.max2idea.android.qube.ui.SpinnerAdapter;
import com.max2idea.android.qube.files.FileUtils;

import java.util.ArrayList;
import java.util.HashMap;

/** A simple custom dialog that serves as a way to change removable drives for Qube.
 * This class communicates passively with the ViewController which observes for changes on the ui.
 */
public class DrivesDialogBox {

    private final Machine currMachine;
    private final AlertDialog dialog;
    private LinearLayout container;
    public FileType fileType;
    private final HashMap<Spinner, Integer> lastSelectedPositions = new HashMap<>();
    // Remember which dynamic spinner opened the file picker so result updates that exact drive
    private StorageDeviceConfig pendingStorageDev;
    private Spinner pendingStorageSpinner;
    private Activity activity;
    private ViewListener viewListener;


    public DrivesDialogBox(Activity activity, Machine currMachine) {
        this.activity = activity;
        this.currMachine = currMachine;

        // inflate and populate before show() so the dialog plays its popup animation at final size
        View view = activity.getLayoutInflater().inflate(R.layout.dev_dialog, null);
        container = view.findViewById(R.id.removable_drives);
        dialog = new MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.RemovableDrives)
                .setIcon(R.drawable.hard_drive_24px)
                .setView(view)
                .create();
        dialog.setCanceledOnTouchOutside(true);
        dialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface dialogInterface) {
                setViewListener(null);
            }
        });
    }

    public void show() {
        if (container != null) {
            container.removeAllViews();
        }
        initUI();
        dialog.show();
        setupController();
    }

    public void dismiss() {
        dialog.dismiss();
    }

    public boolean isShowing() {
        return dialog.isShowing();
    }

    private void setupController() {
        setViewListener(QubeApplication.getViewListener());
    }

    public void setViewListener(ViewListener viewListener) {
        this.viewListener = viewListener;
    }

    private FileType getRemovableFileType(String deviceType) {
        if (StorageDeviceConfig.TYPE_USB.equals(deviceType))
            return FileType.USB;
        if (StorageDeviceConfig.TYPE_FLOPPY.equals(deviceType))
            return FileType.FLOPPY;
        return FileType.CDROM;
    }

    private int getLastPos(Spinner spinner) {
        Integer pos = lastSelectedPositions.get(spinner);
        if (pos == null) {
            return 0;
        }
        return pos;
    }

    // Position 0 ejects media, 1 opens file picker, and 2+ swaps to selected recent image
    private void setupDynamicListener(final Spinner spinner, final StorageDeviceConfig dev, final FileType ft) {
        spinner.setOnItemSelectedListener(new OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parentView, View selectedItemView, int position, long id) {
                // rely on prevPos instead of a one-shot suppression flag that can swallow the first user click
                final int prevPos = getLastPos(spinner);
                if (position == prevPos) {
                    return;
                }
                final String diskValue = (String) ((ArrayAdapter<?>) spinner.getAdapter()).getItem(position);
                if (position == 0) {
                    lastSelectedPositions.put(spinner, 0);
                    new Thread(new Runnable() {
                        @Override
                        public void run() {
                            if (!MachineController.getInstance().changeRemovableStorageDevice(dev, "")) {
                                new Handler(Looper.getMainLooper()).post(new Runnable() {
                                    @Override
                                    public void run() {
                                        lastSelectedPositions.put(spinner, prevPos);
                                        spinner.setSelection(prevPos, false);
                                    }
                                });
                            }
                        }
                    }).start();
                // restore previous selection instead of ejecting
                } else if (position == 1) {
                    fileType = ft;
                    pendingStorageDev = dev;
                    pendingStorageSpinner = spinner;
                    spinner.setSelection(prevPos, false);
                    FileUtils.browse(activity, ft, Config.OPEN_IMAGE_FILE_REQUEST_CODE);
                } else if (position > 1) {
                    lastSelectedPositions.put(spinner, position);
                    new Thread(new Runnable() {
                        @Override
                        public void run() {
                            if (!MachineController.getInstance().changeRemovableStorageDevice(dev, diskValue)) {
                                new Handler(Looper.getMainLooper()).post(new Runnable() {
                                    @Override
                                    public void run() {
                                        lastSelectedPositions.put(spinner, prevPos);
                                        spinner.setSelection(prevPos, false);
                                    }
                                });
                            }
                        }
                    }).start();
                }
            }

            public void onNothingSelected(AdapterView<?> parentView) {
            }
        });
    }

    public void populateDiskAdapter(final Spinner spinner, final StorageDeviceConfig dev, final FileType fileType,
                                    final boolean createOption, final String value) {
        Thread t = new Thread(new Runnable() {
            public void run() {
                ArrayList<String> oldHDs = MachineFilePaths.getRecentFilePaths(fileType);
                final ArrayList<String> arraySpinner = new ArrayList<>();
                arraySpinner.add(activity.getString(R.string.none));
                if (createOption)
                    arraySpinner.add(Config.NEW);
                arraySpinner.add(activity.getString(R.string.open));
                final int index = arraySpinner.size();
                for (String file : oldHDs) {
                    if (file != null) {
                        arraySpinner.add(file);
                    }
                }
                // include current disk path so reopening the dialog doesn't reset to none
                if (value != null && !value.trim().isEmpty() && !arraySpinner.contains(value)) {
                    arraySpinner.add(value);
                }
                new Handler(Looper.getMainLooper()).post(new Runnable() {
                    public void run() {
                        SpinnerAdapter adapter = new SpinnerAdapter(activity, R.layout.custom_spinner_item, arraySpinner, index);
                        adapter.setDropDownViewResource(R.layout.custom_spinner_dropdown_item);
                        spinner.setAdapter(adapter);
                        int pos = 0;
                        if (value != null && !value.trim().isEmpty()) {
                            pos = SpinnerAdapter.getItemPosition(spinner, value);
                            if (pos <= 1) {
                                pos = 0;
                            }
                        }
                        lastSelectedPositions.put(spinner, pos);
                        spinner.setSelection(pos, false);
                        spinner.invalidate();
                        setupDynamicListener(spinner, dev, fileType);
                    }
                });
            }
        });
        t.start();
    }

    private void initUI() {
        final ArrayList<StorageDeviceConfig> storageDevices = currMachine.getStorageDevices();
        // Build one row per removable drive so QGE shows all CD, USB, and Floppy drives
        final ArrayList<StorageDeviceConfig> removable = new ArrayList<>();
        int floppyCount = 0;
        for (int i = 0; i < storageDevices.size(); i++) {
            StorageDeviceConfig dev = storageDevices.get(i);
            if (dev.isRemovable()) {
                // QEMU limits floppy controller to 2 drives, index 0 and 1
                if (StorageDeviceConfig.TYPE_FLOPPY.equals(dev.getDeviceType())) {
                    int maxFloppy = StorageDeviceConfig.getMaxDevices(StorageDeviceConfig.TYPE_FLOPPY);
                    if (maxFloppy >= 0 && floppyCount >= maxFloppy) {
                        continue;
                    }
                    floppyCount++;
                }
                removable.add(dev);
            }
        }
        lastSelectedPositions.clear();
        if (!removable.isEmpty()) {
            int pad = (int) (10 * activity.getResources().getDisplayMetrics().density);
            int iconSize = (int) (48 * activity.getResources().getDisplayMetrics().density);
            int iconPad = (int) (5 * activity.getResources().getDisplayMetrics().density);
            for (int i = 0; i < removable.size(); i++) {
                StorageDeviceConfig dev = removable.get(i);
                LinearLayout row = new LinearLayout(activity);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setPadding(pad, pad, pad, pad);
                ImageView icon = new ImageView(activity);
                LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(iconSize, iconSize);
                iconLp.gravity = Gravity.CENTER_VERTICAL;
                icon.setLayoutParams(iconLp);
                icon.setPadding(0, 0, iconPad, 0);
                FileType ft = getRemovableFileType(dev.getDeviceType());
                if (StorageDeviceConfig.TYPE_USB.equals(dev.getDeviceType())) {
                    icon.setImageResource(R.drawable.usb_24px);
                } else if (StorageDeviceConfig.TYPE_FLOPPY.equals(dev.getDeviceType())) {
                    icon.setImageResource(R.drawable.save_24px);
                } else {
                    icon.setImageResource(R.drawable.album_24px);
                }
                row.addView(icon);
                Spinner sp = new Spinner(activity);
                LinearLayout.LayoutParams spLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
                spLp.gravity = Gravity.CENTER_VERTICAL;
                sp.setLayoutParams(spLp);
                row.addView(sp);
                container.addView(row);
                populateDiskAdapter(sp, dev, ft, false, dev.getPath());
            }
        }
    }

    public void setDriveAttr(FileType fileType, final String file) {
        notifyAction(MachineAction.INSERT_FAV, new Object[]{file, fileType});
        if (pendingStorageDev != null && pendingStorageSpinner != null && file != null && !file.trim().equals("")) {
            final StorageDeviceConfig targetDev = pendingStorageDev;
            final Spinner targetSpinner = pendingStorageSpinner;
            pendingStorageDev = null;
            pendingStorageSpinner = null;
            new Thread(new Runnable() {
                @Override
                public void run() {
                    if (MachineController.getInstance().changeRemovableStorageDevice(targetDev, file)) {
                        setSpinnerValue(targetSpinner, file);
                    }
                }
            }).start();
        }
    }

    private void setSpinnerValue(final Spinner spinner, final String value) {
        new Handler(Looper.getMainLooper()).post(new Runnable() {
            public void run() {
                if (SpinnerAdapter.getItemPosition(spinner, value) < 0) {
                    SpinnerAdapter.addItem(spinner, value);
                }
                int pos = SpinnerAdapter.getItemPosition(spinner, value);
                if (pos <= 1) {
                    pos = 0;
                }
                lastSelectedPositions.put(spinner, pos);
                spinner.setSelection(pos, false);
            }
        });
    }

    public void notifyAction(MachineAction action, Object value) {
        if(viewListener !=null)
            viewListener.onAction(action, value);
    }
}

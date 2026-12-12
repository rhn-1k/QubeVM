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

/** A simple custom dialog that serves as a way to change removable drives for Qube.
 * This class communicates passively with the ViewController which observes for changes on the ui.
 */
public class DrivesDialogBox {
    private static final String TAG = "DrivesDialogBox";

    private final Machine currMachine;
    private final AlertDialog dialog;
    private LinearLayout container;
    public FileType fileType;
    private final ArrayList<Spinner> dynamicSpinners = new ArrayList<>();
    private final ArrayList<StorageDeviceConfig> dynamicDevices = new ArrayList<>();
    // Remember which dynamic spinner opened the file picker so result updates that exact drive
    private StorageDeviceConfig pendingStorageDev;
    private Spinner pendingStorageSpinner;
    private Activity activity;
    private ViewListener viewListener;


    public DrivesDialogBox(Activity activity, int theme, Machine currMachine) {
        this.activity = activity;
        this.currMachine = currMachine;

        dialog = new MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.RemovableDrives)
                .setView(R.layout.dev_dialog)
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
        dialog.show();
        getWidgets();
        initUI();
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

    private void getWidgets() {
        container = dialog.findViewById(R.id.removable_drives);
    }

    private FileType getRemovableFileType(String deviceType) {
        if (StorageDeviceConfig.TYPE_USB.equals(deviceType))
            return FileType.USB;
        if (StorageDeviceConfig.TYPE_FLOPPY.equals(deviceType))
            return FileType.FDA;
        return FileType.CDROM;
    }

    // Position 0 ejects media, 1 opens file picker, and 2+ swaps to selected recent image
    private void setupDynamicListener(final Spinner spinner, final StorageDeviceConfig dev, final FileType ft) {
        spinner.setOnItemSelectedListener(new OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parentView, View selectedItemView, int position, long id) {
                String diskValue = (String) ((ArrayAdapter<?>) spinner.getAdapter()).getItem(position);
                if (position == 0) {
                    MachineController.getInstance().changeRemovableStorageDevice(dev, "");
                } else if (position == 1) {
                    fileType = ft;
                    pendingStorageDev = dev;
                    pendingStorageSpinner = spinner;
                    FileUtils.browse(activity, ft, Config.OPEN_IMAGE_FILE_REQUEST_CODE);
                    spinner.setSelection(0);
                } else if (position > 1) {
                    MachineController.getInstance().changeRemovableStorageDevice(dev, diskValue);
                }
            }

            public void onNothingSelected(AdapterView<?> parentView) {
            }
        });
    }

    public void populateDiskAdapter(final Spinner spinner, final FileType fileType, final boolean createOption,
                                    final String value) {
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
                new Handler(Looper.getMainLooper()).post(new Runnable() {
                    public void run() {
                        SpinnerAdapter adapter = new SpinnerAdapter(activity, R.layout.custom_spinner_item, arraySpinner, index);
                        adapter.setDropDownViewResource(R.layout.custom_spinner_dropdown_item);
                        spinner.setAdapter(adapter);
                        spinner.invalidate();
                        setDiskValue(spinner, value);
                    }
                });
            }
        });
        t.start();
    }

    private void initUI() {
        Thread thread = new Thread(new Runnable() {
            public void run() {
                final ArrayList<StorageDeviceConfig> storageDevices = currMachine.getStorageDevices();
                // Build one row per active removable drive so QGE shows all CD, USB, and Floppy drives
                final ArrayList<StorageDeviceConfig> removable = new ArrayList<>();
                int floppyCount = 0;
                for (int i = 0; i < storageDevices.size(); i++) {
                    StorageDeviceConfig dev = storageDevices.get(i);
                    if (dev.isRemovable() && dev.getPath() != null && !dev.getPath().trim().isEmpty()) {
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
                if (!removable.isEmpty()) {
                    new Handler(Looper.getMainLooper()).post(new Runnable() {
                        public void run() {
                            dynamicSpinners.clear();
                            dynamicDevices.clear();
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
                                dynamicSpinners.add(sp);
                                dynamicDevices.add(dev);
                                populateDiskAdapter(sp, ft, false, dev.getPath());
                            }
                        }
                    });
                    new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
                        public void run() {
                            for (int i = 0; i < dynamicSpinners.size(); i++) {
                                StorageDeviceConfig dev = dynamicDevices.get(i);
                                FileType ft = getRemovableFileType(dev.getDeviceType());
                                setupDynamicListener(dynamicSpinners.get(i), dev, ft);
                            }
                        }
                    }, 500);
                }
            }
        });
        thread.setPriority(Thread.MIN_PRIORITY);
        thread.start();
    }

    public void setDriveAttr(FileType fileType, final String file) {
        notifyAction(MachineAction.INSERT_FAV, new Object[]{file, fileType});
        if (pendingStorageDev != null && pendingStorageSpinner != null && file != null && !file.trim().equals("")) {
            MachineController.getInstance().changeRemovableStorageDevice(pendingStorageDev, file);
            setSpinnerValue(pendingStorageSpinner, file);
            pendingStorageDev = null;
            pendingStorageSpinner = null;
            return;
        }
    }

    private void setSpinnerValue(final Spinner spinner, final String value) {
        new Handler(Looper.getMainLooper()).post(new Runnable() {
            public void run() {
                if (SpinnerAdapter.getItemPosition(spinner, value) < 0) {
                    SpinnerAdapter.addItem(spinner, value);
                }
                setDiskValue(spinner, value);
                int res = spinner.getSelectedItemPosition();
                if (res == 1) {
                    spinner.setSelection(0);
                }
            }
        });
    }


    private void setDiskValue(final Spinner spinner, final String value) {
        activity.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (spinner != null) {
                    int pos = SpinnerAdapter.getItemPosition(spinner, value);
                    if (pos > 1) {
                        spinner.setSelection(pos);
                    } else {
                        spinner.setSelection(0);
                    }
                }
            }
        });

    }

    public void notifyAction(MachineAction action, Object value) {
        if(viewListener !=null)
            viewListener.onAction(action, value);
    }
}

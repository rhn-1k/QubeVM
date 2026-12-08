/*
Copyright (C) Max Kastanas 2012
Copyright (C) Rhn 2026
 */
package com.max2idea.android.qube.main;

import android.Manifest;
import android.app.Activity;
import android.app.NotificationManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.os.Build;
import android.os.Bundle;
import android.text.Html;
import android.os.Handler;
import android.os.Looper;
import android.os.StrictMode;
import android.util.Log;
import android.view.KeyEvent;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.Display;
import android.view.View.OnClickListener;
import android.view.ViewGroup;
import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.RippleDrawable;
import android.view.animation.OvershootInterpolator;
import android.view.animation.PathInterpolator;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.shape.MaterialShapeDrawable;
import com.google.android.material.shape.ShapeAppearanceModel;
import android.view.inputmethod.InputMethodManager;
import android.widget.AdapterView;
import android.widget.AdapterView.OnItemSelectedListener;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.CompoundButton.OnCheckedChangeListener;
import android.widget.EditText;
import com.google.android.material.button.MaterialButton;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.ScrollView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import android.net.Uri;
import android.os.Environment;
import android.provider.Settings;
import androidx.core.widget.NestedScrollView;

import com.max2idea.android.qube.utils.EdgeToEdgeUtils;
import com.max2idea.android.qube.utils.ThemeUtils;
import com.max2idea.android.qube.utils.ToolbarUtils;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.qube.emu.lib.BuildConfig;
import com.qube.emu.lib.R;
import com.max2idea.android.qube.files.FileInstaller;
import com.max2idea.android.qube.files.FileUtils;
import com.max2idea.android.qube.help.Help;
import com.max2idea.android.qube.install.Installer;
import com.max2idea.android.qube.keyboard.KeyboardUtils;
import com.max2idea.android.qube.log.Logger;
import com.max2idea.android.qube.machine.ArchDefinitions;
import com.max2idea.android.qube.machine.GraphicsCapabilities;
import com.max2idea.android.qube.machine.Machine;
import com.max2idea.android.qube.machine.Machine.FileType;
import com.max2idea.android.qube.machine.MachineAction;
import com.max2idea.android.qube.machine.MachineController;
import com.max2idea.android.qube.machine.MachineController.MachineStatus;
import com.max2idea.android.qube.machine.MachineFilePaths;
import com.max2idea.android.qube.machine.MachineProperty;
import com.max2idea.android.qube.server.SharedFolderServer;
import com.max2idea.android.qube.utils.ClipboardUtils;
import com.max2idea.android.qube.network.NetworkUtils;
import com.max2idea.android.qube.toast.ToastUtils;
import com.max2idea.android.qube.ui.SpinnerAdapter;
import com.max2idea.android.qube.updates.UpdateChecker;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class QubeActivity extends AppCompatActivity
        implements MachineController.OnMachineStatusChangeListener,
        MachineController.OnEventListener, Machine.ChangeListener {

    private static final String TAG = "QubeActivity";
    private static final int HELP = 0;
    private static final int QUIT = 1;
    private static final int INSTALL = 2;
    private static final int DELETE = 3;
    private static final int RENAME = 4;

    private static final int CHANGELOG = 6;
    private static final int LICENSE = 7;
    private static final int VIEWLOG = 8;
    private static final int CREATE = 9;
    private static final int SETTINGS = 13;
    private static final int TOOLS = 14;
    private static final int ABOUT = 15;
    private static final int POST_NOTIFICATIONS_REQUEST = 16;

    private final ActivityResultLauncher<Intent> qgeActivityLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result ->
                    handleActivityResult(Config.QGE_REQUEST_CODE, result.getResultCode(), result.getData()));

    // TCG Buffer

    // disk mapping
    private static final Hashtable<FileType, DiskInfo> diskMapping = new Hashtable<>();

    private static boolean libLoaded;
    private boolean machineLoaded;
    private FileType browseFileType = null;

    //Widgets
    private ImageView mStatus;
    private EditText mDNS;
    private EditText mHOSTFWD;
    private EditText mAppend;
    private EditText mExtraParams;
    private TextView mStatusText;
    private View mStatusChip;
    private Spinner mMachine;
    private View mMachinePill;
    private TextView mMachinePillName;
    private ImageView mMachinePillChevron;
    private Spinner mArchitecture;
    private Spinner mCPU;
    private Spinner mMachineType;
    private com.google.android.material.slider.Slider mCPUNum;
    private TextView mCPUNumDisplay;
    private Spinner mKernel;
    private Spinner mInitrd;
    private Spinner mBios;
    private Spinner mBiosType;
    private Spinner mBiosCode;
    private Spinner mBiosVars;
    private MaterialSwitch mBootMenu;

    // HDD
    private ImageView mHDAOptions;
    private Spinner mHDA;
    private ImageView mHDBOptions;
    private Spinner mHDB;
    private ImageView mHDCOptions;
    private Spinner mHDC;
    private ImageView mHDDOptions;
    private Spinner mHDD;
    private Spinner mSharedFolder;
    private ImageView mSharedFolderOptions;

    //removable
    private Spinner mCD;
    private Spinner mFDA;
    private Spinner mFDB;
    private Spinner mUSB;
    private MaterialSwitch mCDenable;
    private MaterialSwitch mFDAenable;
    private MaterialSwitch mFDBenable;
    private MaterialSwitch mUSBenable;
    private ImageView mCDOptions;
    private TextView mCDStr;
    private TextView mFDAStr;
    private TextView mFDBStr;
    private TextView mUSBStr;

    // misc
    private com.google.android.material.slider.Slider mRamSize;
    private TextView mRamSizeDisplay;
    private ArrayList<String> mRamValues;
    private Spinner mBootDevices;
    private Spinner mNetworkCard;
    private Spinner mNetConfig;
    private Spinner mVGAConfig;
    private ImageView mVGAConfigInfo;
    private com.google.android.material.slider.Slider mVideoMemory;
    private TextView mVideoMemoryDisplay;
    private View mVideoMemoryRow;
    private com.google.android.material.slider.Slider mVenusHostMem;
    private TextView mVenusHostMemDisplay;
    private View mVenusHostMemRow;
    private ImageView mUIInfo;
    private MaterialSwitch mEnableVenus;
    private ImageView mEnableVenusInfo;
    private MaterialSwitch mHostShareServer;
    private ImageView mHostShareServerInfo;
    private LinearLayout mHostShareServerRow;
    private final OnCheckedChangeListener mHostShareServerCheckedChangeListener = new OnCheckedChangeListener() {
        @Override
        public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
            if (isChecked) {
                hostShareServerExecutor.execute(() -> {
                    boolean started = SharedFolderServer.startServer();
                    runOnUiThread(() -> {
                        if (!started) {
                            mHostShareServer.setOnCheckedChangeListener(null);
                            mHostShareServer.setChecked(false);
                            mHostShareServer.setOnCheckedChangeListener(mHostShareServerCheckedChangeListener);
                            ToastUtils.toastShort(QubeActivity.this, getString(R.string.share_folder_start_error));
                        }
                    });
                });
            } else {
                SharedFolderServer.stopServer();
            }
        }
    };
    private final ExecutorService hostShareServerExecutor = Executors.newSingleThreadExecutor();
    private Spinner mSoundCard;
    private MaterialSwitch mHighPrio;
    private Spinner mUI;
    private MaterialSwitch mDisableACPI;
    private MaterialSwitch mDisableHPET;
    private MaterialSwitch mDisableTSC;
    private MaterialSwitch mEnableKVM;
    private MaterialSwitch mEnableMTTCG;
    private com.google.android.material.slider.Slider mTcgBuffer;
    private TextView mTcgBufferDisplay;
    private Spinner mKeyboard;
    private Spinner mMouse;

    // buttons
    private MaterialButton mStart;
    private MaterialButton mStop;
    private MaterialButton mRestart;

    //sections
    private LinearLayout mCPUSectionDetails;
    private LinearLayout mStorageSectionDetails;
    private LinearLayout mUserInterfaceSectionDetails;
    private LinearLayout mAdvancedSectionDetails;
    private LinearLayout mBootSectionDetails;
    private LinearLayout mGraphicsSectionDetails;
    private LinearLayout mRemovableStorageSectionDetails;
    private LinearLayout mBiosSectionDetails;
    private LinearLayout mNetworkSectionDetails;
    private LinearLayout mAudioSectionDetails;

    //summary
    private TextView mUISectionSummary;
    private TextView mCPUSectionSummary;
    private TextView mStorageSectionSummary;
    private TextView mRemovableStorageSectionSummary;
    private TextView mBiosSectionSummary;
    private TextView mGraphicsSectionSummary;
    private TextView mAudioSectionSummary;
    private TextView mNetworkSectionSummary;
    private TextView mBootSectionSummary;
    private TextView mAdvancedSectionSummary;

    //layouts
    private NestedScrollView mScrollView;
    private ViewGroup mFormContent;
    private boolean firstMTTCGCheck;
    private ViewListener viewListener;

    public void changeStatus(final MachineStatus status_changed) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (MachineController.getInstance().isRunning() || status_changed == MachineStatus.Running) {
                    mStatus.setImageResource(R.drawable.power_settings_new_24px);
                    mStatusText.setText(R.string.Running);
                    //XXX: we block the user from changing the drives from this activity
                    // while running, since the VM thread will block on it
                    enableRemovableDiskValues(true);
                    unlockRemovableDevices(false);
                    enableNonRemovableDeviceOptions(false);
                    mMachine.setEnabled(false);
                    updateStatusLayout(true);
                    updateMachinePill();
                    } else if (status_changed == MachineStatus.Ready || status_changed == MachineStatus.Stopped) {
                        mStatus.setImageResource(R.drawable.power_settings_new_24px);
                        mStatusText.setText(R.string.Stopped);
                        updateStatusLayout(false);
                        if (getMachine() != null) {
                            unlockRemovableDevices(true);
                            enableRemovableDiskValues(true);
                            enableNonRemovableDeviceOptions(true);
                        } else {
                            unlockRemovableDevices(false);
                            enableRemovableDiskValues(false);
                            enableNonRemovableDeviceOptions(false);
                        }
                    }
                }
            });
        }

    public void setUserPressed(boolean pressed) {
        if (pressed) {
            setupMiscOptions();
            setupNonRemovableDiskListeners();
            enableRemovableDiskListeners();
        } else {
            disableListeners();
            disableRemovableDiskListeners();
        }
    }

    private void disableRemovableDiskListeners() {
        disableRemovableDiskListener(mCDenable, mCD);
        disableRemovableDiskListener(mFDAenable, mFDA);
        disableRemovableDiskListener(mFDBenable, mFDB);
        disableRemovableDiskListener(mUSBenable, mUSB);
    }

    private void disableRemovableDiskListener(MaterialSwitch enableDrive, Spinner spinner) {
        enableDrive.setOnCheckedChangeListener(null);
        spinner.setOnItemSelectedListener(null);
    }

    private void enableRemovableDiskListeners() {
        enableRemovableDiskListener(mCD, mCDenable, mCDOptions, MachineProperty.CDROM, FileType.CDROM);
        enableRemovableDiskListener(mFDA, mFDAenable, null, MachineProperty.FDA, FileType.FDA);
        enableRemovableDiskListener(mFDB, mFDBenable, null, MachineProperty.FDB, FileType.FDB);
        enableRemovableDiskListener(mUSB, mUSBenable, null, MachineProperty.USB, FileType.USB);
    }

    private void enableRemovableDiskListener(final Spinner spinner, final MaterialSwitch driveEnable,
    final ImageView driveOptions,
    final MachineProperty driveName,
    final FileType fileType) {
        spinner.setOnItemSelectedListener(new OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parentView, View selectedItemView, int position, long id) {
                if (getMachine() == null)
                    return;
                String value = (String) ((ArrayAdapter<?>) spinner.getAdapter()).getItem(position);
                if (position == 1 && driveEnable.isChecked()) {
                    browseFileType = fileType;
                    FileUtils.browse(QubeActivity.this, browseFileType, Config.OPEN_IMAGE_FILE_REQUEST_CODE);
                    spinner.setSelection(0);
                } else {
                    notifyFieldChange(MachineProperty.REMOVABLE_DRIVE, new Object[]{driveName, value});
                }
            }

            public void onNothingSelected(AdapterView<?> parentView) {
            }
        });
        driveEnable.setOnCheckedChangeListener(
                new OnCheckedChangeListener() {
                    public void onCheckedChanged(CompoundButton viewButton, boolean isChecked) {
                        // Determine which label TextView belongs to this spinner
                        TextView label = null;
                        if (spinner == mCD) label = mCDStr;
                        else if (spinner == mFDA) label = mFDAStr;
                        else if (spinner == mFDB) label = mFDBStr;
                        else if (spinner == mUSB) label = mUSBStr;
                        setRemovableDriveRowEnabled(label, spinner, isChecked, true);
                        notifyFieldChange(MachineProperty.DRIVE_ENABLED, new Object[]{driveName, isChecked});
                        triggerUpdateSpinner(spinner);
                    }
                }
        );
        if(driveOptions!=null) {
            driveOptions.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    if(driveEnable.isChecked())
                        promptDriveInterface(driveName);
                }
            });
        }
    }


    private void setupMiscOptions() {

        mArchitecture.setOnItemSelectedListener(new OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parentView, View selectedItemView, int position, long id) {
                if (getMachine() == null)
                    return;
                String archName = (String) ((ArrayAdapter<?>) mArchitecture.getAdapter()).getItem(position);
                onArchitectureSelected(archName);
            }

            public void onNothingSelected(AdapterView<?> parentView) {
            }
        });

        mCPU.setOnItemSelectedListener(new OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parentView, View selectedItemView, int position, long id) {
                if (getMachine() == null)
                    return;
                String cpu = SpinnerAdapter.getStoredValue(mCPU, (String) ((ArrayAdapter<?>) mCPU.getAdapter()).getItem(position));
                notifyFieldChange(MachineProperty.CPU, cpu);
            }

            public void onNothingSelected(AdapterView<?> parentView) {
            }
        });

        mMachineType.setOnItemSelectedListener(new OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parentView, View selectedItemView, int position, long id) {
                if (getMachine() == null)
                    return;
                String machineType = SpinnerAdapter.getStoredValue(mMachineType, (String) ((ArrayAdapter<?>) mMachineType.getAdapter()).getItem(position));
                notifyFieldChange(MachineProperty.MACHINETYPE, machineType);
            }

            public void onNothingSelected(AdapterView<?> parentView) {
            }
        });

        mUI.setOnItemSelectedListener(new OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parentView, View selectedItemView, int position, long id) {
                if (getMachine() == null)
                    return;
                String ui = (String) ((ArrayAdapter<?>) mUI.getAdapter()).getItem(position);
                if ("VNC".equals(ui) && GraphicsCapabilities.isVirglGpu(getSelectedVga())) {
                    enforceQGEForVirgl();
                    return;
                }
                notifyFieldChange(MachineProperty.UI, ui);
                boolean isVNC = ui.equals("VNC");
                updateHostShareServerVisibility(isVNC);
                if (!isVNC) {
                    stopHostShareServerIfRunning();
                }
                if (ui.equals("VNC")) {
                    SpinnerAdapter.setDiskAdapterValue(mSoundCard, Config.NONE);
                    notifyFieldChange(MachineProperty.SOUNDCARD, Config.NONE);
                    updateSoundCardEnabledState(false);
                } else if (Config.enableQGESound) {
                    updateSoundCardEnabledState(true);
                }
            }

            public void onNothingSelected(AdapterView<?> parentView) {
            }
        });

        mCPUNum.clearOnChangeListeners();
        mCPUNum.addOnChangeListener(new com.google.android.material.slider.Slider.OnChangeListener() {
            public void onValueChange(com.google.android.material.slider.Slider slider, float value, boolean fromUser) {
                if (getMachine() == null || !fromUser)
                    return;
                vibrateTick();
                final int cpuNumInt = (int) value;
                final String cpuNum = cpuNumInt + "";
                mCPUNumDisplay.setText(cpuNum);
                if (cpuNumInt > 1 && getMachine().getEnableMTTCG() != 1 && getMachine().getEnableKVM() != 1 && !firstMTTCGCheck) {
                    firstMTTCGCheck = true;
                    promptMultiCPU(cpuNum);
                } else {
                    notifyFieldChange(MachineProperty.CPUNUM, cpuNum);
                }
            }
        });

        mRamSize.clearOnChangeListeners();
        mRamSize.addOnChangeListener(new com.google.android.material.slider.Slider.OnChangeListener() {
            public void onValueChange(com.google.android.material.slider.Slider slider, float value, boolean fromUser) {
                if (getMachine() == null || !fromUser)
                    return;
                vibrateTick();
                String ram = mRamValues.get((int) value);
                mRamSizeDisplay.setText(ram + "M");
                notifyFieldChange(MachineProperty.MEMORY, ram);
            }
        });

        mKernel.setOnItemSelectedListener(new OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parentView, View selectedItemView, int position, long id) {
                if (getMachine() == null)
                    return;
                String kernel = (String) ((ArrayAdapter<?>) mKernel.getAdapter()).getItem(position);
                if (position == 0) {
                    notifyFieldChange(MachineProperty.KERNEL, "");
                } else if (position == 1) {
                    browseFileType = FileType.KERNEL;
                    FileUtils.browse(QubeActivity.this, browseFileType, Config.OPEN_IMAGE_FILE_REQUEST_CODE);
                    mKernel.setSelection(0);
                } else if (position > 1) {
                    notifyFieldChange(MachineProperty.KERNEL, kernel);
                }
            }

            public void onNothingSelected(AdapterView<?> parentView) {
            }
        });

        mBiosType.setOnItemSelectedListener(new OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parentView, View selectedItemView, int position, long id) {
                if (getMachine() == null)
                    return;
                String biosType = SpinnerAdapter.getStoredValue(mBiosType, (String) ((ArrayAdapter<?>) mBiosType.getAdapter()).getItem(position));
                notifyFieldChange(MachineProperty.BIOS_TYPE, biosType);
                updateBiosTypeVisibility(biosType);
                if ("UEFI".equalsIgnoreCase(biosType))
                    ensureDefaultUefiFirmware();
            }

            public void onNothingSelected(AdapterView<?> parentView) {
            }
        });

        mBios.setOnItemSelectedListener(new OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parentView, View selectedItemView, int position, long id) {
                if (getMachine() == null)
                    return;
                String bios = (String) ((ArrayAdapter<?>) mBios.getAdapter()).getItem(position);
                if (position == 0) {
                    notifyFieldChange(MachineProperty.BIOS, "");
                } else if (position == 1) {
                    browseFileType = FileType.BIOS;
                    FileUtils.browse(QubeActivity.this, browseFileType, Config.OPEN_IMAGE_FILE_REQUEST_CODE);
                    mBios.setSelection(0);
                } else if (position > 1) {
                    notifyFieldChange(MachineProperty.BIOS, bios);
                }
            }

            public void onNothingSelected(AdapterView<?> parentView) {
            }
        });

        setupUefiFileListener(mBiosCode, MachineProperty.BIOS_CODE, FileType.BIOS_CODE);
        setupUefiFileListener(mBiosVars, MachineProperty.BIOS_VARS, FileType.BIOS_VARS);

        mInitrd.setOnItemSelectedListener(new OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parentView, View selectedItemView, int position, long id) {
                if (getMachine() == null)
                    return;
                String initrd = (String) ((ArrayAdapter<?>) mInitrd.getAdapter()).getItem(position);
                if (position == 0) {
                    notifyFieldChange(MachineProperty.INITRD, "");
                } else if (position == 1) {
                    browseFileType = FileType.INITRD;
                    FileUtils.browse(QubeActivity.this, browseFileType, Config.OPEN_IMAGE_FILE_REQUEST_CODE);
                    mInitrd.setSelection(0);
                } else if (position > 1) {
                    notifyFieldChange(MachineProperty.INITRD, initrd);
                }
            }

            public void onNothingSelected(AdapterView<?> parentView) {
            }
        });

        mBootDevices.setOnItemSelectedListener(new OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parentView, View selectedItemView, int position, long id) {
                if (getMachine() == null)
                    return;

                String bootDev = SpinnerAdapter.getStoredValue(mBootDevices, (String) ((ArrayAdapter<?>) mBootDevices.getAdapter()).getItem(position));
                notifyFieldChange(MachineProperty.BOOT_CONFIG, bootDev);
            }

            public void onNothingSelected(AdapterView<?> parentView) {
            }
        });

        mNetConfig.setOnItemSelectedListener(new OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parentView, View selectedItemView, int position, long id) {
                if (getMachine() == null)
                    return;

                String netcfg = SpinnerAdapter.getStoredValue(mNetConfig, (String) ((ArrayAdapter<?>) mNetConfig.getAdapter()).getItem(position));
                notifyFieldChange(MachineProperty.NETCONFIG, netcfg);
                if (position > 0
                        && MachineController.getInstance().getCurrStatus() != MachineStatus.Running) {
                    mNetworkCard.setEnabled(true);
                    mDNS.setEnabled(true);
                    mHOSTFWD.setEnabled(true);
                } else {
                    mNetworkCard.setEnabled(false);
                    mDNS.setEnabled(false);
                    mHOSTFWD.setEnabled(false);
                }

            }

            public void onNothingSelected(AdapterView<?> parentView) {
            }
        });

        mNetworkCard.setOnItemSelectedListener(new OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parentView, View selectedItemView, int position, long id) {
                if (getMachine() == null)
                    return;
                if (position < 0 || position >= mNetworkCard.getCount()) {
                    mNetworkCard.setSelection(0);
                    return;
                }
                String niccfg = (String) ((ArrayAdapter<?>) mNetworkCard.getAdapter()).getItem(position);
                notifyFieldChange(MachineProperty.NICCONFIG, niccfg);
            }

            public void onNothingSelected(final AdapterView<?> parentView) {
            }
        });

        mVGAConfig.setOnItemSelectedListener(new OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parentView, View selectedItemView, int position, long id) {
                if (getMachine() == null)
                    return;
                String vgacfg = SpinnerAdapter.getStoredValue(mVGAConfig, (String) ((ArrayAdapter<?>) mVGAConfig.getAdapter()).getItem(position));
                notifyFieldChange(MachineProperty.VGA, vgacfg);
                mUI.setEnabled(!Machine.isNoGraphic(vgacfg)
                        && !MachineController.getInstance().isRunning());
                mKeyboard.setEnabled(!Machine.isNoGraphic(vgacfg));
                if (GraphicsCapabilities.isVirglGpu(vgacfg)) {
                    enforceQGEForVirgl();
                }
                updateVenusEnabledState();
                updateVideoMemoryEnabledState();
            }

            public void onNothingSelected(AdapterView<?> parentView) {
            }
        });

        // setupMiscOptions runs on every section toggle, drop old listeners first
        mVideoMemory.clearOnChangeListeners();
        mVideoMemory.addOnChangeListener(new com.google.android.material.slider.Slider.OnChangeListener() {
            public void onValueChange(com.google.android.material.slider.Slider slider, float value, boolean fromUser) {
                if (getMachine() == null || !fromUser)
                    return;
                vibrateTick();
                int videoMemoryInt = (int) value;
                mVideoMemoryDisplay.setText(videoMemoryInt + "M");
                notifyFieldChange(MachineProperty.VIDEO_MEMORY, videoMemoryInt);
            }
        });

        mVenusHostMem.clearOnChangeListeners();
        mVenusHostMem.addOnChangeListener(new com.google.android.material.slider.Slider.OnChangeListener() {
            public void onValueChange(com.google.android.material.slider.Slider slider, float value, boolean fromUser) {
                if (getMachine() == null || !fromUser)
                    return;
                vibrateTick();
                int venusHostMemInt = (int) value;
                mVenusHostMemDisplay.setText(venusHostMemInt + "M");
                notifyFieldChange(MachineProperty.VENUS_HOST_MEM, venusHostMemInt);
            }
        });

        if (mVGAConfigInfo != null) {
            mVGAConfigInfo.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    CharSequence message = Html.fromHtml(getString(R.string.videoDisplayInfoMessage), Html.FROM_HTML_MODE_LEGACY);
                    new MaterialAlertDialogBuilder(QubeActivity.this)
                            .setTitle(R.string.videoDisplayInfoTitle)
                            .setIcon(R.drawable.desktop_windows_24px)
                            .setMessage(message)
                            .setCancelable(false)
                            .setPositiveButton(android.R.string.ok, null)
                            .show();
                }
            });
        }

        if (mUIInfo != null) {
            mUIInfo.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    CharSequence message = Html.fromHtml(getString(R.string.displayInfoMessage), Html.FROM_HTML_MODE_LEGACY);
                    new MaterialAlertDialogBuilder(QubeActivity.this)
                            .setTitle(R.string.displayInfoTitle)
                            .setIcon(R.drawable.cast_24px)
                            .setMessage(message)
                            .setCancelable(false)
                            .setPositiveButton(android.R.string.ok, null)
                            .show();
                }
            });
        }


        mSoundCard.setOnItemSelectedListener(new OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parentView, View selectedItemView, int position, long id) {
                if (getMachine() == null)
                    return;
                String sndcfg = SpinnerAdapter.getStoredValue(mSoundCard, (String) ((ArrayAdapter<?>) mSoundCard.getAdapter()).getItem(position));
                notifyFieldChange(MachineProperty.SOUNDCARD, sndcfg);
            }

            public void onNothingSelected(AdapterView<?> parentView) {
            }
        });

        mDisableACPI.setOnCheckedChangeListener(new OnCheckedChangeListener() {
            public void onCheckedChanged(CompoundButton viewButton, boolean isChecked) {
                if (getMachine() == null)
                    return;
                notifyFieldChange(MachineProperty.DISABLE_ACPI, isChecked);
            }
        });

        mDisableHPET.setOnCheckedChangeListener(new OnCheckedChangeListener() {
            public void onCheckedChanged(CompoundButton viewButton, boolean isChecked) {
                if (getMachine() == null)
                    return;
                notifyFieldChange(MachineProperty.DISABLE_HPET, isChecked);
            }
        });

        mDisableTSC.setOnCheckedChangeListener(new OnCheckedChangeListener() {
            public void onCheckedChanged(CompoundButton viewButton, boolean isChecked) {
                if (getMachine() == null)
                    return;
                notifyFieldChange(MachineProperty.DISABLE_TSC, isChecked);
            }
        });

        mBootMenu.setOnCheckedChangeListener(new OnCheckedChangeListener() {
            public void onCheckedChanged(CompoundButton viewButton, boolean isChecked) {
                if (getMachine() == null)
                    return;
                notifyFieldChange(MachineProperty.BOOT_MENU, isChecked);
            }
        });

        mDNS.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View view, boolean hasFocus) {
                if (getMachine() == null)
                    return;
                if (!hasFocus) {
                    setDNSServer(mDNS.getText().toString());
                    notifyFieldChange(MachineProperty.DNS, mDNS.getText().toString());
                    updateNetworkSummary(false);
                }
            }
        });

        mHOSTFWD.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View view, boolean hasFocus) {
                if (getMachine() == null)
                    return;
                if (!hasFocus) {
                    notifyFieldChange(MachineProperty.HOSTFWD, mHOSTFWD.getText().toString());
                }
            }
        });

        mAppend.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View view, boolean hasFocus) {
                if (getMachine() == null)
                    return;
                if (!hasFocus) {
                    notifyFieldChange(MachineProperty.APPEND, mAppend.getText().toString());
                }
            }
        });

        mExtraParams.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View view, boolean hasFocus) {
                if (getMachine() == null)
                    return;
                if (!hasFocus) {
                    notifyFieldChange(MachineProperty.EXTRA_PARAMS, mExtraParams.getText().toString());
                }
            }
        });

        OnClickListener resetClickListener = new OnClickListener() {
            @Override
            public void onClick(View view) {
                view.setFocusableInTouchMode(true);
                view.setFocusable(true);
            }
        };

        mDNS.setOnClickListener(resetClickListener);
        mAppend.setOnClickListener(resetClickListener);
        mHOSTFWD.setOnClickListener(resetClickListener);
        mExtraParams.setOnClickListener(resetClickListener);
        mEnableKVM.setOnCheckedChangeListener(new OnCheckedChangeListener() {
            public void onCheckedChanged(CompoundButton viewButton, boolean isChecked) {
                if (getMachine() == null)
                    return;
                if (isChecked) {
                    promptKVM();
                } else {
                    notifyFieldChange(MachineProperty.ENABLE_KVM, isChecked);
                }

            }

        });

        mEnableMTTCG.setOnCheckedChangeListener(new OnCheckedChangeListener() {
            public void onCheckedChanged(CompoundButton viewButton, boolean isChecked) {
                if (getMachine() == null)
                    return;
                if (isChecked) {
                    promptEnableMTTCG();
                } else {
                    notifyFieldChange(MachineProperty.ENABLE_MTTCG, isChecked);
                }
            }
        });

        mTcgBuffer.clearOnChangeListeners();
        mTcgBuffer.addOnChangeListener(new com.google.android.material.slider.Slider.OnChangeListener() {
            public void onValueChange(com.google.android.material.slider.Slider slider, float value, boolean fromUser) {
                if (getMachine() == null || !fromUser)
                    return;
                vibrateTick();
                int intValue = (int) value;
                mTcgBufferDisplay.setText(intValue + "M");
                notifyFieldChange(MachineProperty.TCG_BUFFER, (int) value);
            }
        });

        mHighPrio.setOnCheckedChangeListener(new OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                if (getMachine() == null)
                    return;
                if (isChecked) {
                    new MaterialAlertDialogBuilder(QubeActivity.this)
                            .setTitle(R.string.HighPriority)
                            .setMessage(R.string.highPriorityWarning)
                            .setIcon(R.drawable.info_24px)
                            .setPositiveButton(android.R.string.ok, new DialogInterface.OnClickListener() {
                                @Override
                                public void onClick(DialogInterface dialog, int which) {
                                    notifyFieldChange(MachineProperty.PRIO, true);
                                }
                            })
                            .setNegativeButton(android.R.string.cancel, new DialogInterface.OnClickListener() {
                                @Override
                                public void onClick(DialogInterface dialog, int which) {
                                    mHighPrio.setChecked(false);
                                }
                            })
                            .setCancelable(false)
                            .show();
                } else {
                    notifyFieldChange(MachineProperty.PRIO, false);
                }
            }
        });

        mKeyboard.setOnItemSelectedListener(new OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parentView, View selectedItemView, int position, long id) {
                if (getMachine() == null)
                    return;
                String keyboardCfg = (String) ((ArrayAdapter<?>) mKeyboard.getAdapter()).getItem(position);
                boolean changed = !keyboardCfg.equals(getMachine().getKeyboard());
                notifyFieldChange(MachineProperty.KEYBOARD, keyboardCfg);
                if (changed && MachineController.getInstance().isRunning())
                    KeyboardUtils.setRunningLayout(QubeActivity.this, keyboardCfg);
            }

            public void onNothingSelected(AdapterView<?> parentView) {
            }
        });

        mMouse.setOnItemSelectedListener(new OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parentView, View selectedItemView, int position, long id) {
                String mouseCfg = (String) ((ArrayAdapter<?>) mMouse.getAdapter()).getItem(position);
                notifyFieldChange(MachineProperty.MOUSE, mouseCfg);
            }

            public void onNothingSelected(AdapterView<?> parentView) {
            }
        });
    }

    private void setupUefiFileListener(final Spinner spinner, final MachineProperty property,
                                        final FileType fileType) {
        spinner.setOnItemSelectedListener(new OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parentView, View selectedItemView, int position, long id) {
                if (getMachine() == null)
                    return;
                String value = (String) ((ArrayAdapter<?>) spinner.getAdapter()).getItem(position);
                if (position == 0) {
                    notifyFieldChange(property, Config.DEFAULT);
                } else if (position == 1) {
                    browseFileType = fileType;
                    FileUtils.browse(QubeActivity.this, browseFileType, Config.OPEN_IMAGE_FILE_REQUEST_CODE);
                    spinner.setSelection(0);
                } else {
                    notifyFieldChange(property, value);
                }
            }

            public void onNothingSelected(AdapterView<?> parentView) {
            }
        });
    }

    private void ensureDefaultUefiFirmware() {
        if (getMachine() == null)
            return;

        if (isUnsetUefiFirmware(getMachine().getBiosCode())) {
            notifyFieldChange(MachineProperty.BIOS_CODE, Config.DEFAULT);
            seMachineDriveValue(FileType.BIOS_CODE, Config.DEFAULT);
        }
        if (isUnsetUefiFirmware(getMachine().getBiosVars())) {
            notifyFieldChange(MachineProperty.BIOS_VARS, Config.DEFAULT);
            seMachineDriveValue(FileType.BIOS_VARS, Config.DEFAULT);
        }
    }

    private boolean isUnsetUefiFirmware(String value) {
        return value == null || value.trim().isEmpty();
    }

    private void updateBiosTypeVisibility(String biosType) {
        boolean uefi = "UEFI".equalsIgnoreCase(biosType);
        View legacyBios = findViewById(R.id.biosl);
        View code = findViewById(R.id.bioscodel);
        View vars = findViewById(R.id.biosvarsl);
        if (legacyBios != null) legacyBios.setVisibility(uefi ? View.GONE : View.VISIBLE);
        if (code != null) code.setVisibility(uefi ? View.VISIBLE : View.GONE);
        if (vars != null) vars.setVisibility(uefi ? View.VISIBLE : View.GONE);
    }

    private void setCPUOptions() {
        if (MachineController.getInstance().getCurrStatus() != MachineStatus.Running &&
                (QubeApplication.arch == Config.Arch.x86 || QubeApplication.arch == Config.Arch.x86_64)) {
            mDisableACPI.setEnabled(true);
            mDisableHPET.setEnabled(true);
            mDisableTSC.setEnabled(true);
        } else {
            mDisableACPI.setEnabled(false);
            mDisableHPET.setEnabled(false);
            mDisableTSC.setEnabled(false);
        }
    }

    private void setArchOptions() {
        if (!machineLoaded) {
            populateArchitecture(getMachine().getArch());
            refreshArchDependentSpinners();
        }
    }

    // Refresh options for the selected guest architecture
    private void refreshArchDependentSpinners() {
        setArchVisibility();
        populateMachineType(getMachine().getMachineType());
        populateCPUs(getMachine().getCpu());
        populateNetDevices(getMachine().getNetworkCard());
        populateVGA();
        SpinnerAdapter.setDiskAdapterValue(mVGAConfig, getMachine().getVga());
        populateMouse();
        SpinnerAdapter.setDiskAdapterValue(mMouse, getMachine().getMouse());
        populateSoundcardConfig();
        SpinnerAdapter.setDiskAdapterValue(mSoundCard, getMachine().getSoundCard());
        populateKeyboardLayout();
        SpinnerAdapter.setDiskAdapterValue(mKeyboard, getMachine().getKeyboard());
        // bios type depends on arch, resync spinner and rows to the new default
        String biosType = getMachine().getBiosType();
        if (biosType == null || biosType.trim().isEmpty())
            biosType = Config.DEFAULT;
        SpinnerAdapter.setDiskAdapterValue(mBiosType, biosType);
        updateBiosTypeVisibility(biosType);
        if ("UEFI".equalsIgnoreCase(biosType))
            ensureDefaultUefiFirmware();
        setCPUOptions();
        updateSummary();
    }

    private void populateArchitecture(String archValue) {
        ArrayList<String> arrList = ArchDefinitions.getArchitectureValues(this);
        ArrayAdapter<String> archAdapter = new ArrayAdapter<>(this, R.layout.custom_spinner_item, arrList);
        archAdapter.setDropDownViewResource(R.layout.custom_spinner_dropdown_item);
        mArchitecture.setAdapter(archAdapter);
        mArchitecture.invalidate();
        Config.Arch resolved = ArchDefinitions.parseStoredArch(archValue);
        String selection = (resolved != null ? resolved : QubeApplication.arch).name();
        int pos = archAdapter.getPosition(selection);
        mArchitecture.setSelection(Math.max(pos, 0));
    }

    private void onArchitectureSelected(String archName) {
        if (getMachine() == null)
            return;
        final Config.Arch selectedArch = ArchDefinitions.parseStoredArch(archName);
        if (selectedArch == null || selectedArch == QubeApplication.arch)
            return;
        QubeApplication.arch = selectedArch;
        QubeApplication.applyArchQuirks();
        Thread thread = new Thread(new Runnable() {
            public void run() {
                getMachine().resetBoardDefaultsForArchChange();
                runOnUiThread(new Runnable() {
                    public void run() {
                        refreshArchDependentSpinners();
                        // Refresh options for the selected architecture
                        enableNonRemovableDeviceOptions(true);
                        setCPUOptions();
                    }
                });
            }
        });
        thread.setPriority(Thread.MIN_PRIORITY);
        thread.start();
    }

    private void promptKVM() {
        DialogInterface.OnClickListener okListener = new DialogInterface.OnClickListener() {
            public void onClick(DialogInterface dialog, int which) {
                notifyFieldChange(MachineProperty.ENABLE_KVM, true);
                mEnableMTTCG.setChecked(false);
            }
        };

        DialogInterface.OnClickListener cancelListener =
                new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface dialog, int which) {
                        mEnableKVM.setChecked(false);
                        notifyFieldChange(MachineProperty.ENABLE_KVM, false);
                    }
                };

        DialogInterface.OnClickListener helpListener =
                new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface dialog, int which) {
                        mEnableKVM.setChecked(false);
                        notifyFieldChange(MachineProperty.ENABLE_KVM, false);
                        QubeActivityCommon.goToURL(QubeActivity.this, Config.CpuLink);
                    }
                };

        PromptDialogHelper(getString(R.string.EnableKVM), getString(R.string.EnableKVMWarning),
                getString(android.R.string.ok), okListener,
                getString(android.R.string.cancel), cancelListener,
                getString(R.string.help), helpListener);
    }

    private void promptEnableMTTCG() {
        DialogInterface.OnClickListener okListener = new DialogInterface.OnClickListener() {
            public void onClick(DialogInterface dialog, int which) {
                notifyFieldChange(MachineProperty.ENABLE_MTTCG, true);
                mEnableKVM.setChecked(false);
            }
        };
        DialogInterface.OnClickListener cancelListener =
                new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface dialog, int which) {
                        notifyFieldChange(MachineProperty.ENABLE_MTTCG, false);
                        mEnableMTTCG.setChecked(false);
                    }
                };
        DialogInterface.OnClickListener helpListener =
                new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface dialog, int which) {
                        mEnableMTTCG.setChecked(false);
                        notifyFieldChange(MachineProperty.ENABLE_MTTCG, false);
                        QubeActivityCommon.goToURL(QubeActivity.this, Config.CpuLink);
                    }
                };
        PromptDialogHelper(getString(R.string.enableMTTCG), getString(R.string.enableMTTCGWarning),
                getString(android.R.string.ok), okListener,
                getString(android.R.string.cancel), cancelListener,
                getString(R.string.help), helpListener);
    }

    private void promptMultiCPU(final String cpuNum) {
        DialogInterface.OnClickListener okListener = new DialogInterface.OnClickListener() {
            public void onClick(DialogInterface dialog, int which) {
                notifyFieldChange(MachineProperty.CPUNUM, cpuNum);
            }
        };
        DialogInterface.OnClickListener cancelListener =
                new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface dialog, int which) {
                        mCPUNum.setValue(1);
                        mCPUNumDisplay.setText("1");
                    }
                };
        DialogInterface.OnClickListener helpListener =
                new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface dialog, int which) {
                        mCPUNum.setValue(1);
                        mCPUNumDisplay.setText("1");
                        QubeActivityCommon.goToURL(QubeActivity.this, Config.CpuLink);
                    }
                };
        PromptDialogHelper(getString(R.string.multipleVCPU),
                getString(R.string.multipleVCPUWarning)
                        + ((QubeApplication.arch == Config.Arch.x86_64) ?
                        getString(R.string.disableTSCInstructions) : "")
                        + " " + getString(R.string.DoYouWantToContinue),
                getString(android.R.string.ok), okListener,
                getString(android.R.string.cancel), cancelListener,
                getString(R.string.help), helpListener);
    }

    private void PromptDialogHelper(String title, String body,
                                     String okTitle, DialogInterface.OnClickListener okListener,
                                     String cancelTitle, DialogInterface.OnClickListener cancelListener,
                                     String helpTitle, DialogInterface.OnClickListener helpListener) {
        TextView textView = new TextView(this);
        textView.setPadding(20, 20, 20, 20);
        textView.setTextSize(16);
        textView.setText(body);
        ScrollView scrollView = new ScrollView(this);
        scrollView.addView(textView);
        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(title)
                .setIcon(R.drawable.info_24px)
                .setView(scrollView)
                .setCancelable(false)
                .setPositiveButton(okTitle, okListener)
                .setNegativeButton(cancelTitle, cancelListener)
                .setNeutralButton(helpTitle, helpListener)
                .create();
        dialog.show();
    }

    private void setupNonRemovableDiskListeners() {
        setupNonRemovableDiskListener(mHDA, mHDAOptions, MachineProperty.HDA, FileType.HDA);
        setupNonRemovableDiskListener(mHDB, mHDBOptions, MachineProperty.HDB, FileType.HDB);
        setupNonRemovableDiskListener(mHDC, mHDCOptions, MachineProperty.HDC, FileType.HDC);
        setupNonRemovableDiskListener(mHDD, mHDDOptions, MachineProperty.HDD, FileType.HDD);
        setupSharedFolderDisk();
    }

    private void setupNonRemovableDiskListener(final Spinner diskSpinner, final ImageView diskImage,
                                               final MachineProperty machineDriveName,
                                               final FileType diskFileType) {
        diskSpinner.setOnItemSelectedListener(new OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parentView, View selectedItemView, int position, long id) {
                if (getMachine() == null)
                    return;

                String hdName = (String) ((ArrayAdapter<?>) diskSpinner.getAdapter()).getItem(position);
                if (position == 1) {
                    promptImageName(QubeActivity.this, diskFileType);
                    diskSpinner.setSelection(0);
                } else if (position == 2) {
                    browseFileType = diskFileType;
                    FileUtils.browse(QubeActivity.this, browseFileType, Config.OPEN_IMAGE_FILE_REQUEST_CODE);
                    diskSpinner.setSelection(0);
                } else {
                    notifyFieldChange(MachineProperty.NON_REMOVABLE_DRIVE, new Object[]{machineDriveName, hdName});
                }
            }

            public void onNothingSelected(AdapterView<?> parentView) {
            }
        });

        diskImage.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                promptDriveInterface(machineDriveName);
            }
        });
    }

    private void promptDriveInterface(final MachineProperty machineDriveName) {
        if(getMachine() == null)
            return;

        final String[] items = getDriveInterfaces(machineDriveName);
        final AlertDialog.Builder mBuilder = new MaterialAlertDialogBuilder(this);
        String driveTitle = machineDriveName == MachineProperty.SHARED_FOLDER
                ? getString(R.string.SharedFolder)
                : machineDriveName.toString();
        mBuilder.setTitle(driveTitle + " " + getString(R.string.Interface));
        mBuilder.setIcon(machineDriveName == MachineProperty.SHARED_FOLDER
                ? R.drawable.folder_24px
                : R.drawable.hard_drive_24px);
        int driveInterface = getMachineInterface(machineDriveName, items);
        mBuilder.setSingleChoiceItems(items, driveInterface, new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int i) {
                notifyFieldChange(MachineProperty.MEDIA_INTERFACE, new Object[] {machineDriveName, items[i]});
                dialog.dismiss();
            }
        });
        final AlertDialog alertDialog = mBuilder.create();
        alertDialog.show();
    }

    private String[] getDriveInterfaces(MachineProperty driveType) {
        // Shared folder interfaces
        if (driveType == MachineProperty.SHARED_FOLDER) {
            switch (QubeApplication.arch) {
                case x86:
                case x86_64:
                case arm:
                case aarch64:
                case ppc:
                case ppc64:
                    return new String[] { "vvfat", "virtio9p" };
                default:
                    return new String[] { "vvfat" };
            }
        }
        // CDROM has problems with nvme, using this to guard it
        boolean isCdrom = driveType == MachineProperty.CDROM;

        switch (QubeApplication.arch) {
            // x86
            case x86:
            case x86_64:
                return isCdrom
                        ? new String[] { "ide", "virtio", "ahci", "virtio-scsi-pci", "lsi53c895a", "piix3-ide", "piix4-ide" }
                        : new String[] { "ide", "virtio", "ahci", "nvme", "virtio-scsi-pci", "lsi53c895a", "piix3-ide", "piix4-ide" };
            case arm:
            case aarch64:
                return isCdrom
                        ? new String[] { "virtio", "ahci", "virtio-scsi-pci" }
                        : new String[] { "virtio", "ahci", "nvme", "virtio-scsi-pci" };
            case ppc:
            case ppc64:
                return new String[] { "ide", "virtio", "virtio-scsi-pci", "lsi53c895a" };
            case m68k:
                return new String[] { "esp" };
            case sparc:
                return new String[] { "esp" };
            // fallback if unknown
            default:
                return new String[] { "ide" };
        }
    }

    private int getMachineInterface(MachineProperty machineDriveName, String[] items) {
        String hdInterfaceStr = null;
        switch(machineDriveName) {
            case HDA:
                hdInterfaceStr = getMachine().getHdaInterface();
                break;
            case HDB:
                hdInterfaceStr = getMachine().getHdbInterface();
                break;
            case HDC:
                hdInterfaceStr = getMachine().getHdcInterface();
                break;
            case HDD:
                hdInterfaceStr = getMachine().getHddInterface();
                break;
            case CDROM:
                hdInterfaceStr = getMachine().getCDInterface();
                break;
            case SHARED_FOLDER:
                hdInterfaceStr = getMachine().getSharedFolderType();
                break;
        }
        for(int i=0; i<items.length; i++) {
            if(items[i].equals(hdInterfaceStr))
                return i;
        }
        return -1;
    }

    public void setupSharedFolderDisk() {
        mSharedFolder.setOnItemSelectedListener(new OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parentView, View selectedItemView, int position, long id) {

                if (getMachine() == null)
                    return;

                if (position == 1) {
                    browseFileType = FileType.SHARED_DIR;
                    FileUtils.browse(QubeActivity.this, browseFileType, Config.OPEN_SHARED_DIR_REQUEST_CODE);
                  // Reset spinner to "Open" without re-triggering listener to avoid overwriting saved value
                    mSharedFolder.setOnItemSelectedListener(null);
                    mSharedFolder.setSelection(0);
                    mSharedFolder.setOnItemSelectedListener(this);
                    return;
                }

                String shared_folder = (String) ((ArrayAdapter<?>) mSharedFolder.getAdapter()).getItem(position);
                notifyFieldChange(MachineProperty.NON_REMOVABLE_DRIVE, new Object[]{MachineProperty.SHARED_FOLDER, shared_folder});
            }

            public void onNothingSelected(AdapterView<?> parentView) {
            }
        });

        mSharedFolderOptions.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                promptDriveInterface(MachineProperty.SHARED_FOLDER);
            }
        });
    }

    protected synchronized void setDNSServer(String string) {

        File resolvConf = new File(QubeApplication.getBasefileDir() + "/etc/resolv.conf");
        FileOutputStream fileStream = null;
        try {
            fileStream = new FileOutputStream(resolvConf);
            String str = "nameserver " + string + "\n\n";
            byte[] data = str.getBytes();
            fileStream.write(data);
        } catch (Exception ex) {
            Log.e(TAG, "Could not write DNS to file: " + ex);
        } finally {
            if (fileStream != null)
                try {
                    fileStream.close();
                } catch (IOException e) {

                    e.printStackTrace();
                }
        }
    }

    private void disableListeners() {
        if (mMachine == null)
            return;
        mUI.setOnItemSelectedListener(null);
        mKeyboard.setOnItemSelectedListener(null);
        mMouse.setOnItemSelectedListener(null);
        mMachineType.setOnItemSelectedListener(null);
        mCPU.setOnItemSelectedListener(null);
        mDisableACPI.setOnCheckedChangeListener(null);
        mDisableHPET.setOnCheckedChangeListener(null);
        mDisableTSC.setOnCheckedChangeListener(null);
        mEnableKVM.setOnCheckedChangeListener(null);
        mEnableMTTCG.setOnCheckedChangeListener(null);
        mHighPrio.setOnCheckedChangeListener(null);
        mBootMenu.setOnCheckedChangeListener(null);
        mHDA.setOnItemSelectedListener(null);
        mHDB.setOnItemSelectedListener(null);
        mHDC.setOnItemSelectedListener(null);
        mHDD.setOnItemSelectedListener(null);
        mSharedFolder.setOnItemSelectedListener(null);
        mBootDevices.setOnItemSelectedListener(null);
        mKernel.setOnItemSelectedListener(null);
        mInitrd.setOnItemSelectedListener(null);
        mBiosType.setOnItemSelectedListener(null);
        mBios.setOnItemSelectedListener(null);
        mBiosCode.setOnItemSelectedListener(null);
        mBiosVars.setOnItemSelectedListener(null);
        mAppend.setOnFocusChangeListener(null);
        mVGAConfig.setOnItemSelectedListener(null);
        mSoundCard.setOnItemSelectedListener(null);
        mNetConfig.setOnItemSelectedListener(null);
        mNetworkCard.setOnItemSelectedListener(null);
        mDNS.setOnFocusChangeListener(null);
        mHOSTFWD.setOnFocusChangeListener(null);
        mExtraParams.setOnFocusChangeListener(null);
    }

    // Called when the activity is first created.
    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ThemeUtils.trackNightMode(this);
        setupAppEnvironment();
        clearNotifications();
        setupStrictMode();
        setContentView(R.layout.qube_main);
        setupEdgeToEdge();
        setupWidgets();
        setupController();
        setupDiskMapping();
        createListeners();
        populateAttributesUI();
        checkFirstLaunch();
        setupToolbar();
        requestNotificationPermissionIfNeeded();
        checkUpdate();
        checkLog();
        checkAndLoadLibs();
        restore();
        setupListeners();
    }

    private void setupEdgeToEdge() {
        EdgeToEdgeUtils.apply(this, R.id.main_layout, R.id.top_app_bar, R.id.scroll_view);
    }

    private void requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(
                    new String[]{Manifest.permission.POST_NOTIFICATIONS},
                    POST_NOTIFICATIONS_REQUEST
            );
        }
    }

    private void setupAppEnvironment() {
        QubeApplication.setupEnv(this);
    }

    private void setupController() {
        setViewListener(QubeApplication.getViewListener());
    }

    public void setViewListener(ViewListener viewListener) {
        this.viewListener = viewListener;
    }

    private void setupListeners() {
        MachineController.getInstance().addOnStatusChangeListener(this);
        MachineController.getInstance().addOnEventListener(this);
    }

    private void restoreUI(final String machine) {
        int position = SpinnerAdapter.getItemPosition(mMachine, machine);
        mMachine.setSelection(position);
    }

    private void restore() {
        new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
            @Override
            public void run() {
                if (MachineController.getInstance().isRunning()) {
                    restoreUI(MachineController.getInstance().getMachineName());
                }
            }
        }, 1000);
    }

    private void checkAndLoadLibs() {
        if (Config.loadNativeLibsEarly)
            if (Config.loadNativeLibsMainThread)
                setupNativeLibs();
            else
                setupNativeLibsAsync();
    }

    private void clearNotifications() {
        NotificationManager notificationManager = (NotificationManager) getApplicationContext().getSystemService(Context.NOTIFICATION_SERVICE);
        notificationManager.cancelAll();
    }

    private void setupDiskMapping() {
        diskMapping.clear();
        addDiskMapping(FileType.HDA, mHDA, null, MachineProperty.HDA);
        addDiskMapping(FileType.HDB, mHDB, null, MachineProperty.HDB);
        addDiskMapping(FileType.HDC, mHDC, null, MachineProperty.HDC);
        addDiskMapping(FileType.HDD, mHDD, null, MachineProperty.HDD);
        addDiskMapping(FileType.SHARED_DIR, mSharedFolder, null, MachineProperty.SHARED_FOLDER);

        addDiskMapping(FileType.CDROM, mCD, mCDenable, MachineProperty.CDROM);
        addDiskMapping(FileType.FDA, mFDA, mFDAenable, MachineProperty.FDA);
        addDiskMapping(FileType.FDB, mFDB, mFDBenable, MachineProperty.FDB);
        addDiskMapping(FileType.USB, mUSB, mUSBenable, MachineProperty.USB);

        addDiskMapping(FileType.KERNEL, mKernel, null, MachineProperty.KERNEL);
        addDiskMapping(FileType.INITRD, mInitrd, null, MachineProperty.INITRD);
        addDiskMapping(FileType.BIOS, mBios, null, MachineProperty.BIOS);
        addDiskMapping(FileType.BIOS_CODE, mBiosCode, null, MachineProperty.BIOS_CODE);
        addDiskMapping(FileType.BIOS_VARS, mBiosVars, null, MachineProperty.BIOS_VARS);
    }

    private void addDiskMapping(FileType fileType, Spinner spinner,
                                MaterialSwitch enableCheckBox, MachineProperty dbColName) {
        spinner.setTag(fileType);

        diskMapping.put(fileType, new DiskInfo(spinner, enableCheckBox, dbColName));
    }

    private void setupNativeLibsAsync() {

        Thread thread = new Thread(new Runnable() {
            public void run() {
                setupNativeLibs();
            }
        });
        thread.setPriority(Thread.MIN_PRIORITY);
        thread.start();

    }

    private void createListeners() {

        mMachine.setOnItemSelectedListener(new OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> parentView, View selectedItemView, int position, long id) {

                if (position == 0) {
                    enableNonRemovableDeviceOptions(false);
                    enableRemovableDeviceOptions(false);
                    updateSummary();
                    if (!MachineController.getInstance().isRunning())
                        notifyAction(MachineAction.LOAD_VM, null);
                } else if (position == 1) {
                    mMachine.setSelection(0);
                    promptMachineName(QubeActivity.this);
                } else {
                    final String machine = (String) ((ArrayAdapter<?>) mMachine.getAdapter()).getItem(position);
                    setUserPressed(false);
                    machineLoaded = true;
                    notifyAction(MachineAction.LOAD_VM, machine);
                }
            }

            public void onNothingSelected(AdapterView<?> parentView) {
            }
        });

        mScrollView.setOnScrollChangeListener(new NestedScrollView.OnScrollChangeListener() {
            @Override
            public void onScrollChange(NestedScrollView v, int scrollX, int scrollY, int oldScrollX, int oldScrollY) {
                savePendingEditText();
            }
        });

        mStart.setOnClickListener(new OnClickListener() {
            public void onClick(View view) {
                if (!Config.loadNativeLibsEarly && Config.loadNativeLibsMainThread) {
                    setupNativeLibs();
                }
                Thread thread = new Thread(new Runnable() {
                    public void run() {
                        if (!Config.loadNativeLibsEarly && !Config.loadNativeLibsMainThread) {
                            setupNativeLibs();
                        }
                        onStartButton();
                    }
                });
                thread.setPriority(Thread.MIN_PRIORITY);
                thread.start();
            }
        });
        mStop.setOnClickListener(new OnClickListener() {
            public void onClick(View view) {
                onStopButton(false);
            }
        });
        mRestart.setOnClickListener(new OnClickListener() {
            public void onClick(View view) {
                onRestartButton();
            }
        });
    }

    private void savePendingEditText() {
        View currentView = getCurrentFocus();
        if (currentView instanceof EditText) {
            currentView.setFocusable(false);
        }
    }

    private void checkFirstLaunch() {
        Thread t = new Thread(new Runnable() {
            public void run() {
                if (QubeSettingsManager.isFirstLaunch(QubeActivity.this)) {
                    onFirstLaunch();
                } else {
                    checkStoragePermission();
                }
            }
        });
        t.start();
    }

    private void checkLog() {
        Thread t = new Thread(new Runnable() {
            public void run() {
                if (QubeSettingsManager.getExitCode(QubeActivity.this) != Config.EXIT_SUCCESS) {
                    if (MachineController.getInstance().isRunning())
                        QubeSettingsManager.setExitCode(QubeActivity.this, Config.EXIT_UNKNOWN);
                    else
                        QubeSettingsManager.setExitCode(QubeActivity.this, Config.EXIT_SUCCESS);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            com.max2idea.android.qube.log.Logger.promptShowLog(QubeActivity.this);
                        }
                    });
                }
            }
        });
        t.start();
    }

    //XXX: this needs to be called from the main thread otherwise
    //  qemu crashes when it is started later
    public void setupNativeLibs() {
        if (libLoaded)
            return;
        // Compatibility lib
        System.loadLibrary("compat-qube");

        // Glib deps
        System.loadLibrary("compat-musl");

        // Glib for qemu
        System.loadLibrary("glib-2.0");

        // Pixman for qemu
        System.loadLibrary("pixman-1");

        // VirGL for qemu
        try {
            System.loadLibrary("epoxy");
            System.loadLibrary("virglrenderer");
        // If not found (disabled) skip
        } catch (UnsatisfiedLinkError e) {
        }

        //Qube needed for vmexecutor
        System.loadLibrary("qube");

        // qemu arch specific lib
        loadQEMULib();

        libLoaded = true;
    }

    protected void loadQEMULib() {

    }

    public void setupToolbar() {
        ToolbarUtils.setup(this, ToolbarUtils.config());
    }

    public void checkUpdate() {
        Thread t = new Thread(new Runnable() {
            public void run() {
                UpdateChecker.checkNewVersion(QubeActivity.this);
            }
        });
        t.start();
    }

    private void setupStrictMode() {
        if (Config.debugStrictMode) {
            StrictMode.setThreadPolicy(
                    new StrictMode.ThreadPolicy.Builder().detectDiskReads().detectDiskWrites().detectNetwork()
                            .penaltyLog().build());
            StrictMode.setVmPolicy(new StrictMode.VmPolicy.Builder().detectLeakedSqlLiteObjects()
                    .detectLeakedClosableObjects().penaltyLog()
                    .build());
        }
    }

    private void populateAttributesUI() {
        populateMachines(null);
        populateArchitecture(QubeApplication.arch.name());
        populateMachineType(null);
        populateCPUs(null);
        populateCPUNum();
        populateRAM();
        populateTcgBuffer();
        populateVideoMemory();
        populateVenusHostMem();
        populateDisks();
        populateBiosType();
        populateBootDevices();
        populateNet();
        populateNetDevices(null);
        populateVGA();
        populateSoundcardConfig();
        populateUI();
        populateKeyboardLayout();
        populateMouse();
    }

    private void populateDisks() {

        //disks
        populateDiskAdapter(mHDA, FileType.HDA, true);
        populateDiskAdapter(mHDB, FileType.HDB, true);
        populateDiskAdapter(mHDC, FileType.HDC, true);
        populateDiskAdapter(mHDD, FileType.HDD, true);
        populateDiskAdapter(mSharedFolder, FileType.SHARED_DIR, false);

        //removables drives
        populateDiskAdapter(mCD, FileType.CDROM, false);
        populateDiskAdapter(mFDA, FileType.FDA, false);
        populateDiskAdapter(mFDB, FileType.FDB, false);
        populateDiskAdapter(mUSB, FileType.USB, false);

        //bios
        populateDiskAdapter(mBios, FileType.BIOS, false);
        populateDiskAdapter(mBiosCode, FileType.BIOS_CODE, false);
        populateDiskAdapter(mBiosVars, FileType.BIOS_VARS, false);

        //boot
        populateDiskAdapter(mKernel, FileType.KERNEL, false);
        populateDiskAdapter(mInitrd, FileType.INITRD, false);

    }

    public void onFirstLaunch() {
        autoDetectAndSaveRefreshRate();
        runOnUiThread(() -> {
            Help.showHelp(this, () -> {
                Installer.installFiles(this, true);
                checkStoragePermission();
            });
            QubeSettingsManager.setFirstLaunch(this);
        });
    }

    // Detects the screen's own max refresh rate and saves it to settings
    // on first launch only
    private void autoDetectAndSaveRefreshRate() {
        if (QubeSettingsManager.hasRefreshRatePref(this)) {
            return; // already set, don't override
        }
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                float maxRefreshRate = 60f;
                Display display = getDisplay();
                if (display != null) {
                    for (Display.Mode mode : display.getSupportedModes()) {
                        if (mode.getRefreshRate() > maxRefreshRate) {
                            maxRefreshRate = mode.getRefreshRate();
                        }
                    }
                }
                int chosen = Config.SUPPORTED_REFRESH_RATES[0];
                for (int hz : Config.SUPPORTED_REFRESH_RATES) {
                    if (hz <= maxRefreshRate + 0.5f) {
                        chosen = hz;
                    }
                }
                QubeSettingsManager.setRefreshRate(QubeActivity.this, chosen);
            }
        });
    }

    private void createMachine(String machineName) {
        notifyAction(MachineAction.CREATE_VM, machineName);
    }

    private void machineCreated() {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                populateMachines(getMachine().getName());
                enableNonRemovableDeviceOptions(true);
                enableRemovableDeviceOptions(true);
                setArchOptions();
            }
        });
    }

    private void onDeleteMachine() {
        if (getMachine() == null) {
            ToastUtils.toastShort(this, getString(R.string.SelectAMachineFirst));
            return;
        }
        Thread t = new Thread(new Runnable() {
            public void run() {
                final String name = getMachine().getName();
                notifyAction(MachineAction.DELETE_VM, getMachine());
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        disableListeners();
                        disableRemovableDiskListeners();
                        mMachine.setSelection(0);
                        notifyAction(MachineAction.LOAD_VM, null);
                        populateAttributesUI();
                        ToastUtils.toastShort(QubeActivity.this, getString(R.string.MachineDeleted) + ": " + name);
                        setupMiscOptions();
                        setupNonRemovableDiskListeners();
                        enableRemovableDiskListeners();
                    }
                });
            }
        });
        t.start();

    }

    private void promptLicense() {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                try {
                    QubeActivityCommon.promptLicense(QubeActivity.this, QubeActivity.this.getString(R.string.app_name) + " " + QubeApplication.getQubeVersionString(), FileUtils.LoadFile(QubeActivity.this, "LICENSE", false));
                } catch (IOException e) {

                    e.printStackTrace();
                }
            }
        });

    }

    public void exit() {
        if (MachineController.getInstance().isRunning()) {
            if (getMachine() != null && getMachine().getRenderer() == 1)
                QubeActivityCommon.promptStopVM(this, viewListener);
            else
                onStopButton(true);
        } else
            System.exit(0);
    }

    private void unlockRemovableDevices(boolean flag) {
        mCDenable.setEnabled(flag);
        mFDAenable.setEnabled(flag);
        mFDBenable.setEnabled(flag);
        mUSBenable.setEnabled(flag);
        mCDOptions.setEnabled(flag);
    }

    private void enableRemovableDeviceOptions(boolean flag) {
        unlockRemovableDevices(flag);
        enableRemovableDiskValues(flag);
    }

    // Fade helper for enable/disable animations
    private void fadeViewEnabledState(final View view, final boolean enabled, boolean animate,
            final boolean toggleEnabled, long fadeInMs, long fadeOutMs) {
        if (view == null) return;
        final float targetAlpha = enabled ? 1.0f : 0.4f;
        boolean alreadyCorrect = (!toggleEnabled || view.isEnabled() == enabled)
                && Math.abs(view.getAlpha() - targetAlpha) < 0.01f;
        if (!animate) {
            view.setAlpha(targetAlpha);
            if (toggleEnabled) view.setEnabled(enabled);
            return;
        }
        if (alreadyCorrect) return;
        if (!enabled) {
            // Fade out then disable
            view.animate().alpha(0.4f).setDuration(fadeOutMs)
                    .withEndAction(() -> {
                        if (toggleEnabled) view.setEnabled(false);
                    })
                    .start();
        } else {
            // Enable immediately, then fade in
            if (toggleEnabled) view.setEnabled(true);
            view.animate().alpha(1.0f).setDuration(fadeInMs).start();
        }
    }

    private void updateSoundCardEnabledState(boolean enabled) {
        fadeViewEnabledState(mSoundCard, enabled, true, true, Config.FADE_IN_MS, Config.FADE_OUT_MS);
    }

    private void updateVideoMemoryEnabledState() {
        if (mVideoMemoryRow == null || mVGAConfig == null)
            return;
        boolean supported = GraphicsCapabilities.supportsVideoMemory(getSelectedVga());
        mVideoMemoryRow.setVisibility(supported ? View.VISIBLE : View.GONE);
    }

    // Only enabled if a supported virtio device is selected
    private void updateVenusEnabledState() {
        if (!BuildConfig.USE_VENUS)
            return;
        if (mEnableVenus == null || mVGAConfig == null)
            return;
        boolean venusSupported = GraphicsCapabilities.supportsVenus(getSelectedVga());

        if (!venusSupported && mEnableVenus.isEnabled()) {
            // Turn off the switch first, then fade then disable it
            if (mEnableVenus.isChecked()) {
                mEnableVenus.setChecked(false);
            }
            mEnableVenus.postDelayed(() -> fadeViewEnabledState(mEnableVenus, false, true, true, Config.FADE_IN_MS, Config.FADE_OUT_MS), Config.FADE_OUT_MS);
        } else {
            fadeViewEnabledState(mEnableVenus, venusSupported, true, true, Config.FADE_IN_MS, Config.FADE_OUT_MS);
        }
        updateVenusHostMemEnabledState();
    }

    private void updateVenusHostMemEnabledState() {
        if (!BuildConfig.USE_VENUS)
            return;
        if (mVenusHostMem == null || mEnableVenus == null)
            return;
        boolean enabled = GraphicsCapabilities.supportsVenus(getSelectedVga()) && mEnableVenus.isChecked();
        fadeViewEnabledState(mVenusHostMem, enabled, true, true, Config.FADE_IN_MS, Config.FADE_OUT_MS);
        fadeViewEnabledState(mVenusHostMemDisplay, enabled, true, false, Config.FADE_IN_MS, Config.FADE_OUT_MS);
    }

    private void enableRemovableDiskValues(boolean flag) {
        setRemovableDriveRowEnabled(mCDStr, mCD, flag && mCDenable.isChecked(), false);
        setRemovableDriveRowEnabled(mFDAStr, mFDA, flag && mFDAenable.isChecked(), false);
        setRemovableDriveRowEnabled(mFDBStr, mFDB, flag && mFDBenable.isChecked(), false);
        setRemovableDriveRowEnabled(mUSBStr, mUSB, flag && mUSBenable.isChecked(), false);
    }

    // Fades label and spinner
    private void setRemovableDriveRowEnabled(TextView label, Spinner spinner, boolean enabled, boolean animate) {
        if (label == null || spinner == null) {
            if (spinner != null) spinner.setEnabled(enabled);
            return;
        }

        // Label keeps its enabled flag untouched, spinner doesn't
        fadeViewEnabledState(label, enabled, animate, false, Config.FADE_IN_MS, Config.FADE_OUT_MS);
        fadeViewEnabledState(spinner, enabled, animate, true, Config.FADE_IN_MS, Config.FADE_OUT_MS);
    }

    private void enableNonRemovableDeviceOptions(boolean flag) {
        boolean running = MachineController.getInstance().isRunning();
        if (running)
            flag = false;

        //ui, not used when headless
        mUI.setEnabled(flag && !Machine.isNoGraphic(getSelectedVga()));
        // the layout can be switched seamlessly on QGE, disabled when headless
        mKeyboard.setEnabled(!Machine.isNoGraphic(getSelectedVga())
                && (flag || running && getMachine().getRenderer() == 0));
        mMouse.setEnabled(Config.enableMouseOption && flag);

        // Enable everything except removable devices
        mArchitecture.setEnabled(flag);
        mMachineType.setEnabled(flag);
        mCPU.setEnabled(flag);
        mCPUNum.setEnabled(flag);
        mRamSize.setEnabled(flag);
        mEnableKVM.setEnabled(flag && Config.enableKVM);
        mEnableMTTCG.setEnabled(flag && Config.enableMTTCG);
        mTcgBuffer.setEnabled(flag);

        //drives
        mHDA.setEnabled(flag);
        mHDAOptions.setEnabled(flag);
        mHDB.setEnabled(flag);
        mHDBOptions.setEnabled(flag);
        mHDC.setEnabled(flag);
        mHDCOptions.setEnabled(flag);
        mHDD.setEnabled(flag);
        mHDDOptions.setEnabled(flag);
        mSharedFolder.setEnabled(flag);

        //bios
        mBiosType.setEnabled(flag);
        mBios.setEnabled(flag);
        mBiosCode.setEnabled(flag);
        mBiosVars.setEnabled(flag);
        mBootMenu.setEnabled(flag);

        //boot
        mBootDevices.setEnabled(flag);
        mKernel.setEnabled(flag);
        mInitrd.setEnabled(flag);
        mAppend.setEnabled(flag);

        //graphics
        mVGAConfig.setEnabled(flag);
        mVideoMemory.setEnabled(flag);

        //audio
        if (Config.enableQGESound && getMachine() != null
                && getMachine().getRenderer() != 1)
            mSoundCard.setEnabled(flag);
        else
            mSoundCard.setEnabled(false);

        //net
        mNetConfig.setEnabled(flag);
        mNetworkCard.setEnabled(flag && mNetConfig.getSelectedItemPosition() > 0);
        mDNS.setEnabled(flag && mNetConfig.getSelectedItemPosition() > 0);
        mHOSTFWD.setEnabled(flag && mNetConfig.getSelectedItemPosition() > 0);

        //advanced
        mDisableACPI.setEnabled(flag);
        mDisableHPET.setEnabled(flag);
        mDisableTSC.setEnabled(flag);
        mExtraParams.setEnabled(flag);
        mHighPrio.setEnabled(flag);

    }

    // Main event function
    // Retrives values from saved preferences
    private void onStartButton() {

        if (mMachine.getSelectedItemPosition() == 0 || getMachine() == null) {
            ToastUtils.toastShort(QubeActivity.this, getString(R.string.SelectOrCreateVirtualMachineFirst));
            return;
        }
        // focus out of edit texts to make sure they are applied to the db
        mStart.requestFocus();

        if (!validateFiles()) {
            return;
        }

        try {
            createMachineDir(MachineController.getInstance().getMachineSaveDir());
        } catch (Exception ex) {
            ToastUtils.toastLong(QubeActivity.this, getString(R.string.Error) + ": " + ex);
            return;
        }

        //XXX: make sure that bios files are installed in case we ran out of space in the last run
        FileInstaller.installFiles(QubeActivity.this, false);

        startVM();
    }

    private void createMachineDir(String dir) throws Exception {
        File destDir = new File(dir);
        if (!destDir.exists()) {
            if (!destDir.mkdirs())
                throw new Exception(getString(R.string.failToCreateMachineDirError));
        }
    }

    private boolean isNoGraphic() {
        return getMachine() != null && Machine.isNoGraphic(getMachine().getVga());
    }

    public void startVM() {
        if (isNoGraphic()) {
            // Headless, just start the VM without display
            notifyAction(MachineAction.START_VM, null);
        } else if (getMachine().getRenderer() == 0) {
            startQGE();
        } else {
            startWithVNC();
        }
    }

    // Start QGE display wrapper if selected
    public void startQGE() {
        Intent intent = new Intent(QubeActivity.this, QubeQGEActivity.class);
        qgeActivityLauncher.launch(intent);
    }

    // Start VNC host if selected
    public void startWithVNC() {
        if (QubeSettingsManager.getEnableExternalVNC(this)) {
            // VNC external connections
            QubeActivityCommon.promptVNCServer(this,
                    getString(R.string.ExternalVNCEnabledWarning), viewListener);
        } else {
            notifyAction(MachineAction.START_VM, null);
        }
    }

    private boolean validateFiles() {
        return FileUtils.fileValid(getMachine().getHdaImagePath())
                && FileUtils.fileValid(getMachine().getHdbImagePath())
                && FileUtils.fileValid(getMachine().getHdcImagePath())
                && FileUtils.fileValid(getMachine().getHddImagePath())
                && FileUtils.fileValid(getMachine().getFdaImagePath())
                && FileUtils.fileValid(getMachine().getFdbImagePath())
                && FileUtils.fileValid(getMachine().getUsbImagePath())
                && FileUtils.fileValid(getMachine().getCdImagePath())
                && FileUtils.fileValid(getMachine().getKernel())
                && FileUtils.fileValid(getMachine().getInitRd());
    }

    private void onStopButton(boolean exitApp) {
        KeyboardUtils.hideKeyboard(this, mScrollView);
        if (MachineController.getInstance().isRunning()) {
            if (isNoGraphic() || (getMachine() != null && getMachine().getRenderer() == 1))
                QubeActivityCommon.promptStopVM(this, viewListener);
            else {
                QubeQGEActivity.pendingStop = true;
                startQGE();
            }
        } else {
            ToastUtils.toastShort(QubeActivity.this, getString(R.string.vmNotRunning));
        }
    }

    private void onRestartButton() {
        if (!MachineController.getInstance().isRunning()) {
            ToastUtils.toastShort(QubeActivity.this, getString(R.string.VMNotRunning));
            return;
        }
        QubeActivityCommon.promptResetVM(this, viewListener);
    }

    private static final PathInterpolator EMPHASIZED_DECEL = new PathInterpolator(0.05f, 0.7f, 0.1f, 1f);

    private static class SectionState {
        final View header;
        final boolean isFirst;
        final boolean isLast;
        boolean expanded;
        ValueAnimator anim;

        SectionState(View header, boolean isFirst, boolean isLast) {
            this.header = header;
            this.isFirst = isFirst;
            this.isLast = isLast;
        }
    }

    // Seamless Material 3 Segmented vertical fold animation (single unified animator)
    public void toggleSectionVisibility(final View view) {
        final SectionState state = (SectionState) view.getTag();
        if (state == null) return;
        final ViewGroup card = (ViewGroup) view.getParent();

        if (state.anim != null) {
            state.anim.cancel();
        }

        // Flip explicit target state so rapid clicks always reverse cleanly
        final boolean expanding = !state.expanded;
        state.expanded = expanding;

        // Measure full target height cleanly with WRAP_CONTENT
        final ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) view.getLayoutParams();
        // visible height is full height plus the negative margin
        int currentHeight = view.getVisibility() == View.VISIBLE ? Math.max(0, view.getHeight() + lp.bottomMargin) : 0;
        lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
        lp.bottomMargin = 0;
        view.setLayoutParams(lp);

        final int clipWidth = card.getWidth() > 0 ? card.getWidth() : mFormContent.getWidth();
        int widthSpec = View.MeasureSpec.makeMeasureSpec(clipWidth, View.MeasureSpec.EXACTLY);
        int heightSpec = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED);
        view.measure(widthSpec, heightSpec);
        final int fullHeight = Math.max(1, view.getMeasuredHeight());

        float startProgress = view.getVisibility() == View.VISIBLE
                ? Math.min(1f, Math.max(0f, (float) currentHeight / fullHeight))
                : 0f;
        float endProgress = expanding ? 1f : 0f;

        // rows keep full size, the card shrinks through the margin
        lp.bottomMargin = currentHeight - fullHeight;
        view.setLayoutParams(lp);
        if (expanding) {
            view.setAlpha(1f);
            view.setTranslationY(0f);
            view.setVisibility(View.VISIBLE);
        }

        if (view instanceof ViewGroup) {
            ((ViewGroup) view).setClipChildren(true);
            ((ViewGroup) view).setClipToPadding(true);
        }

        updateHeader(state.header, state.isFirst, state.isLast, expanding);

        final ViewGroup outer = getSectionOuterContainer(card);
        final ViewGroup.MarginLayoutParams outerMlp = (ViewGroup.MarginLayoutParams) outer.getLayoutParams();
        final int collapsedMargin = dp(4);
        final int expandedMargin = state.isLast ? dp(4) : dp(10);

        final MaterialShapeDrawable cardBg = (card.getBackground() instanceof MaterialShapeDrawable)
                ? (MaterialShapeDrawable) card.getBackground()
                : null;
        final int fromSurface = MaterialColors.getColor(card, com.google.android.material.R.attr.colorSurfaceContainer);
        final int toSurface = MaterialColors.getColor(card, com.google.android.material.R.attr.colorSurfaceContainerHigh);
        final ArgbEvaluator argb = new ArgbEvaluator();
        final int rCollapsed = dp(6);
        final int rExpanded = dp(24);
        final int stackOffset = dp(24);

        long dur = Math.max(80L, Math.round(Config.SECTION_TOGGLE_MS * Math.abs(endProgress - startProgress)));
        ValueAnimator progressAnim = ValueAnimator.ofFloat(startProgress, endProgress);
        progressAnim.setDuration(dur);
        progressAnim.setInterpolator(EMPHASIZED_DECEL);
        // Clip strictly below paddingTop so rows/pills never bleed into the header while closing
        final int clipTop = view.getPaddingTop();
        final Rect clipRect = new Rect(0, clipTop, clipWidth, Math.max(clipTop, currentHeight));
        view.setClipBounds(clipRect);

        progressAnim.addUpdateListener(anim -> {
            float p = (float) anim.getAnimatedValue();
            int h = Math.round(fullHeight * p);

            lp.bottomMargin = h - fullHeight;
            outerMlp.topMargin = 0;
            outerMlp.bottomMargin = Math.round(collapsedMargin + (expandedMargin - collapsedMargin) * p);
            view.requestLayout();

            int w = view.getWidth() > 0 ? view.getWidth() : clipWidth;
            clipRect.set(0, clipTop, w, Math.max(clipTop, h));
            view.setClipBounds(clipRect);

            if (cardBg != null) {
                cardBg.setFillColor(ColorStateList.valueOf((int) argb.evaluate(p, fromSurface, toSurface)));
                float innerR = rCollapsed + (rExpanded - rCollapsed) * p;
                float top = state.isFirst ? rExpanded : innerR;
                float bot = state.isLast ? rExpanded : innerR;
                cardBg.setShapeAppearanceModel(cardBg.getShapeAppearanceModel().toBuilder()
                        .setTopLeftCornerSize(top).setTopRightCornerSize(top)
                        .setBottomLeftCornerSize(bot).setBottomRightCornerSize(bot)
                        .build());
            }

            if (view instanceof ViewGroup) {
                float remain = 1f - p;
                ViewGroup vg = (ViewGroup) view;
                int visibleIdx = 0;
                for (int i = 0; i < vg.getChildCount(); i++) {
                    View child = vg.getChildAt(i);
                    if (child.getVisibility() == View.VISIBLE) {
                        // Keep first visible row anchored (visibleIdx == 0) while lower rows tuck behind it
                        child.setTranslationY(-stackOffset * visibleIdx * remain);
                        visibleIdx++;
                    }
                }
            }
        });
        progressAnim.addListener(new android.animation.AnimatorListenerAdapter() {
            private boolean cancelled = false;

            @Override
            public void onAnimationCancel(android.animation.Animator animation) {
                cancelled = true;
            }

            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                if (cancelled) return;
                view.setClipBounds(null);
                lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
                lp.bottomMargin = 0;
                view.setLayoutParams(lp);
                if (view instanceof ViewGroup) {
                    ViewGroup vg = (ViewGroup) view;
                    for (int i = 0; i < vg.getChildCount(); i++) {
                        vg.getChildAt(i).setTranslationY(0f);
                    }
                }
                if (!expanding) {
                    view.setVisibility(View.GONE);
                }
                state.anim = null;
            }
        });
        state.anim = progressAnim;
        progressAnim.start();
    }

    private ViewGroup getSectionOuterContainer(ViewGroup card) {
        if (card.getParent() instanceof ViewGroup && ((ViewGroup) card.getParent()).getId() != R.id.form_content) {
            return (ViewGroup) card.getParent();
        }
        return card;
    }
    private void initSection(View header, View details, boolean isFirst, boolean isLast) {
        ViewGroup card = (ViewGroup) details.getParent();
        card.setClipChildren(true);
        card.setClipToPadding(true);
        card.setClipToOutline(true);

        int surface = MaterialColors.getColor(card, com.google.android.material.R.attr.colorSurfaceContainer);
        MaterialShapeDrawable cardBg = new MaterialShapeDrawable(buildSegmentedShape(isFirst, isLast, false));
        cardBg.setFillColor(ColorStateList.valueOf(surface));
        card.setBackground(cardBg);

        setCardExpandedMargins(card, isLast, false);

        int rippleColor = MaterialColors.getColor(header, com.google.android.material.R.attr.colorOnSurface);
        MaterialShapeDrawable rippleMask = new MaterialShapeDrawable(buildSegmentedShape(isFirst, isLast, false));
        rippleMask.setFillColor(ColorStateList.valueOf(Color.WHITE));
        header.setBackground(new RippleDrawable(
                ColorStateList.valueOf(Color.argb(32, Color.red(rippleColor), Color.green(rippleColor), Color.blue(rippleColor))),
                null,
                rippleMask
        ));

        if (header instanceof ViewGroup && ((ViewGroup) header).getChildCount() > 0) {
            View firstChild = ((ViewGroup) header).getChildAt(0);
            if (firstChild instanceof ImageView) {
                ImageView icon = (ImageView) firstChild;
                MaterialShapeDrawable iconBg = new MaterialShapeDrawable(
                        ShapeAppearanceModel.builder().setAllCornerSizes(dp(12)).build());
                iconBg.setFillColor(ColorStateList.valueOf(
                        MaterialColors.getColor(icon, com.google.android.material.R.attr.colorSecondaryContainer)));
                icon.setBackground(iconBg);
                icon.setImageTintList(ColorStateList.valueOf(
                        MaterialColors.getColor(icon, com.google.android.material.R.attr.colorOnSecondaryContainer)));
            }

            View chevron = header.findViewWithTag("m3_chevron");
            if (chevron instanceof ImageView) {
                ImageView chevImg = (ImageView) chevron;
                chevImg.setRotation(0f);
                chevImg.setImageTintList(ColorStateList.valueOf(
                        MaterialColors.getColor(chevImg, com.google.android.material.R.attr.colorOnSurfaceVariant)));
                MaterialShapeDrawable chevBg = new MaterialShapeDrawable(
                        ShapeAppearanceModel.builder().setAllCornerSizes(dp(16)).build());
                chevBg.setFillColor(ColorStateList.valueOf(Color.TRANSPARENT));
                chevImg.setBackground(chevBg);
            }
        }

        details.setTag(new SectionState(header, isFirst, isLast));
    }
    private void updateHeader(View header, boolean isFirst, boolean isLast, boolean expanding) {
        if (header instanceof ViewGroup) {
            if (header.getBackground() instanceof RippleDrawable) {
                RippleDrawable rd = (RippleDrawable) header.getBackground();
                android.graphics.drawable.Drawable mask = rd.findDrawableByLayerId(android.R.id.mask);
                if (mask instanceof MaterialShapeDrawable) {
                    float rTop = (expanding || isFirst) ? dp(24) : dp(6);
                    float rBot = expanding ? 0f : (isLast ? dp(24) : dp(6));
                    ((MaterialShapeDrawable) mask).setShapeAppearanceModel(
                            ShapeAppearanceModel.builder()
                                    .setTopLeftCornerSize(rTop).setTopRightCornerSize(rTop)
                                    .setBottomLeftCornerSize(rBot).setBottomRightCornerSize(rBot)
                                    .build()
                    );
                }
            }

            View chevron = header.findViewWithTag("m3_chevron");
            if (chevron instanceof ImageView) {
                ImageView chevImg = (ImageView) chevron;
                chevImg.animate().cancel();
                chevImg.animate().rotation(expanding ? 180f : 0f)
                        .setDuration(Config.SECTION_TOGGLE_MS).setInterpolator(new OvershootInterpolator(1.2f)).start();
                if (chevImg.getBackground() instanceof MaterialShapeDrawable) {
                    MaterialShapeDrawable chevBg = (MaterialShapeDrawable) chevImg.getBackground();
                    int priColor = MaterialColors.getColor(chevImg, androidx.appcompat.R.attr.colorPrimary);
                    int onSurfaceVar = MaterialColors.getColor(chevImg, com.google.android.material.R.attr.colorOnSurfaceVariant);
                    int pillActive = Color.argb(34, Color.red(priColor), Color.green(priColor), Color.blue(priColor));
                    chevBg.setFillColor(ColorStateList.valueOf(expanding ? pillActive : Color.TRANSPARENT));
                    chevImg.setImageTintList(ColorStateList.valueOf(expanding ? priColor : onSurfaceVar));
                }
            }
        }
    }
    private void initMachinePill() {
        mMachinePill = findViewById(R.id.m3_machine_pill);
        mMachinePillName = findViewById(R.id.m3_machine_name);
        mMachinePillChevron = findViewById(R.id.m3_machine_chevron);
        if (mMachinePill == null) return;

        int pillBgColor = MaterialColors.getColor(mMachinePill, com.google.android.material.R.attr.colorSurfaceContainerHigh);
        int rippleColor = MaterialColors.getColor(mMachinePill, com.google.android.material.R.attr.colorOnSurface);
        MaterialShapeDrawable pillBg = new MaterialShapeDrawable(
                ShapeAppearanceModel.builder().setAllCornerSizes(dp(999)).build());
        pillBg.setFillColor(ColorStateList.valueOf(pillBgColor));
        mMachinePill.setBackground(new RippleDrawable(
                ColorStateList.valueOf(Color.argb(32, Color.red(rippleColor), Color.green(rippleColor), Color.blue(rippleColor))),
                pillBg,
                null
        ));

        if (mMachinePillChevron != null) {
            mMachinePillChevron.setImageTintList(ColorStateList.valueOf(
                    MaterialColors.getColor(mMachinePillChevron, com.google.android.material.R.attr.colorOnSurfaceVariant)));
            MaterialShapeDrawable chevBg = new MaterialShapeDrawable(
                    ShapeAppearanceModel.builder().setAllCornerSizes(dp(14)).build());
            chevBg.setFillColor(ColorStateList.valueOf(Color.TRANSPARENT));
            mMachinePillChevron.setBackground(chevBg);
        }

        mMachinePill.setOnClickListener(v -> {
            if (mMachine == null || !mMachine.isEnabled()) return;
            mMachine.performClick();
        });
        updateMachinePill();
    }

    private void updateMachinePill() {
        if (mMachinePill == null || mMachine == null) return;
        // Fade the spinner, the pill is dimmed while the machine loads from the database
        fadeViewEnabledState(mMachinePill, mMachine.isEnabled(), true, false, Config.FADE_IN_MS, Config.FADE_OUT_MS);
        Object item = mMachine.getSelectedItem();
        if (mMachinePillName != null) {
            mMachinePillName.setText(item != null ? item.toString() : "");
        }
    }

    private void updateStatusLayout(boolean running) {
        if (mStatusChip == null) return;
        MaterialShapeDrawable chipBg = new MaterialShapeDrawable(
                ShapeAppearanceModel.builder().setAllCornerSizes(dp(999)).build());
        int fgColor;
        if (running) {
            chipBg.setFillColor(ColorStateList.valueOf(
                    MaterialColors.getColor(mStatusChip, com.google.android.material.R.attr.colorPrimaryContainer)));
            chipBg.setStrokeWidth(0f);
            fgColor = MaterialColors.getColor(mStatusChip, com.google.android.material.R.attr.colorOnPrimaryContainer);
        } else {
            chipBg.setFillColor(ColorStateList.valueOf(Color.TRANSPARENT));
            chipBg.setStroke(dp(1), MaterialColors.getColor(mStatusChip, com.google.android.material.R.attr.colorOutlineVariant));
            fgColor = MaterialColors.getColor(mStatusChip, com.google.android.material.R.attr.colorOnSurfaceVariant);
        }
        mStatusChip.setBackground(chipBg);
        if (mStatus != null) {
            mStatus.setImageTintList(ColorStateList.valueOf(fgColor));
        }
        if (mStatusText != null) {
            mStatusText.setTextColor(fgColor);
        }
    }

    private void setCardExpandedMargins(ViewGroup card, boolean isLast, boolean expanded) {
        ViewGroup target = getSectionOuterContainer(card);
        if (target != card) {
            ViewGroup.MarginLayoutParams innerLp = (ViewGroup.MarginLayoutParams) card.getLayoutParams();
            if (innerLp.topMargin != 0 || innerLp.bottomMargin != 0) {
                innerLp.topMargin = 0;
                innerLp.bottomMargin = 0;
                card.setLayoutParams(innerLp);
            }
        }
        ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) target.getLayoutParams();
        lp.topMargin = 0;
        lp.bottomMargin = expanded && !isLast ? dp(10) : dp(4);
        target.setLayoutParams(lp);
    }

    private ShapeAppearanceModel buildSegmentedShape(boolean isFirst, boolean isLast, boolean expanded) {
        float top = (expanded || isFirst) ? dp(24) : dp(6);
        float bot = (expanded || isLast) ? dp(24) : dp(6);
        return ShapeAppearanceModel.builder()
                .setTopLeftCornerSize(top).setTopRightCornerSize(top)
                .setBottomLeftCornerSize(bot).setBottomRightCornerSize(bot)
                .build();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
    public void setupWidgets() {
        setupSections();
        mScrollView = findViewById(R.id.scroll_view);
        mFormContent = findViewById(R.id.form_content);
        mStatus = findViewById(R.id.statusVal);
        mStatus.setImageResource(R.drawable.power_settings_new_24px);
        mStatusText = findViewById(R.id.statusStr);
        mStatusChip = findViewById(R.id.m3_status_chip);
        updateStatusLayout(MachineController.getInstance().isRunning());

        mStart = findViewById(R.id.startvm);
        mStop = findViewById(R.id.stopvm);
        mRestart = findViewById(R.id.restartvm);

        //Machine
        mMachine = findViewById(R.id.machineval);
        if (MachineController.getInstance().isRunning())
            mMachine.setEnabled(false);
        initMachinePill();

        //UI
        mKeyboard = findViewById(R.id.keyboardval);
        mMouse = findViewById(R.id.mouseval);

        //cpu/board
        mCPU = findViewById(R.id.cpuval);
        mArchitecture = findViewById(R.id.architectureval);
        mMachineType = findViewById(R.id.machinetypeval);
        mCPUNum = findViewById(R.id.cpunumval);
        mCPUNumDisplay = findViewById(R.id.cpunumValueDisplay);
        mUI = findViewById(R.id.uival);
        mRamSize = findViewById(R.id.rammemval);
        mRamSizeDisplay = findViewById(R.id.rammemValueDisplay);
        mEnableKVM = findViewById(R.id.enablekvmval);
        mEnableMTTCG = findViewById(R.id.enablemttcgval);
        mTcgBuffer = findViewById(R.id.tcgbufferval);
        mTcgBufferDisplay = findViewById(R.id.tcgBufferValueDisplay);
        mDisableACPI = findViewById(R.id.acpival);
        mDisableHPET = findViewById(R.id.hpetval);
        mDisableTSC = findViewById(R.id.tscval);

        //disks
        mHDA = findViewById(R.id.hdaimgval);
        mHDAOptions = findViewById(R.id.hdaoptions);
        mHDB = findViewById(R.id.hdbimgval);
        mHDBOptions = findViewById(R.id.hdboptions);
        mHDC = findViewById(R.id.hdcimgval);
        mHDCOptions = findViewById(R.id.hdcoptions);
        mHDD = findViewById(R.id.hddimgval);
        mHDDOptions = findViewById(R.id.hddoptions);

        LinearLayout sharedFolderLayout = findViewById(R.id.sharedfolderl);
        if (!Config.enableSharedFolder)
            sharedFolderLayout.setVisibility(View.GONE);
        mSharedFolder = findViewById(R.id.sharedfolderval);
        mSharedFolderOptions = findViewById(R.id.sharedfolderoptions);

        //Removable storage
        mCD = findViewById(R.id.cdromimgval);
        mFDA = findViewById(R.id.floppyimgval);
        mFDB = findViewById(R.id.floppybimgval);
        mUSB = findViewById(R.id.usbimgval);
        mCDOptions = findViewById(R.id.cdromoptions);
        mCDenable = findViewById(R.id.cdromimgcheck);
        mFDAenable = findViewById(R.id.floppyimgcheck);
        mFDBenable = findViewById(R.id.floppybimgcheck);
        mUSBenable = findViewById(R.id.usbimgcheck);
        mCDStr = findViewById(R.id.cdromimgstr);
        mFDAStr = findViewById(R.id.floppyimgstr);
        mFDBStr = findViewById(R.id.floppybimgstr);
        mUSBStr = findViewById(R.id.usbimgstr);

        //bios
        mBiosType = findViewById(R.id.biostypeval);
        mBios = findViewById(R.id.biosval);
        mBiosCode = findViewById(R.id.bioscodeval);
        mBiosVars = findViewById(R.id.biosvarsval);
        mBootMenu = findViewById(R.id.bootmenuval);

        //boot
        mBootDevices = findViewById(R.id.bootfromval);
        mKernel = findViewById(R.id.kernelval);
        mInitrd = findViewById(R.id.initrdval);
        mAppend = findViewById(R.id.appendval);

        //display
        mVGAConfig = findViewById(R.id.vgacfgval);
        mVGAConfigInfo = findViewById(R.id.vgacfgInfo);
        mVideoMemory = findViewById(R.id.videomemval);
        mVideoMemoryDisplay = findViewById(R.id.videoMemoryValueDisplay);
        mVideoMemoryRow = findViewById(R.id.videomeml);
        if (mVideoMemoryRow != null)
            mVideoMemoryRow.setVisibility(View.GONE);
        mVenusHostMem = findViewById(R.id.venushostmemval);
        mVenusHostMemDisplay = findViewById(R.id.venusHostMemValueDisplay);
        mVenusHostMemRow = findViewById(R.id.venushostmeml);
        mUIInfo = findViewById(R.id.uiInfo);

        mEnableVenus = findViewById(R.id.venusaccelval);
        mEnableVenusInfo = findViewById(R.id.venusaccelInfo);
        if (BuildConfig.USE_VENUS) {
            // Starts disabled, called once a GL device is selected
            mEnableVenus.setEnabled(false);
            mEnableVenus.setAlpha(0.4f);
            mVenusHostMem.setEnabled(false);
            mVenusHostMem.setAlpha(0.4f);
            mVenusHostMemDisplay.setAlpha(0.4f);
            mEnableVenus.setOnCheckedChangeListener(new OnCheckedChangeListener() {
                @Override
                public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                    if (getMachine() == null)
                        return;
                    notifyFieldChange(MachineProperty.ENABLE_VENUS, isChecked);
                    updateVenusHostMemEnabledState();
                }
            });

            if (mEnableVenusInfo != null) {
                mEnableVenusInfo.setOnClickListener(new OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        CharSequence message = Html.fromHtml(getString(R.string.venusInfoMessage), Html.FROM_HTML_MODE_LEGACY);
                        new MaterialAlertDialogBuilder(QubeActivity.this)
                                .setTitle(R.string.venusInfoTitle)
                                .setIcon(R.drawable.desktop_windows_24px)
                                .setMessage(message)
                                .setCancelable(false)
                                .setPositiveButton(android.R.string.ok, null)
                                .show();
                    }
                });
            }
        }

        //share server
        mHostShareServer = findViewById(R.id.hostsharefolderval);
        mHostShareServerInfo = findViewById(R.id.hostsharefolderInfo);
        mHostShareServerRow = findViewById(R.id.hostsharefolderl);

        if (mHostShareServer != null) {
            mHostShareServer.setChecked(SharedFolderServer.isRunning());
            mHostShareServer.setOnCheckedChangeListener(mHostShareServerCheckedChangeListener);
        }

        if (mHostShareServerInfo != null) {
            mHostShareServerInfo.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    showHostShareServerInfoDialog();
                }
            });
        }

        //sound
        mSoundCard = findViewById(R.id.soundcfgval);

        //network
        mNetConfig = findViewById(R.id.netcfgval);
        mNetworkCard = findViewById(R.id.netDevicesVal);
        mDNS = findViewById(R.id.dnsval);
        mHOSTFWD = findViewById(R.id.hostfwdval);

        // advanced
        mExtraParams = findViewById(R.id.extraparamsval);

        mHighPrio = findViewById(R.id.highprioval);

        setArchVisibility();
        enableRemovableDeviceOptions(false);
        enableNonRemovableDeviceOptions(false);
    }

    private void updateHostShareServerVisibility(boolean isVNC) {
        if (mHostShareServerRow != null) {
            mHostShareServerRow.setVisibility(isVNC ? View.VISIBLE : View.GONE);
        }
    }

     // The shared folder server is only meant to run alongside VNC
     // If the user switches to QGE while it's running, stop it and reset the switch
     // This doesn't affect QubeQGEActivity because it has its own mechanism
    private void stopHostShareServerIfRunning() {
        if (SharedFolderServer.isRunning()) {
            SharedFolderServer.stopServer();
        }
        if (mHostShareServer != null && mHostShareServer.isChecked()) {
            mHostShareServer.setOnCheckedChangeListener(null);
            mHostShareServer.setChecked(false);
            mHostShareServer.setOnCheckedChangeListener(mHostShareServerCheckedChangeListener);
        }
    }

    private void showHostShareServerInfoDialog() {
        View view = getLayoutInflater().inflate(R.layout.dialog_share_folder, null);
        TextView tvDescription = view.findViewById(R.id.tvShareFolderDescription);
        View layoutRunningInfo = view.findViewById(R.id.layoutShareFolderRunningInfo);
        TextView tvLink = view.findViewById(R.id.tvShareFolderLink);
        ImageButton btnCopyLink = view.findViewById(R.id.btnCopyShareFolderLink);

        boolean running = SharedFolderServer.isRunning();

        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(this)
                .setView(view)
                .setCancelable(false)
                .setNegativeButton(R.string.close, null);

        if (running) {
            builder.setTitle(R.string.share_folder_running_title);
            tvDescription.setText(R.string.share_folder_running_desc);
            layoutRunningInfo.setVisibility(View.VISIBLE);
            tvLink.setText(SharedFolderServer.getHostUrl());
            btnCopyLink.setOnClickListener(v -> ClipboardUtils.copyToClipboard(
                    this, getString(R.string.copy_link), SharedFolderServer.getHostUrl()));
        } else {
            builder.setTitle(R.string.share_folder_stopped_title);
            tvDescription.setText(R.string.share_folder_stopped_desc);
            layoutRunningInfo.setVisibility(View.GONE);
        }

        builder.show();
    }

    // Show only options supported by the selected architecture
    private void setArchVisibility() {
        // Mouse type is not available for some architectures, hide it
        if (QubeApplication.arch == Config.Arch.sparc || QubeApplication.arch == Config.Arch.m68k) {
            setRowVisibility(R.id.mouse, View.GONE);
        } else {
            setRowVisibility(R.id.mouse, View.VISIBLE);
        }

        if (Config.enableEmulatedFloppy) {
            setRowVisibility(R.id.floppyimgl, View.VISIBLE);
            setRowVisibility(R.id.floppybimgl, View.VISIBLE);
        } else {
            setRowVisibility(R.id.floppyimgl, View.GONE);
            setRowVisibility(R.id.floppybimgl, View.GONE);
        }

        // UEFI isn't available for some architectures
        if (QubeApplication.arch == Config.Arch.x86 || QubeApplication.arch == Config.Arch.x86_64
                || QubeApplication.arch == Config.Arch.arm || QubeApplication.arch == Config.Arch.aarch64) {
            setRowVisibility(R.id.biostypel, View.VISIBLE);
        } else {
            setRowVisibility(R.id.biostypel, View.GONE);
        }

        // Boot menu is x86 exclusive, hiding it from others
        if (QubeApplication.arch == Config.Arch.x86 || QubeApplication.arch == Config.Arch.x86_64) {
            setRowVisibility(R.id.bootmenul, View.VISIBLE);
            setRowVisibility(R.id.tscl, View.VISIBLE);
            setRowVisibility(R.id.acpil, View.VISIBLE);
            setRowVisibility(R.id.hpetl, View.VISIBLE);
        } else {
            setRowVisibility(R.id.bootmenul, View.GONE);
            setRowVisibility(R.id.tscl, View.GONE);
            setRowVisibility(R.id.acpil, View.GONE);
            setRowVisibility(R.id.hpetl, View.GONE);
            // boot menu is not supported here, clear it so it's not passed to VMExecutor
            if (mBootMenu.isChecked()) {
                mBootMenu.setChecked(false);
                notifyFieldChange(MachineProperty.BOOT_MENU, false);
            }
        }

        // USB is not supported for m68k, hide it
        if (QubeApplication.arch == Config.Arch.m68k) {
            setRowVisibility(R.id.usbimgl, View.GONE);
        } else {
            setRowVisibility(R.id.usbimgl, View.VISIBLE);
        }

        // We hide the graphics section for m68k
        // because each machine has it's own card
        if (QubeApplication.arch == Config.Arch.m68k) {
            setRowVisibility(R.id.graphicssectionl, View.GONE);
        } else {
            setRowVisibility(R.id.graphicssectionl, View.VISIBLE);
        }

        // Venus is not available for some architectures, hide it
        // if the Venus support was not compiled into this build, hide the whole option
        if (!BuildConfig.USE_VENUS || QubeApplication.arch == Config.Arch.ppc || QubeApplication.arch == Config.Arch.ppc64
                || QubeApplication.arch == Config.Arch.m68k) {
            setRowVisibility(R.id.venusaccell, View.GONE);
            setRowVisibility(R.id.venushostmeml, View.GONE);
        } else {
            setRowVisibility(R.id.venusaccell, View.VISIBLE);
            setRowVisibility(R.id.venushostmeml, View.VISIBLE);
        }

        if (Config.enableQGESound) {
            setRowVisibility(R.id.audiosectionl, View.VISIBLE);
        } else {
            setRowVisibility(R.id.audiosectionl, View.GONE);
        }

        setRowVisibility(R.id.kvml, View.VISIBLE);
    }

    private void setRowVisibility(int viewId, int visibility) {
        View view = findViewById(viewId);
        if (view != null) {
            view.setVisibility(visibility);
        }
    }

    private void setupSections() {

        if (Config.collapseSections) {
            mCPUSectionDetails = findViewById(R.id.cpusectionDetails);
            mCPUSectionDetails.setVisibility(View.GONE);
            mCPUSectionSummary = findViewById(R.id.cpusectionsummaryStr);
            LinearLayout mCPUSectionHeader = findViewById(R.id.cpusectionheaderl);
            initSection(mCPUSectionHeader, mCPUSectionDetails, false, false);
            mCPUSectionHeader.setOnClickListener(new OnClickListener() {
                public void onClick(View view) {
                    disableListeners();
                    disableRemovableDiskListeners();
                    toggleSectionVisibility(mCPUSectionDetails);
                    enableListenersDelayed();
                }
            });

            mStorageSectionDetails = findViewById(R.id.storagesectionDetails);
            mStorageSectionDetails.setVisibility(View.GONE);
            mStorageSectionSummary = findViewById(R.id.storagesectionsummaryStr);
            LinearLayout mStorageSectionHeader = findViewById(R.id.storageheaderl);
            initSection(mStorageSectionHeader, mStorageSectionDetails, false, false);
            mStorageSectionHeader.setOnClickListener(new OnClickListener() {
                public void onClick(View view) {
                    disableListeners();
                    disableRemovableDiskListeners();
                    toggleSectionVisibility(mStorageSectionDetails);
                    enableListenersDelayed();
                }
            });

            mUserInterfaceSectionDetails = findViewById(R.id.userInterfaceDetails);
            mUserInterfaceSectionDetails.setVisibility(View.GONE);
            mUISectionSummary = findViewById(R.id.uisectionsummaryStr);
            LinearLayout mUserInterfaceSectionHeader = findViewById(R.id.userinterfaceheaderl);
            initSection(mUserInterfaceSectionHeader, mUserInterfaceSectionDetails, true, false);
            mUserInterfaceSectionHeader.setOnClickListener(new OnClickListener() {
                public void onClick(View view) {
                    disableListeners();
                    disableRemovableDiskListeners();
                    toggleSectionVisibility(mUserInterfaceSectionDetails);
                    enableListenersDelayed();
                }
            });


            mRemovableStorageSectionDetails = findViewById(R.id.removableStoragesectionDetails);
            mRemovableStorageSectionDetails.setVisibility(View.GONE);
            mRemovableStorageSectionSummary = findViewById(R.id.removablesectionsummaryStr);
            LinearLayout mRemovableStorageSectionHeader = findViewById(R.id.removablestorageheaderl);
            initSection(mRemovableStorageSectionHeader, mRemovableStorageSectionDetails, false, false);
            mRemovableStorageSectionHeader.setOnClickListener(new OnClickListener() {
                public void onClick(View view) {
                    disableListeners();
                    disableRemovableDiskListeners();
                    toggleSectionVisibility(mRemovableStorageSectionDetails);
                    enableListenersDelayed();
                }
            });

            mBiosSectionDetails = findViewById(R.id.biossectionDetails);
            mBiosSectionDetails.setVisibility(View.GONE);
            mBiosSectionSummary = findViewById(R.id.biossectionsummaryStr);
            View mBiosSectionHeader = findViewById(R.id.biosheaderl);
            initSection(mBiosSectionHeader, mBiosSectionDetails, false, false);
            mBiosSectionHeader.setOnClickListener(new OnClickListener() {
                public void onClick(View view) {
                    disableListeners();
                    disableRemovableDiskListeners();
                    toggleSectionVisibility(mBiosSectionDetails);
                    enableListenersDelayed();
                }
            });

            mGraphicsSectionDetails = findViewById(R.id.graphicssectionDetails);
            mGraphicsSectionDetails.setVisibility(View.GONE);
            mGraphicsSectionSummary = findViewById(R.id.graphicssectionsummaryStr);
            LinearLayout mGraphicsSectionHeader = findViewById(R.id.graphicsheaderl);
            initSection(mGraphicsSectionHeader, mGraphicsSectionDetails, false, false);
            mGraphicsSectionHeader.setOnClickListener(new OnClickListener() {
                public void onClick(View view) {
                    disableListeners();
                    disableRemovableDiskListeners();
                    toggleSectionVisibility(mGraphicsSectionDetails);
                    enableListenersDelayed();
                }
            });
            mAudioSectionDetails = findViewById(R.id.audiosectionDetails);
            mAudioSectionDetails.setVisibility(View.GONE);
            mAudioSectionSummary = findViewById(R.id.audiosectionsummaryStr);
            LinearLayout mAudioSectionHeader = findViewById(R.id.audioheaderl);
            initSection(mAudioSectionHeader, mAudioSectionDetails, false, false);
            mAudioSectionHeader.setOnClickListener(new OnClickListener() {
                public void onClick(View view) {
                    disableListeners();
                    disableRemovableDiskListeners();
                    toggleSectionVisibility(mAudioSectionDetails);
                    enableListenersDelayed();
                }
            });

            mNetworkSectionDetails = findViewById(R.id.networksectionDetails);
            mNetworkSectionDetails.setVisibility(View.GONE);
            mNetworkSectionSummary = findViewById(R.id.networksectionsummaryStr);
            View mNetworkSectionHeader = findViewById(R.id.networkheaderl);
            initSection(mNetworkSectionHeader, mNetworkSectionDetails, false, false);
            mNetworkSectionHeader.setOnClickListener(new OnClickListener() {
                public void onClick(View view) {
                    disableListeners();
                    disableRemovableDiskListeners();
                    toggleSectionVisibility(mNetworkSectionDetails);
                    enableListenersDelayed();
                }
            });

            mBootSectionDetails = findViewById(R.id.bootsectionDetails);
            mBootSectionDetails.setVisibility(View.GONE);
            mBootSectionSummary = findViewById(R.id.bootsectionsummaryStr);
            View mBootSectionHeader = findViewById(R.id.bootheaderl);
            initSection(mBootSectionHeader, mBootSectionDetails, false, false);
            mBootSectionHeader.setOnClickListener(new OnClickListener() {
                public void onClick(View view) {
                    disableListeners();
                    disableRemovableDiskListeners();
                    toggleSectionVisibility(mBootSectionDetails);
                    enableListenersDelayed();
                }
            });

            mAdvancedSectionDetails = findViewById(R.id.advancedSectionDetails);
            mAdvancedSectionDetails.setVisibility(View.GONE);
            mAdvancedSectionSummary = findViewById(R.id.advancedsectionsummaryStr);
            LinearLayout mAdvancedSectionHeader = findViewById(R.id.advancedheaderl);
            initSection(mAdvancedSectionHeader, mAdvancedSectionDetails, false, true);
            mAdvancedSectionHeader.setOnClickListener(new OnClickListener() {
                public void onClick(View view) {
                    disableListeners();
                    disableRemovableDiskListeners();
                    toggleSectionVisibility(mAdvancedSectionDetails);
                    enableListenersDelayed();
                }
            });
        }
    }

    private void enableListenersDelayed() {
        new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
            @Override
            public void run() {
                setupMiscOptions();
                setupNonRemovableDiskListeners();
                enableRemovableDiskListeners();
            }
        }, Config.SECTION_TOGGLE_MS + 60);
    }

    public void updateUISummary(boolean clear) {
        updateMachinePill();
        if (clear || getMachine() == null || mMachine.getSelectedItemPosition() < 2)
            mUISectionSummary.setText("");
        else {
            boolean headless = isNoGraphic();
            boolean isVNC = !headless && getMachine().getRenderer() == 1;
            String text = getString(R.string.display) + ": "
                    + (headless ? "nographic" : (isVNC ? "VNC" : "QGE"));
            if (isVNC) {
                text += ", " + getString(R.string.server);
                text += ": " + NetworkUtils.getVNCAddress(this) + ":" + Config.defaultVNCPort;
            }
            if (getMachine().getKeyboard() != null) {
                text += ", " + getString(R.string.keyboard) + ": " + getMachine().getKeyboard();
            }
            if (getMachine().getMouse() != null) {
                text += ", " + getString(R.string.mouse) + ": " + getMachine().getMouse();
            }
            mUISectionSummary.setText(text);
        }
    }

    private Machine getMachine() {
        return MachineController.getInstance().getMachine();
    }

    public void updateCPUSummary(boolean clear) {
        if (clear || getMachine() == null || mMachine.getSelectedItemPosition() < 2)
            mCPUSectionSummary.setText("");
        else {
            String text = getString(R.string.summary_machine_type) + ": " + SpinnerAdapter.getDisplayValue(mMachineType, getMachine().getMachineType())
                    + ", " + getString(R.string.summary_cpu) + ": " + SpinnerAdapter.getDisplayValue(mCPU, getMachine().getCpu())
                    + ", " + getMachine().getCpuNum() + " " + (getMachine().getCpuNum() > 1 ? getString(R.string.summary_cpu_plural) : getString(R.string.summary_cpu))
                    + ", " + getMachine().getMemory() + " " + getString(R.string.summary_mb);
            if (mEnableMTTCG.isChecked())
                text = appendOption(getString(R.string.enableMTTCG), text);
            if (mEnableKVM.isChecked())
                text = appendOption(getString(R.string.EnableKVM), text);
            if (mDisableACPI.isChecked())
                text = appendOption(getString(R.string.disable_acpi_label), text);
            if (mDisableHPET.isChecked())
                text = appendOption(getString(R.string.disable_hpet_label), text);
            if (mDisableTSC.isChecked())
                text = appendOption(getString(R.string.disable_tsc_label), text);
            mCPUSectionSummary.setText(text);
        }
    }

    public void updateStorageSummary(boolean clear) {
        if (clear || getMachine() == null || mMachine.getSelectedItemPosition() < 2)
            mStorageSectionSummary.setText("");
        else {
            String text = null;
            text = appendDriveFilename(getMachine().getHdaImagePath(), text, getString(R.string.summary_hda), false);
            text = appendDriveFilename(getMachine().getHdbImagePath(), text, getString(R.string.summary_hdb), false);
            text = appendDriveFilename(getMachine().getHdcImagePath(), text, getString(R.string.summary_hdc), false);
            text = appendDriveFilename(getMachine().getHddImagePath(), text, getString(R.string.summary_hdd), false);

            if (Config.enableSharedFolder)
                text = appendDriveFilename(getMachine().getSharedFolderPath(), text,
                        getString(R.string.SharedFolder), false);

            if (text == null || text.equals("'"))
                text = getString(R.string.none);
            mStorageSectionSummary.setText(text);
        }
    }

    public void updateRemovableStorageSummary(boolean clear) {
        if (clear || getMachine() == null || mMachine.getSelectedItemPosition() < 2)
            mRemovableStorageSectionSummary.setText("");
        else {
            String text = null;

            text = appendDriveFilename(getMachine().getCdImagePath(), text, getString(R.string.summary_cdrom), true);
            text = appendDriveFilename(getMachine().getUsbImagePath(), text, getString(R.string.summary_usb), true);
            text = appendDriveFilename(getMachine().getFdaImagePath(), text, getString(R.string.summary_fda), true);
            text = appendDriveFilename(getMachine().getFdbImagePath(), text, getString(R.string.summary_fdb), true);


            if (text == null || text.equals(""))
                text = getString(R.string.none);

            mRemovableStorageSectionSummary.setText(text);
        }
    }

    public void updateBootSummary(boolean clear) {
        if (clear || getMachine() == null || mMachine.getSelectedItemPosition() < 2)
            mBootSectionSummary.setText("");
        else {
            String text = getString(R.string.summary_boot_from) + ": " + SpinnerAdapter.getDisplayValue(mBootDevices, getMachine().getBootDevice());
            text = appendDriveFilename(getMachine().getKernel(), text, getString(R.string.summary_kernel), false);
            text = appendDriveFilename(getMachine().getInitRd(), text, getString(R.string.summary_initrd), false);
            text = appendDriveFilename(getMachine().getAppend(), text, getString(R.string.summary_append), false);
            mBootSectionSummary.setText(text);
        }
    }

    public void updateBiosSummary(boolean clear) {
        if (clear || getMachine() == null || mMachine.getSelectedItemPosition() < 2) {
            mBiosSectionSummary.setText("");
            return;
        }

        String biosType = getMachine().getBiosType();
        if (biosType == null || biosType.trim().isEmpty())
            biosType = Config.DEFAULT;
        View biosTypeRow = findViewById(R.id.biostypel);
        String text = biosTypeRow != null && biosTypeRow.getVisibility() == View.VISIBLE
                ? getString(R.string.bios_type_label) + ": " + SpinnerAdapter.getDisplayValue(mBiosType, biosType)
                : null;
        if ("UEFI".equalsIgnoreCase(biosType)) {
            text = appendDriveFilename(SpinnerAdapter.getDisplayValue(mBiosCode, getMachine().getBiosCode()), text, getString(R.string.bios_code_label), false);
            text = appendDriveFilename(SpinnerAdapter.getDisplayValue(mBiosVars, getMachine().getBiosVars()), text, getString(R.string.bios_vars_label), false);
        } else {
            text = appendDriveFilename(getMachine().getBios(), text,
                    getString(R.string.bios_label), false);
        }
        if (mBootMenu.isChecked())
            text = appendOption(getString(R.string.boot_menu_label), text);
        mBiosSectionSummary.setText(text);
    }

    private String appendDriveFilename(String driveFile, String text, String drive, boolean allowEmptyDrive) {

        String file = null;
        if (driveFile != null) {
            if ((driveFile.equals("") || driveFile.equals(Config.NONE)) && allowEmptyDrive) {
                file = drive + ": " + SpinnerAdapter.getDisplayValue(mMachine, Config.EMPTY);
            } else if (!driveFile.equals("") && !driveFile.equals(Config.NONE))
                file = drive + ": " + FileUtils.getFilenameFromPath(driveFile);
        }
        if (text == null && file != null)
            text = file;
        else if (file != null)
            text += (", " + file);
        return text;
    }

    public void updateGraphicsSummary(boolean clear) {
        if (clear || getMachine() == null || mMachine.getSelectedItemPosition() < 2)
            mGraphicsSectionSummary.setText("");
        else {
            Machine machine = getMachine();
            String vga = machine.getVga();
            String text = getString(R.string.summary_video_card) + ": " + vga;
            boolean venusSupported = BuildConfig.USE_VENUS && GraphicsCapabilities.supportsVenus(vga);
            if (venusSupported && machine.getEnableVenus() == 1) {
                text = appendOption(getString(R.string.use_venus_accelerator_label), text);
                text += ", " + getString(R.string.venus_host_mem_label) + ": "
                        + machine.getVenusHostMem() + "M";
            } else if (GraphicsCapabilities.supportsVideoMemory(vga)) {
                text += ", " + getString(R.string.video_memory_label) + ": "
                        + machine.getVideoMemory() + "M";
            }
            mGraphicsSectionSummary.setText(text);
        }
    }

    public void updateAudioSummary(boolean clear) {
        if (clear || getMachine() == null
                || mMachine.getSelectedItemPosition() < 2)
            mAudioSectionSummary.setText("");
        else {
            String soundCard = getMachine().getSoundCard();
            String text = getString(R.string.AudioCard) + ": " + (soundCard != null ? soundCard : getString(R.string.none));
            mAudioSectionSummary.setText(text);
        }
    }

    public void updateNetworkSummary(boolean clear) {
        if (clear || getMachine() == null
                || mMachine.getSelectedItemPosition() < 2)
            mNetworkSectionSummary.setText("");
        else {
            String netCfg = getMachine().getNetwork();
            String text = getString(R.string.Network) + ": " + (netCfg != null ? netCfg : getString(R.string.none));
            if (netCfg != null && !netCfg.equals(Config.NONE)) {
                String nicCard = getMachine().getNetworkCard();
                text += ", " + getString(R.string.NicCard) + ": " + (nicCard != null ? nicCard : getString(R.string.none));
                text += ", " + getString(R.string.DNSServer) + ": " + mDNS.getText();
                String hostFWD = getMachine().getHostFwd();
                if (hostFWD != null && !hostFWD.equals(""))
                    text += ", " + getString(R.string.HostForward) + ": " + hostFWD;
            }
            mNetworkSectionSummary.setText(text);
        }
    }

    public void updateAdvancedSummary(boolean clear) {
        if (clear || getMachine() == null || mMachine.getSelectedItemPosition() < 2)
            mAdvancedSectionSummary.setText("");
        else {
            String text = null;
            if (getMachine().getExtraParams() != null
                    && !getMachine().getExtraParams().equals(""))
                text = getString(R.string.ExtraParams) + ": " + getMachine().getExtraParams();
            if (mHighPrio.isChecked())
                text = appendOption(getString(R.string.HighPriority), text);
            mAdvancedSectionSummary.setText(text != null ? text : "");
        }
    }

    private String appendOption(String option, String text) {

        if (text == null && option != null)
            text = option;
        else if (option != null)
            text += (", " + option);
        return text;
    }

    private void triggerUpdateSpinner(final Spinner spinner) {

        final int position = (int) spinner.getSelectedItemId();
        spinner.setSelection(0);

        new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
            @Override
            public void run() {
                spinner.setSelection(position);
            }
        }, 100);
    }

    private void loadMachine() {

        setUserPressed(false);
        if (getMachine() == null) {
            return;
        }
        new Handler(Looper.getMainLooper()).post(new Runnable() {
            public void run() {
                loadMachineUI();
                new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        postLoadMachineUI();
                    }
                }, 1000);
                setCPUOptions();
                getMachine().addChangeListener(QubeActivity.this);
            }
        });
    }

    private void postLoadMachineUI() {

        mFDAenable.setChecked(getMachine().getFdaImagePath() != null);
        mFDBenable.setChecked(getMachine().getFdbImagePath() != null);
        mUSBenable.setChecked(getMachine().getUsbImagePath() != null);
        mCDenable.setChecked(getMachine().getCdImagePath() != null);

        changeStatus(MachineController.getInstance().getCurrStatus());
        enableNonRemovableDeviceOptions(true);
        enableRemovableDeviceOptions(true);
        setUserPressed(true);
        machineLoaded = false;
        mMachine.setEnabled(!MachineController.getInstance().isRunning());
        // Sync pill alpha after DB load re-enables mMachine
        updateMachinePill();
    }

    private void loadMachineUI() {
        Config.Arch loadedArch = ArchDefinitions.parseStoredArch(getMachine().getArch());
        if (loadedArch != null) {
            QubeApplication.arch = loadedArch;
            QubeApplication.applyArchQuirks();
        }
        populateArchitecture(getMachine().getArch());
        refreshArchDependentSpinners();
        int cpuNumValue = getMachine().getCpuNum();
        if (cpuNumValue < 1) cpuNumValue = 1;
        if (cpuNumValue > Config.MAX_CPU_NUM) cpuNumValue = Config.MAX_CPU_NUM;
        mCPUNum.setValue(cpuNumValue);
        mCPUNumDisplay.setText(cpuNumValue + "");

        int ramIndex = mRamValues.indexOf(getMachine().getMemory() + "");
        if (ramIndex < 0) ramIndex = 0;
        mRamSize.setValue(ramIndex);
        mRamSizeDisplay.setText(mRamValues.get(ramIndex) + "M");
        seMachineDriveValue(FileType.KERNEL, getMachine().getKernel());
        seMachineDriveValue(FileType.INITRD, getMachine().getInitRd());
        String biosType = getMachine().getBiosType();
        if (biosType == null || biosType.trim().isEmpty())
            biosType = Config.DEFAULT;
        SpinnerAdapter.setDiskAdapterValue(mBiosType, biosType);
        populateDiskAdapter(mBios, FileType.BIOS, false, getMachine().getBios());
        if ("UEFI".equalsIgnoreCase(biosType))
            ensureDefaultUefiFirmware();
        populateDiskAdapter(mBiosCode, FileType.BIOS_CODE, false, getMachine().getBiosCode());
        populateDiskAdapter(mBiosVars, FileType.BIOS_VARS, false, getMachine().getBiosVars());
        mBootMenu.setChecked(getMachine().getBootMenu() == 1);
        updateBiosTypeVisibility(biosType);
        if (getMachine().getAppend() != null)
            mAppend.setText(getMachine().getAppend());
        else
            mAppend.setText("");

        if (getMachine().getHostFwd() != null)
            mHOSTFWD.setText(getMachine().getHostFwd());
        else
            mHOSTFWD.setText("");

        if (getMachine().getExtraParams() != null)
            mExtraParams.setText(getMachine().getExtraParams());
        else
            mExtraParams.setText("");

        if (getMachine().getDns() != null)
            mDNS.setText(getMachine().getDns());
        else
            mDNS.setText(Config.defaultDNSServer);

        // CDROM
        seMachineDriveValue(FileType.CDROM, getMachine().getCdImagePath());

        // Floppy
        seMachineDriveValue(FileType.FDA, getMachine().getFdaImagePath());
        seMachineDriveValue(FileType.FDB, getMachine().getFdbImagePath());

        // USB drive
        seMachineDriveValue(FileType.USB, getMachine().getUsbImagePath());

        // HDD
        seMachineDriveValue(FileType.HDA, getMachine().getHdaImagePath());
        seMachineDriveValue(FileType.HDB, getMachine().getHdbImagePath());
        seMachineDriveValue(FileType.HDC, getMachine().getHdcImagePath());
        seMachineDriveValue(FileType.HDD, getMachine().getHddImagePath());

        //sharedfolder
        seMachineDriveValue(FileType.SHARED_DIR, getMachine().getSharedFolderPath());

        // Advanced
        SpinnerAdapter.setDiskAdapterValue(mBootDevices, getMachine().getBootDevice());
        SpinnerAdapter.setDiskAdapterValue(mNetConfig, getMachine().getNetwork());
        int videoMemory = getMachine().getVideoMemory();
        if (videoMemory < Config.VIDEO_MEMORY_STEP) videoMemory = Config.VIDEO_MEMORY_STEP;
        if (videoMemory > Config.VIDEO_MEMORY_MAX) videoMemory = Config.VIDEO_MEMORY_MAX;
        mVideoMemory.setValue(videoMemory);
        mVideoMemoryDisplay.setText(videoMemory + "M");
        int venusHostMem = getMachine().getVenusHostMem();
        if (venusHostMem < Config.VENUS_HOST_MEMORY_STEP) venusHostMem = Config.VENUS_HOST_MEMORY_STEP;
        if (venusHostMem > Config.VENUS_HOST_MEMORY_MAX) venusHostMem = Config.VENUS_HOST_MEMORY_MAX;
        mVenusHostMem.setValue(venusHostMem);
        mVenusHostMemDisplay.setText(venusHostMem + "M");
        SpinnerAdapter.setDiskAdapterValue(mUI, getMachine().getRenderer() == 1 ? "VNC" : "QGE");
        updateHostShareServerVisibility(getMachine().getRenderer() == 1);

        // motherboard settings
        mDisableACPI.setChecked(getMachine().getDisableAcpi() == 1);
        mDisableHPET.setChecked(getMachine().getDisableHPET() == 1);
        if (QubeApplication.arch == Config.Arch.x86 || QubeApplication.arch == Config.Arch.x86_64)
            mDisableTSC.setChecked(getMachine().getDisableTSC() == 1);
        mEnableKVM.setChecked(getMachine().getEnableKVM() == 1);
        mEnableMTTCG.setChecked(getMachine().getEnableMTTCG() == 1);
        int tcgBuffer = getMachine().getTcgBuffer();
        if (tcgBuffer < Config.TCG_BUFFER_STEP) tcgBuffer = Config.TCG_BUFFER_STEP;
        if (tcgBuffer > Config.TCG_BUFFER_MAX) tcgBuffer = Config.TCG_BUFFER_MAX;
        mTcgBuffer.setValue(tcgBuffer);
        mTcgBufferDisplay.setText(tcgBuffer + "M");
        mHighPrio.setChecked(getMachine().getPrio() == 1);
        if (BuildConfig.USE_VENUS)
            mEnableVenus.setChecked(getMachine().getEnableVenus() == 1);

        enableNonRemovableDeviceOptions(true);
        enableRemovableDeviceOptions(!MachineController.getInstance().isRunning());

        if (Config.enableQGESound) {
            updateSoundCardEnabledState(getMachine().getRenderer() != 1);
        } else
            mSoundCard.setEnabled(false);

        // updateVenusEnabledState must run AFTER the spinner's post{} completes
        mVGAConfig.post(() -> updateVenusEnabledState());
        mVGAConfig.post(() -> updateVideoMemoryEnabledState());

        mMachine.setEnabled(false);
        updateMachinePill();
    }

    private synchronized void updateSummary() {
        updateUISummary(false);
        updateCPUSummary(false);
        updateStorageSummary(false);
        updateRemovableStorageSummary(false);
        updateBiosSummary(false);
        updateGraphicsSummary(false);
        updateAudioSummary(false);
        updateNetworkSummary(false);
        updateBootSummary(false);
        updateAdvancedSummary(false);
    }

    public void promptMachineName(final Activity activity) {
        final AlertDialog alertDialog;
        alertDialog = new MaterialAlertDialogBuilder(activity).create();
        alertDialog.setTitle(getString(R.string.NewMachineName));
        alertDialog.setIcon(R.drawable.developer_board_24px);
        final EditText vmNameTextView = new EditText(activity);
        vmNameTextView.setPadding(20, 20, 20, 20);
        vmNameTextView.setEnabled(true);
        vmNameTextView.setVisibility(View.VISIBLE);
        vmNameTextView.setSingleLine();
        alertDialog.setView(vmNameTextView);
        alertDialog.setCanceledOnTouchOutside(false);
        alertDialog.setButton(DialogInterface.BUTTON_POSITIVE, getString(R.string.Create), (DialogInterface.OnClickListener) null);

        alertDialog.show();

        Button button = alertDialog.getButton(DialogInterface.BUTTON_POSITIVE);
        button.setOnClickListener(new View.OnClickListener() {
            public void onClick(View view) {
                if (vmNameTextView.getText().toString().trim().equals(""))
                    ToastUtils.toastShort(activity, getString(R.string.MachineNameCannotBeEmpty));
                else {
                    createMachine(vmNameTextView.getText().toString());
                    alertDialog.dismiss();
                }
            }
        });
        alertDialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface dialog) {
                InputMethodManager imm = (InputMethodManager) activity.getSystemService(Context.INPUT_METHOD_SERVICE);
                imm.hideSoftInputFromWindow(vmNameTextView.getWindowToken(), 0);
            }
        });
    }

    public void promptImageName(final Activity activity, final FileType fileType) {

        final AlertDialog alertDialog;
        alertDialog = new MaterialAlertDialogBuilder(activity).create();
        alertDialog.setTitle(getString(R.string.ImageName));
        alertDialog.setIcon(R.drawable.hard_drive_24px);

        LinearLayout mLayout = new LinearLayout(this);
        mLayout.setPadding(20, 20, 20, 20);
        mLayout.setOrientation(LinearLayout.VERTICAL);

        final EditText imageNameView = new EditText(activity);
        imageNameView.setEnabled(true);
        imageNameView.setVisibility(View.VISIBLE);
        imageNameView.setSingleLine();
        LinearLayout.LayoutParams imageNameViewParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        mLayout.addView(imageNameView, imageNameViewParams);

        final Spinner size = new Spinner(this);
        LinearLayout.LayoutParams spinnerParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);

        String[] arraySpinner = getResources().getStringArray(R.array.diskSizeOptions);

        ArrayAdapter<?> sizeAdapter = new ArrayAdapter<Object>(this, R.layout.custom_spinner_item, arraySpinner);
        sizeAdapter.setDropDownViewResource(R.layout.custom_spinner_dropdown_item);
        size.setAdapter(sizeAdapter);
        mLayout.addView(size, spinnerParams);

        alertDialog.setView(mLayout);

        alertDialog.setButton(DialogInterface.BUTTON_POSITIVE, getString(R.string.Create), (DialogInterface.OnClickListener) null);
        alertDialog.setButton(DialogInterface.BUTTON_NEGATIVE, getString(R.string.ChangeDirectory), (DialogInterface.OnClickListener) null);

        alertDialog.show();

        Button positiveButton = alertDialog.getButton(AlertDialog.BUTTON_POSITIVE);
        positiveButton.setOnClickListener(new View.OnClickListener() {

            @Override
            public void onClick(View view) {
                if (QubeSettingsManager.getImagesDir(QubeActivity.this) == null) {
                    changeImagesDir();
                    return;
                }

                int sizeSel = size.getSelectedItemPosition();
                String templateImage = "hd1g.qcow2";
                if (sizeSel == 0) {
                    templateImage = "hd1g.qcow2";
                } else if (sizeSel == 1) {
                    templateImage = "hd2g.qcow2";
                } else if (sizeSel == 2) {
                    templateImage = "hd4g.qcow2";
                } else if (sizeSel == 3) {
                    templateImage = "hd10g.qcow2";
                } else if (sizeSel == 4) {
                    templateImage = "hd16g.qcow2";
                } else if (sizeSel == 5) {
                    templateImage = "hd32g.qcow2";
                } else if (sizeSel == 6) {
                    templateImage = "hd48g.qcow2";
                } else if (sizeSel == 7) {
                    templateImage = "hd64g.qcow2";
                } else if (sizeSel == 8) {
                    templateImage = "hd128g.qcow2";
                } else if (sizeSel == 9) {
                    templateImage = "hd256g.qcow2";
                }

                String image = imageNameView.getText().toString();
                if (image.trim().equals(""))
                    ToastUtils.toastShort(activity, getString(R.string.ImageFilenameCannotBeEmpty));
                else {
                    if (!image.endsWith(".qcow2")) {
                        image += ".qcow2";
                    }
                    String filePath = FileUtils.createImgFromTemplate(QubeActivity.this, templateImage, image, fileType);
                    if (filePath!=null) {
                        updateDrive(fileType, filePath);
                        alertDialog.dismiss();
                    }

                }
            }
        });

        Button negativeButton = alertDialog.getButton(AlertDialog.BUTTON_NEGATIVE);
        negativeButton.setOnClickListener(new View.OnClickListener() {

            @Override
            public void onClick(View view) {
                changeImagesDir();

            }
        });
    }

    public void changeImagesDir() {
        ToastUtils.toastLong(QubeActivity.this, getString(R.string.chooseDirToCreateImage));
        FileUtils.browse(QubeActivity.this, FileType.IMAGE_DIR, Config.OPEN_IMAGE_DIR_REQUEST_CODE);
    }

    public boolean onKeyDown(int keyCode, KeyEvent event) {

        if (keyCode == KeyEvent.KEYCODE_BACK) {
            moveTaskToBack(true);
            return true; // return
        }

        return false;
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        handleActivityResult(requestCode, resultCode, data);
    }

    private void handleActivityResult(int requestCode, int resultCode, Intent data) {

        if (resultCode == Config.QGE_QUIT_RESULT_CODE) {
            finish();
            if (MachineController.getInstance().isRunning()) {
                notifyAction(MachineAction.STOP_VM, null);
            }
        } else if (requestCode == Config.OPEN_IMAGE_FILE_REQUEST_CODE || requestCode == Config.OPEN_IMAGE_FILE_ASF_REQUEST_CODE) {
            String file;
            if (requestCode == Config.OPEN_IMAGE_FILE_ASF_REQUEST_CODE) {
                file = FileUtils.getFileUriFromIntent(this, data, true);
            } else {
                browseFileType = FileUtils.getFileTypeFromIntent(data);
                file = FileUtils.getFilePathFromIntent(data);
            }
            if (file != null)
                updateDrive(browseFileType, file);
        } else if (requestCode == Config.OPEN_IMAGE_DIR_REQUEST_CODE || requestCode == Config.OPEN_IMAGE_DIR_ASF_REQUEST_CODE) {
            String imageDir;
            if (requestCode == Config.OPEN_IMAGE_DIR_ASF_REQUEST_CODE) {
                imageDir = FileUtils.getFileUriFromIntent(this, data, true);
            } else {
                imageDir = FileUtils.getDirPathFromIntent(data);
            }
            if (imageDir != null)
                QubeSettingsManager.setImagesDir(this, imageDir);

        } else if (requestCode == Config.OPEN_SHARED_DIR_REQUEST_CODE || requestCode == Config.OPEN_SHARED_DIR_ASF_REQUEST_CODE) {
            String file;
            if (requestCode == Config.OPEN_SHARED_DIR_ASF_REQUEST_CODE) {
                file = FileUtils.getFileUriFromIntent(this, data, true);
            } else {
                browseFileType = FileUtils.getFileTypeFromIntent(data);
                file = FileUtils.getDirPathFromIntent(data);
            }
            if (file != null) {
                updateDrive(browseFileType, file);
                QubeSettingsManager.setSharedDir(this, file);
            }
        } else if (requestCode == Config.OPEN_LOG_FILE_DIR_REQUEST_CODE || requestCode == Config.OPEN_LOG_FILE_DIR_ASF_REQUEST_CODE) {
            String file;
            if (requestCode == Config.OPEN_LOG_FILE_DIR_ASF_REQUEST_CODE) {
                file = FileUtils.getFileUriFromIntent(this, data, true);
            } else {
                file = FileUtils.getDirPathFromIntent(data);
            }
            if (file != null) {
                FileUtils.saveLogToFile(QubeActivity.this, file);
            }
        }
    }

    private void updateDrive(FileType fileType, String diskValue) {
        //FIXME: sometimes the array adapters try to set invalid values
        if (fileType == null || diskValue == null) {
            return;
        }
        Spinner spinner = getSpinner(fileType);
        if (!diskValue.trim().isEmpty()) {
            if (SpinnerAdapter.getPositionFromSpinner(spinner, diskValue) < 0) {
                android.widget.SpinnerAdapter adapter = spinner.getAdapter();
                if (adapter instanceof ArrayAdapter) {
                    SpinnerAdapter.addItem(spinner, diskValue);
                }
            }
            notifyAction(MachineAction.INSERT_FAV, new Object[]{diskValue, fileType});
            seMachineDriveValue(fileType, diskValue);
        }
        int res = spinner.getSelectedItemPosition();
        if (res == 1) {
            spinner.setSelection(0);
        }
    }

    private ArrayAdapter getAdapter(FileType fileType) {
        Spinner spinner = getSpinner(fileType);
        return (ArrayAdapter) spinner.getAdapter();
    }

    private Spinner getSpinner(FileType fileType) {
        if (diskMapping.containsKey(fileType))
            return diskMapping.get(fileType).spinner;
        return null;
    }

    private MachineProperty getProperty(FileType fileType) {
        if (diskMapping.containsKey(fileType))
            return diskMapping.get(fileType).colName;
        return null;
    }

    @Override
    public void onStop() {
        super.onStop();
    }

    @Override
    public void onDestroy() {
        savePendingEditText();
        MachineController.getInstance().removeOnStatusChangeListener(this);
        Machine machine = getMachine();
        if (machine != null) {
            machine.removeChangeListener(QubeActivity.this);
        }
        setViewListener(null);
        super.onDestroy();
    }

    private void populateRAM() {
        mRamValues = new ArrayList<>();
        // We add these because some OSes need lower ram size to boot
        mRamValues.add("64");
        mRamValues.add("128");
        for (int mb = Config.RAM_STEP_MB; mb <= Config.RAM_MAX_MB; mb += Config.RAM_STEP_MB) {
            mRamValues.add(mb + "");
        }
        mRamSize.setValueFrom(0);
        mRamSize.setValueTo(mRamValues.size() - 1);
        mRamSize.setStepSize(1);
        mRamSize.setLabelFormatter(value -> mRamValues.get((int) value) + " MB");
        mRamSize.setValue(0);
        mRamSizeDisplay.setText(mRamValues.get(0) + "M");
    }

    private void populateCPUNum() {
        mCPUNum.setValueFrom(1);
        mCPUNum.setValueTo(Config.MAX_CPU_NUM);
        mCPUNum.setStepSize(1);
        mCPUNum.setValue(1);
        mCPUNumDisplay.setText("1");
    }

    private void populateTcgBuffer() {
        mTcgBuffer.setValueFrom(Config.TCG_BUFFER_STEP);
        mTcgBuffer.setValueTo(Config.TCG_BUFFER_MAX);
        mTcgBuffer.setStepSize(Config.TCG_BUFFER_STEP);
        mTcgBuffer.setValue(Config.TCG_BUFFER_STEP);
        mTcgBufferDisplay.setText(Config.TCG_BUFFER_STEP + "M");
    }

    private void populateVideoMemory() {
        mVideoMemory.setValueFrom(Config.VIDEO_MEMORY_STEP);
        mVideoMemory.setValueTo(Config.VIDEO_MEMORY_MAX);
        mVideoMemory.setStepSize(Config.VIDEO_MEMORY_STEP);
        mVideoMemory.setValue(Config.VIDEO_MEMORY_STEP);
        mVideoMemoryDisplay.setText(Config.VIDEO_MEMORY_STEP + "M");
    }

    private void populateVenusHostMem() {
        mVenusHostMem.setValueFrom(Config.VENUS_HOST_MEMORY_STEP);
        mVenusHostMem.setValueTo(Config.VENUS_HOST_MEMORY_MAX);
        mVenusHostMem.setStepSize(Config.VENUS_HOST_MEMORY_STEP);
        mVenusHostMem.setValue(Config.VENUS_HOST_MEMORY_STEP);
        mVenusHostMemDisplay.setText(Config.VENUS_HOST_MEMORY_STEP + "M");
    }

    private void populateBiosType() {
        String[] biosTypes = {getString(R.string.default_option), "UEFI"};
        ArrayAdapter<String> biosTypeAdapter = new ArrayAdapter<>(this, R.layout.custom_spinner_item, biosTypes);
        biosTypeAdapter.setDropDownViewResource(R.layout.custom_spinner_dropdown_item);
        mBiosType.setAdapter(biosTypeAdapter);
        mBiosType.invalidate();
        updateBiosTypeVisibility(Config.DEFAULT);
    }

    private void populateBootDevices() {
        ArrayList<String> bootDevicesList = new ArrayList<>();
        bootDevicesList.add(getString(R.string.default_option));
        bootDevicesList.add("CDROM");
        bootDevicesList.add("Hard Disk");
        if (Config.enableEmulatedFloppy)
            bootDevicesList.add("Floppy");
        bootDevicesList.add("USB");

        String[] arraySpinner = bootDevicesList.toArray(new String[0]);

        ArrayAdapter<String> bootDevAdapter = new ArrayAdapter<>(this, R.layout.custom_spinner_item, arraySpinner);
        bootDevAdapter.setDropDownViewResource(R.layout.custom_spinner_dropdown_item);
        mBootDevices.setAdapter(bootDevAdapter);
        mBootDevices.invalidate();
    }

    private void populateNet() {
        String[] arraySpinner = {getString(R.string.none), "User"};
        ArrayAdapter<String> netAdapter = new ArrayAdapter<>(this, R.layout.custom_spinner_item, arraySpinner);
        netAdapter.setDropDownViewResource(R.layout.custom_spinner_dropdown_item);
        mNetConfig.setAdapter(netAdapter);
        mNetConfig.invalidate();
    }

    private void populateVGA() {
        ArrayList<String> arrList = ArchDefinitions.getVGAValues(this);
        ArrayAdapter<String> vgaAdapter = new ArrayAdapter<>(this, R.layout.custom_spinner_item, arrList);
        vgaAdapter.setDropDownViewResource(R.layout.custom_spinner_dropdown_item);
        mVGAConfig.setAdapter(vgaAdapter);
        mVGAConfig.invalidate();
    }

    private String getSelectedVga() {
        if (mVGAConfig == null || mVGAConfig.getSelectedItem() == null) {
            return null;
        }
        return SpinnerAdapter.getStoredValue(mVGAConfig, (String) mVGAConfig.getSelectedItem());
    }

    private void enforceQGEForVirgl() {
        if (mUI != null && mUI.getSelectedItem() != null && !"QGE".equals(mUI.getSelectedItem())) {
            SpinnerAdapter.setDiskAdapterValue(mUI, "QGE");
            notifyFieldChange(MachineProperty.UI, "QGE");
            ToastUtils.toastShort(this, getString(R.string.virgl_requires_qge));
        }
    }

    private void populateKeyboardLayout() {
        ArrayList<String> arrList = ArchDefinitions.getKeyboardValues(this);
        ArrayAdapter<String> keyboardAdapter = new ArrayAdapter<>(this, R.layout.custom_spinner_item, arrList);
        keyboardAdapter.setDropDownViewResource(R.layout.custom_spinner_dropdown_item);
        mKeyboard.setAdapter(keyboardAdapter);
        mKeyboard.invalidate();
    }

    private void populateMouse() {
        ArrayList<String> arrList = ArchDefinitions.getMouseValues(this);
        ArrayAdapter<String> mouseAdapter = new ArrayAdapter<>(this, R.layout.custom_spinner_item, arrList);
        mouseAdapter.setDropDownViewResource(R.layout.custom_spinner_dropdown_item);
        mMouse.setAdapter(mouseAdapter);
        mMouse.invalidate();
    }

    private void populateSoundcardConfig() {
        ArrayList<String> soundCards = new ArrayList<>();
        soundCards.add(getString(R.string.none));
        soundCards.addAll(ArchDefinitions.getSoundcards(this));
        ArrayAdapter<String> sndAdapter = new ArrayAdapter<>(this, R.layout.custom_spinner_item, soundCards);
        sndAdapter.setDropDownViewResource(R.layout.custom_spinner_dropdown_item);
        mSoundCard.setAdapter(sndAdapter);
        mSoundCard.invalidate();
    }

    private void populateNetDevices(String nic) {
        ArrayList<String> networkCards = ArchDefinitions.getNetworkDevices(this);
        ArrayAdapter<String> nicCfgAdapter = new ArrayAdapter<>(this, R.layout.custom_spinner_item, networkCards);
        nicCfgAdapter.setDropDownViewResource(R.layout.custom_spinner_dropdown_item);
        mNetworkCard.setAdapter(nicCfgAdapter);
        mNetworkCard.invalidate();

        int pos = nicCfgAdapter.getPosition(nic);
        if (pos >= 0) {
            mNetworkCard.setSelection(pos);
        } else if (!networkCards.isEmpty()) {
            // stored card not valid for this arch, use the first one
            mNetworkCard.setSelection(0);
            notifyFieldChange(MachineProperty.NICCONFIG, networkCards.get(0));
        }
    }

    private void populateMachines(final String machineValue) {
        Thread thread = new Thread(new Runnable() {
            public void run() {
                final ArrayList<String> machinesList = ArchDefinitions.getMachineValues(QubeActivity.this);
                ArrayList<String> machinesDB = MachineController.getInstance().getStoredMachines();
                machinesList.addAll(machinesDB);
                new Handler(Looper.getMainLooper()).post(new Runnable() {
                    public void run() {
                        ArrayAdapter<String> machineAdapter = new ArrayAdapter<>(QubeActivity.this, R.layout.custom_spinner_item, machinesList);
                        machineAdapter.setDropDownViewResource(R.layout.custom_spinner_dropdown_item);
                        mMachine.setAdapter(machineAdapter);
                        mMachine.invalidate();
                        if (machineValue != null)
                            SpinnerAdapter.setDiskAdapterValue(mMachine, machineValue);
                        updateMachinePill();
                        }
                });
            }
        });
        thread.setPriority(Thread.MIN_PRIORITY);
        thread.start();
    }

    private void seMachineDriveValue(FileType fileType, final String diskValue) {
        Spinner spinner = getSpinner(fileType);
        if (spinner != null)
            SpinnerAdapter.setDiskAdapterValue(spinner, diskValue);
    }

    private void populateCPUs(String cpu) {
        ArrayList<String> arrList = ArchDefinitions.getCpuValues(this);
        ArrayAdapter<String> cpuAdapter = new ArrayAdapter<>(this, R.layout.custom_spinner_item, arrList);
        cpuAdapter.setDropDownViewResource(R.layout.custom_spinner_dropdown_item);
        mCPU.setAdapter(cpuAdapter);
        mCPU.invalidate();
        int pos = cpuAdapter.getPosition(SpinnerAdapter.getDisplayValue(mCPU, cpu));
        if (pos >= 0) {
            mCPU.setSelection(pos);
        }
    }

    private void populateMachineType(String machineType) {
        ArrayList<String> arrList = ArchDefinitions.getMachineTypeValues(this);

        ArrayAdapter<String> machineTypeAdapter = new ArrayAdapter<>(this, R.layout.custom_spinner_item, arrList);
        machineTypeAdapter.setDropDownViewResource(R.layout.custom_spinner_dropdown_item);
        mMachineType.setAdapter(machineTypeAdapter);

        mMachineType.invalidate();
        int pos = machineTypeAdapter.getPosition(SpinnerAdapter.getDisplayValue(mMachineType, machineType));
        mMachineType.setSelection(Math.max(pos, 0));

    }

    private void populateUI() {
        ArrayList<String> arrList = ArchDefinitions.getUIValues();
        ArrayAdapter<String> uiAdapter = new ArrayAdapter<>(this, R.layout.custom_spinner_item, arrList);
        uiAdapter.setDropDownViewResource(R.layout.custom_spinner_dropdown_item);
        mUI.setAdapter(uiAdapter);
        mUI.invalidate();
    }

    public void populateDiskAdapter(final Spinner spinner, final FileType fileType, final boolean createOption) {
        populateDiskAdapter(spinner, fileType, createOption, null);
    }

    public void populateDiskAdapter(final Spinner spinner, final FileType fileType, final boolean createOption, final String selectedValue) {
        Thread t = new Thread(new Runnable() {
            public void run() {
                ArrayList<String> oldHDs = MachineFilePaths.getRecentFilePaths(fileType);
                final ArrayList<String> arraySpinner = new ArrayList<>();
                final boolean uefiFirmware = fileType == FileType.BIOS_CODE || fileType == FileType.BIOS_VARS;
                arraySpinner.add(uefiFirmware ? getString(R.string.default_option) : getString(R.string.none));
                if (createOption)
                    arraySpinner.add("New");
                arraySpinner.add(getString(R.string.open));
                final int index = arraySpinner.size();
                if (oldHDs != null) {
                    for (String file : oldHDs) {
                        if (file != null && !(uefiFirmware && (Config.NONE.equalsIgnoreCase(file)
                                || Config.DEFAULT.equalsIgnoreCase(file)))) {
                            arraySpinner.add(file);
                        }
                    }
                }
                // Ensure current configured value is always present,
                // even if not in recent files, so the selection can find it
                if (selectedValue != null && !selectedValue.trim().isEmpty()
                        && !arraySpinner.contains(selectedValue)) {
                    arraySpinner.add(selectedValue);
                }
                new Handler(Looper.getMainLooper()).post(new Runnable() {
                    public void run() {
                        SpinnerAdapter adapter = new SpinnerAdapter(QubeActivity.this, R.layout.custom_spinner_item, arraySpinner, index);
                        adapter.setDropDownViewResource(R.layout.custom_spinner_dropdown_item);
                        spinner.setAdapter(adapter);
                        spinner.invalidate();
                        if (selectedValue != null) {
                            int pos = SpinnerAdapter.getPositionFromSpinner(spinner, selectedValue);
                            spinner.setSelection(Math.max(pos, 0));
                        }
                    }
                });
            }
        });
        t.start();
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (ThemeUtils.recreateIfThemeChanged(this, newConfig))
            return;
        invalidateOptionsMenu();
    }

    @Override
    public boolean onPrepareOptionsMenu(Menu menu) {
        menu.clear();
        menu.add(0, HELP, 0, R.string.help).setIcon(R.drawable.help_24px);
        menu.add(0, INSTALL, 0, R.string.InstallRoms).setIcon(R.drawable.archive_24px);
        if(!MachineController.getInstance().isRunning()) {
            menu.add(0, CREATE, 0, R.string.CreateMachine).setIcon(R.drawable.developer_board_24px);
            menu.add(0, RENAME, 0, R.string.renameMachine).setIcon(R.drawable.edit_note_24px);
            menu.add(0, DELETE, 0, R.string.DeleteMachine).setIcon(R.drawable.delete_24px);
        }
        menu.add(0, SETTINGS, 0, R.string.Settings).setIcon(R.drawable.settings_24px);
        menu.add(0, TOOLS, 0, R.string.advancedTools).setIcon(R.drawable.build_24px);
        menu.add(0, VIEWLOG, 0, R.string.ViewLog).setIcon(R.drawable.notes_24px);
        menu.add(0, HELP, 0, R.string.help).setIcon(R.drawable.help_24px);
        menu.add(0, CHANGELOG, 0, R.string.Changelog).setIcon(R.drawable.notes_24px);
        menu.add(0, LICENSE, 0, R.string.License).setIcon(R.drawable.copyright_24px);
        menu.add(0, ABOUT, 0, R.string.About).setIcon(R.drawable.info_24px);
        menu.add(0, QUIT, 0, R.string.Exit).setIcon(R.drawable.power_settings_new_24px);

        for (int i = 0; i < 2; i++) {
            menu.getItem(i).setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM);
        }
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(final MenuItem item) {

        super.onOptionsItemSelected(item);
        if (item.getItemId() == INSTALL) {
            Installer.installFiles(this, true);
        } else if (item.getItemId() == DELETE) {
            promptDeleteMachine();
        } else if (item.getItemId() == CREATE) {
            promptMachineName(this);
        } else if (item.getItemId() == RENAME) {
            promptRenameMachine();
        } else if (item.getItemId() == SETTINGS) {
            showSettings();
        } else if (item.getItemId() == TOOLS) {
            QubeActivityCommon.goToURL(this, Config.toolsLink);
        } else if (item.getItemId() == HELP) {
            Help.showHelp(this);
        } else if (item.getItemId() == VIEWLOG) {
            Logger.viewQubeLog(QubeActivity.this);
        } else if (item.getItemId() == CHANGELOG) {
            QubeActivityCommon.showChangelog(QubeActivity.this);
        } else if (item.getItemId() == LICENSE) {
            promptLicense();
        } else if (item.getItemId() == ABOUT) {
            startActivity(new Intent(this, AboutActivity.class));
        } else if (item.getItemId() == QUIT) {
            exit();
        }
        return true;
    }

    private void showSettings() {
        Intent i = new Intent(this, QubeSettingsManager.class);
        startActivity(i);
    }

    private void promptRenameMachine() {
        Machine machine = getMachine();
        if (machine == null) {
            ToastUtils.toastShort(this, getString(R.string.NoMachineSelected));
            return;
        }
        EditText nameInput = new EditText(this);
        nameInput.setSingleLine(true);
        nameInput.setText(machine.getName());
        nameInput.setSelectAllOnFocus(true);
        int padding = (int) (24 * getResources().getDisplayMetrics().density);
        nameInput.setPadding(padding, padding / 2, padding, padding / 2);
        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.renameMachine)
                .setIcon(R.drawable.edit_note_24px)
                .setView(nameInput)
                .setPositiveButton(R.string.Save, null)
                .setNegativeButton(android.R.string.cancel, null)
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(v -> {
            String newName = nameInput.getText().toString().trim();
            if (newName.isEmpty()) {
                ToastUtils.toastShort(this, getString(R.string.MachineNameCannotBeEmpty));
                return;
            }
            if (!MachineController.getInstance().renameMachine(machine, newName)) {
                ToastUtils.toastShort(this, getString(R.string.VMNameExistsChooseAnother));
                return;
            }
            dialog.dismiss();
            populateMachines(newName);
        }));
        dialog.show();
    }

    public void promptDeleteMachine() {
        if (getMachine() == null) {
            ToastUtils.toastShort(this, getString(R.string.NoMachineSelected));
            return;
        }
        new MaterialAlertDialogBuilder(this).setTitle(getString(R.string.DeleteVM) + ": " + getMachine().getName())
                .setIcon(R.drawable.delete_24px)
                .setMessage(R.string.deleteVMWarning)
                .setPositiveButton(R.string.Yes, new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface dialog, int which) {
                        onDeleteMachine();
                    }
                }).setNegativeButton(R.string.No, new DialogInterface.OnClickListener() {
            public void onClick(DialogInterface dialog, int which) {
            }
        }).show();
    }

    public void onPause() {
        View currentView = getCurrentFocus();
        if (currentView instanceof EditText) {
            currentView.setFocusable(false);
        }
        super.onPause();
    }

    public void onResume() {
        super.onResume();
        new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
            @Override
            public void run() {
                updateValues();
            }
        }, 1000);

    }

    private void updateValues() {
        Thread t = new Thread(new Runnable() {
            public void run() {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        changeStatus(MachineController.getInstance().getCurrStatus());
                        updateRemovableDiskValues();
                        updateSummary();
                    }
                });
            }
        });
        t.start();
    }

    private void updateRemovableDiskValues() {
        if (getMachine() != null) {
            disableRemovableDiskListeners();
            updateDrive(FileType.CDROM, getMachine().getCdImagePath());
            updateDrive(FileType.FDA, getMachine().getFdaImagePath());
            updateDrive(FileType.FDB, getMachine().getFdbImagePath());
            updateDrive(FileType.USB, getMachine().getUsbImagePath());
            enableRemovableDiskListeners();
        }
    }

    public boolean isLandscapeOrientation(Activity activity) {
        return activity.getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE;
    }

    @Override
    public void onMachineStatusChanged(Machine machine, MachineStatus status, Object o) {
        changeStatus(status);
    }

    @Override
    public void onEvent(Machine machine, MachineController.Event event, Object o) {
        switch (event) {
            case MachineCreateFailed:
                if (o instanceof Integer) {
                    ToastUtils.toastShort(QubeActivity.this, getString((int) o));
                } else if (o instanceof String) {
                    ToastUtils.toastShort(QubeActivity.this, (String) o);
                }
                break;
            case MachineCreated:
                machineCreated();
                break;
            case MachineLoaded:
                loadMachine();
                break;
        }
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                updateSummary();
            }
        });
    }


    @Override
    public void onMachineChanged(Machine machine, final MachineProperty property, final Object value) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (property == MachineProperty.UI) {

                    mSoundCard.setEnabled(getMachine().getRenderer() != 1);
                } else if (property == MachineProperty.KEYBOARD) {
                    // changed from the QGE dialog
                    SpinnerAdapter.setDiskAdapterValue(mKeyboard, getMachine().getKeyboard());
                }
                updateSummary();
            }
        });

    }

    public void notifyFieldChange(MachineProperty property, Object value) {
        if (viewListener != null)
            viewListener.onFieldChange(property, value);
    }

    private void vibrateTick() {
        android.os.Vibrator vibrator = getSystemService(android.os.Vibrator.class);
        if (vibrator != null && vibrator.hasVibrator()) {
            vibrator.vibrate(android.os.VibrationEffect.createPredefined(
                    android.os.VibrationEffect.EFFECT_CLICK));
        }
    }

    public void notifyAction(MachineAction action, Object value) {
        if (viewListener != null)
            viewListener.onAction(action, value);
    }

    //check permissions before start
    private void checkStoragePermission() {
        runOnUiThread(() -> {
            if (!Environment.isExternalStorageManager()) {
                new MaterialAlertDialogBuilder(this)
                    .setTitle(R.string.WriteAccess)
                    .setIcon(R.drawable.folder_24px)
                    .setMessage(R.string.FullAccessWarning)
                    .setCancelable(false)
                    .setPositiveButton(R.string.OkIUnderstand, (dialog, which) -> {
                        Intent intent = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION);
                        intent.setData(Uri.parse("package:" + getPackageName()));
                        startActivity(intent);
                    })
                    .show();
            }
        });
    }

    static class DiskInfo {
        public MaterialSwitch enableCheckBox;
        public Spinner spinner;
        public MachineProperty colName;

        public DiskInfo(Spinner spinner, MaterialSwitch enableCheckbox, MachineProperty dbColName) {
            this.spinner = spinner;
            this.enableCheckBox = enableCheckbox;
            this.colName = dbColName;
        }
    }

}

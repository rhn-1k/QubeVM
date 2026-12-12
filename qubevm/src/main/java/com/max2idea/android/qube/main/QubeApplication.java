/*
Copyright (C) Max Kastanas 2012
Copyright (C) Rhn 2026
 */
package com.max2idea.android.qube.main;

import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Environment;
import android.util.Log;
import com.google.android.material.color.DynamicColors;
import com.max2idea.android.qube.files.FileUtils;
import com.max2idea.android.qube.machine.Dispatcher;
import com.max2idea.android.qube.machine.FavOpenHelper;
import com.max2idea.android.qube.machine.Machine;
import com.max2idea.android.qube.machine.MachineController;
import com.max2idea.android.qube.machine.MachineOpenHelper;
import com.max2idea.android.qube.toast.ToastUtils;
import java.io.File;

public class QubeApplication extends Application {
    private static final String TAG = "QubeApplication";
    public static Config.Arch arch = Machine.DefaultArchType;
    private static Context instance;
    private static String qemuVersionString;
    private static int qemuVersion;
    private static String qubeVersionString;
    private static int qubeVersion;
    private static boolean libLoaded;

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        DynamicColors.applyToActivitiesIfAvailable(this);
        try {
            Class.forName("android.os.AsyncTask");
        } catch (Throwable ignored) {
            // ignored
        }
        MachineOpenHelper.initialize(this);
        FavOpenHelper.initialize(this);
        setupFolders();
        // load native libs early only in the vm process
        if (isVmProcess()) {
            checkAndLoadLibs();
        }
    }

    private void setupFolders() {
        Config.storagedir = Environment.getExternalStorageDirectory().toString();
        File folder = new File(getTmpFolder());
        if (!folder.exists() && !folder.mkdirs()) {
            Log.e(TAG, "Could not create temp folder: " + folder.getPath());
        }
    }

    public static Context getInstance() {
        if (instance == null) {
            throw new IllegalStateException("QubeApplication has not been created yet");
        }
        return instance;
    }

    public static void setupEnv(Context context) {
        try {
            // use the app package name instead of the java class package
            PackageInfo packageInfo = context.getPackageManager().getPackageInfo(
                    context.getPackageName(), PackageManager.GET_META_DATA);
            qubeVersion = getPackageVersionCode(packageInfo);
            qubeVersionString = packageInfo.versionName;
            Log.d(TAG, "QubeVM Version: " + qubeVersion);
            Log.d(TAG, "QubeVM Version Code: " + qubeVersionString);

            qemuVersionString = FileUtils.LoadFile(context, "QEMU_VERSION", false);
            if (qemuVersionString == null) {
                throw new IllegalStateException("QEMU_VERSION is missing");
            }
            String[] parts = qemuVersionString.trim().split("\\.");
            qemuVersion = Integer.parseInt(parts[0]) * 10000
                    + Integer.parseInt(parts[1]) * 100
                    + Integer.parseInt(parts[2]);
            Log.d(TAG, "Qemu Version: " + qemuVersionString);
            Log.d(TAG, "Qemu Version Number: " + qemuVersion);
        } catch (Exception ex) {
            ex.printStackTrace();
            ToastUtils.toastShort(context, "Could not load version information: " + ex);
        }
    }

    // check if running in the vm process
    public static boolean isVmProcess() {
        String processName = getProcessName();
        return processName != null && processName.endsWith(":vm");
    }

    // load native libs early according to config flags
    public static void checkAndLoadLibs() {
        if (Config.loadNativeLibsEarly) {
            if (Config.loadNativeLibsMainThread) {
                setupNativeLibs();
            } else {
                setupNativeLibsAsync();
            }
        }
    }

    // load native libs off the main thread when configured
    public static void setupNativeLibsAsync() {
        Thread thread = new Thread(new Runnable() {
            public void run() {
                setupNativeLibs();
            }
        });
        thread.setPriority(Thread.MIN_PRIORITY);
        thread.start();
    }

    // initialize arch, env, native libs, and machine in the vm process
    public static void initVmProcess(Context context, Intent intent) {
        if (intent == null) {
            return;
        }
        String archName = intent.getStringExtra(Config.EXTRA_ARCH);
        if (archName != null) {
            arch = Config.Arch.valueOf(archName);
        }
        if (qemuVersion == 0) {
            setupEnv(context);
        }
        applyArchQuirks();
        if (!Config.loadNativeLibsEarly && Config.loadNativeLibsMainThread) {
            setupNativeLibs();
        }
        if (MachineController.getInstance().getMachine() == null) {
            String machineName = intent.getStringExtra(Config.EXTRA_MACHINE_NAME);
            if (machineName != null) {
                MachineController.getInstance().setStoredMachine(machineName);
            }
        }
    }

    //XXX: this needs to be called from the main thread otherwise
    //  qemu crashes when it is started later
    public static synchronized void setupNativeLibs() {
        if (libLoaded) {
            return;
        }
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
        switch (arch) {
            case x86_64:
                System.loadLibrary("qemu-system-x86_64");
                break;
            case aarch64:
                System.loadLibrary("qemu-system-aarch64");
                break;
            case ppc64:
                System.loadLibrary("qemu-system-ppc64");
                break;
            case sparc:
                System.loadLibrary("qemu-system-sparc");
                break;
            case m68k:
                System.loadLibrary("qemu-system-m68k");
                break;
            default:
                throw new IllegalStateException("Unsupported guest architecture: " + arch);
        }
        libLoaded = true;
    }

    public static boolean isHostX86_64() {
        return contains(Build.SUPPORTED_64_BIT_ABIS, "x86_64");
    }

    public static boolean isHostArmv8() {
        return contains(Build.SUPPORTED_64_BIT_ABIS, "arm64-v8a");
    }

    public static boolean isX86Arch() {
        return arch == Config.Arch.x86 || arch == Config.Arch.x86_64;
    }

    public static void applyArchQuirks() {
        Config.enableKVM = false;
        Config.enableMTTCG = true;
        Config.enableQGESound = true;
        Config.enableEmulatedFloppy = true;
        switch (arch) {
            case x86_64:
                Config.enableKVM = isHostX86_64();
                break;
            case aarch64:
                Config.enableKVM = isHostArmv8();
                Config.enableEmulatedFloppy = false;
                break;
            case sparc:
                // XXX: sparc emulators are not mttcg capable (yet)
                // XXX: audio isn't available in sparc arch (yet)
                Config.enableMTTCG = false;
                Config.enableQGESound = false;
                break;
            case m68k:
                // XXX: m68k emulators are not mttcg capable (yet)
                // XXX: it looks like audio isn't stable for m68k
                Config.enableMTTCG = false;
                Config.enableQGESound = false;
                break;
        }
    }

    private static boolean contains(String[] values, String target) {
        if (values == null) {
            return false;
        }
        for (String value : values) {
            if (target.equals(value)) {
                return true;
            }
        }
        return false;
    }

    public static ViewListener getViewListener() {
        return Dispatcher.getInstance();
    }

    public static String getBasefileDir() {
        return getInstance().getCacheDir() + "/qube/";
    }

    public static String getTmpFolder() {
        return getBasefileDir() + "var/tmp";
    }

    public static String getMachineDir() {
        return getBasefileDir() + Config.machineFolder + getArchMachineSubfolder();
    }

    private static String getArchMachineSubfolder() {
        switch (arch) {
            case aarch64:
                return "other/arm_machines/";
            case ppc64:
                return "other/ppc_machines/";
            case sparc:
                return "other/sparc_machines/";
            case m68k:
                return "other/m68k_machines/";
            default:
                return "";
        }
    }

    public static String getLocalQMPSocketPath() {
        return getInstance().getCacheDir() + "/qmpsocket";
    }

    public static String getLocalSerialSocketPath(String portId) {
        return getInstance().getCacheDir() + "/serial_" + portId + ".sock";
    }

    public static String getQemuVersionString() {
        return qemuVersionString;
    }

    public static int getQemuVersion() {
        return qemuVersion;
    }

    public static String getQubeVersionString() {
        return qubeVersionString;
    }

    public static int getQubeVersion() {
        return qubeVersion;
    }

    private static int getPackageVersionCode(PackageInfo packageInfo) {
        return (int) packageInfo.getLongVersionCode();
    }
}

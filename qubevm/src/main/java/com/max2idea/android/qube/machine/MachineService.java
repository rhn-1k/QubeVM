/*
Copyright (C) Max Kastanas 2012
Copyright (C) Rhn 2026
 */
package com.max2idea.android.qube.machine;

import android.app.ActivityManager;
import android.app.Activity;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.wifi.WifiManager;
import android.net.wifi.WifiManager.WifiLock;
import android.os.IBinder;
import android.os.PowerManager;
import android.os.PowerManager.WakeLock;
import android.util.Log;

import java.util.List;

import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

import com.qube.emu.lib.R;
import com.max2idea.android.qube.files.FileUtils;
import com.max2idea.android.qube.keyboard.KeyboardUtils;
import com.max2idea.android.qube.log.Logger;
import com.max2idea.android.qube.main.Config;
import com.max2idea.android.qube.main.QubeApplication;
import com.max2idea.android.qube.main.QubeQGEActivity;
import com.max2idea.android.qube.main.QubeSettingsManager;
import com.max2idea.android.qube.network.NetworkUtils;
import com.max2idea.android.qube.toast.ToastUtils;

/** MachineService is responsible only for owning and starting the thread that executes the jni part
 * This implementation is needed for Android to make sure that the process is started from a
 * foreground service so it will remain alive but with its thread running in the background.
 * All other communications with the native process will happen via MachineController -> MachineExecutor.
  */
public class MachineService extends Service {
    public static final int notifID = 1000;
    private static final String TAG = "MachineService";
    private static MachineService service;
    public Thread qubeThread;
    private NotificationCompat.Builder builder;
    private Notification mNotification;
    private WifiLock mWifiLock;
    private WakeLock mWakeLock;

    // reply to main ui status queries while the vm is running
    private final BroadcastReceiver statusQueryReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (qubeThread != null && MachineController.getInstance().getMachine() != null) {
                setResultCode(Activity.RESULT_OK);
                sendVmStartedBroadcast();
            }
        }
    };

    // check if the vm process is alive
    public static boolean isProcessRunning(Context context) {
        ActivityManager am = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
        if (am == null) {
            return false;
        }
        String vmProcess = context.getPackageName() + ":vm";
        List<ActivityManager.RunningAppProcessInfo> procs = am.getRunningAppProcesses();
        if (procs == null) {
            return false;
        }
        for (ActivityManager.RunningAppProcessInfo proc : procs) {
            if (vmProcess.equals(proc.processName)) {
                return true;
            }
        }
        return false;
    }

    public static MachineService getService() {
        return service;
    }

    @Override
    public void onCreate() {
        Log.d(TAG, "Creating Service");
        service = this;
        ContextCompat.registerReceiver(this, statusQueryReceiver,
                new IntentFilter(Config.ACTION_QUERY_STATUS), ContextCompat.RECEIVER_NOT_EXPORTED);
    }

    @Override
    public IBinder onBind(Intent arg0) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null || intent.getAction() == null)
            return START_NOT_STICKY;
        final String action = intent.getAction();

        // handle stop and reset forwarded from the main process
        if (Config.ACTION_STOP.equals(action)) {
            MachineController.getInstance().stopvm();
            return START_NOT_STICKY;
        }

        if (Config.ACTION_RESET.equals(action)) {
            MachineController.getInstance().restartvm();
            return START_NOT_STICKY;
        }

        // handle keyboard layout changes forwarded from the main process
        if (Config.ACTION_SET_KEYBOARD.equals(action)) {
            setKeyboardLayout(intent.getStringExtra(Config.EXTRA_KEYBOARD));
            return START_NOT_STICKY;
        }

        if (qubeThread != null)
            return START_NOT_STICKY;

        if (Config.ACTION_START.equals(action)) {
            QubeApplication.initVmProcess(this, intent);
            if (MachineController.getInstance().getMachine() == null)
                return START_NOT_STICKY;

            String text = MachineController.getInstance().getMachine().getName() + ": VM Running";
            if (MachineController.getInstance().isVNCEnabled()) {
                text += " - " + service.getString(R.string.vncServer);
                text += ": " + NetworkUtils.getVNCAddress(service) + ":" + Config.defaultVNCPort;
            }
            // we need to start the service in the foreground
            setUpAsForeground(text);

            // start logging
            if (!QubeSettingsManager.getDisableLogging(this)) {
                Logger.refreshLogFile();
                FileUtils.startLogging();
            }

            // start the thread in the background
            ThreadGroup group = new ThreadGroup("threadGroup");
            qubeThread = new Thread(group, new Runnable() {
                public void run() {
                    // load native libs on worker thread when main thread loading is off
                    if (!Config.loadNativeLibsEarly && !Config.loadNativeLibsMainThread) {
                        QubeApplication.setupNativeLibs();
                    }
                    startVM();
                }
            }, "QubeThread");
            if (MachineController.getInstance().getMachine().getPrio() == 1)
                qubeThread.setPriority(Thread.MAX_PRIORITY);
            qubeThread.start();
        }

        // Don't restart if killed
        return START_NOT_STICKY;
    }

    private void setKeyboardLayout(String layout) {
        if (qubeThread == null || layout == null)
            return;
        MachineController controller = MachineController.getInstance();
        Machine machine = controller.getMachine();
        // keep this process copy in sync for the layout dialog
        machine.setKeyboard(layout);
        // vnc and nographic don't use qge input, so the saved layout applies on the next vm boot
        if (controller.isVNCEnabled() || Machine.isNoGraphic(machine.getVga()))
            return;
        KeyboardUtils.setRunningLayout(this, layout);
    }

    private void startVM() {
        //XXX: wait till logging starts capturing
        try {
            Thread.sleep(1000);
        } catch (InterruptedException e) {
            e.printStackTrace();
        }

        QubeApplication.setupEnv(this);
        Log.d(TAG, "Starting VM: " + MachineController.getInstance().getMachine().getName());
        setupLocks();

        // notify we started
        MachineController.getInstance().onServiceStarted();
        sendVmStartedBroadcast();

        String res = MachineController.getInstance().start();

        //set the exit code
        // TODO: create int return codes instead of strings
        int exitCode = Config.EXIT_UNKNOWN;
        if (res != null) {
            if (!res.equals("VM shutdown")) {
                Log.e(TAG, res);
            } else {
                Log.d(TAG, res);
                exitCode = Config.EXIT_SUCCESS;
            }
            // wait for the toast to be queued, killProcess below would kill it
            ToastUtils.toastLongSync(service, res);
        }

        // notify listeners in this process and the main UI
        MachineController.getInstance().onServiceStopped();

        cleanUp();
        stopService();
        // include exit code so the main process shows the log dialog on failure
        Intent stopIntent = new Intent(Config.ACTION_VM_STOPPED);
        stopIntent.setPackage(getPackageName());
        stopIntent.putExtra(Config.EXTRA_EXIT_CODE, exitCode);
        sendBroadcast(stopIntent);

        // wait for the display activity to finish so android returns
        // to the main ui instead of backgrounding when something went wrong
        if (QubeQGEActivity.active) {
            try {
                Thread.sleep(300);
            } catch (InterruptedException ignored) {
            }
        }

        Log.d(TAG, "Exiting Qube");
        // stop logcat before killing the vm process so the file flushes cleanly
        FileUtils.stopLogging();
        //XXX: We kill the process here to force unload the native libs
        // without triggering libc exit crashes
        android.os.Process.killProcess(android.os.Process.myPid());

    }


    private void sendVmStartedBroadcast() {
        Intent intent = new Intent(Config.ACTION_VM_STARTED);
        intent.setPackage(getPackageName());
        Machine machine = MachineController.getInstance().getMachine();
        if (machine != null) {
            intent.putExtra(Config.EXTRA_MACHINE_NAME, machine.getName());
        }
        sendBroadcast(intent);
    }

    public void cleanUp() {
        //XXX flush and close all file descriptors if we haven't already
        FileUtils.close_fds();
    }

    private void setUpAsForeground(String text) {
        if (MachineController.getInstance().getMachine() == null) {
            Log.w(TAG, "No Machine selected");
            return;
        }
        // fall back to launcher activity when started directly in the vm process
        Intent intent;
        if (Config.clientClass != null) {
            intent = new Intent(service.getApplicationContext(), Config.clientClass);
        } else {
            intent = service.getApplicationContext().getPackageManager().getLaunchIntentForPackage(service.getPackageName());
        }
        int pendingIntentFlags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        PendingIntent pi = PendingIntent.getActivity(service.getApplicationContext(), 0, intent,
                pendingIntentFlags);
        NotificationChannel chan = new NotificationChannel(Config.notificationChannelID, Config.notificationChannelName, NotificationManager.IMPORTANCE_NONE);
        NotificationManager notifService = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        notifService.createNotificationChannel(chan);
        builder = new NotificationCompat.Builder(service, Config.notificationChannelID);
        mNotification = builder.setContentIntent(pi).setContentTitle(service.getString(R.string.app_name)).setContentText(text)
                .setSmallIcon(R.drawable.qube).build();
        mNotification.tickerText = text;
        mNotification.flags |= Notification.FLAG_ONGOING_EVENT;
        service.startForeground(notifID, mNotification);
    }

    public void updateServiceNotification(String text) {
        if (builder != null) {
            builder.setContentText(text);
            mNotification = builder.build();
            NotificationManager mNotificationManager = (NotificationManager)
                    service.getApplicationContext().getSystemService(Context.NOTIFICATION_SERVICE);
            mNotificationManager.notify(notifID, mNotification);
        }
    }

    private void setupLocks() {
        WifiManager wm = (WifiManager) service.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
        mWifiLock = wm.createWifiLock(WifiManager.WIFI_MODE_FULL_LOW_LATENCY, Config.wifiLockTag);
        mWifiLock.setReferenceCounted(false);

        PowerManager pm = (PowerManager) service.getApplicationContext().getSystemService(Context.POWER_SERVICE);
        mWakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, Config.wakeLockTag);
        mWakeLock.setReferenceCounted(false);
    }

    public void onDestroy() {
        Log.d(TAG, "Service destroyed");
        unregisterReceiver(statusQueryReceiver);
        super.onDestroy();
    }

    private void releaseLocks() {
        if (mWifiLock != null && mWifiLock.isHeld()) {
            Log.d(TAG, "Release Wifi lock...");
            mWifiLock.release();
        }

        if (mWakeLock != null && mWakeLock.isHeld()) {
            Log.d(TAG, "Release Wake lock...");
            mWakeLock.release();
        }
    }

    private void stopService() {
        releaseLocks();
        if (service != null) {
            service.stopForeground(Service.STOP_FOREGROUND_REMOVE);
            service.stopSelf();
        }
    }

}

/*
Copyright (C) Max Kastanas 2012
Copyright (C) Rhn 2026
 */
package com.max2idea.android.qube.install;

import android.app.Activity;
import android.content.Context;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.loadingindicator.LoadingIndicator;
import com.qube.emu.lib.R;
import com.max2idea.android.qube.files.FileInstaller;
import com.max2idea.android.qube.toast.ToastUtils;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.concurrent.Executors;

public class Installer {
    private static final String TAG = "Installer";

    private boolean force;
    private Activity activity;
    private androidx.appcompat.app.AlertDialog progDialog;
    private Runnable onDone;

    private Installer(Activity activity, boolean force, Runnable onDone) {
        this.activity = activity;
        this.force = force;
        this.onDone = onDone;
    }

    public static String[] getAttrs(Context context, int res) {
        StringBuilder stringBuilder = new StringBuilder();
        try {
            InputStream stream = context.getResources().openRawResource(res);
            byte[] buff = new byte[32768];
            int bytesRead = 0;
            while ((bytesRead = stream.read(buff, 0, buff.length)) > 0) {
                stringBuilder.append(new String(buff, 0, bytesRead));
            }
        } catch(Exception ex) {
            ToastUtils.toastShort(context, context.getString(R.string.CouldNotOpenRawFile) +": " + ex);
        }
        String fileContents = stringBuilder.toString();
        return fileContents.split("\\r\\n|\\n");
    }

    public static void installFiles(Activity activity, boolean force) {
        installFiles(activity, force, null);
    }

    // onDone runs on the UI thread after the progress dialog is dismissed
    public static void installFiles(Activity activity, boolean force, Runnable onDone) {
        Installer installer = new Installer(activity, force, onDone);
        installer.start();
    }

    private void start() {
        activity.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                int pad = (int) (24 * activity.getResources().getDisplayMetrics().density);

                LoadingIndicator progressIndicator = new LoadingIndicator(activity);

                TextView messageView = new TextView(activity);
                messageView.setText(activity.getString(R.string.InstallingBIOS));
                messageView.setPadding(pad, 0, 0, 0);

                LinearLayout layout = new LinearLayout(activity);
                layout.setOrientation(LinearLayout.HORIZONTAL);
                layout.setPadding(pad, pad, pad, pad);
                layout.setGravity(android.view.Gravity.CENTER_VERTICAL);
                layout.addView(progressIndicator);
                layout.addView(messageView);

                progDialog = new MaterialAlertDialogBuilder(activity)
                        .setTitle(activity.getString(R.string.PleaseWait))
                        .setView(layout)
                        .setCancelable(false)
                        .show();
            }
        });
        Executors.newSingleThreadExecutor().execute(() -> {
            FileInstaller.installFiles(activity, force);
            activity.runOnUiThread(() -> {
                ToastUtils.toastShort(activity, activity.getString(R.string.BIOSKeymapInstalled));
                if (progDialog != null && progDialog.isShowing())
                    progDialog.dismiss();
                if (onDone != null && !activity.isFinishing() && !activity.isDestroyed())
                    onDone.run();
            });
        });
    }
}

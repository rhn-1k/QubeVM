/*
Copyright (C) Max Kastanas 2012
Copyright (C) Rhn 2026
 */
package com.max2idea.android.qube.main;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.qube.emu.lib.R;
import com.max2idea.android.qube.files.FileUtils;
import com.max2idea.android.qube.machine.Machine;
import com.max2idea.android.qube.machine.MachineAction;
import com.max2idea.android.qube.network.NetworkUtils;

import java.io.IOException;
import java.util.ArrayList;

public final class QubeActivityCommon {
    private QubeActivityCommon() {
    }

    public static void promptStopVM(final Activity activity, final ViewListener viewListener) {
        activity.runOnUiThread(() -> new MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.ShutdownVM)
                .setIcon(R.drawable.power_settings_new_24px)
                .setMessage(R.string.ShutdownVMWarning)
                .setPositiveButton(android.R.string.ok,
                        (dialog, which) -> viewListener.onAction(MachineAction.STOP_VM, null))
                .setNegativeButton(android.R.string.cancel, null)
                .show());
    }

    public static void promptResetVM(final Activity activity, final ViewListener viewListener) {
        activity.runOnUiThread(() -> new MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.ResetVM)
                .setIcon(R.drawable.refresh_24px)
                .setMessage(R.string.ResetVMWarning)
                .setPositiveButton(R.string.Yes,
                        (dialog, which) -> viewListener.onAction(MachineAction.RESET_VM, null))
                .setNegativeButton(R.string.No, null)
                .show());
    }

    public static void promptVNCServer(final Context context, final String msg,
                                       final ViewListener viewListener) {
        new Handler(Looper.getMainLooper()).post(() -> new MaterialAlertDialogBuilder(context)
                .setTitle(context.getString(R.string.vncServer))
                .setIcon(R.drawable.cast_24px)
                .setMessage(context.getString(R.string.vncServer) + ": "
                        + NetworkUtils.getVNCAddress(context) + ":" + Config.defaultVNCPort
                        + "\n\n" + (msg == null ? "" : msg))
                .setPositiveButton(android.R.string.ok,
                        (dialog, which) -> viewListener.onAction(MachineAction.START_VM, null))
                .setNegativeButton(R.string.Cancel, null)
                .show());
    }

    public static void promptLicense(final Activity activity, final String title, final String body) {
        activity.runOnUiThread(() -> {
            TextView textView = new TextView(activity);
            textView.setText(body == null ? "" : body);
            textView.setTextSize(10f);
            textView.setPadding(20, 20, 20, 20);
            ScrollView scrollView = new ScrollView(activity);
            scrollView.addView(textView);
            new MaterialAlertDialogBuilder(activity)
                    .setTitle(title)
                    .setIcon(R.drawable.copyright_24px)
                    .setView(scrollView)
                    .setPositiveButton(android.R.string.ok, null)
                    .show();
        });
    }

    public static void goToURL(Context context, String url) {
        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setData(Uri.parse(url));
        context.startActivity(intent);
    }

    public static void promptMachinesImported(final Activity activity, final ArrayList<Machine> machines) {
        activity.runOnUiThread(() -> new MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.ImportMachines)
                .setIcon(R.drawable.folder_24px)
                .setMessage(activity.getString(R.string.machinesImported)
                        + ": " + machines.size() + "\n" + activity.getString(R.string.reassignDiskFilesInstructions))
                .setPositiveButton(android.R.string.ok, null)
                .show());
    }

    public static void showChangelog(final Activity activity) {
        try {
            TextView textView = new TextView(activity);
            textView.setPadding(20, 20, 20, 20);
            textView.setText(FileUtils.LoadFile(activity, "CHANGELOG", false));
            ScrollView scrollView = new ScrollView(activity);
            scrollView.addView(textView);
            androidx.appcompat.app.AlertDialog alertDialog = new MaterialAlertDialogBuilder(activity)
                    .setTitle(activity.getString(R.string.CHANGELOG))
                    .setIcon(R.drawable.notes_24px)
                    .setView(scrollView)
                    .setPositiveButton(android.R.string.ok, null)
                    .create();
            alertDialog.setCanceledOnTouchOutside(false);
            alertDialog.show();
        } catch (IOException ex) {
            ex.printStackTrace();
        }
    }

}

/*
Copyright (C) Max Kastanas 2012
Copyright (C) Rhn 2026
 */
package com.max2idea.android.qube.toast;

import android.app.Activity;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;

import java.util.concurrent.CountDownLatch;

/** ToastUtils offers wrappers for showing toast notifications
 *
 */
public class ToastUtils {
    private static final String TAG = "ToastUtils";

    public static void toastLong(final Context activity, final String msg) {
        toastLong(activity, Gravity.CENTER, msg);
    }

    public static void toastLong(final Context activity, final int gravity, final String msg) {
        new Handler(Looper.getMainLooper()).post(new Runnable() {
            @Override
            public void run() {
                android.widget.Toast.makeText(activity, msg, android.widget.Toast.LENGTH_LONG).show();
            }
        });
    }

    // Blocks until the toast is handed to the system, use before System.exit
    public static void toastLongSync(final Context context, final String msg) {
        final CountDownLatch shown = new CountDownLatch(1);
        new Handler(Looper.getMainLooper()).post(() -> {
            android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_LONG).show();
            shown.countDown();
        });
        try {
            shown.await();
        } catch (InterruptedException ignored) {
        }
    }

    public static void toastShortTop(final Activity activity, final String msg) {
        toast(activity, msg, Gravity.TOP | Gravity.CENTER, android.widget.Toast.LENGTH_SHORT);
    }

    public static void toast(final Context context, final String msg, final int gravity, final int length) {
        new Handler(Looper.getMainLooper()).post(new Runnable() {
            @Override
            public void run() {
                if (context instanceof Activity && ((Activity) context).isFinishing()) {
                    return;
                }
                android.widget.Toast.makeText(context, msg, length).show();
            }
        });
    }

    public static void toastShort(final Context context, final String msg) {
        toast(context, msg, Gravity.CENTER, android.widget.Toast.LENGTH_SHORT);
    }
}

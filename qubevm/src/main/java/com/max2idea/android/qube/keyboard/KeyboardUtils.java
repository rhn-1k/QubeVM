/*
Copyright (C) Max Kastanas 2012
Copyright (C) Rhn 2026
 */
package com.max2idea.android.qube.keyboard;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.view.inputmethod.InputMethodManager;

import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.max2idea.android.qube.jni.QubeInput;
import com.max2idea.android.qube.machine.MachineService;
import com.max2idea.android.qube.main.Config;
import com.max2idea.android.qube.main.QubeActivity;
import com.max2idea.android.qube.main.QubeApplication;
import com.max2idea.android.qube.toast.ToastUtils;
import com.qube.emu.lib.R;

public class KeyboardUtils {
    private static final String TAG = "KeyboardUtils";

    public static boolean showKeyboard(Activity activity, boolean toggle, View view) {
        InputMethodManager inputMgr = (InputMethodManager) activity.getSystemService(Context.INPUT_METHOD_SERVICE);
        if (toggle || !Config.enableToggleKeyboard) {
            if (view != null) {
                view.requestFocus();
                inputMgr.showSoftInput(view, 0);
            }
        } else {
            if (view != null) {
                inputMgr.hideSoftInputFromWindow(view.getWindowToken(), 0);
            }
        }
        return !toggle;
    }

    public static void hideKeyboard(Activity activity, View view) {
        InputMethodManager inputMgr = (InputMethodManager) activity.getSystemService(Context.INPUT_METHOD_SERVICE);
        if (view != null) {
            inputMgr.hideSoftInputFromWindow(view.getWindowToken(), 0);
        }
    }

    // Don't keep focus after the IME is dismissed so text input doesn't stay active
    public static void clearImeFocus(View windowRoot, View focusTarget) {
        if (windowRoot == null || focusTarget == null)
            return;
        boolean[] imeShown = {false};
        ViewCompat.setOnApplyWindowInsetsListener(windowRoot, (v, insets) -> {
            boolean visible = insets.isVisible(WindowInsetsCompat.Type.ime());
            if (imeShown[0] && !visible)
                focusTarget.requestFocus();
            imeShown[0] = visible;
            return ViewCompat.onApplyWindowInsets(v, insets);
        });
    }

    // takes the BQL so it stays off the UI thread
    public static void setRunningLayout(final Context context, final String layout) {
        // qemu only lives in the vm process, so forward the change from the main ui
        if (!QubeApplication.isVmProcess()) {
            Intent intent = new Intent(Config.ACTION_SET_KEYBOARD, null, context, MachineService.class);
            intent.putExtra(Config.EXTRA_KEYBOARD, layout);
            context.startService(intent);
            return;
        }
        new Thread(() -> {
            if (!QubeInput.nativeSetKeyboardLayout(layout))
                ToastUtils.toastLong(context, context.getString(R.string.Error) + ": " + layout);
        }).start();
    }
}

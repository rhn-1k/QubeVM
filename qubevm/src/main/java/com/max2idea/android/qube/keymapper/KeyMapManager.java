/*
Copyright (C) Max Kastanas 2012
Copyright (C) Rhn 2026
 */
package com.max2idea.android.qube.keymapper;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.max2idea.android.qube.main.QubeSettingsManager;
import com.max2idea.android.qube.toast.ToastUtils;
import com.qube.emu.lib.R;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** Manages loading, editing, storing, and viewing the keymapper layouts
 *
 */
public class KeyMapManager {
    private final Activity activity;
    private final List<KeyMapper> profiles = new ArrayList<>();
    public FrameLayout mapperOverlay;
    public KeySurfaceView keySurfaceView;
    public KeyMapper activeMapper;
    private boolean overlayAllowed = true;
    private final Handler repeatHandler = new Handler(Looper.getMainLooper());
    private final HashMap<Integer, Runnable> autoRepeats = new HashMap<>();

    OnSendKeyEventListener sendKeyEventListener = null;
    OnSendMouseEventListener sendMouseEventListener = null;
    OnUnhandledTouchEventListener unhandledTouchEventListener = null;

    public KeyMapManager(Activity activity) {
        this.activity = activity;
        mapperOverlay = activity.findViewById(R.id.mapperOverlay);
        if (mapperOverlay != null) {
            mapperOverlay.setVisibility(View.GONE);
            keySurfaceView = new KeySurfaceView(activity, this);
            FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT);
            mapperOverlay.addView(keySurfaceView, params);
        }
        reloadProfiles();
    }

    public void release() {
        if (keySurfaceView != null) {
            keySurfaceView.releaseAll();
        }
        releaseAutoRepeats();
    }

    public static List<KeyMapper> loadProfiles(Context context) {
        List<KeyMapper> list = new ArrayList<>();
        String json = QubeSettingsManager.getKeyMapperProfilesJson(context);
        if (json == null || json.isEmpty())
            return list;
        try {
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                list.add(KeyMapper.fromJson(arr.getJSONObject(i)));
            }
        } catch (JSONException e) {
            e.printStackTrace();
        }
        Collections.sort(list, (a, b) -> a.name.compareToIgnoreCase(b.name));
        return list;
    }

    public static void saveProfiles(Context context, List<KeyMapper> list) {
        JSONArray arr = new JSONArray();
        for (KeyMapper mapper : list) {
            try {
                arr.put(mapper.toJson());
            } catch (JSONException e) {
                e.printStackTrace();
            }
        }
        QubeSettingsManager.setKeyMapperProfilesJson(context, arr.toString());
    }

    public void reloadProfiles() {
        profiles.clear();
        profiles.addAll(loadProfiles(activity));
        String activeName = QubeSettingsManager.getKeyMapperActiveProfile(activity);
        if (activeName != null && !activeName.isEmpty()) {
            KeyMapper matched = findByName(activeName);
            if (matched != null) {
                applyProfile(matched, false);
                return;
            }
        }
        hideOverlay();
    }

    private KeyMapper findByName(String name) {
        for (KeyMapper mapper : profiles) {
            if (name.equals(mapper.name))
                return mapper;
        }
        return null;
    }

    public void applyProfile(KeyMapper mapper, boolean showToast) {
        activeMapper = mapper;
        if (keySurfaceView != null) {
            keySurfaceView.setKeyMapper(mapper);
        }
        releaseAutoRepeats();
        if (mapperOverlay != null) {
            if (overlayAllowed) {
                mapperOverlay.setVisibility(View.VISIBLE);
            } else {
                mapperOverlay.setVisibility(View.GONE);
            }
        }
        QubeSettingsManager.setKeyMapperActiveProfile(activity, mapper.name);
        if (showToast) {
            ToastUtils.toastShort(activity, activity.getString(R.string.UsingKeyMapper) + " " + mapper.name);
        }
    }

    public void hideOverlay() {
        activeMapper = null;
        if (keySurfaceView != null) {
            keySurfaceView.setKeyMapper(null);
        }
        releaseAutoRepeats();
        if (mapperOverlay != null) {
            mapperOverlay.setVisibility(View.GONE);
        }
    }

    // hides overlay without clearing the active profile (e.g. in portrait)
    public void setOverlayAllowed(boolean allowed) {
        overlayAllowed = allowed;
        if (mapperOverlay == null) {
            return;
        }
        if (allowed && activeMapper != null) {
            mapperOverlay.setVisibility(View.VISIBLE);
        } else {
            release();
            mapperOverlay.setVisibility(View.GONE);
        }
    }

    // Shows a quick chooser to activate a profile, hide the overlay or open the grid editor
    public void showProfileDialog() {
        reloadProfiles();
        String[] labels = new String[profiles.size() + 1];
        labels[0] = activity.getString(R.string.none);
        int checked = 0;
        for (int i = 0; i < profiles.size(); i++) {
            labels[i + 1] = profiles.get(i).name;
            if (activeMapper != null && profiles.get(i).name.equals(activeMapper.name)) {
                checked = i + 1;
            }
        }
        new MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.KeyMapper)
                .setIcon(R.drawable.keyboard_24px)
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    if (which == 0) {
                        hideOverlay();
                        QubeSettingsManager.setKeyMapperActiveProfile(activity, "");
                    } else {
                        applyProfile(profiles.get(which - 1), true);
                    }
                    dialog.dismiss();
                })
                .setPositiveButton(R.string.EditKeyMapper, (dialog, which) -> {
                    activity.startActivity(new Intent(activity, KeyMapperEditorActivity.class));
                })
                .setNegativeButton(R.string.Cancel, null)
                .show();
    }

    // Exports a single profile as JSON to the user-selected SAF destination Uri
    public static boolean exportProfile(Context context, KeyMapper mapper, Uri destinationUri) {
        try (OutputStream out = context.getContentResolver().openOutputStream(destinationUri)) {
            if (out == null)
                return false;
            String json = mapper.toJson().toString(2);
            out.write(json.getBytes(StandardCharsets.UTF_8));
            out.flush();
            return true;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    // Imports a profile JSON file from the user-selected SAF source Uri
    public static KeyMapper importProfile(Context context, Uri sourceUri) {
        try (InputStream in = context.getContentResolver().openInputStream(sourceUri)) {
            if (in == null)
                return null;
            BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line).append('\n');
            }
            JSONObject obj = new JSONObject(sb.toString());
            if (!obj.has("name"))
                return null;
            if (!obj.has("elements"))
                return null;
            return KeyMapper.fromJson(obj);
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    public static String makeSafeFileName(String name) {
        String base;
        if (name == null || name.trim().isEmpty()) {
            base = "profile";
        } else {
            base = name.trim();
        }
        base = base.replaceAll("[^a-zA-Z0-9._-]", "_");
        if (base.endsWith(".json")) {
            return base;
        } else {
            return base + ".json";
        }
    }

    // Routes physical gamepad key events through the active profile's external bindings
    public boolean handleExternalKeyEvent(KeyEvent event) {
        if (activeMapper == null)
            return false;
        int action = event.getAction();
        if (action != KeyEvent.ACTION_DOWN && action != KeyEvent.ACTION_UP)
            return false;
        boolean down = action == KeyEvent.ACTION_DOWN;
        int keyCode = event.getKeyCode();
        boolean matched = false;
        // dispatch all matching bindings so one button can trigger multiple targets
        for (KeyMapper.ControllerBinding cb : activeMapper.getControllerBindings()) {
            if (cb.gamepadKeyCode == keyCode) {
                // swallow repeats so the raw button does not reach the guest
                if (event.getRepeatCount() > 0)
                    return true;
                if (cb.isMouse) {
                    sendMouseEvent(cb.targetCode, down);
                } else {
                    sendKeyEvent(cb.targetCode, down);
                }
                matched = true;
            }
        }
        return matched;
    }

    public void sendKeyEvent(int keyCode, boolean down) {
        stopAutoRepeat(keyCode);
        if (sendKeyEventListener != null)
            sendKeyEventListener.onSendKeyEvent(keyCode, down);
        if (down) {
            startAutoRepeat(keyCode);
        }
    }

    // keeps sending key down while held like a physical keyboard
    private void startAutoRepeat(final int keyCode) {
        Runnable repeat = new Runnable() {
            @Override
            public void run() {
                if (sendKeyEventListener != null) {
                    sendKeyEventListener.onSendKeyEvent(keyCode, true);
                }
                repeatHandler.postDelayed(this, ViewConfiguration.getKeyRepeatDelay());
            }
        };
        autoRepeats.put(keyCode, repeat);
        repeatHandler.postDelayed(repeat, ViewConfiguration.getKeyRepeatTimeout());
    }

    void stopAutoRepeat(int keyCode) {
        Runnable repeat = autoRepeats.remove(keyCode);
        if (repeat != null) {
            repeatHandler.removeCallbacks(repeat);
        }
    }

    // sends key up for keys still held such as gamepad bindings
    private void releaseAutoRepeats() {
        for (int keyCode : new ArrayList<>(autoRepeats.keySet())) {
            sendKeyEvent(keyCode, false);
        }
    }

    public void sendMouseEvent(int button, boolean down) {
        if (sendMouseEventListener != null)
            sendMouseEventListener.onSendMouseEvent(button, down);
    }

    public void setOnSendKeyEventListener(OnSendKeyEventListener listener) {
        this.sendKeyEventListener = listener;
    }

    public void setOnSendMouseEventListener(OnSendMouseEventListener listener) {
        this.sendMouseEventListener = listener;
    }

    public void setOnUnhandledTouchEventListener(OnUnhandledTouchEventListener listener) {
        this.unhandledTouchEventListener = listener;
    }

    public interface OnSendKeyEventListener {
        void onSendKeyEvent(int keyCode, boolean down);
    }

    public interface OnSendMouseEventListener {
        void onSendMouseEvent(int button, boolean down);
    }

    public interface OnUnhandledTouchEventListener {
        void OnUnhandledTouchEvent(MotionEvent event);
    }
}

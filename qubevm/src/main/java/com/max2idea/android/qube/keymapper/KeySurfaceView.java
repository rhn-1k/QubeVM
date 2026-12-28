/*
Copyright (C) Max Kastanas 2012
Copyright (C) Rhn 2026
 */
package com.max2idea.android.qube.keymapper;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;

import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;

import com.google.android.material.color.MaterialColors;
import com.max2idea.android.qube.main.Config;
import com.qube.emu.lib.R;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;

/**
 * The view that renders the user-defined keys. If the user pressed outside of the user keys
 * the events are delegated to the activity plus surface.
 */
public class KeySurfaceView extends View {
    private static final long KEY_REPEAT_MS = 100;
    private static final float TAP_SLOP_PX = 8f;
    private static final float STICK_DEAD_ZONE = 0.15f;
    private static final float DPAD_DEAD_ZONE = 0.3f;

    // Built-in vector icons available for button controls (index 0 means text label)
    public static final int[] ICON_RES_IDS = new int[]{
            0,
            R.drawable.keyboard_arrow_up_24px,
            R.drawable.keyboard_arrow_down_24px,
            R.drawable.keyboard_arrow_left_24px,
            R.drawable.keyboard_arrow_right_24px,
            R.drawable.keyboard_24px,
            R.drawable.mouse_24px,
            R.drawable.play_arrow_24px,
            R.drawable.super_key_24px,
            R.drawable.settings_24px,
            R.drawable.zoom_in_24px
    };

    private final RectF keyRect = new RectF();
    private final Drawable[] iconCache = new Drawable[ICON_RES_IDS.length];

    public KeyMapper keyMapper;
    public HashMap<Integer, KeyMapper.KeyMapping> pointers = new HashMap<>();
    private final HashSet<KeyMapper.KeyMapping> toggledElements = new HashSet<>();
    // Per-element active directional keys (D-Pad/Stick) and range/radial states
    private final HashMap<Integer, int[]> activeMultiKeys = new HashMap<>();
    private final HashMap<KeyMapper.KeyMapping, float[]> stickOffsets = new HashMap<>();
    private final HashMap<Integer, Integer> activeRangeKeys = new HashMap<>();
    private final HashMap<KeyMapper.KeyMapping, Float> rangeScrollOffsets = new HashMap<>();
    private final HashMap<Integer, Float> rangeLastTouch = new HashMap<>();
    private final HashSet<Integer> rangeScrolling = new HashSet<>();
    private final HashMap<Integer, Integer> activeRadialIndex = new HashMap<>();

    private final Paint mPaintKey = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mPaintKeySelected = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mPaintKeySelectedRepeat = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mPaintKeyStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mPaintGridLine = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mPaintGridCenter = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mPaintCursor = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mPaintEditorBg = new Paint();
    private final Paint mPaintSelectionOutline = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mPaintText = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Handler repeatHandler = new Handler(Looper.getMainLooper());
    private final HashSet<Integer> mousePointers = new HashSet<>();
    private boolean repeatDown = true;
    private boolean repeating = false;

    // runs on the ui thread so a released key can never be pressed again
    private final Runnable repeatRunnable = new Runnable() {
        @Override
        public void run() {
            HashSet<KeyMapper.KeyMapping> keys = new HashSet<>();
            for (KeyMapper.KeyMapping km : pointers.values()) {
                if (km.isRepeat() && !km.isToggleSwitch() && !km.isEmpty()) {
                    keys.add(km);
                }
            }
            if (keys.isEmpty()) {
                repeating = false;
                return;
            }
            repeatDown = !repeatDown;
            for (KeyMapper.KeyMapping km : keys) {
                sendKeyEvent(km, repeatDown);
                sendMouseEvent(km, repeatDown);
            }
            repeatHandler.postDelayed(this, KEY_REPEAT_MS / 2);
        }
    };

    private KeyMapManager keyMapManager;
    private OnElementListener elementListener;
    private boolean editMode = false;

    private int snappingSize = 10;
    private int cursorX = -1;
    private int cursorY = -1;
    private float startX;
    private float startY;
    private float offsetX;
    private float offsetY;
    private boolean moveCursor;
    private boolean moveElement;
    private KeyMapper.KeyMapping selectedElement;

    private int colorKeyFill;
    private int colorKeyPressedFill;
    private int colorKeyPressedRepeatFill;
    private int colorKeyStroke;
    private int colorSelectionStroke;
    private int textColorKey;
    private int textColorKeyPressed;
    private int textColorRepeatPressed;

    public interface OnElementListener {
        void onElementSelected(KeyMapper.KeyMapping element);
        void onElementMoved(KeyMapper.KeyMapping element);
    }

    public KeySurfaceView(Context context) {
        super(context);
        setupView();
        setupPaints();
    }

    public KeySurfaceView(Context context, AttributeSet attrs) {
        super(context, attrs);
        setupView();
        setupPaints();
    }

    public KeySurfaceView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setupView();
        setupPaints();
    }

    public KeySurfaceView(Context context, KeyMapManager keyMapManager) {
        super(context);
        this.editMode = false;
        this.keyMapManager = keyMapManager;
        setupView();
        setupPaints();
    }

    public KeySurfaceView(Context context, boolean editMode) {
        super(context);
        this.editMode = editMode;
        setupView();
        setupPaints();
    }

    public void setKeyMapper(KeyMapper keyMapper) {
        releaseAll();
        this.keyMapper = keyMapper;
        this.selectedElement = null;
        updateDimensions();
        postInvalidate();
    }

    public void setOnElementListener(OnElementListener listener) {
        this.elementListener = listener;
    }

    public KeyMapper.KeyMapping getSelectedElement() {
        return selectedElement;
    }

    public void selectElement(KeyMapper.KeyMapping element) {
        this.selectedElement = element;
        if (elementListener != null) {
            elementListener.onElementSelected(element);
        }
        postInvalidate();
    }

    public void clearSelection() {
        this.selectedElement = null;
        if (elementListener != null) {
            elementListener.onElementSelected(null);
        }
        postInvalidate();
    }

    public float getCursorNormX() {
        int w = getWidth();
        if (w <= 0 || cursorX < 0)
            return 0.5f;
        return KeyMapper.clamp01(cursorX / (float) w);
    }

    public float getCursorNormY() {
        int h = getHeight();
        if (h <= 0 || cursorY < 0)
            return 0.5f;
        return KeyMapper.clamp01(cursorY / (float) h);
    }

    public void refreshView() {
        postInvalidate();
    }

    private void setupView() {
        setWillNotDraw(false);
        setFocusable(true);
        setFocusableInTouchMode(true);
    }

    private void setupPaints() {
        Context ctx = getContext();
        int surfaceContainerLowest = MaterialColors.getColor(ctx, com.google.android.material.R.attr.colorSurfaceContainerLowest, Color.rgb(18, 19, 22));
        int primaryContainer = MaterialColors.getColor(ctx, com.google.android.material.R.attr.colorPrimaryContainer, Color.rgb(58, 72, 99));
        int onPrimaryContainer = MaterialColors.getColor(ctx, com.google.android.material.R.attr.colorOnPrimaryContainer, Color.WHITE);
        int primary = MaterialColors.getColor(ctx, androidx.appcompat.R.attr.colorPrimary, Color.rgb(168, 199, 250));
        int onPrimary = MaterialColors.getColor(ctx, com.google.android.material.R.attr.colorOnPrimary, Color.rgb(6, 46, 111));
        int tertiary = MaterialColors.getColor(ctx, com.google.android.material.R.attr.colorTertiary, Color.rgb(208, 188, 255));
        int onTertiary = MaterialColors.getColor(ctx, com.google.android.material.R.attr.colorOnTertiary, Color.rgb(56, 30, 114));
        int outlineVariant = MaterialColors.getColor(ctx, com.google.android.material.R.attr.colorOutlineVariant, Color.argb(120, 180, 185, 200));
        int errorColor = MaterialColors.getColor(ctx, androidx.appcompat.R.attr.colorError, Color.rgb(198, 40, 40));

        colorKeyFill = primaryContainer;
        colorKeyPressedFill = primary;
        colorKeyPressedRepeatFill = tertiary;
        colorKeyStroke = outlineVariant;
        colorSelectionStroke = primary;
        textColorKey = onPrimaryContainer;
        textColorKeyPressed = onPrimary;
        textColorRepeatPressed = onTertiary;

        mPaintKey.setStyle(Paint.Style.FILL);
        mPaintKeySelected.setStyle(Paint.Style.FILL);
        mPaintKeySelectedRepeat.setStyle(Paint.Style.FILL);
        mPaintKeyStroke.setStyle(Paint.Style.STROKE);

        mPaintEditorBg.setColor(surfaceContainerLowest);
        mPaintEditorBg.setStyle(Paint.Style.FILL);

        mPaintGridLine.setColor(ColorUtils.setAlphaComponent(outlineVariant, 70));
        mPaintGridLine.setStyle(Paint.Style.STROKE);
        mPaintGridLine.setStrokeWidth(Math.max(1f, dpToPx(0.75f)));

        mPaintGridCenter.setColor(ColorUtils.setAlphaComponent(outlineVariant, 175));
        mPaintGridCenter.setStyle(Paint.Style.STROKE);
        mPaintGridCenter.setStrokeWidth(Math.max(1f, dpToPx(1.25f)));
        mPaintGridCenter.setPathEffect(new DashPathEffect(new float[]{dpToPx(6f), dpToPx(6f)}, 0f));

        mPaintCursor.setColor(ColorUtils.setAlphaComponent(errorColor, 220));
        mPaintCursor.setStyle(Paint.Style.STROKE);
        mPaintCursor.setStrokeWidth(Math.max(1.5f, dpToPx(1.5f)));

        mPaintSelectionOutline.setColor(colorSelectionStroke);
        mPaintSelectionOutline.setStyle(Paint.Style.STROKE);
        mPaintSelectionOutline.setStrokeWidth(dpToPx(2.5f));

        mPaintText.setColor(textColorKey);
        mPaintText.setTextAlign(Paint.Align.CENTER);
        mPaintText.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
    }

    private float dpToPx(float dp) {
        return TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, dp, getResources().getDisplayMetrics());
    }

    private static float roundTo(float value, float multiple) {
        if (multiple <= 0f)
            return value;
        return Math.round(value / multiple) * multiple;
    }

    @Override
    protected void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        setupPaints();
        updateDimensions();
        postInvalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        updateDimensions();
        postInvalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (editMode) {
            drawGrid(canvas);
        }
        if (keyMapper != null) {
            for (KeyMapper.KeyMapping km : keyMapper.getElements()) {
                boolean pressed = pointers.containsValue(km) || toggledElements.contains(km);
                boolean selected = editMode && km == selectedElement;
                drawElement(canvas, km, pressed, selected);
            }
        }
        if (editMode) {
            drawCursor(canvas);
        }
    }

    // sends key up for everything still held or toggled and clears the state
    public void releaseAll() {
        repeatHandler.removeCallbacks(repeatRunnable);
        repeating = false;
        for (Integer pointerId : new ArrayList<>(pointers.keySet())) {
            cancelKeyPressed(pointerId, pointers.get(pointerId));
        }
        for (KeyMapper.KeyMapping km : toggledElements) {
            sendKeyEvent(km, false);
            sendMouseEvent(km, false);
        }
        toggledElements.clear();
        activeMultiKeys.clear();
        stickOffsets.clear();
        activeRangeKeys.clear();
        rangeLastTouch.clear();
        rangeScrolling.clear();
        activeRadialIndex.clear();
        mousePointers.clear();
        postInvalidate();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (keyMapper == null)
            return false;

        if (editMode) {
            return handleEditorTouch(event);
        }

        int actionMasked = event.getActionMasked();
        int actionIndex = event.getActionIndex();
        int pointerId = event.getPointerId(actionIndex);
        float x = event.getX(actionIndex);
        float y = event.getY(actionIndex);

        if (actionMasked == MotionEvent.ACTION_DOWN) {
            mousePointers.clear();
        }

        if (actionMasked == MotionEvent.ACTION_CANCEL) {
            for (int i = 0; i < event.getPointerCount(); i++) {
                int pid = event.getPointerId(i);
                KeyMapper.KeyMapping held = pointers.get(pid);
                if (mousePointers.contains(pid)
                        || (held != null && held.getType() == KeyMapper.Type.TRACKPAD)) {
                    delegateMouseEvent(event, i);
                }
                // toggled keys stay latched and only the finger is forgotten
                if (held != null && held.isToggleSwitch()) {
                    pointers.remove(pid);
                } else {
                    cancelKeyPressed(pid, held);
                }
            }
            mousePointers.clear();
            postInvalidate();
            return true;
        }

        if (actionMasked == MotionEvent.ACTION_MOVE) {
            for (int i = 0; i < event.getPointerCount(); i++) {
                int pid = event.getPointerId(i);
                float px = event.getX(i);
                float py = event.getY(i);
                // a finger that started on the screen only moves the cursor
                if (mousePointers.contains(pid)) {
                    delegateMouseEvent(event, i);
                    continue;
                }
                KeyMapper.KeyMapping prev = pointers.get(pid);
                if (prev != null && handleSpecialMove(pid, prev, px, py, event, i)) {
                    continue;
                }
                KeyMapper.KeyMapping hit = intersectElement(px, py);
                if (prev != null && prev != hit) {
                    if (prev.isToggleSwitch()) {
                        pointers.remove(pid);
                    } else {
                        cancelKeyPressed(pid, prev);
                    }
                    if (hit != null) {
                        handleElementDown(pid, hit, px, py, event, i);
                    }
                } else if (prev == null && hit != null) {
                    handleElementDown(pid, hit, px, py, event, i);
                }
            }
            postInvalidate();
            return true;
        }

        KeyMapper.KeyMapping prev = pointers.get(pointerId);
        KeyMapper.KeyMapping hit = intersectElement(x, y);

        boolean isDown = actionMasked == MotionEvent.ACTION_DOWN
                || actionMasked == MotionEvent.ACTION_POINTER_DOWN;
        if (isDown && hit == null) {
            mousePointers.add(pointerId);
        }
        // XXX: fingers that started outside the visible keys go to the external surface view
        if (mousePointers.contains(pointerId)) {
            delegateMouseEvent(event, actionIndex);
            if (!isDown) {
                mousePointers.remove(pointerId);
            }
            return true;
        }

        if (actionMasked == MotionEvent.ACTION_DOWN || actionMasked == MotionEvent.ACTION_POINTER_DOWN) {
            if (hit != null) {
                handleElementDown(pointerId, hit, x, y, event, actionIndex);
            }
        } else if (actionMasked == MotionEvent.ACTION_UP
                || actionMasked == MotionEvent.ACTION_POINTER_UP) {
            if (prev != null) {
                handleElementUp(pointerId, prev, x, y, event, actionIndex);
            }
        }

        postInvalidate();
        return true;
    }

    // Dispatches touch down based on the control type
    private void handleElementDown(int pointerId, KeyMapper.KeyMapping km, float x, float y, MotionEvent event, int index) {
        switch (km.getType()) {
            case TRACKPAD:
                pointers.put(pointerId, km);
                delegateMouseEvent(event, index);
                break;
            case D_PAD:
            case STICK:
                pointers.put(pointerId, km);
                updateDirectionalInput(pointerId, km, x, y);
                break;
            case RANGE_BUTTON:
                pointers.put(pointerId, km);
                if (km.getOrientation() == 0) {
                    rangeLastTouch.put(pointerId, x);
                } else {
                    rangeLastTouch.put(pointerId, y);
                }
                rangeScrolling.remove(pointerId);
                pressRangeKeyAt(pointerId, km, x, y);
                break;
            case RADIAL_MENU:
                pointers.put(pointerId, km);
                updateRadialSelection(pointerId, km, x, y);
                break;
            case BUTTON:
            default:
                processKeyPressed(pointerId, km, MotionEvent.ACTION_DOWN);
                break;
        }
    }

    // Handles continuous drag for D-Pad, Stick, Trackpad, and Radial controls
    private boolean handleSpecialMove(int pointerId, KeyMapper.KeyMapping km, float x, float y, MotionEvent event, int index) {
        switch (km.getType()) {
            case TRACKPAD:
                delegateMouseEvent(event, index);
                return true;
            case D_PAD:
            case STICK:
                updateDirectionalInput(pointerId, km, x, y);
                return true;
            case RANGE_BUTTON:
                handleRangeMove(pointerId, km, x, y);
                return true;
            case RADIAL_MENU:
                updateRadialSelection(pointerId, km, x, y);
                return true;
            default:
                return false;
        }
    }

    // Releases active keys for any control type on pointer up or cancel
    private void handleElementUp(int pointerId, KeyMapper.KeyMapping km, float x, float y, MotionEvent event, int index) {
        switch (km.getType()) {
            case TRACKPAD:
                delegateMouseEvent(event, index);
                pointers.remove(pointerId);
                break;
            case D_PAD:
            case STICK:
                releaseDirectionalInput(pointerId, km);
                stickOffsets.remove(km);
                pointers.remove(pointerId);
                break;
            case RANGE_BUTTON: {
                Integer keyCode = activeRangeKeys.remove(pointerId);
                if (keyCode != null && keyMapManager != null) {
                    keyMapManager.sendKeyEvent(keyCode, false);
                }
                rangeLastTouch.remove(pointerId);
                rangeScrolling.remove(pointerId);
                pointers.remove(pointerId);
                break;
            }
            case RADIAL_MENU: {
                Integer idx = activeRadialIndex.remove(pointerId);
                if (idx != null && idx >= 0) {
                    sendSingleBindingByIndex(km, idx, true);
                    sendSingleBindingByIndex(km, idx, false);
                }
                pointers.remove(pointerId);
                break;
            }
            case BUTTON:
            default:
                if (km.isToggleSwitch()) {
                    pointers.remove(pointerId);
                } else {
                    processKeyPressed(pointerId, km, MotionEvent.ACTION_UP);
                }
                break;
        }
    }

    // Converts touch offset from center into 4-way Up/Right/Down/Left key states
    private void updateDirectionalInput(int pointerId, KeyMapper.KeyMapping km, float x, float y) {
        computeElementRect(km, keyRect);
        float radius = Math.max(1f, Math.min(keyRect.width(), keyRect.height()) * 0.5f);
        float nx = Math.max(-1f, Math.min(1f, (x - keyRect.centerX()) / radius));
        float ny = Math.max(-1f, Math.min(1f, (y - keyRect.centerY()) / radius));
        if (km.getType() == KeyMapper.Type.STICK) {
            stickOffsets.put(km, new float[]{nx, ny});
        }
        float dz;
        if (km.getType() == KeyMapper.Type.STICK) {
            dz = STICK_DEAD_ZONE;
        } else {
            dz = DPAD_DEAD_ZONE;
        }
        int up = 0;
        if (ny < -dz) {
            up = 1;
        }
        int right = 0;
        if (nx > dz) {
            right = 1;
        }
        int down = 0;
        if (ny > dz) {
            down = 1;
        }
        int left = 0;
        if (nx < -dz) {
            left = 1;
        }
        int[] next = new int[]{up, right, down, left};
        int[] prev = activeMultiKeys.get(pointerId);
        if (prev == null) {
            prev = new int[4];
        }
        ArrayList<Integer> keys = km.getKeyCodes();
        for (int i = 0; i < 4 && i < keys.size(); i++) {
            if (prev[i] != next[i] && keyMapManager != null) {
                keyMapManager.sendKeyEvent(keys.get(i), next[i] == 1);
            }
        }
        activeMultiKeys.put(pointerId, next);
    }

    private void releaseDirectionalInput(int pointerId, KeyMapper.KeyMapping km) {
        int[] prev = activeMultiKeys.remove(pointerId);
        if (prev == null || keyMapManager == null)
            return;
        ArrayList<Integer> keys = km.getKeyCodes();
        for (int i = 0; i < 4 && i < keys.size(); i++) {
            if (prev[i] == 1) {
                keyMapManager.sendKeyEvent(keys.get(i), false);
            }
        }
    }

    private int getRangeStartIndex(KeyMapper.KeyMapping km) {
        int count = km.getRange().max;
        int showCount = Math.min(8, count);
        int maxOffset = Math.max(0, count - showCount);
        float offset = 0f;
        Float saved = rangeScrollOffsets.get(km);
        if (saved != null) {
            offset = saved;
        }
        return Math.max(0, Math.min(maxOffset, Math.round(offset)));
    }

    // Scrolls the range strip when dragged along its axis, releasing the tapped key
    private void handleRangeMove(int pointerId, KeyMapper.KeyMapping km, float x, float y) {
        int count = km.getRange().max;
        int showCount = Math.min(8, count);
        int maxOffset = Math.max(0, count - showCount);
        if (maxOffset <= 0) {
            pressRangeKeyAt(pointerId, km, x, y);
            return;
        }
        computeElementRect(km, keyRect);
        float pos;
        float cell;
        if (km.getOrientation() == 0) {
            pos = x;
            cell = Math.max(1f, keyRect.width() / (float) showCount);
        } else {
            pos = y;
            cell = Math.max(1f, keyRect.height() / (float) showCount);
        }
        Float last = rangeLastTouch.get(pointerId);
        if (last == null) {
            rangeLastTouch.put(pointerId, pos);
            return;
        }
        float delta = pos - last;
        if (!rangeScrolling.contains(pointerId)) {
            if (Math.abs(delta) < TAP_SLOP_PX) {
                return;
            }
            rangeScrolling.add(pointerId);
            Integer prevKey = activeRangeKeys.remove(pointerId);
            if (prevKey != null && keyMapManager != null) {
                keyMapManager.sendKeyEvent(prevKey, false);
            }
        }
        float current = 0f;
        Float saved = rangeScrollOffsets.get(km);
        if (saved != null) {
            current = saved;
        }
        float next = Math.max(0f, Math.min(maxOffset, current - delta / cell));
        rangeScrollOffsets.put(km, next);
        rangeLastTouch.put(pointerId, pos);
    }

    // Triggers the visible range strip key directly under the user's finger
    private void pressRangeKeyAt(int pointerId, KeyMapper.KeyMapping km, float x, float y) {
        computeElementRect(km, keyRect);
        int count = km.getRange().max;
        int showCount = Math.min(8, count);
        int startIdx = getRangeStartIndex(km);
        float frac;
        if (km.getOrientation() == 0) {
            frac = (x - keyRect.left) / Math.max(1f, keyRect.width());
        } else {
            frac = (y - keyRect.top) / Math.max(1f, keyRect.height());
        }
        int cellIdx = Math.max(0, Math.min(showCount - 1, (int) (frac * showCount)));
        int idx = Math.min(count - 1, startIdx + cellIdx);
        int keyCode = getRangeKeyCode(km.getRange(), idx);
        Integer prevKey = activeRangeKeys.get(pointerId);
        if (prevKey != null && prevKey == keyCode) {
            return;
        }
        if (prevKey != null && keyMapManager != null) {
            keyMapManager.sendKeyEvent(prevKey, false);
        }
        if (keyCode != KeyEvent.KEYCODE_UNKNOWN && keyMapManager != null) {
            activeRangeKeys.put(pointerId, keyCode);
            keyMapManager.sendKeyEvent(keyCode, true);
        }
    }

    // Tracks which radial menu sector the finger is pointing toward
    private void updateRadialSelection(int pointerId, KeyMapper.KeyMapping km, float x, float y) {
        int count = km.getKeyCodes().size() + km.getMouseButtons().size();
        if (count <= 0) {
            activeRadialIndex.put(pointerId, -1);
            return;
        }
        computeElementRect(km, keyRect);
        float dx = x - keyRect.centerX();
        float dy = y - keyRect.centerY();
        float dist = (float) Math.hypot(dx, dy);
        if (dist < keyRect.width() * 0.25f) {
            activeRadialIndex.put(pointerId, -1);
            return;
        }
        double angle = Math.atan2(dy, dx);
        if (angle < 0)
            angle += Math.PI * 2;
        int idx = (int) Math.floor((angle / (Math.PI * 2)) * count) % count;
        activeRadialIndex.put(pointerId, idx);
    }

    private void sendSingleBindingByIndex(KeyMapper.KeyMapping km, int idx, boolean down) {
        if (keyMapManager == null)
            return;
        ArrayList<Integer> keys = km.getKeyCodes();
        if (idx < keys.size()) {
            keyMapManager.sendKeyEvent(keys.get(idx), down);
            return;
        }
        int mIdx = idx - keys.size();
        ArrayList<Integer> mouse = km.getMouseButtons();
        if (mIdx >= 0 && mIdx < mouse.size()) {
            keyMapManager.sendMouseEvent(mouse.get(mIdx), down);
        }
    }

    // snaps and clamps the editor crosshair for both element drags and empty-space drags
    private void setCursorPosition(float rawX, float rawY) {
        cursorX = (int) roundTo(rawX, snappingSize);
        cursorY = (int) roundTo(rawY, snappingSize);
        cursorX = Math.max(0, Math.min(getWidth(), cursorX));
        cursorY = Math.max(0, Math.min(getHeight(), cursorY));
    }

    private boolean handleEditorTouch(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                startX = event.getX();
                startY = event.getY();

                KeyMapper.KeyMapping hit = intersectElement(startX, startY);
                moveCursor = true;
                moveElement = false;
                if (hit != null) {
                    float cx = hit.getPosX() * getWidth();
                    float cy = hit.getPosY() * getHeight();
                    offsetX = startX - cx;
                    offsetY = startY - cy;
                    moveCursor = false;
                    setCursorPosition(cx, cy);
                } else {
                    setCursorPosition(startX, startY);
                }
                selectElement(hit);
                return true;
            }
            case MotionEvent.ACTION_MOVE: {
                if (selectedElement != null) {
                    float dx = Math.abs(event.getX() - startX);
                    float dy = Math.abs(event.getY() - startY);
                    if (dx >= TAP_SLOP_PX || dy >= TAP_SLOP_PX) {
                        moveElement = true;
                    }
                    if (moveElement && getWidth() > 0 && getHeight() > 0) {
                        // Snap directly to Winlator-style grid with no smooth lerp
                        float snappedX = roundTo(event.getX() - offsetX, snappingSize);
                        float snappedY = roundTo(event.getY() - offsetY, snappingSize);
                        selectedElement.setPosX(snappedX / (float) getWidth());
                        selectedElement.setPosY(snappedY / (float) getHeight());
                        setCursorPosition(snappedX, snappedY);
                        postInvalidate();
                    }
                } else if (moveCursor) {
                    setCursorPosition(event.getX(), event.getY());
                    postInvalidate();
                }
                return true;
            }
            case MotionEvent.ACTION_UP: {
                if (selectedElement != null && moveElement && elementListener != null) {
                    elementListener.onElementMoved(selectedElement);
                }
                if (moveCursor) {
                    setCursorPosition(event.getX(), event.getY());
                }
                moveElement = false;
                moveCursor = false;
                postInvalidate();
                return true;
            }
        }
        return true;
    }

    /**
     * Cancel a Key Pressed
     *
     * @param pointerId  Android MotionEvent PointerId
     * @param keyMapping KeyMapping to be Canceled
     */
    private void cancelKeyPressed(int pointerId, KeyMapper.KeyMapping keyMapping) {
        if (keyMapping != null) {
            releaseDirectionalInput(pointerId, keyMapping);
            Integer rangeKey = activeRangeKeys.remove(pointerId);
            if (rangeKey != null && keyMapManager != null) {
                keyMapManager.sendKeyEvent(rangeKey, false);
            }
            rangeLastTouch.remove(pointerId);
            rangeScrolling.remove(pointerId);
            activeRadialIndex.remove(pointerId);
            stickOffsets.remove(keyMapping);
            sendKeyEvent(keyMapping, false);
            sendMouseEvent(keyMapping, false);
            pointers.remove(pointerId);
        }
    }

    /**
     * Processes a key pressed that has been mapped by the user
     *
     * @param pointerId Android MotionEvent pointerId
     * @param km        Target KeyMapping
     * @param action    Android MotionEvent action
     */
    private void processKeyPressed(int pointerId, KeyMapper.KeyMapping km, int action) {
        if (km == null || km.isEmpty())
            return;

        if (km.isToggleSwitch()) {
            if (action == MotionEvent.ACTION_DOWN) {
                if (!toggledElements.contains(km)) {
                    toggledElements.add(km);
                    sendKeyEvent(km, true);
                    sendMouseEvent(km, true);
                    // a latched key has no finger on it so it must not type on its own
                    if (keyMapManager != null) {
                        for (int keyCode : km.getKeyCodes()) {
                            keyMapManager.stopAutoRepeat(keyCode);
                        }
                    }
                } else {
                    toggledElements.remove(km);
                    sendKeyEvent(km, false);
                    sendMouseEvent(km, false);
                }
                pointers.put(pointerId, km);
            }
            return;
        }

        if (action == MotionEvent.ACTION_DOWN) {
            pointers.put(pointerId, km);
            sendKeyEvent(km, true);
            sendMouseEvent(km, true);
            if (km.isRepeat()) {
                startRepeater();
            }
        } else if (action == MotionEvent.ACTION_UP) {
            sendKeyEvent(km, false);
            sendMouseEvent(km, false);
            pointers.remove(pointerId);
        }
    }

    /**
     * Delegates a MotionEvent to the surfaceView for handling as a mouse movement
     *
     * @param event Original MotionEvent
     * @param index Pointer index from the MotionEvent that needs to be delegated
     */
    private void delegateMouseEvent(MotionEvent event, int index) {
        if (keyMapManager == null || keyMapManager.unhandledTouchEventListener == null)
            return;
        // XXX: we need to generate a new event with 1 pointer and pass it to the external surfaceview
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_POINTER_DOWN) {
            action = MotionEvent.ACTION_DOWN;
        } else if (action == MotionEvent.ACTION_POINTER_UP || action == MotionEvent.ACTION_CANCEL) {
            action = MotionEvent.ACTION_UP;
        }
        // keep the tool type and source so trackpad mode still sees a finger
        MotionEvent.PointerProperties props = new MotionEvent.PointerProperties();
        MotionEvent.PointerCoords coords = new MotionEvent.PointerCoords();
        event.getPointerProperties(index, props);
        event.getPointerCoords(index, coords);
        MotionEvent newEvent = MotionEvent.obtain(event.getDownTime(), event.getEventTime(), action, 1,
                new MotionEvent.PointerProperties[]{props}, new MotionEvent.PointerCoords[]{coords},
                event.getMetaState(), event.getButtonState(), event.getXPrecision(), event.getYPrecision(),
                event.getDeviceId(), event.getEdgeFlags(), event.getSource(), event.getFlags());
        keyMapManager.unhandledTouchEventListener.OnUnhandledTouchEvent(newEvent);
        newEvent.recycle();
    }

    private void startRepeater() {
        if (repeating)
            return;
        repeating = true;
        repeatDown = true;
        repeatHandler.postDelayed(repeatRunnable, KEY_REPEAT_MS / 2);
    }

    /**
     * Sends a Mouse Event to the QubeVM input listener
     *
     * @param keyMapping KeyMapping containing Mouse Button Events
     * @param down       If true, send Mouse Button events with action down
     */
    private void sendMouseEvent(KeyMapper.KeyMapping keyMapping, boolean down) {
        if (keyMapManager == null)
            return;
        for (int button : keyMapping.getMouseButtons()) {
            keyMapManager.sendMouseEvent(button, down);
        }
    }

    /**
     * Sends a Key Event to the QubeVM input listener
     *
     * @param keyMapping KeyMapping containing Key Events
     * @param down       If true, send Key Events with action down
     */
    private void sendKeyEvent(KeyMapper.KeyMapping keyMapping, boolean down) {
        if (keyMapManager == null)
            return;
        for (int keyCode : keyMapping.getKeyCodes()) {
            keyMapManager.sendKeyEvent(keyCode, down);
        }
    }

    /**
     * Refreshes the Dimension of the KeyMapper Buttons, this should be called when the screen
     * configuration changes or when the layout resize, etc...
     */
    private void updateDimensions() {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0)
            return;
        snappingSize = Math.max(1, w / 100);
        if (cursorX < 0 || cursorX > w) {
            cursorX = (int) roundTo(w * 0.5f, snappingSize);
        }
        if (cursorY < 0 || cursorY > h) {
            cursorY = (int) roundTo(h * 0.5f, snappingSize);
        }
    }

    // Computes Winlator-proportioned bounding box for each control type
    private void computeElementRect(KeyMapper.KeyMapping km, RectF out) {
        int w = getWidth();
        int h = getHeight();
        float cx = roundTo(km.getPosX() * w, snappingSize);
        float cy = roundTo(km.getPosY() * h, snappingSize);
        float scale = km.getScale();
        float halfW;
        float halfH;
        switch (km.getType()) {
            case D_PAD:
                halfW = snappingSize * 7f * scale;
                halfH = snappingSize * 7f * scale;
                break;
            case STICK:
            case TRACKPAD:
                halfW = snappingSize * 6f * scale;
                halfH = snappingSize * 6f * scale;
                break;
            case RANGE_BUTTON: {
                int visibleCount = Math.min(8, km.getRange().max);
                halfW = snappingSize * (visibleCount * 1.5f) * scale;
                halfH = snappingSize * 2.2f * scale;
                if (km.getOrientation() == 1) {
                    float tmp = halfW;
                    halfW = halfH;
                    halfH = tmp;
                }
                break;
            }
            case RADIAL_MENU:
                halfW = snappingSize * 3.5f * scale;
                halfH = snappingSize * 3.5f * scale;
                break;
            case BUTTON:
            default:
                switch (km.getShape()) {
                    case RECT:
                    case ROUND_RECT:
                        halfW = snappingSize * 4f * scale;
                        halfH = snappingSize * 2f * scale;
                        break;
                    case SQUARE:
                        halfW = snappingSize * 2.5f * scale;
                        halfH = snappingSize * 2.5f * scale;
                        break;
                    case CIRCLE:
                    default:
                        halfW = snappingSize * 3f * scale;
                        halfH = snappingSize * 3f * scale;
                        break;
                }
                break;
        }
        out.set(cx - halfW, cy - halfH, cx + halfW, cy + halfH);
    }

    private KeyMapper.KeyMapping intersectElement(float x, float y) {
        if (keyMapper == null)
            return null;
        ArrayList<KeyMapper.KeyMapping> list = keyMapper.getElements();
        for (int i = list.size() - 1; i >= 0; i--) {
            KeyMapper.KeyMapping km = list.get(i);
            computeElementRect(km, keyRect);
            if (keyRect.contains(x, y))
                return km;
        }
        return null;
    }

    private void drawGrid(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        canvas.drawRect(0, 0, w, h, mPaintEditorBg);

        int step = Math.max(4, snappingSize);
        for (int x = 0; x < w; x += step) {
            canvas.drawLine(x, 0, x, h, mPaintGridLine);
        }
        for (int y = 0; y < h; y += step) {
            canvas.drawLine(0, y, w, y, mPaintGridLine);
        }

        float cx = roundTo(w * 0.5f, step);
        float cy = roundTo(h * 0.5f, step);
        canvas.drawLine(cx, 0, cx, h, mPaintGridCenter);
        canvas.drawLine(0, cy, w, cy, mPaintGridCenter);
    }

    private void drawCursor(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        if (cursorX < 0 || cursorY < 0)
            return;
        canvas.drawLine(cursorX, 0, cursorX, h, mPaintCursor);
        canvas.drawLine(0, cursorY, w, cursorY, mPaintCursor);
    }

    private void drawElement(Canvas canvas, KeyMapper.KeyMapping km, boolean pressed, boolean selected) {
        computeElementRect(km, keyRect);
        int baseAlpha = Math.round(255f * km.getOpacity());
        int fillAlpha = baseAlpha;
        if (pressed) {
            fillAlpha = Math.min(255, Math.max(baseAlpha, 0xEB));
        }
        int strokeAlpha = Math.min(255, baseAlpha);

        int fillColor;
        int textColor;
        Paint fillPaint;
        if (pressed) {
            if (km.isRepeat() || km.isToggleSwitch()) {
                fillColor = colorKeyPressedRepeatFill;
                textColor = textColorRepeatPressed;
                fillPaint = mPaintKeySelectedRepeat;
            } else {
                fillColor = colorKeyPressedFill;
                textColor = textColorKeyPressed;
                fillPaint = mPaintKeySelected;
            }
        } else {
            fillColor = colorKeyFill;
            textColor = textColorKey;
            fillPaint = mPaintKey;
        }
        fillPaint.setColor(ColorUtils.setAlphaComponent(fillColor, fillAlpha));

        float strokeWidth = Math.max(dpToPx(1.5f), snappingSize * 0.2f * km.getScale());
        mPaintKeyStroke.setStrokeWidth(strokeWidth);
        if (selected) {
            mPaintKeyStroke.setColor(ColorUtils.setAlphaComponent(colorSelectionStroke, 255));
        } else {
            mPaintKeyStroke.setColor(ColorUtils.setAlphaComponent(colorKeyStroke, strokeAlpha));
        }

        switch (km.getType()) {
            case D_PAD:
                drawDPad(canvas, km, keyRect, km.getScale(), baseAlpha, mPaintKeyStroke);
                break;
            case STICK:
                drawStick(canvas, km, keyRect, fillPaint, mPaintKeyStroke);
                break;
            case TRACKPAD:
                drawTrackpad(canvas, keyRect, km.getScale(), fillPaint, mPaintKeyStroke, textColor);
                break;
            case RANGE_BUTTON:
                drawRangeButton(canvas, km, keyRect, baseAlpha, mPaintKeyStroke);
                break;
            case RADIAL_MENU:
                drawRadialMenu(canvas, km, keyRect, pressed, selected, fillPaint, mPaintKeyStroke, textColor);
                break;
            case BUTTON:
            default:
                drawShape(canvas, km.getShape(), keyRect, km.getScale(), fillPaint);
                drawShape(canvas, km.getShape(), keyRect, km.getScale(), mPaintKeyStroke);
                drawButtonContent(canvas, km, keyRect, strokeWidth, textColor);
                break;
        }

        if (selected) {
            RectF outlineRect = new RectF(keyRect);
            float inset = -dpToPx(3f);
            outlineRect.inset(inset, inset);
            KeyMapper.Shape outlineShape = KeyMapper.Shape.SQUARE;
            if (km.getType() == KeyMapper.Type.BUTTON) {
                outlineShape = km.getShape();
            }
            drawShape(canvas, outlineShape, outlineRect, km.getScale(), mPaintSelectionOutline);
        }
    }

    // Draws Winlator-style 4-way arrow cross highlighting each active direction individually
    private void drawDPad(Canvas canvas, KeyMapper.KeyMapping km, RectF rect, float scale, int baseAlpha, Paint stroke) {
        float cx = rect.centerX();
        float cy = rect.centerY();
        float offsetX = snappingSize * 2f * scale;
        float offsetY = snappingSize * 3f * scale;
        float start = snappingSize * scale;

        int[] active = new int[4];
        for (Integer pid : pointers.keySet()) {
            if (pointers.get(pid) == km) {
                int[] dirs = activeMultiKeys.get(pid);
                if (dirs != null) {
                    for (int i = 0; i < 4; i++) {
                        if (dirs[i] == 1) {
                            active[i] = 1;
                        }
                    }
                }
            }
        }

        mPaintKey.setColor(ColorUtils.setAlphaComponent(colorKeyFill, baseAlpha));
        int pressedAlpha = Math.min(255, Math.max(baseAlpha, 0xEB));
        mPaintKeySelected.setColor(ColorUtils.setAlphaComponent(colorKeyPressedFill, pressedAlpha));

        // 0=Up, 1=Right, 2=Down, 3=Left matching updateDirectionalInput
        Path[] arrows = new Path[4];
        arrows[0] = new Path();
        arrows[0].moveTo(cx, cy - start);
        arrows[0].lineTo(cx - offsetX, cy - offsetY);
        arrows[0].lineTo(cx - offsetX, rect.top);
        arrows[0].lineTo(cx + offsetX, rect.top);
        arrows[0].lineTo(cx + offsetX, cy - offsetY);
        arrows[0].close();

        arrows[1] = new Path();
        arrows[1].moveTo(cx + start, cy);
        arrows[1].lineTo(cx + offsetY, cy - offsetX);
        arrows[1].lineTo(rect.right, cy - offsetX);
        arrows[1].lineTo(rect.right, cy + offsetX);
        arrows[1].lineTo(cx + offsetY, cy + offsetX);
        arrows[1].close();

        arrows[2] = new Path();
        arrows[2].moveTo(cx, cy + start);
        arrows[2].lineTo(cx - offsetX, cy + offsetY);
        arrows[2].lineTo(cx - offsetX, rect.bottom);
        arrows[2].lineTo(cx + offsetX, rect.bottom);
        arrows[2].lineTo(cx + offsetX, cy + offsetY);
        arrows[2].close();

        arrows[3] = new Path();
        arrows[3].moveTo(cx - start, cy);
        arrows[3].lineTo(cx - offsetY, cy - offsetX);
        arrows[3].lineTo(rect.left, cy - offsetX);
        arrows[3].lineTo(rect.left, cy + offsetX);
        arrows[3].lineTo(cx - offsetY, cy + offsetX);
        arrows[3].close();

        for (int i = 0; i < 4; i++) {
            Paint arrowFill;
            if (active[i] == 1) {
                arrowFill = mPaintKeySelected;
            } else {
                arrowFill = mPaintKey;
            }
            canvas.drawPath(arrows[i], arrowFill);
            canvas.drawPath(arrows[i], stroke);
        }
    }

    // Draws outer ring and movable inner thumb circle for analog sticks
    private void drawStick(Canvas canvas, KeyMapper.KeyMapping km, RectF rect, Paint fill, Paint stroke) {
        float cx = rect.centerX();
        float cy = rect.centerY();
        float outerR = Math.min(rect.width(), rect.height()) * 0.5f;
        canvas.drawCircle(cx, cy, outerR, fill);
        canvas.drawCircle(cx, cy, outerR, stroke);

        float[] off = stickOffsets.get(km);
        float thumbX = cx;
        float thumbY = cy;
        if (off != null) {
            thumbX = cx + off[0] * outerR * 0.55f;
            thumbY = cy + off[1] * outerR * 0.55f;
        }
        canvas.drawCircle(thumbX, thumbY, outerR * 0.38f, stroke);
    }

    // Draws a rounded mouse-movement zone with a subtle label
    private void drawTrackpad(Canvas canvas, RectF rect, float scale, Paint fill, Paint stroke, int textColor) {
        float r = snappingSize * 0.9f * scale;
        canvas.drawRoundRect(rect, r, r, fill);
        canvas.drawRoundRect(rect, r, r, stroke);
        mPaintText.setTextSize(Math.min(rect.height() * 0.25f, snappingSize * 2f * scale));
        mPaintText.setColor(textColor);
        float cy = rect.centerY() - (mPaintText.descent() + mPaintText.ascent()) * 0.5f;
        canvas.drawText(getContext().getString(R.string.KeyMapperTrackpadHint), rect.centerX(), cy, mPaintText);
    }

    // Draws a segmented strip of keys for RANGE_BUTTON controls highlighting only active cells
    private void drawRangeButton(Canvas canvas, KeyMapper.KeyMapping km, RectF rect, int baseAlpha, Paint stroke) {
        float r = snappingSize * 0.75f * km.getScale();
        mPaintKey.setColor(ColorUtils.setAlphaComponent(colorKeyFill, baseAlpha));
        int pressedAlpha = Math.min(255, Math.max(baseAlpha, 0xEB));
        mPaintKeySelected.setColor(ColorUtils.setAlphaComponent(colorKeyPressedFill, pressedAlpha));
        canvas.drawRoundRect(rect, r, r, mPaintKey);

        int count = km.getRange().max;
        boolean horiz = km.getOrientation() == 0;
        int showCount = Math.min(8, count);
        int startIdx = getRangeStartIndex(km);
        float cell;
        if (horiz) {
            cell = rect.width() / (float) showCount;
        } else {
            cell = rect.height() / (float) showCount;
        }

        // gather active range keyCodes for this strip
        HashSet<Integer> activeKeys = new HashSet<>();
        for (Integer pid : pointers.keySet()) {
            if (pointers.get(pid) == km) {
                Integer keyCode = activeRangeKeys.get(pid);
                if (keyCode != null) {
                    activeKeys.add(keyCode);
                }
            }
        }

        // clip active cell highlights to the rounded strip corners
        Path clipPath = new Path();
        clipPath.addRoundRect(rect, r, r, Path.Direction.CW);
        canvas.save();
        canvas.clipPath(clipPath);
        for (int i = 0; i < showCount; i++) {
            if (activeKeys.contains(getRangeKeyCode(km.getRange(), startIdx + i))) {
                if (horiz) {
                    float left = rect.left + i * cell;
                    canvas.drawRect(left, rect.top, left + cell, rect.bottom, mPaintKeySelected);
                } else {
                    float top = rect.top + i * cell;
                    canvas.drawRect(rect.left, top, rect.right, top + cell, mPaintKeySelected);
                }
            }
        }
        canvas.restore();

        canvas.drawRoundRect(rect, r, r, stroke);
        mPaintText.setTextSize(Math.min(cell * 0.52f, snappingSize * 1.8f * km.getScale()));

        for (int i = 0; i < showCount; i++) {
            if (i > 0) {
                if (horiz) {
                    float lx = rect.left + i * cell;
                    canvas.drawLine(lx, rect.top, lx, rect.bottom, stroke);
                } else {
                    float ly = rect.top + i * cell;
                    canvas.drawLine(rect.left, ly, rect.right, ly, stroke);
                }
            }
            if (activeKeys.contains(getRangeKeyCode(km.getRange(), startIdx + i))) {
                mPaintText.setColor(textColorKeyPressed);
            } else {
                mPaintText.setColor(textColorKey);
            }
            String txt = getRangeText(km.getRange(), startIdx + i);
            float tx;
            float tyBase;
            if (horiz) {
                tx = rect.left + (i + 0.5f) * cell;
                tyBase = rect.centerY();
            } else {
                tx = rect.centerX();
                tyBase = rect.top + (i + 0.5f) * cell;
            }
            float ty = tyBase - (mPaintText.descent() + mPaintText.ascent()) * 0.5f;
            canvas.drawText(txt, tx, ty, mPaintText);
        }
    }

    // Draws the radial anchor and expanding sector ring while pressed or editing
    private void drawRadialMenu(Canvas canvas, KeyMapper.KeyMapping km, RectF rect,
                                boolean pressed, boolean selected, Paint fill, Paint stroke, int textColor) {
        float cx = rect.centerX();
        float cy = rect.centerY();
        float r = Math.min(rect.width(), rect.height()) * 0.5f;
        canvas.drawCircle(cx, cy, r, fill);
        canvas.drawCircle(cx, cy, r, stroke);
        drawButtonContent(canvas, km, rect, stroke.getStrokeWidth(), textColor);

        if (pressed || (editMode && selected)) {
            int hoveredIdx = -1;
            if (pressed) {
                for (Integer pid : pointers.keySet()) {
                    if (pointers.get(pid) == km) {
                        Integer idx = activeRadialIndex.get(pid);
                        if (idx != null) {
                            hoveredIdx = idx;
                        }
                        break;
                    }
                }
            }
            int count = km.getKeyCodes().size() + km.getMouseButtons().size();
            float ringR = r * 2.1f;
            float sectorR = r * 0.58f;
            for (int i = 0; i < count; i++) {
                double angle = (Math.PI * 2 * i) / count;
                float sx = cx + (float) Math.cos(angle) * ringR;
                float sy = cy + (float) Math.sin(angle) * ringR;
                Paint sectorFill = fill;
                int sectorTextColor = textColor;
                if (i == hoveredIdx) {
                    int hoverAlpha = Math.min(255, Math.max(Color.alpha(fill.getColor()), 0xEB));
                    mPaintKeySelected.setColor(ColorUtils.setAlphaComponent(colorKeyPressedFill, hoverAlpha));
                    sectorFill = mPaintKeySelected;
                    sectorTextColor = textColorKeyPressed;
                }
                canvas.drawCircle(sx, sy, sectorR, sectorFill);
                canvas.drawCircle(sx, sy, sectorR, stroke);

                String label = getBindingLabelByIndex(km, i);
                if (!label.isEmpty()) {
                    float maxW = Math.max(10f, sectorR * 1.55f);
                    float targetSize = Math.min(sectorR * 0.72f, snappingSize * 1.6f * km.getScale());
                    mPaintText.setTextSize(targetSize);
                    float measured = mPaintText.measureText(label);
                    if (measured > maxW && measured > 0f) {
                        mPaintText.setTextSize(targetSize * (maxW / measured));
                    }
                    mPaintText.setColor(sectorTextColor);
                    float ty = sy - (mPaintText.descent() + mPaintText.ascent()) * 0.5f;
                    canvas.drawText(label, sx, ty, mPaintText);
                }
            }
        }
    }

    // returns the short display label for a single binding slot inside a radial menu
    private String getBindingLabelByIndex(KeyMapper.KeyMapping km, int idx) {
        ArrayList<Integer> keys = km.getKeyCodes();
        if (idx < keys.size()) {
            ArrayList<Integer> chars = km.getUnicodeChars();
            int uni = -1;
            if (idx < chars.size()) {
                uni = chars.get(idx);
            }
            return getKeyText(keys.get(idx), uni);
        }
        int mIdx = idx - keys.size();
        ArrayList<Integer> mouse = km.getMouseButtons();
        if (mIdx >= 0 && mIdx < mouse.size()) {
            return getMouseText(mouse.get(mIdx));
        }
        return "";
    }

    // Draws either the selected built-in vector icon or the auto-fitted text label
    private void drawButtonContent(Canvas canvas, KeyMapper.KeyMapping km, RectF rect, float strokeWidth, int textColor) {
        int iconId = km.getIconId();
        if (iconId > 0 && iconId < ICON_RES_IDS.length) {
            Drawable d = getIconDrawable(iconId);
            if (d != null) {
                int size = Math.round(Math.min(rect.width(), rect.height()) * 0.56f);
                int left = Math.round(rect.centerX() - size * 0.5f);
                int top = Math.round(rect.centerY() - size * 0.5f);
                d.setBounds(left, top, left + size, top + size);
                d.setTint(textColor);
                d.draw(canvas);
                return;
            }
        }
        String label = getElementDisplayText(km);
        if (!label.isEmpty()) {
            float maxTextWidth = Math.max(12f, rect.width() - strokeWidth * 2.5f);
            float targetSize = Math.min(rect.height() * 0.44f, snappingSize * 2.0f * km.getScale());
            mPaintText.setTextSize(targetSize);
            float measured = mPaintText.measureText(label);
            if (measured > maxTextWidth && measured > 0f) {
                mPaintText.setTextSize(targetSize * (maxTextWidth / measured));
            }
            mPaintText.setColor(textColor);
            float cy = rect.centerY() - (mPaintText.descent() + mPaintText.ascent()) * 0.5f;
            canvas.drawText(label, rect.centerX(), cy, mPaintText);
        }
    }

    private Drawable getIconDrawable(int iconId) {
        if (iconCache[iconId] == null) {
            Drawable d = ContextCompat.getDrawable(getContext(), ICON_RES_IDS[iconId]);
            if (d != null) {
                iconCache[iconId] = d.mutate();
            }
        }
        return iconCache[iconId];
    }

    private void drawShape(Canvas canvas, KeyMapper.Shape shape, RectF rect, float scale, Paint paint) {
        switch (shape) {
            case RECT:
                canvas.drawRect(rect, paint);
                break;
            case ROUND_RECT: {
                float r = rect.height() * 0.5f;
                canvas.drawRoundRect(rect, r, r, paint);
                break;
            }
            case SQUARE: {
                float r = snappingSize * 0.75f * scale;
                canvas.drawRoundRect(rect, r, r, paint);
                break;
            }
            case CIRCLE:
            default: {
                float r = Math.min(rect.width(), rect.height()) * 0.5f;
                canvas.drawCircle(rect.centerX(), rect.centerY(), r, paint);
                break;
            }
        }
    }

    private static int getRangeKeyCode(KeyMapper.Range range, int idx) {
        switch (range) {
            case FROM_A_TO_Z:
                return KeyEvent.KEYCODE_A + (idx % 26);
            case FROM_0_TO_9:
                return KeyEvent.KEYCODE_0 + ((idx + 1) % 10);
            case FROM_F1_TO_F12:
                return KeyEvent.KEYCODE_F1 + (idx % 12);
            case FROM_NP0_TO_NP9:
                return KeyEvent.KEYCODE_NUMPAD_0 + ((idx + 1) % 10);
            default:
                return KeyEvent.KEYCODE_UNKNOWN;
        }
    }

    private static String getRangeText(KeyMapper.Range range, int idx) {
        switch (range) {
            case FROM_A_TO_Z:
                return String.valueOf((char) ('A' + (idx % 26)));
            case FROM_0_TO_9:
                return String.valueOf((idx + 1) % 10);
            case FROM_F1_TO_F12:
                return "F" + (idx + 1);
            case FROM_NP0_TO_NP9:
                return "N" + ((idx + 1) % 10);
            default:
                return "";
        }
    }

    private String getElementDisplayText(KeyMapper.KeyMapping km) {
        String custom = km.getCustomText();
        if (!custom.isEmpty()) {
            return custom;
        }
        StringBuilder sb = new StringBuilder();
        ArrayList<Integer> keys = km.getKeyCodes();
        ArrayList<Integer> chars = km.getUnicodeChars();
        for (int i = 0; i < keys.size(); i++) {
            int uni = -1;
            if (i < chars.size()) {
                uni = chars.get(i);
            }
            String label = getKeyText(keys.get(i), uni);
            if (!label.isEmpty()) {
                if (sb.length() > 0)
                    sb.append("+");
                sb.append(label);
            }
        }
        for (int btn : km.getMouseButtons()) {
            if (sb.length() > 0)
                sb.append("+");
            sb.append(getMouseText(btn));
        }
        if (sb.length() > 0) {
            return sb.toString();
        } else {
            return "?";
        }
    }

    private String getMouseText(int button) {
        if (button == Config.MOUSE_BUTTON_LEFT)
            return "LMB";
        if (button == Config.MOUSE_BUTTON_RIGHT)
            return "RMB";
        if (button == Config.MOUSE_BUTTON_MIDDLE)
            return "MMB";
        return "M" + button;
    }

    /**
     * Retrieves the keyboard character from KeyEvents and translates Special Keys to
     * short abbreviations
     *
     * @param keycode     Android KeyEvent keyCode
     * @param unicodeChar Unicode Character if exists
     * @return The string represented by the keyCode
     */
    public static String getKeyText(int keycode, int unicodeChar) {
        switch (keycode) {
            case KeyEvent.KEYCODE_DPAD_UP: return "UP";
            case KeyEvent.KEYCODE_DPAD_DOWN: return "DN";
            case KeyEvent.KEYCODE_DPAD_LEFT: return "LT";
            case KeyEvent.KEYCODE_DPAD_RIGHT: return "RT";
            case KeyEvent.KEYCODE_ENTER: return "ENT";
            case KeyEvent.KEYCODE_SPACE: return "SPC";
            case KeyEvent.KEYCODE_ESCAPE: return "ESC";
            case KeyEvent.KEYCODE_TAB: return "TAB";
            case KeyEvent.KEYCODE_DEL: return "BK";
            case KeyEvent.KEYCODE_FORWARD_DEL: return "DEL";
            case KeyEvent.KEYCODE_SHIFT_LEFT:
            case KeyEvent.KEYCODE_SHIFT_RIGHT: return "SHF";
            case KeyEvent.KEYCODE_CTRL_LEFT:
            case KeyEvent.KEYCODE_CTRL_RIGHT: return "CTR";
            case KeyEvent.KEYCODE_ALT_LEFT:
            case KeyEvent.KEYCODE_ALT_RIGHT: return "ALT";
            case KeyEvent.KEYCODE_MOVE_HOME: return "HM";
            case KeyEvent.KEYCODE_MOVE_END: return "END";
            case KeyEvent.KEYCODE_PAGE_UP: return "PGU";
            case KeyEvent.KEYCODE_PAGE_DOWN: return "PGD";
            case KeyEvent.KEYCODE_F1: return "F1";
            case KeyEvent.KEYCODE_F2: return "F2";
            case KeyEvent.KEYCODE_F3: return "F3";
            case KeyEvent.KEYCODE_F4: return "F4";
            case KeyEvent.KEYCODE_F5: return "F5";
            case KeyEvent.KEYCODE_F6: return "F6";
            case KeyEvent.KEYCODE_F7: return "F7";
            case KeyEvent.KEYCODE_F8: return "F8";
            case KeyEvent.KEYCODE_F9: return "F9";
            case KeyEvent.KEYCODE_F10: return "F10";
            case KeyEvent.KEYCODE_F11: return "F11";
            case KeyEvent.KEYCODE_F12: return "F12";
            default:
                if (unicodeChar > 32 && unicodeChar < 127) {
                    return String.valueOf((char) unicodeChar).toUpperCase();
                }
                String label = KeyEvent.keyCodeToString(keycode);
                if (label.startsWith("KEYCODE_")) {
                    label = label.substring(8);
                }
                if (label.length() > 4) {
                    return label.substring(0, 4);
                } else {
                    return label;
                }
        }
    }
}

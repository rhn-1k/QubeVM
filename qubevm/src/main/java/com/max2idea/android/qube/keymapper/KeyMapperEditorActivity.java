/*
Copyright (C) Max Kastanas 2012
Copyright (C) Rhn 2026
 */
package com.max2idea.android.qube.keymapper;

import android.app.Activity;
import android.content.Intent;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.text.InputFilter;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.PopupWindow;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.slider.Slider;
import com.google.android.material.textfield.TextInputEditText;
import com.max2idea.android.qube.main.Config;
import com.max2idea.android.qube.main.QubeSettingsManager;
import com.max2idea.android.qube.toast.ToastUtils;
import com.max2idea.android.qube.utils.ThemeUtils;
import com.google.android.material.textfield.TextInputLayout;
import com.max2idea.android.qube.ui.TextInputs;
import com.qube.emu.lib.R;

import androidx.appcompat.app.AlertDialog;
import com.max2idea.android.qube.keyboard.KeyboardUtils;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

// Full-screen landscape Winlator-style key mapper editor with MD3 styling
public class KeyMapperEditorActivity extends AppCompatActivity implements KeySurfaceView.OnElementListener {

    private static final int[] BINDING_KEY_CODES = new int[]{
            KeyEvent.KEYCODE_W, KeyEvent.KEYCODE_A, KeyEvent.KEYCODE_S, KeyEvent.KEYCODE_D,
            KeyEvent.KEYCODE_E, KeyEvent.KEYCODE_Q, KeyEvent.KEYCODE_R, KeyEvent.KEYCODE_F,
            KeyEvent.KEYCODE_C, KeyEvent.KEYCODE_V, KeyEvent.KEYCODE_X, KeyEvent.KEYCODE_Z,
            KeyEvent.KEYCODE_G, KeyEvent.KEYCODE_I, KeyEvent.KEYCODE_J, KeyEvent.KEYCODE_K,
            KeyEvent.KEYCODE_L, KeyEvent.KEYCODE_M, KeyEvent.KEYCODE_N, KeyEvent.KEYCODE_O,
            KeyEvent.KEYCODE_P, KeyEvent.KEYCODE_T, KeyEvent.KEYCODE_U, KeyEvent.KEYCODE_Y,
            KeyEvent.KEYCODE_B, KeyEvent.KEYCODE_H,
            KeyEvent.KEYCODE_0, KeyEvent.KEYCODE_1, KeyEvent.KEYCODE_2, KeyEvent.KEYCODE_3,
            KeyEvent.KEYCODE_4, KeyEvent.KEYCODE_5, KeyEvent.KEYCODE_6, KeyEvent.KEYCODE_7,
            KeyEvent.KEYCODE_8, KeyEvent.KEYCODE_9,
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT,
            KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_ESCAPE,
            KeyEvent.KEYCODE_TAB, KeyEvent.KEYCODE_DEL, KeyEvent.KEYCODE_FORWARD_DEL,
            KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_CTRL_LEFT, KeyEvent.KEYCODE_ALT_LEFT,
            KeyEvent.KEYCODE_MOVE_HOME, KeyEvent.KEYCODE_MOVE_END,
            KeyEvent.KEYCODE_PAGE_UP, KeyEvent.KEYCODE_PAGE_DOWN,
            KeyEvent.KEYCODE_F1, KeyEvent.KEYCODE_F2, KeyEvent.KEYCODE_F3, KeyEvent.KEYCODE_F4,
            KeyEvent.KEYCODE_F5, KeyEvent.KEYCODE_F6, KeyEvent.KEYCODE_F7, KeyEvent.KEYCODE_F8,
            KeyEvent.KEYCODE_F9, KeyEvent.KEYCODE_F10, KeyEvent.KEYCODE_F11, KeyEvent.KEYCODE_F12
    };

    private static final String[] BINDING_KEY_LABELS = new String[]{
            "W", "A", "S", "D", "E", "Q", "R", "F",
            "C", "V", "X", "Z", "G", "I", "J", "K",
            "L", "M", "N", "O", "P", "T", "U", "Y",
            "B", "H",
            "0", "1", "2", "3", "4", "5", "6", "7", "8", "9",
            "Arrow Up", "Arrow Down", "Arrow Left", "Arrow Right",
            "Space", "Enter", "Esc", "Tab", "Backspace", "Delete",
            "Shift", "Ctrl", "Alt", "Home", "End", "Page Up", "Page Down",
            "F1", "F2", "F3", "F4", "F5", "F6", "F7", "F8", "F9", "F10", "F11", "F12"
    };

    private static final int[] BINDING_MOUSE_BUTTONS = new int[]{
            Config.MOUSE_BUTTON_LEFT,
            Config.MOUSE_BUTTON_RIGHT,
            Config.MOUSE_BUTTON_MIDDLE
    };

    private static final String[] BINDING_MOUSE_LABELS = new String[]{
            "Left Click (LMB)",
            "Right Click (RMB)",
            "Middle Click (MMB)"
    };

    private static final int[] GAMEPAD_KEY_CODES = new int[]{
            KeyEvent.KEYCODE_BUTTON_A,
            KeyEvent.KEYCODE_BUTTON_B,
            KeyEvent.KEYCODE_BUTTON_X,
            KeyEvent.KEYCODE_BUTTON_Y,
            KeyEvent.KEYCODE_BUTTON_L1,
            KeyEvent.KEYCODE_BUTTON_R1,
            KeyEvent.KEYCODE_BUTTON_L2,
            KeyEvent.KEYCODE_BUTTON_R2,
            KeyEvent.KEYCODE_BUTTON_START,
            KeyEvent.KEYCODE_BUTTON_SELECT,
            KeyEvent.KEYCODE_DPAD_UP,
            KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_LEFT,
            KeyEvent.KEYCODE_DPAD_RIGHT
    };

    private static final String[] GAMEPAD_KEY_LABELS = new String[]{
            "A", "B", "X", "Y", "L1", "R1", "L2", "R2",
            "Start", "Select", "D-Pad Up", "D-Pad Down", "D-Pad Left", "D-Pad Right"
    };

    private static final String[] ICON_LABELS = new String[]{
            "None (Text)", "Arrow Up", "Arrow Down", "Arrow Left", "Arrow Right",
            "Keyboard", "Mouse", "Play", "Super", "Settings", "Zoom"
    };

    private final List<KeyMapper> profiles = new ArrayList<>();
    private KeyMapper activeMapper;
    private FrameLayout container;
    private KeySurfaceView surfaceView;
    private View toolbox;
    private TextView profileNameView;
    private MaterialButton removeButton;
    private MaterialButton settingsButton;

    private float toolboxDragX;
    private float toolboxDragY;
    private PopupWindow activeSettingsPopup;

    // Launches SAF save dialog to export the active profile as JSON
    private final ActivityResultLauncher<Intent> exportProfileLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() != Activity.RESULT_OK || result.getData() == null)
                    return;
                Uri uri = result.getData().getData();
                if (uri == null)
                    return;
                boolean ok = KeyMapManager.exportProfile(this, activeMapper, uri);
                if (ok) {
                    ToastUtils.toastShort(this, getString(R.string.KeyMapperExportSuccess));
                } else {
                    ToastUtils.toastShort(this, getString(R.string.KeyMapperExportFailed));
                }
            });

    // Launches SAF open dialog to import a profile JSON file
    private final ActivityResultLauncher<Intent> importProfileLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() != Activity.RESULT_OK || result.getData() == null)
                    return;
                Uri uri = result.getData().getData();
                if (uri == null)
                    return;
                KeyMapper imported = KeyMapManager.importProfile(this, uri);
                if (imported == null) {
                    ToastUtils.toastShort(this, getString(R.string.KeyMapperImportFailed));
                    return;
                }
                int existingIdx = -1;
                for (int i = 0; i < profiles.size(); i++) {
                    if (imported.name.equalsIgnoreCase(profiles.get(i).name)) {
                        existingIdx = i;
                        break;
                    }
                }
                if (existingIdx != -1) {
                    profiles.set(existingIdx, imported);
                } else {
                    profiles.add(imported);
                }
                setActiveProfile(imported);
                saveCurrentProfiles();
                ToastUtils.toastShort(this, getString(R.string.KeyMapperImportSuccess, imported.name));
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ThemeUtils.trackNightMode(this);
        setContentView(R.layout.activity_key_mapper_editor);
        enableFullscreen();

        container = findViewById(R.id.FLContainer);
        toolbox = findViewById(R.id.kmToolbox);
        profileNameView = findViewById(R.id.TVProfileName);
        removeButton = findViewById(R.id.BTRemoveElement);
        settingsButton = findViewById(R.id.BTElementSettings);

        surfaceView = new KeySurfaceView(this, true);
        surfaceView.setOnElementListener(this);
        container.addView(surfaceView, 0, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));

        setupToolboxDrag();
        setupToolbarButtons();
        loadOrCreateProfiles();
        updateActionButtons();
    }

    @Override
    public void onConfigurationChanged(@NonNull Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        ThemeUtils.recreateIfThemeChanged(this, newConfig);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (activeSettingsPopup != null && activeSettingsPopup.isShowing()) {
            activeSettingsPopup.dismiss();
        }
        saveCurrentProfiles();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        surfaceView.releaseAll();
    }

    private void enableFullscreen() {
        WindowInsetsController controller = getWindow().getInsetsController();
        if (controller != null) {
            controller.hide(WindowInsets.Type.systemBars());
            controller.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        }
    }

    // Mirrors Winlator ControlsEditorActivity toolbox drag clamped inside parent bounds
    private void setupToolboxDrag() {
        View moveHandle = findViewById(R.id.BTMove);
        moveHandle.setOnTouchListener((v, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    toolboxDragX = event.getX();
                    toolboxDragY = event.getY();
                    return true;
                case MotionEvent.ACTION_MOVE: {
                    float pad = getResources().getDisplayMetrics().density * 8f;
                    float nextX = toolbox.getX() + (event.getX() - toolboxDragX);
                    float nextY = toolbox.getY() + (event.getY() - toolboxDragY);
                    float maxX = Math.max(pad, container.getWidth() - toolbox.getWidth() - pad);
                    float maxY = Math.max(pad, container.getHeight() - toolbox.getHeight() - pad);
                    toolbox.setX(Math.max(pad, Math.min(maxX, nextX)));
                    toolbox.setY(Math.max(pad, Math.min(maxY, nextY)));
                    return true;
                }
                default:
                    return false;
            }
        });
    }

    private void setupToolbarButtons() {
        findViewById(R.id.LLProfileSelector).setOnClickListener(v -> showProfileMenu());
        findViewById(R.id.BTAddElement).setOnClickListener(v -> addElementAtCursor());
        removeButton.setOnClickListener(v -> removeSelectedElement());
        settingsButton.setOnClickListener(v -> openElementSettings(v));
        findViewById(R.id.BTCloseEditor).setOnClickListener(v -> {
            saveCurrentProfiles();
            finish();
        });
    }

    private void loadOrCreateProfiles() {
        profiles.clear();
        profiles.addAll(KeyMapManager.loadProfiles(this));
        if (profiles.isEmpty()) {
            setActiveProfile(null);
            return;
        }
        String activeName = QubeSettingsManager.getKeyMapperActiveProfile(this);
        KeyMapper target = profiles.get(0);
        for (KeyMapper km : profiles) {
            if (activeName.equals(km.name)) {
                target = km;
                break;
            }
        }
        setActiveProfile(target);
    }

    private void setActiveProfile(KeyMapper mapper) {
        activeMapper = mapper;
        if (mapper != null) {
            profileNameView.setText(mapper.name);
        } else {
            profileNameView.setText(R.string.none);
        }
        surfaceView.setKeyMapper(mapper);
        updateActionButtons();
    }

    private void saveCurrentProfiles() {
        KeyMapManager.saveProfiles(this, profiles);
    }

    private void updateActionButtons() {
        boolean hasSelection = surfaceView.getSelectedElement() != null;
        removeButton.setEnabled(hasSelection);
        float alpha;
        if (hasSelection) {
            alpha = 1f;
        } else {
            alpha = 0.45f;
        }
        removeButton.setAlpha(alpha);
        settingsButton.setEnabled(hasSelection);
        settingsButton.setAlpha(alpha);
    }

    private void addElementAtCursor() {
        if (activeMapper == null) {
            showNewProfileDialog();
            return;
        }
        KeyMapper.KeyMapping element = activeMapper.addElementAt(
                surfaceView.getCursorNormX(), surfaceView.getCursorNormY());
        surfaceView.selectElement(element);
        saveCurrentProfiles();
    }

    private void removeSelectedElement() {
        KeyMapper.KeyMapping selected = surfaceView.getSelectedElement();
        if (activeMapper == null || selected == null) {
            ToastUtils.toastShort(this, getString(R.string.KeyMapperSelectElementFirst));
            return;
        }
        activeMapper.removeElement(selected);
        surfaceView.clearSelection();
        saveCurrentProfiles();
    }

    // Opens a Winlator-style floating PopupWindow anchored to the toolbox button with live preview
    private void openElementSettings(View anchorView) {
        if (activeSettingsPopup != null && activeSettingsPopup.isShowing()) {
            activeSettingsPopup.dismiss();
            return;
        }
        KeyMapper.KeyMapping element = surfaceView.getSelectedElement();
        if (element == null) {
            ToastUtils.toastShort(this, getString(R.string.KeyMapperSelectElementFirst));
            return;
        }

        View popupView = LayoutInflater.from(this)
                .inflate(R.layout.dialog_key_mapper_element_settings, null, false);

        Spinner typeSpinner = popupView.findViewById(R.id.SType);
        View shapeSection = popupView.findViewById(R.id.LLShape);
        Spinner shapeSpinner = popupView.findViewById(R.id.SShape);
        View rangeSection = popupView.findViewById(R.id.LLRange);
        Spinner rangeSpinner = popupView.findViewById(R.id.SRange);
        View orientSection = popupView.findViewById(R.id.LLOrientation);
        Spinner orientSpinner = popupView.findViewById(R.id.SOrientation);
        View iconSection = popupView.findViewById(R.id.LLIcon);
        Spinner iconSpinner = popupView.findViewById(R.id.SIcon);
        Slider scaleSlider = popupView.findViewById(R.id.SLScale);
        TextView scaleValue = popupView.findViewById(R.id.TVScaleValue);
        Slider opacitySlider = popupView.findViewById(R.id.SLOpacity);
        TextView opacityValue = popupView.findViewById(R.id.TVOpacityValue);
        TextInputLayout customTextLayout = popupView.findViewById(R.id.TILCustomText);
        TextInputEditText customTextInput = (TextInputEditText) customTextLayout.getEditText();
        // the shared layout has no hint or limit so set them here
        customTextLayout.setHint(R.string.KeyMapperCustomText);
        customTextLayout.setCounterEnabled(true);
        customTextLayout.setCounterMaxLength(8);
        customTextInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        customTextInput.setFilters(new InputFilter[]{new InputFilter.LengthFilter(8)});
        MaterialSwitch toggleSwitch = popupView.findViewById(R.id.SWToggleSwitch);
        MaterialSwitch repeatSwitch = popupView.findViewById(R.id.SWRepeatKey);
        View bindingsSection = popupView.findViewById(R.id.LLBindingsSection);
        LinearLayout bindingsContainer = popupView.findViewById(R.id.LLBindings);
        MaterialButton addBindingBtn = popupView.findViewById(R.id.BTAddBinding);

        List<View> bindingRows = new ArrayList<>();

        // Saves all currently selected bindings back onto the control live
        Runnable applyBindings = () -> {
            element.clearBindings();
            for (View row : bindingRows) {
                Spinner typeSp = row.findViewById(R.id.SBindingType);
                Spinner valSp = row.findViewById(R.id.SBinding);
                int type = typeSp.getSelectedItemPosition();
                int valPos = valSp.getSelectedItemPosition();
                if (type == 1 && valPos >= 0 && valPos < BINDING_KEY_CODES.length) {
                    element.addKeyCodeRaw(BINDING_KEY_CODES[valPos], -1);
                } else if (type == 1 && valPos == BINDING_KEY_CODES.length && row.getTag() != null) {
                    element.addKeyCodeRaw((Integer) row.getTag(), -1);
                } else if (type == 2 && valPos >= 0 && valPos < BINDING_MOUSE_BUTTONS.length) {
                    element.addMouseButton(BINDING_MOUSE_BUTTONS[valPos]);
                }
            }
            surfaceView.refreshView();
        };

        String[] typeLabels = new String[]{
                getString(R.string.KeyMapperTypeButton),
                getString(R.string.KeyMapperTypeDpad),
                getString(R.string.KeyMapperTypeStick),
                getString(R.string.KeyMapperTypeTrackpad),
                getString(R.string.KeyMapperTypeRange),
                getString(R.string.KeyMapperTypeRadial)
        };
        typeSpinner.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, typeLabels));
        typeSpinner.setSelection(element.getType().ordinal(), false);

        String[] shapeLabels = new String[]{
                getString(R.string.KeyMapperShapeCircle),
                getString(R.string.KeyMapperShapeRect),
                getString(R.string.KeyMapperShapeRoundRect),
                getString(R.string.KeyMapperShapeSquare)
        };
        shapeSpinner.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, shapeLabels));
        shapeSpinner.setSelection(element.getShape().ordinal(), false);

        String[] rangeLabels = new String[]{
                getString(R.string.KeyMapperRangeAz),
                getString(R.string.KeyMapperRange09),
                getString(R.string.KeyMapperRangeF1f12),
                getString(R.string.KeyMapperRangeNp0np9)
        };
        rangeSpinner.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, rangeLabels));
        rangeSpinner.setSelection(element.getRange().ordinal(), false);

        String[] orientLabels = new String[]{
                getString(R.string.KeyMapperOrientationHorizontal),
                getString(R.string.KeyMapperOrientationVertical)
        };
        orientSpinner.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, orientLabels));
        orientSpinner.setSelection(element.getOrientation(), false);

        iconSpinner.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, ICON_LABELS));
        iconSpinner.setSelection(Math.min(ICON_LABELS.length - 1, element.getIconId()), false);

        Runnable syncVisibility = () -> {
            KeyMapper.Type t = KeyMapper.Type.values()[typeSpinner.getSelectedItemPosition()];
            boolean isButton = t == KeyMapper.Type.BUTTON;
            boolean isRange = t == KeyMapper.Type.RANGE_BUTTON;
            boolean isTrackpad = t == KeyMapper.Type.TRACKPAD;
            boolean isRadial = t == KeyMapper.Type.RADIAL_MENU;
            if (isButton) {
                shapeSection.setVisibility(View.VISIBLE);
                toggleSwitch.setVisibility(View.VISIBLE);
                repeatSwitch.setVisibility(View.VISIBLE);
            } else {
                shapeSection.setVisibility(View.GONE);
                toggleSwitch.setVisibility(View.GONE);
                repeatSwitch.setVisibility(View.GONE);
            }
            if (isButton || isRadial) {
                iconSection.setVisibility(View.VISIBLE);
                customTextLayout.setVisibility(View.VISIBLE);
            } else {
                iconSection.setVisibility(View.GONE);
                customTextLayout.setVisibility(View.GONE);
            }
            if (isRange) {
                rangeSection.setVisibility(View.VISIBLE);
                orientSection.setVisibility(View.VISIBLE);
            } else {
                rangeSection.setVisibility(View.GONE);
                orientSection.setVisibility(View.GONE);
            }
            if (isRange || isTrackpad) {
                bindingsSection.setVisibility(View.GONE);
            } else {
                bindingsSection.setVisibility(View.VISIBLE);
            }
        };
        syncVisibility.run();

        // compare against current values; setSelection(..., false) may skip the initial callback
        typeSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                syncVisibility.run();
                KeyMapper.Type t = KeyMapper.Type.values()[position];
                if (t == element.getType()) {
                    return;
                }
                element.setType(t);
                if ((t == KeyMapper.Type.D_PAD || t == KeyMapper.Type.STICK) && element.getKeyCodes().size() < 4) {
                    element.applyDefaultBindingsForType(t);
                    // rebuild the rows or closing the popup writes the old ones back
                    bindingsContainer.removeAllViews();
                    bindingRows.clear();
                    for (int keyCode : element.getKeyCodes()) {
                        addBindingRow(bindingsContainer, bindingRows, 1, indexOfKey(keyCode), keyCode);
                    }
                }
                surfaceView.refreshView();
                saveCurrentProfiles();
            }
            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        shapeSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                KeyMapper.Shape s = KeyMapper.Shape.values()[position];
                if (s == element.getShape()) {
                    return;
                }
                element.setShape(s);
                surfaceView.refreshView();
                saveCurrentProfiles();
            }
            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        rangeSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                KeyMapper.Range r = KeyMapper.Range.values()[position];
                if (r == element.getRange()) {
                    return;
                }
                element.setRange(r);
                surfaceView.refreshView();
                saveCurrentProfiles();
            }
            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        orientSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (position == element.getOrientation()) {
                    return;
                }
                element.setOrientation(position);
                surfaceView.refreshView();
                saveCurrentProfiles();
            }
            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        iconSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (position == element.getIconId()) {
                    return;
                }
                element.setIconId(position);
                surfaceView.refreshView();
                saveCurrentProfiles();
            }
            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        int currentScale = Math.max(50, Math.min(300, Math.round(element.getScale() * 20f) * 5));
        scaleSlider.setValue(currentScale);
        scaleValue.setText(currentScale + "%");
        scaleSlider.addOnChangeListener((slider, value, fromUser) -> {
            int pct = Math.round(value);
            scaleValue.setText(pct + "%");
            element.setScale(pct / 100f);
            surfaceView.refreshView();
        });

        int currentOpacity = Math.max(10, Math.min(100, Math.round(element.getOpacity() * 20f) * 5));
        opacitySlider.setValue(currentOpacity);
        opacityValue.setText(currentOpacity + "%");
        opacitySlider.addOnChangeListener((slider, value, fromUser) -> {
            int pct = Math.round(value);
            opacityValue.setText(pct + "%");
            element.setOpacity(pct / 100f);
            surfaceView.refreshView();
        });

        customTextInput.setText(element.getCustomText());
        customTextInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }
            @Override
            public void afterTextChanged(Editable s) {
                element.setCustomText(s.toString().trim());
                surfaceView.refreshView();
            }
        });

        toggleSwitch.setChecked(element.isToggleSwitch());
        toggleSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            element.setToggleSwitch(isChecked);
            surfaceView.refreshView();
            saveCurrentProfiles();
        });

        repeatSwitch.setChecked(element.isRepeat());
        repeatSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            element.setRepeat(isChecked);
            surfaceView.refreshView();
            saveCurrentProfiles();
        });

        for (int keyCode : element.getKeyCodes()) {
            addBindingRow(bindingsContainer, bindingRows, 1, indexOfKey(keyCode), keyCode);
        }
        for (int btn : element.getMouseButtons()) {
            addBindingRow(bindingsContainer, bindingRows, 2, indexOfMouse(btn), 0);
        }
        if (bindingRows.isEmpty()) {
            addBindingRow(bindingsContainer, bindingRows, 0, 0, 0);
        }

        addBindingBtn.setOnClickListener(v -> {
            if (bindingRows.size() >= KeyMapper.KeyMapping.MAX_KEY_MOUSE_BTNS) {
                ToastUtils.toastShort(this, getString(R.string.TooManyKeysButtons));
                return;
            }
            addBindingRow(bindingsContainer, bindingRows, 1, 0, 0);
        });

        // Match Winlator 340dp floating popup width without dimming the editor canvas
        float density = getResources().getDisplayMetrics().density;
        int popupWidth = Math.round(340f * density);
        int maxPopupHeight = Math.max(Math.round(220f * density), container.getHeight() - Math.round(72f * density));
        PopupWindow popupWindow = new PopupWindow(popupView, popupWidth, maxPopupHeight, true);
        popupWindow.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        popupWindow.setOutsideTouchable(true);
        popupWindow.setElevation(8f * density);
        popupWindow.setOnDismissListener(() -> {
            activeSettingsPopup = null;
            applyBindings.run();
            saveCurrentProfiles();
        });

        // drop text focus once the keyboard closes
        popupView.setFocusableInTouchMode(true);
        KeyboardUtils.clearImeFocus(popupView, popupView);

        activeSettingsPopup = popupWindow;
        popupWindow.showAsDropDown(anchorView, 0, Math.round(6f * density));
    }

    private void addBindingRow(LinearLayout container, List<View> rows, int initialType, int initialValIdx, int keyCode) {
        View row = LayoutInflater.from(this)
                .inflate(R.layout.item_key_mapper_binding, container, false);
        Spinner typeSpinner = row.findViewById(R.id.SBindingType);
        Spinner valueSpinner = row.findViewById(R.id.SBinding);
        MaterialButton removeBtn = row.findViewById(R.id.BTRemoveBinding);

        String[] types = new String[]{
                getString(R.string.KeyMapperBindingNone),
                getString(R.string.KeyMapperBindingKeyboard),
                getString(R.string.KeyMapperBindingMouse)
        };
        typeSpinner.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, types));

        // keep a key that is not in the list as an extra entry
        boolean unlisted = initialType == 1 && initialValIdx < 0;
        if (unlisted) {
            row.setTag(keyCode);
            initialValIdx = BINDING_KEY_LABELS.length;
        }
        final int[] pendingVal = new int[]{Math.max(0, initialValIdx)};
        Runnable populateValues = () -> {
            int t = typeSpinner.getSelectedItemPosition();
            String[] values;
            if (t == 1 && unlisted) {
                values = Arrays.copyOf(BINDING_KEY_LABELS, BINDING_KEY_LABELS.length + 1);
                values[BINDING_KEY_LABELS.length] = KeyEvent.keyCodeToString(keyCode);
            } else if (t == 1) {
                values = BINDING_KEY_LABELS;
            } else if (t == 2) {
                values = BINDING_MOUSE_LABELS;
            } else {
                values = new String[]{getString(R.string.KeyMapperBindingNone)};
            }
            valueSpinner.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, values));
            valueSpinner.setEnabled(t != 0);
            if (pendingVal[0] >= 0 && pendingVal[0] < values.length) {
                valueSpinner.setSelection(pendingVal[0]);
            }
            pendingVal[0] = 0;
        };

        typeSpinner.setSelection(initialType);
        populateValues.run();
        final int[] lastType = new int[]{initialType};
        typeSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (position == lastType[0]) {
                    return;
                }
                lastType[0] = position;
                populateValues.run();
            }
            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        removeBtn.setOnClickListener(v -> {
            container.removeView(row);
            rows.remove(row);
        });

        rows.add(row);
        container.addView(row);
    }

    // Opens the physical gamepad mapping dialog for the active profile
    private void showControllerBindingsDialog() {
        View dialogView = LayoutInflater.from(this)
                .inflate(R.layout.dialog_key_mapper_controller_bindings, null, false);
        LinearLayout rowsContainer = dialogView.findViewById(R.id.LLControllerBindings);
        MaterialButton addBtn = dialogView.findViewById(R.id.BTAddControllerBinding);

        List<View> rows = new ArrayList<>();
        for (KeyMapper.ControllerBinding cb : activeMapper.getControllerBindings()) {
            addControllerBindingRow(rowsContainer, rows, cb.gamepadKeyCode, cb.isMouse, cb.targetCode);
        }
        if (rows.isEmpty()) {
            addControllerBindingRow(rowsContainer, rows, KeyEvent.KEYCODE_BUTTON_A, false, KeyEvent.KEYCODE_SPACE);
        }

        addBtn.setOnClickListener(v ->
                addControllerBindingRow(rowsContainer, rows, KeyEvent.KEYCODE_BUTTON_A, false, KeyEvent.KEYCODE_SPACE));

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.KeyMapperControllerBindings)
                .setView(dialogView)
                .setPositiveButton(R.string.Ok, (dialog, which) -> {
                    activeMapper.getControllerBindings().clear();
                    for (View row : rows) {
                        Spinner gpSp = row.findViewById(R.id.SBindingType);
                        Spinner valSp = row.findViewById(R.id.SBinding);
                        int gpIdx = gpSp.getSelectedItemPosition();
                        int valIdx = valSp.getSelectedItemPosition();
                        if (gpIdx >= 0 && gpIdx < GAMEPAD_KEY_CODES.length && valIdx >= 0) {
                            if (valIdx < BINDING_KEY_CODES.length) {
                                activeMapper.getControllerBindings().add(new KeyMapper.ControllerBinding(
                                        GAMEPAD_KEY_CODES[gpIdx], false, BINDING_KEY_CODES[valIdx]));
                            } else if (valIdx == BINDING_KEY_CODES.length + BINDING_MOUSE_BUTTONS.length
                                    && row.getTag() != null) {
                                activeMapper.getControllerBindings().add(new KeyMapper.ControllerBinding(
                                        GAMEPAD_KEY_CODES[gpIdx], false, (Integer) row.getTag()));
                            } else {
                                int mIdx = valIdx - BINDING_KEY_CODES.length;
                                if (mIdx < BINDING_MOUSE_BUTTONS.length) {
                                    activeMapper.getControllerBindings().add(new KeyMapper.ControllerBinding(
                                            GAMEPAD_KEY_CODES[gpIdx], true, BINDING_MOUSE_BUTTONS[mIdx]));
                                }
                            }
                        }
                    }
                    saveCurrentProfiles();
                })
                .setNegativeButton(R.string.Cancel, null)
                .show();
    }

    private void addControllerBindingRow(LinearLayout container, List<View> rows,
                                         int gamepadKeyCode, boolean isMouse, int targetCode) {
        View row = LayoutInflater.from(this)
                .inflate(R.layout.item_key_mapper_binding, container, false);
        Spinner gpSpinner = row.findViewById(R.id.SBindingType);
        Spinner targetSpinner = row.findViewById(R.id.SBinding);
        MaterialButton removeBtn = row.findViewById(R.id.BTRemoveBinding);

        gpSpinner.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, GAMEPAD_KEY_LABELS));
        int gpIdx = 0;
        for (int i = 0; i < GAMEPAD_KEY_CODES.length; i++) {
            if (GAMEPAD_KEY_CODES[i] == gamepadKeyCode) {
                gpIdx = i;
                break;
            }
        }
        gpSpinner.setSelection(gpIdx);

        String[] combined = new String[BINDING_KEY_LABELS.length + BINDING_MOUSE_LABELS.length];
        System.arraycopy(BINDING_KEY_LABELS, 0, combined, 0, BINDING_KEY_LABELS.length);
        System.arraycopy(BINDING_MOUSE_LABELS, 0, combined, BINDING_KEY_LABELS.length, BINDING_MOUSE_LABELS.length);
        targetSpinner.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, combined));
        int targetIdx;
        if (!isMouse && indexOfKey(targetCode) < 0) {
            String[] extended = Arrays.copyOf(combined, combined.length + 1);
            extended[combined.length] = KeyEvent.keyCodeToString(targetCode);
            combined = extended;
            row.setTag(targetCode);
            targetSpinner.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, combined));
            targetIdx = combined.length - 1;
        } else if (isMouse) {
            targetIdx = BINDING_KEY_LABELS.length + indexOfMouse(targetCode);
        } else {
            targetIdx = indexOfKey(targetCode);
        }
        targetSpinner.setSelection(Math.max(0, Math.min(combined.length - 1, targetIdx)));

        removeBtn.setOnClickListener(v -> {
            container.removeView(row);
            rows.remove(row);
        });
        rows.add(row);
        container.addView(row);
    }

    private int indexOfKey(int keyCode) {
        for (int i = 0; i < BINDING_KEY_CODES.length; i++) {
            if (BINDING_KEY_CODES[i] == keyCode)
                return i;
        }
        return -1;
    }

    private int indexOfMouse(int button) {
        for (int i = 0; i < BINDING_MOUSE_BUTTONS.length; i++) {
            if (BINDING_MOUSE_BUTTONS[i] == button)
                return i;
        }
        return 0;
    }

    private void showProfileMenu() {
        if (activeMapper == null) {
            String[] emptyActions = new String[]{
                    getString(R.string.AddKeyMapper),
                    getString(R.string.KeyMapperImportProfile)
            };
            new MaterialAlertDialogBuilder(this)
                    .setTitle(R.string.KeyMapper)
                    .setItems(emptyActions, (dialog, which) -> {
                        if (which == 0) {
                            showNewProfileDialog();
                        } else {
                            launchImportProfile();
                        }
                    })
                    .setNegativeButton(R.string.Cancel, null)
                    .show();
            return;
        }
        String[] actions = new String[]{
                getString(R.string.KeyMapperSwitchProfile),
                getString(R.string.AddKeyMapper),
                getString(R.string.KeyMapperDuplicateProfile),
                getString(R.string.KeyMapperRenameProfile),
                getString(R.string.KeyMapperControllerBindings),
                getString(R.string.KeyMapperExportProfile),
                getString(R.string.KeyMapperImportProfile),
                getString(R.string.RemoveKeyMapper)
        };
        new MaterialAlertDialogBuilder(this)
                .setTitle(activeMapper.name)
                .setItems(actions, (dialog, which) -> {
                    switch (which) {
                        case 0: showSwitchProfileDialog(); break;
                        case 1: showNewProfileDialog(); break;
                        case 2: duplicateCurrentProfile(); break;
                        case 3: showRenameProfileDialog(); break;
                        case 4: showControllerBindingsDialog(); break;
                        case 5: launchExportProfile(); break;
                        case 6: launchImportProfile(); break;
                        case 7: showDeleteProfileDialog(); break;
                    }
                })
                .setNegativeButton(R.string.Cancel, null)
                .show();
    }

    private void duplicateCurrentProfile() {
        String baseName = activeMapper.name + " " + getString(R.string.KeyMapperDuplicateSuffix);
        String uniqueName = baseName;
        int n = 2;
        while (profileNameExists(uniqueName)) {
            uniqueName = baseName + " " + n++;
        }
        KeyMapper copy = activeMapper.duplicate(uniqueName);
        profiles.add(copy);
        setActiveProfile(copy);
        saveCurrentProfiles();
    }

    private boolean profileNameExists(String name) {
        for (KeyMapper km : profiles) {
            if (name.equalsIgnoreCase(km.name))
                return true;
        }
        return false;
    }

    private void launchExportProfile() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/json");
        intent.putExtra(Intent.EXTRA_TITLE, KeyMapManager.makeSafeFileName(activeMapper.name));
        exportProfileLauncher.launch(intent);
    }

    private void launchImportProfile() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/json");
        intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"application/json", "text/plain", "*/*"});
        importProfileLauncher.launch(intent);
    }

    private void showSwitchProfileDialog() {
        String[] names = new String[profiles.size()];
        int checked = 0;
        for (int i = 0; i < profiles.size(); i++) {
            names[i] = profiles.get(i).name;
            if (profiles.get(i) == activeMapper)
                checked = i;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.KeyMapperSwitchProfile)
                .setSingleChoiceItems(names, checked, (dialog, which) -> {
                    setActiveProfile(profiles.get(which));
                    dialog.dismiss();
                })
                .setNegativeButton(R.string.Cancel, null)
                .show();
    }

    private void showNewProfileDialog() {
        LinearLayout content = TextInputs.newContainer(this);
        TextInputLayout inputLayout = TextInputs.add(content);
        inputLayout.setHint(getString(R.string.KeyMapperName));
        TextInputEditText input = (TextInputEditText) inputLayout.getEditText();
        AlertDialog alertDialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.AddKeyMapper)
                .setView(content)
                .setPositiveButton(R.string.Create, (dialog, which) -> {
                    String name = "";
                    if (input != null && input.getText() != null) {
                        name = input.getText().toString().trim();
                    }
                    if (name.isEmpty())
                        return;
                    if (profileNameExists(name)) {
                        ToastUtils.toastShort(this, getString(R.string.MapperExistsChooseAnotherName));
                        return;
                    }
                    KeyMapper created = new KeyMapper(name);
                    profiles.add(created);
                    setActiveProfile(created);
                    saveCurrentProfiles();
                })
                .setNegativeButton(R.string.Cancel, null)
                .show();
        KeyboardUtils.clearImeFocus(alertDialog.getWindow().getDecorView(), content);
    }

    private void showRenameProfileDialog() {
        LinearLayout content = TextInputs.newContainer(this);
        TextInputLayout inputLayout = TextInputs.add(content);
        inputLayout.setHint(getString(R.string.KeyMapperName));
        TextInputEditText input = (TextInputEditText) inputLayout.getEditText();
        if (input != null) {
            input.setText(activeMapper.name);
        }
        AlertDialog alertDialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.KeyMapperRenameProfile)
                .setView(content)
                .setPositiveButton(R.string.Ok, (dialog, which) -> {
                    String name = "";
                    if (input != null && input.getText() != null) {
                        name = input.getText().toString().trim();
                    }
                    if (name.isEmpty())
                        return;
                    for (KeyMapper km : profiles) {
                        if (km != activeMapper && name.equalsIgnoreCase(km.name)) {
                            ToastUtils.toastShort(this, getString(R.string.MapperExistsChooseAnotherName));
                            return;
                        }
                    }
                    String oldName = activeMapper.name;
                    activeMapper.name = name;
                    profileNameView.setText(name);
                    if (oldName.equals(QubeSettingsManager.getKeyMapperActiveProfile(this))) {
                        QubeSettingsManager.setKeyMapperActiveProfile(this, name);
                    }
                    saveCurrentProfiles();
                })
                .setNegativeButton(R.string.Cancel, null)
                .show();
        KeyboardUtils.clearImeFocus(alertDialog.getWindow().getDecorView(), content);
    }

    private void showDeleteProfileDialog() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.DeleteKeyMapper)
                .setMessage(activeMapper.name)
                .setPositiveButton(R.string.Delete, (dialog, which) -> {
                    String deletedName = activeMapper.name;
                    profiles.remove(activeMapper);
                    if (deletedName.equals(QubeSettingsManager.getKeyMapperActiveProfile(this))) {
                        QubeSettingsManager.setKeyMapperActiveProfile(this, "");
                    }
                    if (profiles.isEmpty()) {
                        setActiveProfile(null);
                    } else {
                        setActiveProfile(profiles.get(0));
                    }
                    saveCurrentProfiles();
                })
                .setNegativeButton(R.string.Cancel, null)
                .show();
    }

    @Override
    public void onElementSelected(KeyMapper.KeyMapping element) {
        updateActionButtons();
    }

    @Override
    public void onElementMoved(KeyMapper.KeyMapping element) {
        saveCurrentProfiles();
    }
}

/*
Copyright (C) Max Kastanas 2012
Copyright (C) Rhn 2026
 */
package com.max2idea.android.qube.keymapper;

import android.view.KeyEvent;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;

/**
 * Definition of the Key mapper profile containing positioned overlay controls
 * and optional external controller bindings.
 */
public class KeyMapper {
    public static final float DEFAULT_SCALE = 1.0f;
    // Match bg_virtual_keys.xml transparency (0xCF / 255)
    public static final float DEFAULT_OPACITY = 207f / 255f;

    // Supported on-screen control types matching Winlator
    public enum Type {
        BUTTON, D_PAD, STICK, TRACKPAD, RANGE_BUTTON, RADIAL_MENU
    }

    // Supported button shapes matching Winlator
    public enum Shape {
        CIRCLE, RECT, ROUND_RECT, SQUARE
    }

    // Key ranges for scrollable RANGE_BUTTON strips
    public enum Range {
        FROM_A_TO_Z(26), FROM_0_TO_9(10), FROM_F1_TO_F12(12), FROM_NP0_TO_NP9(10);
        public final int max;

        Range(int max) {
            this.max = max;
        }
    }

    public String name;
    public final ArrayList<KeyMapping> elements = new ArrayList<>();
    public final ArrayList<ControllerBinding> controllerBindings = new ArrayList<>();

    public KeyMapper(String name) {
        this.name = name;
    }

    // Adds a new control element centered at normalized screen coordinates
    public KeyMapping addElementAt(float normX, float normY) {
        KeyMapping km = new KeyMapping();
        km.setPosX(clamp01(normX));
        km.setPosY(clamp01(normY));
        km.setType(Type.BUTTON);
        km.setShape(Shape.CIRCLE);
        km.setScale(DEFAULT_SCALE);
        km.setOpacity(DEFAULT_OPACITY);
        elements.add(km);
        return km;
    }

    public boolean removeElement(KeyMapping km) {
        return elements.remove(km);
    }

    public ArrayList<KeyMapping> getElements() {
        return elements;
    }

    public ArrayList<ControllerBinding> getControllerBindings() {
        return controllerBindings;
    }

    // Creates a deep copy of this profile under a new name
    public KeyMapper duplicate(String newName) {
        try {
            JSONObject obj = toJson();
            obj.put("name", newName);
            return fromJson(obj);
        } catch (JSONException e) {
            KeyMapper copy = new KeyMapper(newName);
            return copy;
        }
    }

    public static float clamp01(float v) {
        return Math.max(0f, Math.min(1f, v));
    }

    // Serializes the profile, overlay controls, and external controller bindings
    public JSONObject toJson() throws JSONException {
        JSONObject obj = new JSONObject();
        obj.put("name", name);
        JSONArray elArr = new JSONArray();
        for (KeyMapping km : elements) {
            elArr.put(km.toJson());
        }
        obj.put("elements", elArr);
        JSONArray cbArr = new JSONArray();
        for (ControllerBinding cb : controllerBindings) {
            cbArr.put(cb.toJson());
        }
        obj.put("controllerBindings", cbArr);
        return obj;
    }

    // Parses a profile JSON object into elements and external controller bindings
    public static KeyMapper fromJson(JSONObject obj) throws JSONException {
        String name = obj.optString("name", "Profile");
        KeyMapper mapper = new KeyMapper(name);

        JSONArray elArr = obj.optJSONArray("elements");
        if (elArr != null) {
            for (int i = 0; i < elArr.length(); i++) {
                JSONObject b = elArr.getJSONObject(i);
                mapper.elements.add(KeyMapping.fromJson(b));
            }
        }
        JSONArray cbArr = obj.optJSONArray("controllerBindings");
        if (cbArr != null) {
            for (int i = 0; i < cbArr.length(); i++) {
                mapper.controllerBindings.add(ControllerBinding.fromJson(cbArr.getJSONObject(i)));
            }
        }
        return mapper;
    }

    // Maps a physical gamepad keycode to a VM keyboard key or mouse button
    public static class ControllerBinding {
        public int gamepadKeyCode;
        public boolean isMouse;
        public int targetCode;

        public ControllerBinding(int gamepadKeyCode, boolean isMouse, int targetCode) {
            this.gamepadKeyCode = gamepadKeyCode;
            this.isMouse = isMouse;
            this.targetCode = targetCode;
        }

        public JSONObject toJson() throws JSONException {
            JSONObject obj = new JSONObject();
            obj.put("gamepadKeyCode", gamepadKeyCode);
            obj.put("isMouse", isMouse);
            obj.put("targetCode", targetCode);
            return obj;
        }

        public static ControllerBinding fromJson(JSONObject obj) {
            return new ControllerBinding(
                    obj.optInt("gamepadKeyCode", KeyEvent.KEYCODE_BUTTON_A),
                    obj.optBoolean("isMouse", false),
                    obj.optInt("targetCode", KeyEvent.KEYCODE_SPACE)
            );
        }
    }

    public static class KeyMapping {

        public final static int MAX_KEY_MOUSE_BTNS = 6;

        private ArrayList<Integer> keyCodes = new ArrayList<>();
        private ArrayList<Integer> mouseButtons = new ArrayList<>();
        private ArrayList<Integer> unicodeChars = new ArrayList<>();
        private Type type = Type.BUTTON;
        private Shape shape = Shape.CIRCLE;
        private Range range = Range.FROM_A_TO_Z;
        // 0 for horizontal, 1 for vertical (used by RANGE_BUTTON)
        private int orientation = 0;
        // 0 draws text label, > 0 draws a built-in vector icon
        private int iconId = 0;
        private float posX = 0.5f;
        private float posY = 0.5f;
        private float scale = DEFAULT_SCALE;
        private float opacity = DEFAULT_OPACITY;
        private boolean repeat;
        private boolean toggleSwitch;
        private String customText = "";

        public KeyMapping() {
        }

        public boolean isEmpty() {
            if (type == Type.TRACKPAD || type == Type.RANGE_BUTTON)
                return false;
            return keyCodes.isEmpty() && mouseButtons.isEmpty();
        }

        public void addKeyCodeRaw(int keyCode, int unicodeChar) {
            if (!availKeysButtons())
                return;
            if (keyCodes.contains(keyCode))
                return;
            keyCodes.add(keyCode);
            unicodeChars.add(unicodeChar);
        }

        public void addMouseButton(int button) {
            if (!availKeysButtons())
                return;
            if (mouseButtons.contains(button))
                return;
            mouseButtons.add(button);
        }

        private boolean availKeysButtons() {
            return keyCodes.size() + mouseButtons.size() < MAX_KEY_MOUSE_BTNS;
        }

        public void clear() {
            keyCodes.clear();
            unicodeChars.clear();
            mouseButtons.clear();
            repeat = false;
            toggleSwitch = false;
        }

        public void clearBindings() {
            keyCodes.clear();
            unicodeChars.clear();
            mouseButtons.clear();
        }

        // Populates sensible default WASD bindings for D-Pad and Stick controls
        public void applyDefaultBindingsForType(Type newType) {
            if (newType == Type.D_PAD || newType == Type.STICK) {
                clearBindings();
                addKeyCodeRaw(KeyEvent.KEYCODE_W, -1);
                addKeyCodeRaw(KeyEvent.KEYCODE_D, -1);
                addKeyCodeRaw(KeyEvent.KEYCODE_S, -1);
                addKeyCodeRaw(KeyEvent.KEYCODE_A, -1);
            }
        }

        public void setRepeat(boolean repeat) {
            this.repeat = repeat;
        }

        public boolean isToggleSwitch() {
            return toggleSwitch;
        }

        public void setToggleSwitch(boolean toggleSwitch) {
            this.toggleSwitch = toggleSwitch;
        }

        public ArrayList<Integer> getKeyCodes() {
            return new ArrayList<>(keyCodes);
        }

        public boolean isRepeat() {
            return repeat;
        }

        public ArrayList<Integer> getMouseButtons() {
            return new ArrayList<>(mouseButtons);
        }

        public Type getType() {
            return type;
        }

        public void setType(Type type) {
            this.type = type;
        }

        public Shape getShape() {
            return shape;
        }

        public void setShape(Shape shape) {
            this.shape = shape;
        }

        public Range getRange() {
            return range;
        }

        public void setRange(Range range) {
            this.range = range;
        }

        public int getOrientation() {
            return orientation;
        }

        public void setOrientation(int orientation) {
            if (orientation == 1) {
                this.orientation = 1;
            } else {
                this.orientation = 0;
            }
        }

        public int getIconId() {
            return iconId;
        }

        public void setIconId(int iconId) {
            this.iconId = Math.max(0, iconId);
        }

        public float getPosX() {
            return posX;
        }

        public void setPosX(float posX) {
            this.posX = clamp01(posX);
        }

        public float getPosY() {
            return posY;
        }

        public void setPosY(float posY) {
            this.posY = clamp01(posY);
        }

        public float getScale() {
            return scale;
        }

        public void setScale(float scale) {
            this.scale = Math.max(0.5f, Math.min(3.0f, scale));
        }

        public float getOpacity() {
            return opacity;
        }

        public void setOpacity(float opacity) {
            this.opacity = Math.max(0.1f, Math.min(1.0f, opacity));
        }

        public String getCustomText() {
            return customText;
        }

        public void setCustomText(String customText) {
            if (customText == null) {
                this.customText = "";
                return;
            }
            if (customText.length() > 8) {
                this.customText = customText.substring(0, 8);
            } else {
                this.customText = customText;
            }
        }

        public ArrayList<Integer> getUnicodeChars() {
            return new ArrayList<>(unicodeChars);
        }

        public JSONObject toJson() throws JSONException {
            JSONObject obj = new JSONObject();
            obj.put("type", getType().name());
            obj.put("shape", getShape().name());
            obj.put("range", getRange().name());
            obj.put("orientation", orientation);
            obj.put("iconId", iconId);
            obj.put("posX", posX);
            obj.put("posY", posY);
            obj.put("scale", scale);
            obj.put("opacity", opacity);
            obj.put("repeat", repeat);
            obj.put("toggleSwitch", toggleSwitch);
            obj.put("customText", getCustomText());
            JSONArray keysArr = new JSONArray();
            for (int code : keyCodes) {
                keysArr.put(code);
            }
            obj.put("keyCodes", keysArr);
            JSONArray charsArr = new JSONArray();
            for (int ch : unicodeChars) {
                charsArr.put(ch);
            }
            obj.put("unicodeChars", charsArr);
            JSONArray mouseArr = new JSONArray();
            for (int btn : mouseButtons) {
                mouseArr.put(btn);
            }
            obj.put("mouseButtons", mouseArr);
            return obj;
        }

        public static KeyMapping fromJson(JSONObject obj) {
            KeyMapping km = new KeyMapping();
            String typeStr = obj.optString("type", Type.BUTTON.name());
            try {
                km.type = Type.valueOf(typeStr);
            } catch (IllegalArgumentException e) {
                km.type = Type.BUTTON;
            }
            String shapeStr = obj.optString("shape", Shape.CIRCLE.name());
            try {
                km.shape = Shape.valueOf(shapeStr);
            } catch (IllegalArgumentException e) {
                km.shape = Shape.CIRCLE;
            }
            String rangeStr = obj.optString("range", Range.FROM_A_TO_Z.name());
            try {
                km.range = Range.valueOf(rangeStr);
            } catch (IllegalArgumentException e) {
                km.range = Range.FROM_A_TO_Z;
            }
            km.setOrientation(obj.optInt("orientation", 0));
            km.setIconId(obj.optInt("iconId", 0));
            km.posX = clamp01((float) obj.optDouble("posX", 0.5));
            km.posY = clamp01((float) obj.optDouble("posY", 0.5));
            km.setScale((float) obj.optDouble("scale", DEFAULT_SCALE));
            km.setOpacity((float) obj.optDouble("opacity", DEFAULT_OPACITY));
            km.repeat = obj.optBoolean("repeat", false);
            km.toggleSwitch = obj.optBoolean("toggleSwitch", false);
            km.setCustomText(obj.optString("customText", ""));
            JSONArray keysArr = obj.optJSONArray("keyCodes");
            JSONArray charsArr = obj.optJSONArray("unicodeChars");
            if (keysArr != null) {
                for (int i = 0; i < keysArr.length(); i++) {
                    km.keyCodes.add(keysArr.optInt(i));
                    int ch = -1;
                    if (charsArr != null && i < charsArr.length()) {
                        ch = charsArr.optInt(i, -1);
                    }
                    km.unicodeChars.add(ch);
                }
            }
            JSONArray mouseArr = obj.optJSONArray("mouseButtons");
            if (mouseArr != null) {
                for (int i = 0; i < mouseArr.length(); i++) {
                    km.mouseButtons.add(mouseArr.optInt(i));
                }
            }
            return km;
        }
    }
}

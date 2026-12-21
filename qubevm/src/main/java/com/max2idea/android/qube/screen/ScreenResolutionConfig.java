/*
Copyright (C) Rhn 2026
 */
package com.max2idea.android.qube.screen;

import android.content.Context;
import android.content.res.AssetManager;
import android.util.Log;

import com.max2idea.android.qube.main.QubeApplication;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

// Reads and updates the VBE video modes in the VGA BIOS files
public class ScreenResolutionConfig {
    private static final String TAG = "ScreenResolutionConfig";

    private static final String[] BIOS_FILES = {
            "vgabios.bin",
            "vgabios-stdvga.bin",
            "vgabios-vmware.bin",
            "vgabios-virtio.bin"
    };

    private static final int ENTRY_SIZE = 14;
    private static final int MODE_REMOVED = 0xFFFF;
    private static final int LAST_STANDARD_MODE = 287;
    private static final int FIRST_CUSTOM_MODE = 0x140;
    private static final int LAST_CUSTOM_MODE = 0x1FF;

    public static class VideoMode {
        public int mode;
        public final int width;
        public final int height;
        public final int depth;

        public VideoMode(int mode, int width, int height, int depth) {
            this.mode = mode;
            this.width = width;
            this.height = height;
            this.depth = depth;
        }
    }

    // Returns the resolutions stored in vgabios.bin, or null on error
    public static List<VideoMode> readVideoModes(Context context) {
        byte[] bios = readBios(context, "vgabios.bin");
        if (bios == null)
            return null;
        return parseModes(bios);
    }

    // Writes the resolution list into all VGA BIOS files
    public static boolean applyVideoModes(Context context, List<VideoMode> modes) {
        for (String name : BIOS_FILES) {
            byte[] bios = readBios(context, name);
            if (bios == null) {
                Log.e(TAG, "Could not read " + name);
                return false;
            }
            byte[] updated = updateBios(bios, modes);
            if (updated == null) {
                Log.e(TAG, "Could not update " + name);
                return false;
            }
            if (!writeBaseFile(name, updated)) {
                Log.e(TAG, "Could not write " + name);
                return false;
            }
        }
        return true;
    }

    // Restores the original VGA BIOS files from the assets
    public static boolean resetVideoModes(Context context) {
        AssetManager assets = context.getAssets();
        for (String name : BIOS_FILES) {
            byte[] original = readAsset(assets, name);
            if (original == null) {
                Log.e(TAG, "Original BIOS file is missing: " + name);
                return false;
            }
            if (!writeBaseFile(name, original)) {
                Log.e(TAG, "Could not restore " + name);
                return false;
            }
        }
        return true;
    }

    // True when the resolution is a valid VBE mode
    private static boolean isValidMode(int memModel, int width, int height, int depth) {
        if (width <= 0 || height <= 0)
            return false;
        if (memModel == 3)
            return depth == 4;
        if (memModel == 4)
            return depth == 8;
        if (memModel == 6)
            return depth == 15 || depth == 16 || depth == 24 || depth == 32;
        return false;
    }

    private static List<VideoMode> parseModes(byte[] bios) {
        List<Integer> offsets = getEntryOffsets(bios);
        if (offsets == null)
            return null;
        List<VideoMode> modes = new ArrayList<>();
        for (int offset : offsets) {
            int mode = getShort(bios, offset);
            if (mode == MODE_REMOVED || mode <= LAST_STANDARD_MODE)
                continue;
            int memModel = getShort(bios, offset + 2);
            int width = getShort(bios, offset + 4);
            int height = getShort(bios, offset + 6);
            int depth = bios[offset + 8] & 0xFF;
            if (!isValidMode(memModel, width, height, depth))
                continue;
            modes.add(new VideoMode(mode, width, height, depth));
        }
        return modes;
    }

    private static byte[] updateBios(byte[] bios, List<VideoMode> modes) {
        List<Integer> offsets = getEntryOffsets(bios);
        if (offsets == null)
            return null;
        byte[] data = bios.clone();

        // Refuse to touch a table that we don't understand
        for (int offset : offsets) {
            int memModel = getShort(data, offset + 2);
            int width = getShort(data, offset + 4);
            int height = getShort(data, offset + 6);
            int depth = data[offset + 8] & 0xFF;
            if (!isValidMode(memModel, width, height, depth)) {
                Log.e(TAG, "Unsupported video mode in BIOS: memModel=" + memModel + " width=" + width + " height=" + height + " depth=" + depth);
                return null;
            }
        }

        List<Integer> slots = new ArrayList<>();
        Set<Integer> used = new HashSet<>();
        for (int offset : offsets) {
            int mode = getShort(data, offset);
            if (mode != MODE_REMOVED)
                used.add(mode);
            if (mode == MODE_REMOVED || mode > LAST_STANDARD_MODE)
                slots.add(offset);
        }
        // Keep the newest resolutions when the list is longer than the table
        int shift = 0;
        if (modes.size() > slots.size())
            shift = modes.size() - slots.size();

        for (int i = 0; i < slots.size(); i++) {
            int offset = slots.get(i);
            int index = shift + i;
            if (index >= modes.size()) {
                setShort(data, offset, MODE_REMOVED);
                continue;
            }
            VideoMode mode = modes.get(index);
            int number = mode.mode;
            if (number == 0) {
                number = findFreeModeNumber(used);
                if (number == 0) {
                    Log.e(TAG, "No free VBE mode number left");
                    return null;
                }
                used.add(number);
                mode.mode = number;
            }
            int memModel;
            if (mode.depth == 8)
                memModel = 4;
            else if (mode.depth < 8)
                memModel = 3;
            else
                memModel = 6;
            setShort(data, offset, number);
            setShort(data, offset + 2, memModel);
            setShort(data, offset + 4, mode.width & ~7);
            setShort(data, offset + 6, mode.height);
            data[offset + 8] = (byte) mode.depth;
            data[offset + 9] = 8;
            setShort(data, offset + 10, 16);
            setShort(data, offset + 12, 0xA000);
        }

        int sum = 0;
        for (byte b : data)
            sum += b & 0xFF;
        data[6] = (byte) ((data[6] - sum) & 0xFF);
        return data;
    }

    private static int findFreeModeNumber(Set<Integer> used) {
        for (int candidate = FIRST_CUSTOM_MODE; candidate <= LAST_CUSTOM_MODE; candidate++) {
            if (!used.contains(candidate))
                return candidate;
        }
        return 0;
    }

    private static List<Integer> getEntryOffsets(byte[] bios) {
        int sum = 0;
        for (byte b : bios)
            sum += b & 0xFF;
        if ((sum & 0xFF) != 0) {
            Log.e(TAG, "VGA BIOS checksum mismatch");
            return null;
        }
        int start = findTable(bios);
        if (start < 0) {
            Log.e(TAG, "Video mode table not found in VGA BIOS");
            return null;
        }
        List<Integer> offsets = new ArrayList<>();
        int limit = bios.length - 56;
        int offset = start;
        while (getShort(bios, offset) != 0) {
            offsets.add(offset);
            offset += ENTRY_SIZE;
            if (offset >= limit)
                break;
        }
        return offsets;
    }

    private static int findTable(byte[] bios) {
        int limit = bios.length - 56;
        for (int i = 0; i <= limit; i++) {
            if (getShort(bios, i) == 256
                    && getShort(bios, i + ENTRY_SIZE) == 257
                    && getShort(bios, i + 2 * ENTRY_SIZE) == 258)
                return i;
        }
        return -1;
    }

    private static int getShort(byte[] data, int index) {
        return (data[index] & 0xFF) | ((data[index + 1] & 0xFF) << 8);
    }

    private static void setShort(byte[] data, int index, int value) {
        data[index] = (byte) (value & 0xFF);
        data[index + 1] = (byte) ((value >> 8) & 0xFF);
    }

    // Prefers the installed copy in the base folder, then the asset copy
    private static byte[] readBios(Context context, String name) {
        File file = new File(QubeApplication.getBasefileDir(), name);
        if (file.exists()) {
            byte[] data = readFile(file);
            if (data != null && data.length > 0)
                return data;
        }
        return readAsset(context.getAssets(), name);
    }

    private static byte[] readAsset(AssetManager assets, String name) {
        InputStream in = null;
        try {
            in = assets.open("roms/" + name);
            return readStream(in);
        } catch (Exception ex) {
            Log.e(TAG, "Could not read asset " + name + ": " + ex.getMessage());
            return null;
        } finally {
            if (in != null) {
                try {
                    in.close();
                } catch (Exception ignored) {
                }
            }
        }
    }

    private static byte[] readFile(File file) {
        FileInputStream in = null;
        try {
            in = new FileInputStream(file);
            return readStream(in);
        } catch (Exception ex) {
            Log.e(TAG, "Could not read " + file.getName() + ": " + ex.getMessage());
            return null;
        } finally {
            if (in != null) {
                try {
                    in.close();
                } catch (Exception ignored) {
                }
            }
        }
    }

    private static byte[] readStream(InputStream in) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int count;
        while ((count = in.read(buffer)) > 0)
            out.write(buffer, 0, count);
        return out.toByteArray();
    }

    private static boolean writeBaseFile(String name, byte[] data) {
        File dir = new File(QubeApplication.getBasefileDir());
        if (!dir.exists() && !dir.mkdirs())
            return false;
        FileOutputStream out = null;
        try {
            out = new FileOutputStream(new File(dir, name));
            out.write(data);
            out.flush();
            return true;
        } catch (Exception ex) {
            Log.e(TAG, "Could not write " + name + ": " + ex.getMessage());
            return false;
        } finally {
            if (out != null) {
                try {
                    out.close();
                } catch (Exception ignored) {
                }
            }
        }
    }
}

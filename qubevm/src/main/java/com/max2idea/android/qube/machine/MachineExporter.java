/*
Copyright (C) Max Kastanas 2012
Copyright (C) Rhn 2026
 */
package com.max2idea.android.qube.machine;

import android.content.Context;
import android.net.Uri;

import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;

public class MachineExporter {
    // writes the picked machines as json to the uri the user chose
    public static boolean exportMachines(Context context, Uri destinationUri, ArrayList<String> machineNames) {
        try (OutputStream out = context.getContentResolver().openOutputStream(destinationUri)) {
            if (out == null)
                return false;
            String json = MachineOpenHelper.getInstance().exportMachines(machineNames);
            out.write(json.getBytes(StandardCharsets.UTF_8));
            out.flush();
            return true;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    // strip unsafe chars so the suggested export filename always works
    public static String makeSafeFileName(String name) {
        String base;
        if (name == null || name.trim().isEmpty()) {
            base = "qube_machines";
        } else {
            base = name.trim();
        }
        return base.replaceAll("[^a-zA-Z0-9._-]", "_") + ".json";
    }
}

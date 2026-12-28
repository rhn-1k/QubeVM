package com.max2idea.android.qube.files;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;

import com.max2idea.android.qube.main.QubeApplication;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;

// custom vulkan drivers imported once into the base dir
public class VkDrivers {

    private static File getDir() {
        return new File(QubeApplication.getInstance().getFilesDir(), "drivers");
    }

    public static ArrayList<String> list() {
        ArrayList<String> paths = new ArrayList<>();
        File[] files = getDir().listFiles();
        if (files != null) {
            for (File file : files) {
                if (file.getName().endsWith(".so")) {
                    paths.add(file.getAbsolutePath());
                }
            }
        }
        Collections.sort(paths);
        return paths;
    }

    public static boolean isImported(String path) {
        return path != null && path.startsWith(getDir().getAbsolutePath() + "/");
    }

    // where a picked file lands once imported
    public static File getTarget(Context context, String picked) {
        String decoded = FileUtils.decodeDocumentFilePath(picked);
        String name = new File(decoded).getName();
        if (decoded.startsWith("content://")) {
            try (Cursor cursor = context.getContentResolver().query(Uri.parse(decoded),
                    new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
                if (cursor != null && cursor.moveToFirst() && cursor.getString(0) != null) {
                    name = cursor.getString(0);
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
        name = name.replaceAll("[^A-Za-z0-9._-]", "_");
        if (!name.endsWith(".so")) {
            name = name + ".so";
        }
        return new File(getDir(), name);
    }

    public static String importDriver(Context context, String picked) throws IOException {
        File dir = getDir();
        if (!dir.isDirectory() && !dir.mkdirs()) {
            throw new IOException("could not create " + dir);
        }
        String decoded = FileUtils.decodeDocumentFilePath(picked);
        File out = getTarget(context, picked);
        InputStream in;
        if (decoded.startsWith("content://")) {
            in = context.getContentResolver().openInputStream(Uri.parse(decoded));
        } else {
            in = new FileInputStream(decoded);
        }
        if (in == null) {
            throw new IOException("could not open " + decoded);
        }
        // copy to a temp file first so a broken copy is never listed
        File tmp = new File(dir, out.getName() + ".tmp");
        try (InputStream src = in; OutputStream os = new FileOutputStream(tmp)) {
            byte[] buf = new byte[65536];
            int n;
            while ((n = src.read(buf)) > 0) {
                os.write(buf, 0, n);
            }
        } catch (IOException e) {
            tmp.delete();
            throw e;
        }
        if (!tmp.setReadOnly() || !tmp.renameTo(out)) {
            tmp.delete();
            throw new IOException("could not save " + out);
        }
        return out.getAbsolutePath();
    }
}

/*
Copyright (C) Max Kastanas 2012
Copyright (C) Rhn 2026
 */
package com.max2idea.android.qube.machine;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;

public class MachineFilePaths {

    public static void insertRecentFilePath(Machine.FileType fileType, String filePath) {
        if (fileType == null || filePath == null || filePath.equals(""))
            return;
        if (!isRecentFilePathStored(fileType, filePath)) {
            FavOpenHelper.getInstance().insertFav(fileType.name().toLowerCase(), filePath);
        }
    }

    public static boolean isRecentFilePathStored(Machine.FileType type, String filePath) {
        return FavOpenHelper.getInstance().getFavSeq(type.toString().toLowerCase(), filePath) >= 0;
    }
    synchronized
    public static  ArrayList<String> getRecentFilePaths(Machine.FileType fileType) {
        return FavOpenHelper.getInstance().getFav(fileType.toString().toLowerCase());
    }

    // remove only paths that are not used by any existing machine
    public static synchronized boolean clearUnusedRecentFilePaths() {
        Set<String> inUse = new HashSet<>();
        MachineOpenHelper db = MachineOpenHelper.getInstance();
        if (db != null) {
            for (String name : db.getMachineNames()) {
                Machine m = db.getMachine(name);
                if (m == null) {
                    continue;
                }
                addIfNotEmpty(inUse, m.getKernel());
                addIfNotEmpty(inUse, m.getInitRd());
                addIfNotEmpty(inUse, m.getDtb());
                addIfNotEmpty(inUse, m.getBios());
                addIfNotEmpty(inUse, m.getBiosCode());
                addIfNotEmpty(inUse, m.getBiosVars());
                addIfNotEmpty(inUse, m.getVkDriver());
                ArrayList<StorageDeviceConfig> drives = m.getStorageDevices();
                if (drives != null) {
                    for (StorageDeviceConfig drive : drives) {
                        addIfNotEmpty(inUse, drive.getPath());
                    }
                }
            }
        }
        return FavOpenHelper.getInstance().deleteUnusedFavs(inUse);
    }

    private static void addIfNotEmpty(Set<String> set, String path) {
        if (path != null && !path.isEmpty()) {
            set.add(path);
        }
    }

    public static synchronized boolean clearRecentFilePathsByType(Machine.FileType fileType) {
        return FavOpenHelper.getInstance().deleteFavsByType(fileType.toString().toLowerCase());
    }

}

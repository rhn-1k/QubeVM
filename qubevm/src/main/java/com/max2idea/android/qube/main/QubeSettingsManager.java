/*
Copyright (C) Max Kastanas 2012
Copyright (C) Rhn 2026
 */
package com.max2idea.android.qube.main;

import java.io.File;
import com.max2idea.android.qube.files.VkDrivers;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.net.Uri;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import java.util.ArrayList;
import java.util.Map;
import java.util.Set;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.os.Bundle;
import android.os.Environment;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.PreferenceManager;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.qube.emu.lib.R;
import com.max2idea.android.qube.toast.ToastUtils;
import java.util.HashSet;
import com.max2idea.android.qube.machine.Machine;
import com.max2idea.android.qube.machine.MachineFilePaths;
import com.max2idea.android.qube.machine.MachineOpenHelper;
import com.max2idea.android.qube.machine.MachineProperty;
import com.max2idea.android.qube.utils.EdgeToEdgeUtils;
import com.max2idea.android.qube.utils.ThemeUtils;
import com.max2idea.android.qube.utils.ToolbarUtils;
import com.max2idea.android.qube.keymapper.KeyMapperEditorActivity;
import com.max2idea.android.qube.virtualkeys.VirtualKeysEditorActivity;

public class QubeSettingsManager extends AppCompatActivity {
    private SettingsFragment settingsFragment;

    private static Bundle readRemotePrefs(Context context) {
        if (!QubeApplication.isVmProcess()) {
            return null;
        }
        try {
            return context.getContentResolver().call(
                    SettingsProvider.getUri(context),
                    SettingsProvider.METHOD_GET_ALL,
                    null,
                    null);
        } catch (Exception e) {
            return null;
        }
    }

    private static boolean getPrefBoolean(Context context, String key, boolean def) {
        Bundle remote = readRemotePrefs(context);
        if (remote != null) {
            return remote.getBoolean(key, def);
        }
        return PreferenceManager.getDefaultSharedPreferences(context).getBoolean(key, def);
    }

    private static int getPrefInt(Context context, String key, int def) {
        Bundle remote = readRemotePrefs(context);
        if (remote != null) {
            return remote.getInt(key, def);
        }
        return PreferenceManager.getDefaultSharedPreferences(context).getInt(key, def);
    }

    private static String getPrefString(Context context, String key, String def) {
        Bundle remote = readRemotePrefs(context);
        if (remote != null) {
            return remote.getString(key, def);
        }
        return PreferenceManager.getDefaultSharedPreferences(context).getString(key, def);
    }

    private static boolean hasPref(Context context, String key) {
        Bundle remote = readRemotePrefs(context);
        if (remote != null) {
            return remote.containsKey(key);
        }
        return PreferenceManager.getDefaultSharedPreferences(context).contains(key);
    }

    // Screen
    public static int getOrientationSetting(Context context) {
        return Integer.parseInt(getPrefString(context, "orientationPref", "0"));
    }

    public static boolean getAlwaysShowMenuToolbar(Context activity) {
        return getPrefBoolean(activity, "AlwaysShowMenuToolbar", false);
    }

    public static boolean getFullscreen(Context activity) {
        return getPrefBoolean(activity, "ShowFullscreen", true);
    }

    // updates
    public static boolean getPromptUpdateVersion(Context context) {
        if(!Config.enableSoftwareUpdates)
            return false;
        return getPrefBoolean(context, "updateVersionPrompt", Config.defaultCheckNewVersion);
    }

    public static void setPromptUpdateVersion(Context context, boolean value) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        SharedPreferences.Editor edit = prefs.edit();
        edit.putBoolean("updateVersionPrompt", value);
        edit.apply();
    }

    // files
    // REMOVED: getEnableLegacyFileManager - no longer needed, we always use SAF

    public static String getLastDir(Context context) {
        return getPrefString(context, "lastDir", null);
    }

    public static void setLastDir(Context context, String imagesPath) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        SharedPreferences.Editor edit = prefs.edit();
        edit.putString("lastDir", imagesPath);
        edit.apply();
    }

    public static String getImagesDir(Context context) {
        return getPrefString(context, "imagesDir", null);
    }

    public static void setImagesDir(Context context, String imagesPath) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        SharedPreferences.Editor edit = prefs.edit();
        edit.putString("imagesDir", imagesPath);
        edit.apply();
    }

    public static String getSharedDir(Context context) {
        String lastDir = Environment.getExternalStorageDirectory().getPath();
        return getPrefString(context, "sharedDir", lastDir);
    }

    public static void setSharedDir(Context context, String lastDir) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        SharedPreferences.Editor edit = prefs.edit();
        edit.putString("sharedDir", lastDir);
        edit.apply();
    }

    // log
    public static boolean getLogToStorage(Context context) {
        return getPrefBoolean(context, "logToStorage", false);
    }

    public static boolean getDisableLogging(Context context) {
        return getPrefBoolean(context, "disableLogging", false);
    }

    public static boolean getDisableSummaryLog(Context context) {
        return getPrefBoolean(context, "disableSummaryLog", false);
    }

    // exit code
    public static int getExitCode(Context context) {
        return getPrefInt(context, "exitCode", Config.EXIT_SUCCESS);
    }

    //XXX: we need to make sure this gets written to preferences right before we call System.exit()
    // so we need to use commit instead of apply
    @SuppressLint("ApplySharedPref")
    public static void setExitCode(Context context, int exitCode) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        SharedPreferences.Editor edit = prefs.edit();
        edit.putInt("exitCode", exitCode);
        edit.commit();
    }

    public static boolean isFirstLaunch(Context context) {
        return getPrefBoolean(context, "firstTime" + QubeApplication.getQubeVersionString(), true);
    }

    public static void setFirstLaunch(Context context) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        SharedPreferences.Editor edit = prefs.edit();
        edit.putBoolean("firstTime" + QubeApplication.getQubeVersionString(), false);
        edit.apply();
    }

    // VNC
    public static boolean getEnableExternalVNC(Context context) {
        return getPrefBoolean(context, "enableExternalVNC", false);
    }

    // QMP
    public static boolean getEnableQmp(Context context) {
        return getPrefBoolean(context, "enableQMP", true);
    }

    public static boolean getEnableExternalQMP(Context context) {
        return getPrefBoolean(context, "enableExternalQMP", false);
    }

    public static int getMouseButtonDelay(Context context) {
        return Integer.parseInt(getPrefString(context, "mouseButtonDelay", "100"));
    }

    // Refresh Rate (Hz), drives both qemu's frame pump (QubeGfx.nativeSetRefreshRate)
    public static int getRefreshRate(Context context) {
        return Integer.parseInt(getPrefString(context, "refreshRatePref", "60"));
    }

    // Pointer Speed scale for trackpad/relative mouse movement (PointerAcceleration).
    // Stored as a percentage so it works as a plain ListPreference
    public static float getPointerSpeed(Context context) {
        String pctStr = getPrefString(context, "pointerSpeedPref", "100");
        int pct;
        try {
            pct = Integer.parseInt(pctStr);
        } catch (NumberFormatException e) {
            pct = 100;
        }
        return pct / 100f;
    }

    public static void setRefreshRate(Context context, int hz) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        SharedPreferences.Editor edit = prefs.edit();
        edit.putString("refreshRatePref", String.valueOf(hz));
        edit.apply();
    }

    // Whether the user (or the first-launch auto-detect below) has ever set this explicitly,
    // vs. still sitting on the "60" fallback default from getRefreshRate() above.
    public static boolean hasRefreshRatePref(Context context) {
        return hasPref(context, "refreshRatePref");
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ThemeUtils.trackNightMode(this);
        setContentView(R.layout.activity_settings);
        setupEdgeToEdgeToolbar();

        ToolbarUtils.setup(this, ToolbarUtils.config()
                .homeAsUp(true)
                .title(this, R.string.Settings)
                .onNavigationClick(() -> getOnBackPressedDispatcher().onBackPressed()));

        Intent data = new Intent();
        setResult(Config.SETTINGS_RETURN_CODE, data);

        // after recreate() the old fragment is restored with its scroll position, don't replace it
        if (savedInstanceState == null) {
            settingsFragment = new SettingsFragment();
            getSupportFragmentManager()
                    .beginTransaction()
                    .replace(R.id.settings_container, settingsFragment)
                    .commit();
        }
    }

    private void setupEdgeToEdgeToolbar() {
        EdgeToEdgeUtils.apply(this, R.id.settings_root, R.id.settings_top_app_bar, R.id.settings_container);
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        ThemeUtils.recreateIfThemeChanged(this, newConfig);
    }

    public void onPreferencesCreated(SettingsFragment fragment) {
        // a restored fragment gets here from super.onCreate(), so keep the field set from here
        settingsFragment = fragment;

        Preference clearDirHistory = settingsFragment.findPreference("clearDirHistory");
        if (clearDirHistory != null) {
            clearDirHistory.setOnPreferenceClickListener(preference -> {
                promptClearDirHistory(QubeSettingsManager.this);
                return true;
            });
        }

        Preference manageVkDrivers = settingsFragment.findPreference("manageVkDrivers");
        if (manageVkDrivers != null) {
            manageVkDrivers.setOnPreferenceClickListener(preference -> {
                showVkDriversDialog();
                return true;
            });
        }

        // App language
        Preference appLanguage = settingsFragment.findPreference("appLanguage");
        if (appLanguage != null) {
            String language = LanguageDialog.getCurrentLanguage(this);
            appLanguage.setSummary(LanguageDialog.getDisplayName(language));
            appLanguage.setOnPreferenceClickListener(preference -> {
                new LanguageDialog(this, language, selected -> AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(selected))).show();
                return true;
            });
        }

        // Virtual Keys Customize layout
        Preference customizeVirtualKeys = settingsFragment.findPreference("customizeVirtualKeys");
        if (customizeVirtualKeys != null) {
            customizeVirtualKeys.setOnPreferenceClickListener(preference -> {
                startActivity(new Intent(QubeSettingsManager.this, VirtualKeysEditorActivity.class));
                return true;
            });
        }

        // Key Mapper Customize layout
        Preference customizeKeyMapper = settingsFragment.findPreference("customizeKeyMapper");
        if (customizeKeyMapper != null) {
            customizeKeyMapper.setOnPreferenceClickListener(preference -> {
                startActivity(new Intent(QubeSettingsManager.this, KeyMapperEditorActivity.class));
                return true;
            });
        }
    }

    public static class SettingsFragment extends PreferenceFragmentCompat {
        @Override
        public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
            setPreferencesFromResource(R.xml.settings, rootKey);

            // update software category based on the flag
            if (!Config.enableSoftwareUpdates) {
                Preference updates = findPreference("SoftwareUpdate");
                if (updates != null)
                    getPreferenceScreen().removePreference(updates);
            }

            if (getActivity() instanceof QubeSettingsManager) {
                ((QubeSettingsManager) getActivity()).onPreferencesCreated(this);
            }
        }

        @Override
        public void onDisplayPreferenceDialog(@androidx.annotation.NonNull Preference preference) {
            if (preference instanceof androidx.preference.ListPreference) {
                showListPreferenceDialog((androidx.preference.ListPreference) preference);
            } else {
                super.onDisplayPreferenceDialog(preference);
            }
        }

        private void showListPreferenceDialog(final androidx.preference.ListPreference preference) {
            final CharSequence[] entries = preference.getEntries();
            final CharSequence[] entryValues = preference.getEntryValues();
            if (entries == null || entryValues == null || entries.length != entryValues.length) {
                super.onDisplayPreferenceDialog(preference);
                return;
            }

            int checkedIndex = preference.findIndexOfValue(preference.getValue());
            CharSequence dialogTitle = preference.getDialogTitle() != null
                    ? preference.getDialogTitle()
                    : preference.getTitle();

            MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(requireContext())
                    .setTitle(dialogTitle)
                    .setSingleChoiceItems(entries, checkedIndex, (dialog, which) -> {
                        String newValue = entryValues[which].toString();
                        if (preference.callChangeListener(newValue)) {
                            preference.setValue(newValue);
                        }
                        dialog.dismiss();
                    })
                    .setNegativeButton(getString(R.string.Cancel), null);

            if (preference.getDialogIcon() != null) {
                builder.setIcon(preference.getDialogIcon());
            }

            builder.show();
        }
    }

    // lets the user tick imported vulkan drivers and delete them
    private void showVkDriversDialog() {
        final ArrayList<String> paths = VkDrivers.list();
        if (paths.isEmpty()) {
            ToastUtils.toastShort(this, getString(R.string.NoVkDrivers));
            return;
        }
        final String[] names = new String[paths.size()];
        final boolean[] checked = new boolean[paths.size()];
        for (int i = 0; i < names.length; i++) {
            names[i] = new File(paths.get(i)).getName();
        }
        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.ManageVkDrivers)
                .setMultiChoiceItems(names, checked, (d, which, isChecked) -> checked[which] = isChecked)
                .setPositiveButton(R.string.Delete, (d, which) -> {
                    HashSet<String> deleted = new HashSet<>();
                    for (int i = 0; i < checked.length; i++) {
                        if (checked[i]) {
                            File file = new File(paths.get(i));
                            if (file.delete() || !file.exists()) {
                                deleted.add(file.getAbsolutePath());
                            }
                        }
                    }
                    if (!deleted.isEmpty()) {
                        clearDeletedVkDrivers(deleted);
                    }
                })
                .setNeutralButton(R.string.SelectAllDrivers, null)
                .setNegativeButton(R.string.Cancel, null)
                .show();
        // set after show so select all keeps the dialog open
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
            for (int i = 0; i < checked.length; i++) {
                checked[i] = true;
                dialog.getListView().setItemChecked(i, true);
            }
        });
    }

    // clears removed vulkan drivers from every saved machine referencing them
    private void clearDeletedVkDrivers(HashSet<String> deleted) {
        MachineOpenHelper db = MachineOpenHelper.getInstance();
        ArrayList<String> names = db.getMachineNames();
        if (names == null) {
            return;
        }
        for (String name : names) {
            Machine machine = db.getMachine(name);
            if (machine == null) {
                continue;
            }
            String driver = machine.getVkDriver();
            if (driver != null && deleted.contains(new File(driver).getAbsolutePath())) {
                db.updateMachineField(machine, MachineProperty.VK_DRIVER, "");
            }
        }
    }

    public void promptClearDirHistory(final Activity activity) {
        new MaterialAlertDialogBuilder(activity)
                .setTitle(getString(R.string.ClearDirHistory))
                .setMessage(getString(R.string.ClearDirHistoryConfirm))
                .setPositiveButton(R.string.Yes, (dialog, which) -> {
                    MachineFilePaths.clearUnusedRecentFilePaths();
                    ToastUtils.toastShort(activity, getString(R.string.DirHistoryCleared));
                })
                .setNegativeButton(getString(R.string.Cancel), null)
                .show();
    }

    // Key Mapper
    public static String getKeyMapperProfilesJson(Context context) {
        return getPrefString(context, "keyMapperProfilesJson", "");
    }

    public static void setKeyMapperProfilesJson(Context context, String json) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        SharedPreferences.Editor edit = prefs.edit();
        edit.putString("keyMapperProfilesJson", json != null ? json : "");
        edit.apply();
    }

    public static String getKeyMapperActiveProfile(Context context) {
        return getPrefString(context, "keyMapperActiveProfile", "");
    }

    public static void setKeyMapperActiveProfile(Context context, String name) {
        String value = "";
        if (name != null) {
            value = name;
        }
        // the vm process must write to the main process since reads come from there
        if (QubeApplication.isVmProcess()) {
            Bundle extras = new Bundle();
            extras.putString("keyMapperActiveProfile", value);
            try {
                context.getContentResolver().call(SettingsProvider.getUri(context),
                        SettingsProvider.METHOD_PUT_STRINGS, null, extras);
            } catch (Exception e) {
                e.printStackTrace();
            }
            return;
        }
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        SharedPreferences.Editor edit = prefs.edit();
        edit.putString("keyMapperActiveProfile", value);
        edit.apply();
    }

    // Virtual Keys
    public static boolean getVkShowAll(Context context) {
        return getPrefBoolean(context, "vkShowAll", false);
    }

    public static boolean getVkOpenWithKeyboard(Context context) {
        return getPrefBoolean(context, "vkOpenWithKeyboard", false);
    }

    public static boolean getVkUseSuperWithSingleTap(Context context) {
        return getPrefBoolean(context, "vkUseSuperWithSingleTap", false);
    }

    public static int getVkRowCount(Context context) {
        return Integer.parseInt(getPrefString(context, "vkRowCount", "2"));
    }

    // Comma separated list of VirtualKey names, or null if user has not customized the layout
    public static String getVkLayout(Context context) {
        return getPrefString(context, "vkLayout", null);
    }

    public static void setVkLayout(Context context, String layout) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        SharedPreferences.Editor edit = prefs.edit();
        if (layout == null)
            edit.remove("vkLayout");
        else
            edit.putString("vkLayout", layout);
        edit.apply();
    }


    // Exposes default SharedPreferences from the main process to the :vm process
    // so runtime settings changes apply without restarting the VM
    public static class SettingsProvider extends ContentProvider {
        public static final String METHOD_GET_ALL = "getAll";
        public static final String METHOD_PUT_STRINGS = "putStrings";

        public static Uri getUri(Context context) {
            return Uri.parse("content://" + context.getPackageName() + ".settings");
        }

        @Override
        public boolean onCreate() {
            return true;
        }

        @Nullable
        @Override
        public Bundle call(@NonNull String method, @Nullable String arg, @Nullable Bundle extras) {
            if (getContext() == null) {
                return null;
            }
            SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(getContext());
            if (METHOD_PUT_STRINGS.equals(method) && extras != null) {
                SharedPreferences.Editor edit = prefs.edit();
                for (String key : extras.keySet()) {
                    edit.putString(key, extras.getString(key));
                }
                edit.apply();
                return null;
            }
            if (!METHOD_GET_ALL.equals(method)) {
                return null;
            }
            Bundle out = new Bundle();
            for (Map.Entry<String, ?> entry : prefs.getAll().entrySet()) {
                String key = entry.getKey();
                Object val = entry.getValue();
                if (val instanceof Boolean) {
                    out.putBoolean(key, (Boolean) val);
                } else if (val instanceof Integer) {
                    out.putInt(key, (Integer) val);
                } else if (val instanceof Long) {
                    out.putLong(key, (Long) val);
                } else if (val instanceof Float) {
                    out.putFloat(key, (Float) val);
                } else if (val instanceof String) {
                    out.putString(key, (String) val);
                } else if (val instanceof Set) {
                    ArrayList<String> list = new ArrayList<>();
                    for (Object item : (Set<?>) val) {
                        if (item != null) {
                            list.add(item.toString());
                        }
                    }
                    out.putStringArrayList(key, list);
                }
            }
            return out;
        }

        @Nullable
        @Override
        public Cursor query(@NonNull Uri uri, @Nullable String[] projection, @Nullable String selection,
                            @Nullable String[] selectionArgs, @Nullable String sortOrder) {
            return null;
        }

        @Nullable
        @Override
        public String getType(@NonNull Uri uri) {
            return null;
        }

        @Nullable
        @Override
        public Uri insert(@NonNull Uri uri, @Nullable ContentValues values) {
            return null;
        }

        @Override
        public int delete(@NonNull Uri uri, @Nullable String selection, @Nullable String[] selectionArgs) {
            return 0;
        }

        @Override
        public int update(@NonNull Uri uri, @Nullable ContentValues values, @Nullable String selection,
                          @Nullable String[] selectionArgs) {
            return 0;
        }
    }
}

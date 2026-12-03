package com.max2idea.android.qube.utils;

import android.app.Activity;
import android.content.res.Configuration;

import java.util.WeakHashMap;

// Recreates activities when the theme or language changes, they handle config changes themselves
public class ThemeUtils {

    private static final WeakHashMap<Activity, Integer> sNightModeAtCreate = new WeakHashMap<>();
    private static final WeakHashMap<Activity, String> sLanguageAtCreate = new WeakHashMap<>();

    private ThemeUtils() {
    }

    // call once from onCreate, after super.onCreate()
    public static void trackNightMode(Activity activity) {
        sNightModeAtCreate.put(activity, nightMode(activity.getResources().getConfiguration()));
        sLanguageAtCreate.put(activity, language(activity.getResources().getConfiguration()));
    }

    // call from onConfigurationChanged, true if the activity was recreated
    public static boolean recreateIfThemeChanged(Activity activity, Configuration newConfig) {
        Integer previous = sNightModeAtCreate.get(activity);
        String previousLanguage = sLanguageAtCreate.get(activity);
        if ((previous != null && previous != nightMode(newConfig)) || (previousLanguage != null && !previousLanguage.equals(language(newConfig)))) {
            activity.recreate();
            return true;
        }
        return false;
    }

    private static String language(Configuration config) {
        return config.getLocales().get(0).getLanguage();
    }

    private static int nightMode(Configuration config) {
        return config.uiMode & Configuration.UI_MODE_NIGHT_MASK;
    }
}

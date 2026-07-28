package com.example.project_orpheus;

import android.app.Activity;
import android.content.SharedPreferences;

public class ThemeManager {

    public static void applyTheme(Activity activity) {
        SharedPreferences prefs = activity.getSharedPreferences("settings", Activity.MODE_PRIVATE);
        boolean usePink = prefs.getBoolean("darkMode", false);

        if (usePink) {
            activity.setTheme(R.style.Theme_P3P_Pink);
        } else {
            activity.setTheme(R.style.Theme_P3P_Blue);
        }
    }
}

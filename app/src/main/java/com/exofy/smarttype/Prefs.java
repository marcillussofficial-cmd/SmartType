package com.exofy.smarttype;

import android.content.Context;
import android.content.SharedPreferences;

/** Settings shared by the setup screen and the keyboard service. */
final class Prefs {
    private static final String NAME = "smarttype";

    private Prefs() {}

    static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    static boolean bool(Context c, String key) {
        return sp(c).getBoolean(key, !key.equals("haptics"));
    }

    static void setBool(Context c, String key, boolean v) {
        sp(c).edit().putBoolean(key, v).apply();
    }

    /** "dark", "white", or "" to follow the phone. */
    static String theme(Context c) {
        return sp(c).getString("theme", "");
    }

    static void setTheme(Context c, String v) {
        sp(c).edit().putString("theme", v).apply();
    }

    /** "s", "m" or "l". */
    static String size(Context c) {
        return sp(c).getString("size", "m");
    }

    static void setSize(Context c, String v) {
        sp(c).edit().putString("size", v).apply();
    }

    static boolean isDark(Context c) {
        String t = theme(c);
        if (t.equals("dark")) return true;
        if (t.equals("white")) return false;
        int night = c.getResources().getConfiguration().uiMode
                & android.content.res.Configuration.UI_MODE_NIGHT_MASK;
        return night == android.content.res.Configuration.UI_MODE_NIGHT_YES;
    }
}

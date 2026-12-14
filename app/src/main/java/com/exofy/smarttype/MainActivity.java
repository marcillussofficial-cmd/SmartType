package com.exofy.smarttype;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

/** Setup screen: turn the keyboard on in Android, make it the active keyboard, pick options, and try it out. */
public class MainActivity extends Activity {

    private interface Pick { void on(String value); }

    private int bg, card, fg, muted, line, accent, onAccent;
    private TextView status1, status2;
    private EditText tryField;
    private String tryText = "";

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        render();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshStatus();
    }

    /* ---------- real system checks ---------- */

    private boolean isEnabled() {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        for (InputMethodInfo i : imm.getEnabledInputMethodList()) {
            if (i.getPackageName().equals(getPackageName())) return true;
        }
        return false;
    }

    private boolean isSelected() {
        String cur = Settings.Secure.getString(getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD);
        return cur != null && cur.startsWith(getPackageName() + "/");
    }

    private void refreshStatus() {
        if (status1 == null) return;
        boolean on = isEnabled(), sel = isSelected();
        status1.setText(on ? "\u2713 On" : "Not on yet");
        status1.setTextColor(on ? accent : muted);
        status2.setText(sel ? "\u2713 Active" : "Not active yet");
        status2.setTextColor(sel ? accent : muted);
    }

    /* ---------- screen ---------- */

    private int dp(float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    private TextView tv(String s, float sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private GradientDrawable round(int color, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    private LinearLayout.LayoutParams lp(int w, int h, int topDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.topMargin = dp(topDp);
        return p;
    }

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(round(card, 16));
        c.setPadding(dp(16), dp(16), dp(16), dp(16));
        return c;
    }

    private TextView button(String label, View.OnClickListener l) {
        TextView b = tv(label, 16, onAccent, true);
        b.setGravity(Gravity.CENTER);
        b.setMinHeight(dp(48));
        b.setBackground(round(accent, 12));
        b.setOnClickListener(l);
        return b;
    }

    private View seg(String[] labels, String[] vals, String cur, final Pick cb) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        GradientDrawable border = round(0x00000000, 10);
        border.setStroke(dp(1), line);
        row.setBackground(border);
        for (int i = 0; i < labels.length; i++) {
            final String v = vals[i];
            boolean sel = v.equals(cur);
            TextView t = tv(labels[i], 15, sel ? onAccent : fg, true);
            t.setGravity(Gravity.CENTER);
            t.setMinHeight(dp(42));
            if (sel) t.setBackground(round(accent, 10));
            t.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View view) { cb.on(v); }
            });
            row.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        return row;
    }

    private View toggle(String title, String sub, final String key) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(10), 0, dp(10));
        LinearLayout words = new LinearLayout(this);
        words.setOrientation(LinearLayout.VERTICAL);
        words.addView(tv(title, 16, fg, true));
        words.addView(tv(sub, 13, muted, false));
        row.addView(words, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Switch sw = new Switch(this);
        sw.setChecked(Prefs.bool(this, key));
        sw.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(android.widget.CompoundButton b, boolean on) {
                Prefs.setBool(MainActivity.this, key, on);
            }
        });
        row.addView(sw);
        return row;
    }

    private void render() {
        if (tryField != null) tryText = tryField.getText().toString();
        boolean dark = Prefs.isDark(this);
        bg = dark ? 0xFF111214 : 0xFFFFFFFF;
        card = dark ? 0xFF1B1C1F : 0xFFF1F2F4;
        fg = dark ? 0xFFF2F3F5 : 0xFF15171A;
        muted = dark ? 0xFF9A9FA7 : 0xFF656B73;
        line = dark ? 0xFF2B2D31 : 0xFFDFE2E6;
        accent = dark ? 0xFF7AA7F7 : 0xFF1F5FD0;
        onAccent = dark ? 0xFF0B1426 : 0xFFFFFFFF;

        getWindow().setStatusBarColor(bg);
        getWindow().setNavigationBarColor(bg);
        int flags = 0;
        if (!dark) {
            flags = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (Build.VERSION.SDK_INT >= 26) flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        }
        getWindow().getDecorView().setSystemUiVisibility(flags);

        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(bg);
        sv.setFillViewport(true);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(24), dp(20), dp(28));
        sv.addView(root, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        root.addView(tv("SmartType", 26, fg, true));
        root.addView(tv("Version 1.3 \u00B7 Exofy LLC", 13, muted, false));
        root.addView(tv("A real keyboard for your phone. Two quick steps and you can type with it in any app.", 15, muted, false),
                lp(-1, -2, 10));

        // Step 1
        LinearLayout c1 = card();
        c1.addView(tv("1. Turn on SmartType", 18, fg, true));
        status1 = tv("", 14, muted, true);
        c1.addView(status1, lp(-2, -2, 2));
        c1.addView(tv("Android will open its keyboard list. Switch SmartType on and accept the notice.", 14, muted, false), lp(-1, -2, 6));
        c1.addView(button("Open keyboard settings", new View.OnClickListener() {
            @Override public void onClick(View v) {
                startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS));
            }
        }), lp(-1, -2, 12));
        root.addView(c1, lp(-1, -2, 20));

        // Step 2
        LinearLayout c2 = card();
        c2.addView(tv("2. Make it your keyboard", 18, fg, true));
        status2 = tv("", 14, muted, true);
        c2.addView(status2, lp(-2, -2, 2));
        c2.addView(tv("Pick SmartType in the \"Choose input method\" window.", 14, muted, false), lp(-1, -2, 6));
        c2.addView(button("Choose keyboard", new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (!isEnabled()) {
                    Toast.makeText(MainActivity.this, "Turn on SmartType first (step 1).", Toast.LENGTH_LONG).show();
                    return;
                }
                ((InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE)).showInputMethodPicker();
            }
        }), lp(-1, -2, 12));
        root.addView(c2, lp(-1, -2, 12));

        // Options
        LinearLayout c3 = card();
        c3.addView(tv("Options", 18, fg, true));
        c3.addView(tv("Theme", 16, fg, true), lp(-2, -2, 12));
        c3.addView(seg(new String[]{"Phone", "Dark", "White"}, new String[]{"", "dark", "white"}, Prefs.theme(this),
                new Pick() { @Override public void on(String v) { Prefs.setTheme(MainActivity.this, v); render(); } }),
                lp(-1, -2, 8));
        c3.addView(toggle("Auto-capitalize", "Start each sentence with a capital letter.", "autoCap"), lp(-1, -2, 8));
        c3.addView(toggle("Double-space period", "Press space twice to type a period and a space.", "dotSpace"));
        c3.addView(toggle("Key preview", "Show a larger letter above the key you press.", "preview"));
        c3.addView(toggle("Vibrate on key press", "Short buzz with each tap.", "haptics"));
        c3.addView(tv("Text size", 16, fg, true), lp(-2, -2, 8));
        c3.addView(seg(new String[]{"Small", "Medium", "Large"}, new String[]{"s", "m", "l"}, Prefs.size(this),
                new Pick() { @Override public void on(String v) { Prefs.setSize(MainActivity.this, v); render(); } }),
                lp(-1, -2, 8));
        root.addView(c3, lp(-1, -2, 12));

        // Try it
        LinearLayout c4 = card();
        c4.addView(tv("Try it", 18, fg, true));
        tryField = new EditText(this);
        tryField.setHint("Tap here and type");
        tryField.setHintTextColor(muted);
        tryField.setTextColor(fg);
        tryField.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        tryField.setMinLines(3);
        tryField.setGravity(Gravity.TOP | Gravity.START);
        tryField.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        tryField.setText(tryText);
        c4.addView(tryField, lp(-1, -2, 8));
        root.addView(c4, lp(-1, -2, 12));

        root.addView(tv("SmartType 1.3 \u00B7 Exofy LLC", 13, muted, false), lp(-2, -2, 16));
        ((LinearLayout.LayoutParams) root.getChildAt(root.getChildCount() - 1).getLayoutParams()).gravity = Gravity.CENTER_HORIZONTAL;

        setContentView(sv);
        refreshStatus();
    }
}

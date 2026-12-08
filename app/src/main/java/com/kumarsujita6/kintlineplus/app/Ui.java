// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Poelys
// Modified for Kintline Plus, December 2026.

package com.kumarsujita6.kintlineplus.app;

import android.app.Activity;
import android.content.Context;
import android.content.res.Configuration;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsetsController;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

/**
 * The look: an instrument panel. Pure black, hairline rules instead of cards, numbered mono
 * labels, square corners, and one colour, the line's own green. Black in dark mode, paper in light
 * mode (the strip itself is always black).
 */
final class Ui {
    private Ui() {}

    static int BG, RULE, EDGE, TEXT, SUB, FAINT, WELL, RIPPLE, TRACK;
    static boolean light;

    static {
        palette(false);
    }

    static final String[] THEMES = {"System", "Light", "Dark", "AMOLED black"};

    static int themeChoice(Context context) {
        return context.getSharedPreferences("appearance", Context.MODE_PRIVATE).getInt("theme", 0);
    }

    static void chooseTheme(Context context, int choice) {
        context.getSharedPreferences("appearance", Context.MODE_PRIVATE).edit().putInt("theme", choice).apply();
    }

    /** Picks the palette for the phone's dark or light mode and colours the system bars to match. */
    static void apply(Activity a) {
        int night = a.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        int choice = themeChoice(a);
        boolean useLight = choice == 1 || (choice == 0 && night != Configuration.UI_MODE_NIGHT_YES);
        palette(useLight);
        if (choice == 2 || (choice == 0 && !useLight)) {
            BG = 0xFF0B1622;
            WELL = 0xFF192938;
            RULE = 0xFF323232;
        }
        if (choice != 0) a.setTheme(useLight ? android.R.style.Theme_DeviceDefault_Light_NoActionBar
                : android.R.style.Theme_DeviceDefault_NoActionBar);
        Window w = a.getWindow();
        w.getDecorView(); // makes the window's views now, so its insets controller exists
        w.setStatusBarColor(BG);
        w.setNavigationBarColor(BG);
        WindowInsetsController ic = w.getInsetsController();
        int both = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
        if (ic != null) ic.setSystemBarsAppearance(light ? both : 0, both);
    }

    /** Always dark (the calibration screen). */
    static void dark() {
        palette(false);
    }

    private static void palette(boolean l) {
        light = l;
        if (l) {
            BG = 0xFFF0F4F8; RULE = 0xFFE3E3DF; EDGE = 0xFFC4C4BE; TEXT = 0xFF152940; SUB = 0xFF475C70;
            FAINT = 0xFF8E8E8E; WELL = 0xFFFFFFFF; RIPPLE = 0x22000000; TRACK = 0xFFCFCFCA;
        } else {
            BG = 0xFF000000; RULE = 0xFF1C1C1C; EDGE = 0xFF363636; TEXT = 0xFFEDEDED; SUB = 0xFFACC0D1;
            FAINT = 0xFF4D4D4D; WELL = 0xFF111D29; RIPPLE = 0x22FFFFFF; TRACK = 0xFF2A2A2A;
        }
    }

    /** The accent as text or a thin line. On paper a bright accent can't be read, so it is darkened. */
    static int ink(int accent) {
        if (!light) return accent;
        float k = 0.48f;
        int r = Math.round(((accent >> 16) & 0xFF) * k), g = Math.round(((accent >> 8) & 0xFF) * k), b = Math.round((accent & 0xFF) * k);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    /** Widest the page gets (landscape, tablets): lines stay readable and buttons don't stretch. */
    static int maxWidth(Context c) {
        return Math.min(c.getResources().getDisplayMetrics().widthPixels, dp(c, 640));
    }

    static final Typeface MONO = Typeface.MONOSPACE;
    static final Typeface SANS = Typeface.create("sans-serif", Typeface.NORMAL);
    static final Typeface SANS_LIGHT = Typeface.create("sans-serif-light", Typeface.NORMAL);
    static final Typeface SANS_MEDIUM = Typeface.create("sans-serif-medium", Typeface.NORMAL);

    static void insetMenu(View root) {
        root.setOnApplyWindowInsetsListener((view,insets)->{
            android.graphics.Insets bars=insets.getInsets(android.view.WindowInsets.Type.systemBars()
                    | android.view.WindowInsets.Type.displayCutout());
            view.setPadding(bars.left,bars.top,bars.right,bars.bottom);
            return insets;
        });
    }

    private static int controlAccent(Context c,int accent) {
        if (android.os.Build.VERSION.SDK_INT>=31 && c.getSharedPreferences("appearance",0).getBoolean("dynamic",false))
            return c.getColor(android.R.color.system_accent1_200);
        return accent==0xff39ff5a?0xff78dbca:accent;
    }

    static int dp(Context c, float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics()));
    }

    static GradientDrawable rect(int fill, int stroke, float strokeDp, float radiusDp, Context c) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        if (stroke != 0) d.setStroke(Math.max(1, dp(c, strokeDp)), stroke);
        d.setCornerRadius(dp(c, radiusDp));
        return d;
    }

    static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    /** A numbered section: hairline on top, "02  KEYBOARD" label, then whatever is added to it. */
    static LinearLayout section(Context c, String number, String label, int accent) {
        LinearLayout outer = column(c);
        outer.setPadding(0, 0, 0, dp(c, 12));
        LinearLayout body = column(c);
        int pad = dp(c, 16);
        body.setPadding(pad, pad, pad, pad);
        body.setBackground(rect(WELL, 0, 0, 22, c));
        TextView title = text(c, label, 19, TEXT, SANS_MEDIUM);
        title.setPadding(0, 0, 0, dp(c, 10));
        body.addView(title);
        outer.addView(body);
        outer.setTag(body);
        return outer;
    }

    /** The content column of a {@link #section}. */
    static LinearLayout body(LinearLayout section) {
        return (LinearLayout) section.getTag();
    }

    static TextView text(Context c, CharSequence s, float sp, int color, Typeface tf) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp * (c.getSharedPreferences("appearance", 0).getBoolean("large", false) ? 1.15f : 1f));
        t.setTextColor(color);
        t.setTypeface(tf);
        t.setLineSpacing(0, 1.2f);
        t.setIncludeFontPadding(false);
        return t;
    }

    static TextView mono(Context c, CharSequence s, float sp, int color) {
        TextView t = text(c, s, sp, color, MONO);
        t.setLetterSpacing(0.04f);
        return t;
    }

    static TextView body(Context c, CharSequence s) {
        TextView t = text(c, s, 14, SUB, SANS);
        t.setPadding(0, 0, 0, dp(c, 14));
        return t;
    }

    static TextView label(Context c, CharSequence s) {
        TextView t = mono(c, s.toString().toUpperCase(), 11, FAINT);
        t.setLetterSpacing(0.14f);
        t.setPadding(0, dp(c, 4), 0, dp(c, 8));
        return t;
    }

    /** A command to copy: "$ adb shell …" in a hairline box. */
    static TextView command(Context c, String cmd, int accent) {
        SpannableStringBuilder sb = new SpannableStringBuilder("$ " + cmd);
        sb.setSpan(new ForegroundColorSpan(ink(accent)), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        TextView t = mono(c, sb, 12.5f, TEXT);
        t.setTextIsSelectable(true);
        t.setBackground(rect(WELL, RULE, 1, 2, c));
        int p = dp(c, 14);
        t.setPadding(p, p, p, p);
        return t;
    }

    static Button button(Context c, CharSequence s, int accent, boolean primary, View.OnClickListener l) {
        Button b = new Button(c);
        b.setText(s);
        b.setAllCaps(false);
        b.setTypeface(SANS_MEDIUM);
        b.setLetterSpacing(0f);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        b.setTextColor(primary ? Color.BLACK : TEXT);
        b.setStateListAnimator(null);
        GradientDrawable bg = primary ? rect(controlAccent(c,accent), 0, 0, 16, c) : rect(BG, EDGE, 1, 16, c);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(primary ? 0x33000000 : RIPPLE), bg, null));
        int ph = dp(c, 16);
        b.setPadding(ph, 0, ph, 0);
        b.setMinHeight(dp(c, 48));
        b.setMinimumHeight(dp(c, 48));
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setOnClickListener(l);
        return b;
    }

    static Switch toggle(Context c, CharSequence s, boolean on, int accent) {
        Switch sw = new Switch(c);
        sw.setText(s);
        sw.setTextColor(TEXT);
        sw.setTypeface(SANS);
        sw.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        sw.setChecked(on);
        int[][] states = {{android.R.attr.state_checked}, {}};
        sw.setThumbTintList(new ColorStateList(states, new int[] {Color.BLACK, 0xFF8A8A8A}));
        sw.setTrackTintList(new ColorStateList(states, new int[] {controlAccent(c,accent), TRACK}));
        sw.setTrackTintMode(android.graphics.PorterDuff.Mode.SRC);
        sw.setPadding(0, dp(c, 8), 0, dp(c, 8));
        return sw;
    }

    static View gap(Context c, int dp) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(c, dp), dp(c, dp)));
        return v;
    }

    /** A segmented control: square segments in a hairline frame, the chosen one filled. */
    static LinearLayout choices(Context c, String[] labels, int selected, int accent, java.util.function.IntConsumer onPick) {
        LinearLayout r = row(c);
        r.setBackground(rect(BG, EDGE, 1, 2, c));
        int p = Math.max(1, dp(c, 1));
        r.setPadding(p, p, p, p);
        TextView[] bs = new TextView[labels.length];
        final int[] sel = {selected};
        Runnable repaint = () -> {
            for (int i = 0; i < bs.length; i++) {
                boolean on = i == sel[0];
                bs[i].setBackgroundColor(on ? controlAccent(c,accent) : Color.TRANSPARENT);
                bs[i].setTextColor(on ? Color.BLACK : SUB);
            }
        };
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            TextView b = mono(c, labels[i].toUpperCase(), 12, SUB);
            b.setLetterSpacing(0f);
            b.setGravity(Gravity.CENTER);
            b.setMinHeight(dp(c, 48));
            b.setOnClickListener(v -> {
                sel[0] = idx;
                repaint.run();
                onPick.accept(idx);
            });
            bs[i] = b;
            r.addView(b, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        }
        repaint.run();
        return r;
    }

    /** A small square status lamp. */
    static View lamp(Context c, int color) {
        View v = new View(c);
        v.setBackgroundColor(color);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(c, 8), dp(c, 8));
        lp.rightMargin = dp(c, 10);
        v.setLayoutParams(lp);
        return v;
    }
}

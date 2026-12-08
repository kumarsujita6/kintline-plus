// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Poelys
// Modified for Kintline Plus, December 2026.

package com.kumarsujita6.kintlineplus.app;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Point;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Display;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.kumarsujita6.kintlineplus.shared.Conf;
import com.kumarsujita6.kintlineplus.shared.Proto;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Full-screen calibration. The strip is paused so the screen is its normal size; the user drags two
 * markers onto the first and the last column of the line(s). Everything between the screen edge and
 * the last marker becomes the strip; the UI starts right after it.
 */
public final class CalibrateActivity extends Activity {
    private static final String[] EDGES = {
        Conf.EDGE_LEFT, Conf.EDGE_RIGHT, Conf.EDGE_TOP, Conf.EDGE_BOTTOM
    };

    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private Conf conf;
    private Markers markers;
    private TextView readout, waiting;
    private boolean saved;
    private String edge;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ui.dark(); // calibration is always dark, so the line stands out
        conf = BoundaryActivity.draft(this);
        int index = getIntent().getIntExtra("index", -1);
        edge =
                index >= 0 && index < conf.layout.defects.size()
                        ? EDGES[conf.layout.defects.get(index).edge]
                        : conf.edge;
        WindowManager.LayoutParams lp = getWindow().getAttributes();
        lp.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        getWindow().setAttributes(lp);
        getWindow().setDecorFitsSystemWindows(false);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        markers = new Markers(this);
        root.addView(
                markers,
                new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout panel = Ui.column(this);
        panel.setGravity(Gravity.CENTER_HORIZONTAL);
        panel.setBackground(Ui.rect(0xF2050505, Ui.EDGE, 1, 2, this));
        int p = Ui.dp(this, 16);
        panel.setPadding(p, p, p, p);
        TextView title = Ui.text(this, "Where is the line?", 20, Ui.TEXT, Ui.SANS_LIGHT);
        title.setGravity(Gravity.CENTER);
        panel.addView(title);
        TextView help =
                Ui.text(
                        this,
                        "Drag the white marker onto the first column of the line, the orange one"
                            + " onto the last. One thin line: put both on it. − and + move one"
                            + " pixel.",
                        13,
                        Ui.SUB,
                        Ui.SANS);
        help.setGravity(Gravity.CENTER);
        help.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 10));
        panel.addView(help);
        int sel = 0;
        for (int i = 0; i < EDGES.length; i++) if (EDGES[i].equals(edge)) sel = i;
        panel.addView(
                Ui.choices(
                        this,
                        new String[] {"Left", "Right", "Top", "Bottom"},
                        sel,
                        conf.accent,
                        i -> {
                            edge = EDGES[i];
                            markers.resetFor(edge);
                        }),
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        panel.addView(Ui.gap(this, 10));
        panel.addView(nudgeRow(0, "Line start"));
        panel.addView(Ui.gap(this, 6));
        panel.addView(nudgeRow(1, "Line end"));
        panel.addView(Ui.button(this,"Precision tools",conf.accent,false,v->markers.tools()));
        readout = Ui.mono(this, "", 12, Ui.TEXT);
        readout.setGravity(Gravity.CENTER);
        readout.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 10));
        panel.addView(readout);
        LinearLayout actions = Ui.row(this);
        actions.addView(
                Ui.button(this, "Cancel", conf.accent, false, v -> finish()),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        actions.addView(Ui.gap(this, 0), new LinearLayout.LayoutParams(Ui.dp(this, 10), 1));
        actions.addView(
                Ui.button(this, "Save", conf.accent, true, v -> save()),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        panel.addView(
                actions,
                new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        FrameLayout.LayoutParams plp =
                new FrameLayout.LayoutParams(
                        Math.min(Ui.dp(this, 350), getResources().getDisplayMetrics().widthPixels),
                        Math.min(Ui.dp(this,400),getResources().getDisplayMetrics().heightPixels / 2),
                        Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        plp.topMargin = plp.bottomMargin = Ui.dp(this, 40);
        android.widget.ScrollView controls=new android.widget.ScrollView(this);
        controls.addView(panel);root.addView(controls, plp);

        waiting = Ui.mono(this, "PAUSING THE STRIP…", 12, Ui.SUB);
        waiting.setGravity(Gravity.CENTER);
        waiting.setBackgroundColor(Color.BLACK);
        root.addView(
                waiting,
                new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(root);

        // Move the panel away from whichever edge is being calibrated, so it never hides the line.
        markers.onEdge =
                e -> {
                    plp.gravity =
                            (e.equals(Conf.EDGE_BOTTOM) ? Gravity.TOP : Gravity.BOTTOM)
                                    | Gravity.CENTER_HORIZONTAL;
                    controls.setLayoutParams(plp);
                };

        io.execute(
                () -> {
                    if (!PanelService.command(Proto.PAUSE)) EngineLink.oneShot(conf, Proto.PAUSE);
                });
        waitForFullScreen(0);
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            WindowInsetsController c = getWindow().getInsetsController();
            if (c != null) {
                c.hide(WindowInsets.Type.systemBars());
                c.setSystemBarsBehavior(
                        WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            }
        }
    }

    /** The engine restores the normal screen size asynchronously; wait for it before measuring. */
    private void waitForFullScreen(int tries) {
        Display d = getDisplay();
        Point real = new Point();
        d.getRealSize(real);
        Display.Mode m = d.getMode();
        boolean full =
                Math.min(real.x, real.y) == Math.min(m.getPhysicalWidth(), m.getPhysicalHeight())
                        && Math.max(real.x, real.y)
                                == Math.max(m.getPhysicalWidth(), m.getPhysicalHeight());
        // A smaller user-selected wm size can cover the full panel proportionally.
        // Wait for the pause transition first; a trial with the native ratio also looks
        // proportional.
        if (!full
                && tries > 40
                && real.x > 0
                && real.y > 0
                && getDisplay().getRotation() == android.view.Surface.ROTATION_0
                && Math.abs(
                                (long) real.x * m.getPhysicalHeight()
                                        - (long) real.y * m.getPhysicalWidth())
                        <= Math.max(real.x, real.y)) full = true;
        if (!full && tries > 40) {
            waiting.setText(
                    "Physical and logical dimensions differ. Restore the original resolution to"
                        + " calibrate individual pixels. Tap to return.");
            waiting.setOnClickListener(v -> finish());
            return;
        }
        if (full) {
            waiting.animate()
                    .alpha(0f)
                    .setDuration(getSharedPreferences("appearance",0).getBoolean("reduce",false)?0:200)
                    .withEndAction(() -> waiting.setVisibility(View.GONE))
                    .start();
            markers.post(() -> markers.resetFor(edge));
            return;
        }
        main.postDelayed(() -> waitForFullScreen(tries + 1), 100);
    }

    private View nudgeRow(int which, String label) {
        LinearLayout r = Ui.row(this);
        TextView t = Ui.mono(this, label.toUpperCase(), 11, Ui.SUB);
        t.setLetterSpacing(0.14f);
        r.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        r.addView(
                Ui.button(this, "−", conf.accent, false, v -> markers.nudge(which, -1)),
                new LinearLayout.LayoutParams(
                        Ui.dp(this, 56), ViewGroup.LayoutParams.WRAP_CONTENT));
        r.addView(Ui.gap(this, 0), new LinearLayout.LayoutParams(Ui.dp(this, 8), 1));
        r.addView(
                Ui.button(this, "+", conf.accent, false, v -> markers.nudge(which, 1)),
                new LinearLayout.LayoutParams(
                        Ui.dp(this, 56), ViewGroup.LayoutParams.WRAP_CONTENT));
        return r;
    }

    private void save() {
        int across = markers.across();
        int lo = Math.min(markers.pos[0], markers.pos[1]),
                hi = Math.max(markers.pos[0], markers.pos[1]);
        boolean nearSide = edge.equals(Conf.EDGE_LEFT) || edge.equals(Conf.EDGE_TOP);
        int strip = nearSide ? hi + 1 : across - lo;
        int band = hi - lo + 1;
        int index = getIntent().getIntExtra("index", -1);
        com.kumarsujita6.kintlineplus.shared.Layout.Defect defect =
                new com.kumarsujita6.kintlineplus.shared.Layout.Defect(
                        com.kumarsujita6.kintlineplus.shared.Layout.edge(edge), lo, hi, across);
        if (index >= 0 && index < conf.layout.defects.size()) {
            var previous = conf.layout.defects.get(index);
            defect.maskOn = previous.maskOn;
            defect.maskOffset = previous.maskOffset;
            defect.maskPadding = previous.maskPadding;
            defect.maskColor = previous.maskColor;
            conf.layout.defects.set(index, defect);
        }
        else if (conf.layout.defects.size() < 32) conf.layout.defects.add(defect);
        else {
            readout.setText("Maximum 32 defect bands");
            return;
        }
        if (index == 0 || conf.layout.defects.size() == 1) {
            conf.edge = edge;
            conf.ref = across;
            conf.strip = strip;
            conf.band = band;
        }
        try {
            conf.save(BoundaryActivity.draftDir(this));
        } catch (java.io.IOException e) {
            readout.setText("Could not save the calibration");
            return;
        }
        saved = true;
        setResult(RESULT_OK);
        finish();
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (!isFinishing()) finish();
    }

    @Override
    protected void onDestroy() {
        // Saved or not, let the engine read the config again: it un-pauses with it.
        Conf c = conf;
        io.execute(
                () -> {
                    if (!PanelService.command(Proto.RELOAD)) EngineLink.oneShot(c, Proto.RELOAD);
                });
        io.shutdown();
        super.onDestroy();
    }

    private void showReadout() {
        int across = markers.across();
        if (across <= 0) return;
        int lo = Math.min(markers.pos[0], markers.pos[1]),
                hi = Math.max(markers.pos[0], markers.pos[1]);
        boolean nearSide = edge.equals(Conf.EDGE_LEFT) || edge.equals(Conf.EDGE_TOP);
        int strip = nearSide ? hi + 1 : across - lo;
        readout.setTextColor(Ui.TEXT);
        readout.setText(
                "Strip "
                        + strip
                        + " px ("
                        + Math.round(strip * 100f / across)
                        + "%) · lines "
                        + (hi - lo + 1)
                        + " px");
    }

    /** The two markers, drawn as 1 px lines across the screen with grab handles. */
    private final class Markers extends View {
        final int[] pos = new int[2]; // pixel column (or row) each marker sits on
        private final Paint line = new Paint(),
                handle = new Paint(Paint.ANTI_ALIAS_FLAG),
                label = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int dragging = -1;
        private float dragFrom;
        private int posFrom;
        java.util.function.Consumer<String> onEdge;
        private final int[] origin = new int[2];

        Markers(Context c) {
            super(c);
            line.setStrokeWidth(1);
            label.setColor(Ui.TEXT);
            label.setTextSize(Ui.dp(c, 12));
        }

        boolean vertical() {
            return edge.equals(Conf.EDGE_LEFT) || edge.equals(Conf.EDGE_RIGHT);
        }

        /** Panel size across the strip, in physical pixels (natural orientation). */
        int across() {
            Point real = new Point();
            getDisplay().getRealSize(real);
            Display.Mode m = getDisplay().getMode();
            return vertical() ? m.getPhysicalWidth() : m.getPhysicalHeight();
        }

        float unitsPerPixel() {
            Point real = new Point();
            getDisplay().getRealSize(real);
            return (vertical() ? real.x : real.y) / (float) across();
        }

        void resetFor(String e) {
            undo.clear();redo.clear();
            int n = across();
            if (n <= 0) return;
            int index = getIntent().getIntExtra("index", -1);
            if (index >= 0
                    && index < conf.layout.defects.size()
                    && EDGES[conf.layout.defects.get(index).edge].equals(e)) {
                com.kumarsujita6.kintlineplus.shared.Layout.Defect d =
                        conf.layout.defects.get(index);
                pos[0] = d.start(n);
                pos[1] = d.end(n);
            } else {
                boolean near = e.equals(Conf.EDGE_LEFT) || e.equals(Conf.EDGE_TOP);
                int at = Math.round(n * 0.15f);
                pos[0] = near ? at - 3 : n - at + 3;
                pos[1] = near ? at : n - at;
            }
            if (onEdge != null) onEdge.accept(e);
            changed();
        }

        int selected, step=1;
        boolean grid=true, haptic=false;
        final java.util.ArrayDeque<int[]> undo=new java.util.ArrayDeque<>(), redo=new java.util.ArrayDeque<>();
        void remember(){if(undo.size()==64)undo.removeLast();undo.push(pos.clone());redo.clear();}
        void history(java.util.ArrayDeque<int[]> from,java.util.ArrayDeque<int[]> to){
            if(from.isEmpty())return;to.push(pos.clone());int[] previous=from.pop();
            pos[0]=previous[0];pos[1]=previous[1];changed();
        }
        void tools(){
            String[] options={"Enter start pixel or %","Enter end pixel or %","Step 1 pixel","Step 5 pixels","Step 10 pixels","Undo","Redo",grid?"Hide magnifier grid":"Show magnifier grid",haptic?"Turn haptics off":"Turn haptics on"};
            new android.app.AlertDialog.Builder(getContext()).setTitle("Precision tools").setItems(options,(d,i)->{
                if(i<2){
                    android.widget.EditText f=new android.widget.EditText(getContext());f.setSingleLine();f.setText(String.valueOf(pos[i]));f.selectAll();
                    android.app.AlertDialog input=new android.app.AlertDialog.Builder(getContext()).setTitle(options[i]).setView(f).setPositiveButton("Set",null).setNegativeButton("Cancel",null).create();
                    input.show();input.getButton(-1).setOnClickListener(v->{try{String t=f.getText().toString().trim();double value=t.endsWith("%")?Double.parseDouble(t.substring(0,t.length()-1))*(across()-1)/100:Integer.parseInt(t);
                        if(!Double.isFinite(value)||value<0||value>across()-1)throw new IllegalArgumentException();
                        remember();selected=i;pos[i]=(int)Math.round(value);changed();input.dismiss();}catch(RuntimeException e){f.setError("Enter a valid panel coordinate");}});
                }else if(i<5)step=new int[]{1,5,10}[i-2];
                else if(i==5)history(undo,redo);else if(i==6)history(redo,undo);
                else if(i==7){grid=!grid;invalidate();}else haptic=!haptic;
            }).show();
        }
        void nudge(int which, int d) {
            remember(); selected=which;d*=step;
            if(haptic)performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);
            pos[which] = Math.max(0, Math.min(across() - 1, pos[which] + d));
            changed();
        }

        private void changed() {
            invalidate();
            showReadout();
        }

        @Override
        protected void onDraw(Canvas c) {
            getLocationOnScreen(origin);
            int ox = origin[0], oy = origin[1];
            int[] colors = {
                0xFFFFFFFF, 0xFFFF6B1A
            }; // white and signal orange: both stand out against a green line
            String[] names = {"start", "end"};
            float cell=Ui.dp(getContext(),10), left=getWidth()/2f-cell*4.5f, top=getHeight()*.40f;
            for(int col=0;col<9;col++){
                int pixel=pos[selected]+col-4;
                handle.setColor(pixel<0 || pixel>=across()?0xff03080d:
                    pixel==pos[selected]?colors[selected]:pixel==pos[1-selected]?colors[1-selected]:0xff294150);
                c.drawRect(left+col*cell,top,left+(col+1)*cell-(grid?1:0),top+cell*2,handle);
            }
            label.setColor(Color.WHITE);label.setTextAlign(Paint.Align.CENTER);
            c.drawText("Pixel "+pos[selected]+"   ·   step "+step,getWidth()/2f,top+cell*3.5f,label);
            for (int i = 0; i < 2; i++) {
                line.setColor(colors[i]);
                handle.setColor(colors[i]);
                float r = Ui.dp(getContext(), 19);
                if (vertical()) {
                    float x = (pos[i] + 0.5f) * unitsPerPixel() - ox;
                    c.drawLine(x, 0, x, getHeight(), line);
                    float hy =
                            getHeight() * (i == 0 ? 0.12f : 0.3f); // upper half; the panel sits low
                    boolean flip = edge.equals(Conf.EDGE_LEFT);
                    float hx = x + (flip ? r * 1.6f : -r * 1.6f);
                    c.drawLine(x, hy, hx, hy, line);
                    c.drawCircle(hx, hy, r, handle);
                    label.setTextAlign(flip ? Paint.Align.LEFT : Paint.Align.RIGHT);
                    c.drawText(names[i], hx + (flip ? r * 1.4f : -r * 1.4f), hy + r * 0.35f, label);
                } else {
                    float y = (pos[i] + 0.5f) * unitsPerPixel() - oy;
                    c.drawLine(0, y, getWidth(), y, line);
                    float hx = getWidth() * (i == 0 ? 0.2f : 0.8f);
                    boolean flip = edge.equals(Conf.EDGE_TOP);
                    float hy = y + (flip ? r * 1.6f : -r * 1.6f);
                    c.drawLine(hx, y, hx, hy, line);
                    c.drawCircle(hx, hy, r, handle);
                    label.setTextAlign(Paint.Align.CENTER);
                    c.drawText(names[i], hx, hy + (flip ? r * 2.2f : -r * 1.4f), label);
                }
            }
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            float v = (vertical() ? e.getRawX() : e.getRawY()) / unitsPerPixel();
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    {
                        // Grab the marker whose handle row is nearest; otherwise the nearest
                        // marker.
                        float along = vertical() ? e.getY() / getHeight() : e.getX() / getWidth();
                        int byHalf = along < (vertical() ? 0.21f : 0.5f) ? 0 : 1;
                        float d0 = Math.abs(v - pos[0]), d1 = Math.abs(v - pos[1]);
                        float slop = Ui.dp(getContext(), 40);
                        if (Math.min(d0, d1) > slop * 3) return false;
                        dragging = Math.abs(d0 - d1) < slop ? byHalf : (d0 < d1 ? 0 : 1);
                        selected=dragging;remember();
                        dragFrom = v;
                        posFrom = pos[dragging];
                        return true;
                    }
                case MotionEvent.ACTION_MOVE:
                    if (dragging < 0) return false;
                    pos[dragging] =
                            Math.max(
                                    0,
                                    Math.min(across() - 1, Math.round(posFrom + (v - dragFrom))));
                    changed();
                    return true;
                default:
                    dragging = -1;
                    return true;
            }
        }
    }
}

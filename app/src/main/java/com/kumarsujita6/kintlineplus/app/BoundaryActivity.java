// SPDX-License-Identifier: Apache-2.0
package com.kumarsujita6.kintlineplus.app;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.os.Bundle;
import android.view.*;
import android.widget.*;

import com.kumarsujita6.kintlineplus.shared.*;

import java.io.*;

public final class BoundaryActivity extends Activity {
    private Conf c;
    private Layout.Box confirmed;
    private LinearLayout page, defects;
    private TextView dimensions, value;
    private Sketch sketch;
    private SeekBar slider;
    private int edge, w, h;

    static File draftDir(Context c) {
        return new File(Settings.dir(c), "draft");
    }

    static Conf draft(Context c) {
        Conf base = Settings.conf(c), edit = Conf.load(draftDir(c));
        return edit.token.equals(base.token) ? edit : base;
    }

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        Ui.apply(this);
        Display.Mode mode = getDisplay().getMode();
        w = mode.getPhysicalWidth();
        h = mode.getPhysicalHeight();
        c = draft(this);
        try { confirmed=Settings.conf(this).layout.resolve(w,h); } catch(IllegalArgumentException ignored) { }
        build();
    }

    private void build() {
        ScrollView scroll = new ScrollView(this);
        Ui.insetMenu(scroll);
        scroll.setBackgroundColor(Ui.BG);
        page = Ui.column(this);
        int pad = Ui.dp(this, 16);
        page.setPadding(pad, pad, pad, pad);
        scroll.addView(page);
        setContentView(scroll);
        page.addView(Ui.text(this, "Display calibration", 25, Ui.TEXT, Ui.SANS));
        dimensions = Ui.body(this, "");
        page.addView(dimensions);
        sketch = new Sketch();
        page.addView(sketch, -1, Ui.dp(this, 235));
        label("Defective pixels");
        defects = Ui.column(this);
        page.addView(defects);
        listDefects();
        button("Add a defect band", () -> editDefect(-1));
        button(
                "Safety margin · " + c.layout.safety + " px",
                () ->
                        number(
                                "Safety margin in current panel pixels",
                                c.layout.safety,
                                v -> {
                                    c.layout.safety = integer(v, 0, 256);
                                    build();
                                }));
        button("Recommended fit · top right",()->{c.layout.ratio=0;c.layout.place=0;build();});
        button("Reset selected manual boundary",()->setMargin(0));
        label("Screen boundaries");
        page.addView(
                Ui.choices(
                        this,
                        new String[] {"Left", "Right", "Top", "Bottom"},
                        edge,
                        c.accent,
                        i -> {
                            edge = i;
                            refresh();
                        }));
        value = Ui.body(this, "");
        page.addView(value);
        slider = new SeekBar(this);
        page.addView(slider);
        slider.setOnSeekBarChangeListener(
                new SeekBar.OnSeekBarChangeListener() {
                    public void onProgressChanged(SeekBar s, int p, boolean user) {
                        if (user) setMargin(p);
                    }

                    public void onStartTrackingTouch(SeekBar s) {}

                    public void onStopTrackingTouch(SeekBar s) {}
                });
        LinearLayout steps = Ui.row(this);
        page.addView(steps);
        for (int d : new int[] {-10, -5, -1, 1, 5, 10}) {
            Button b = new Button(this);
            b.setText(d > 0 ? "+" + d : "" + d);
            b.setPadding(0, 0, 0, 0);
            steps.addView(b, new LinearLayout.LayoutParams(0, -2, 1));
            b.setOnClickListener(v -> setMargin(Math.max(0, Math.min(axis(), current() + d))));
        }
        button(
                "Enter pixels or percentage",
                () ->
                        number(
                                "Boundary distance, e.g. 480 or 33.33%",
                                current(),
                                s -> {
                                    int n =
                                            s.endsWith("%")
                                                    ? (int)
                                                            Math.round(
                                                                    axis()
                                                                            * Double.parseDouble(
                                                                                    s.substring(
                                                                                            0,
                                                                                            s
                                                                                                            .length()
                                                                                                    - 1))
                                                                            / 100)
                                                    : integer(s, 0, axis());
                                    if (n < 0 || n > axis()) throw new IllegalArgumentException();
                                    setMargin(n);
                                }));
        label("Smart Aspect Ratio · portrait height : width");
        choose(
                Layout.RATIOS,
                c.layout.ratio,
                i -> {
                    c.layout.ratio = i;
                    if (i == 7) customRatio();
                    refresh();
                });
        button("Set custom ratio", this::customRatio);
        label("Placement");
        choose(
                Layout.PLACES,
                c.layout.place,
                i -> {
                    c.layout.place = i;
                    refresh();
                });
        button(
                "Custom placement X%, Y%",
                () ->
                        number(
                                "Position within healthy area, e.g. 100,0",
                                c.layout.xPercent + "," + c.layout.yPercent,
                                s -> {
                                    String[] v = s.split(",");
                                    int x = integer(v[0], 0, 100), y = integer(v[1], 0, 100);
                                    c.layout.xPercent = x;
                                    c.layout.yPercent = y;
                                    c.layout.place = 5;
                                    build();
                                }));
        button(
                "Use calculated margins for free adjustment",
                () -> {
                    try {
                        Layout.Box a = c.layout.resolve(w, h);
                        int[] m = {a.l, w - a.r, a.t, h - a.b};
                        for (int i = 0; i < 4; i++) {
                            c.layout.margin[i] = m[i];
                            c.layout.reference[i] = i < 2 ? w : h;
                        }
                        c.layout.ratio = 8;
                        build();
                    } catch (IllegalArgumentException e) {
                        message(e.getMessage());
                    }
                });
        label("Compatibility profiles");
        toggle(
                "Full display in landscape",
                c.layout.fullLandscape,
                b -> c.layout.fullLandscape = b);
        button(
                "Apps that use the full display",
                () ->
                        number(
                                "Full-display package names, comma separated. Leave empty to"
                                    + " disable.",
                                c.layout.fullApps,
                                s -> {
                                    c.layout.fullApps = Layout.checkedApps(s);
                                    build();
                                }));
        page.addView(
                Ui.body(
                        this,
                        c.layout.fullApps.isEmpty()
                                ? "All apps use the calibrated rectangle."
                                : "Full display: " + c.layout.fullApps));
        label("Touch, keyboard and excluded areas");
        toggle("Samsung Touch Compatibility Mode", c.deadZone, b -> c.deadZone = b);
        page.addView(
                Ui.body(
                        this,
                        "Enable only if edge targets fail with native touch. Compensation requires"
                            + " a reported viewport and a detected finger touchscreen."));
        toggle(
                "Full keyboard",
                Conf.KEYBOARD_FULL.equals(c.keyboard),
                b -> c.keyboard = b ? Conf.KEYBOARD_FULL : Conf.KEYBOARD_COMPACT);
        toggle(
                "Black line masks, including while typing",
                c.layout.fullMask,
                b -> c.layout.fullMask = b);
        toggle(
                "Bottom navigation and hold to restore",
                c.layout.bottomBar,
                b -> c.layout.bottomBar = b);
        button(
                "Replay edge width and offsets",
                () ->
                        number(
                                "Width, X offset, Y offset in pixels. Width 0 uses the reported"
                                    + " rejected band.",
                                c.layout.edgeWidth
                                        + ","
                                        + c.layout.offsetX
                                        + ","
                                        + c.layout.offsetY,
                                s -> {
                                    String[] fields = s.split(",");
                                    int width = integer(fields[0], 0, 512),
                                            dx = integer(fields[1], -64, 64),
                                            dy = integer(fields[2], -64, 64);
                                    c.layout.edgeWidth = width;
                                    c.layout.offsetX = dx;
                                    c.layout.offsetY = dy;
                                    build();
                                }));
        button("Rollback timer · "+c.layout.rollback+" seconds",()->
                number("Preview duration (10 to 60 seconds)",c.layout.rollback,s->{c.layout.rollback=integer(s,10,60);build();}));
        label("Display density");
        button(
                c.layout.density == 0
                        ? "Density · original"
                        : c.layout.density == -1
                                ? "Density · automatic"
                                : "Density · " + c.layout.density + " dpi",
                () ->
                        number(
                                "Density: 0 original, -1 automatic, or 72 to 1000 dpi",
                                c.layout.density,
                                s -> {
                                    int n = integer(s, -1, 1000);
                                    if (n > 0 && n < 72) throw new IllegalArgumentException();
                                    c.layout.density = n;
                                    build();
                                }));
        button(
                "Preview for "+c.layout.rollback+" seconds",
                () -> {
                    try {
                        c.layout.resolve(w, h);
                        if (!c.isConfigured())
                            throw new IllegalArgumentException("Add a defect or boundary first.");
                        c.enabled = true;
                        c.save(draftDir(this));
                        c.save(new File(Settings.dir(this), "candidate"));
                        startActivity(new Intent(this, TrialActivity.class).putExtra("profile",getIntent().getStringExtra("profile")));
                    } catch (Exception e) {
                        message(e.getMessage());
                    }
                });
        button(
                "Reset draft",
                () ->
                        new AlertDialog.Builder(this)
                                .setMessage("Clear the draft calibration?")
                                .setNegativeButton("Cancel", null)
                                .setPositiveButton(
                                        "Reset",
                                        (d, b) -> {
                                            c.layout = new Layout();
                                            c.strip = 0;
                                            c.band = 0;
                                            c.ref = 0;
                                            build();
                                        })
                                .show());
        button(
                "Cancel and discard edits",
                () -> {
                    new File(draftDir(this), Conf.FILE).delete();
                    finish();
                });
        refresh();
    }

    private void customRatio() {
        number(
                "Portrait height : width, e.g. 19.5:9",
                c.layout.custom,
                s -> {
                    String[] a = s.split(":");
                    double v =
                            Double.parseDouble(a[0])
                                    / (a.length == 2 ? Double.parseDouble(a[1]) : 1);
                    if (!Double.isFinite(v) || v < 0.25 || v > 8)
                        throw new IllegalArgumentException();
                    c.layout.custom = v;
                    c.layout.ratio = 7;
                    build();
                });
    }

    private void label(String text) {
        page.addView(Ui.text(this, text, 18, Ui.TEXT, Ui.SANS));
    }

    private void button(String text, Runnable f) {
        page.addView(Ui.button(this, text, c.accent, false, v -> f.run()));
    }

    private void toggle(String text, boolean state, java.util.function.Consumer<Boolean> action) {
        Switch s = Ui.toggle(this, text, state, c.accent);
        page.addView(s);
        s.setOnCheckedChangeListener((v, b) -> action.accept(b));
    }

    private void choose(String[] items, int selected, java.util.function.IntConsumer action) {
        Button b = new Button(this);
        b.setText(items[selected]);
        page.addView(b);
        b.setOnClickListener(
                v ->
                        new AlertDialog.Builder(this)
                                .setItems(
                                        items,
                                        (d, i) -> {
                                            b.setText(items[i]);
                                            action.accept(i);
                                        })
                                .show());
    }

    private void editDefect(int index) {
        try {
            c.save(draftDir(this));
            startActivityForResult(
                    new Intent(this, CalibrateActivity.class).putExtra("index", index), 1);
        } catch (IOException e) {
            message("Could not save draft");
        }
    }

    private void listDefects() {
        defects.removeAllViews();
        for (int i = 0; i < c.layout.defects.size(); i++) {
            final int idx = i;
            Layout.Defect d = c.layout.defects.get(i);
            int n = d.edge < 2 ? w : h;
            Button b = new Button(this);
            b.setText(Layout.EDGES[d.edge] + " · " + d.start(n) + " to " + d.end(n) + " px");
            defects.addView(b);
            b.setOnClickListener(
                    v ->
                            new AlertDialog.Builder(this)
                                    .setItems(
                                            new String[] {"Adjust markers", "Configure mask", "Remove band"},
                                            (dlg, j) -> {
                                                if (j == 0) editDefect(idx);
                                                else if(j==1) number("Mask: on/off, offset px, extra px per side, RGB hex",
                                                    (d.maskOn?"on":"off")+","+d.maskOffset+","+d.maskPadding+","+String.format(java.util.Locale.ROOT,"%06X",d.maskColor&0xffffff),s->{
                                                        String[] m=s.trim().split(",");
                                                        if(m.length!=4||!m[0].matches("on|off")||!m[3].matches("[a-fA-F0-9]{6}"))throw new IllegalArgumentException();
                                                        int shift=integer(m[1].trim(),-512,512),pad=integer(m[2].trim(),0,256);
                                                        d.maskOn=m[0].equals("on");d.maskOffset=shift;d.maskPadding=pad;d.maskColor=0xff000000|Integer.parseInt(m[3],16);
                                                    });
                                                else {
                                                    c.layout.defects.remove(idx);
                                                    listDefects();
                                                    refresh();
                                                }
                                            })
                                    .show());
        }
    }

    @Override
    protected void onActivityResult(int req, int result, Intent data) {
        super.onActivityResult(req, result, data);
        if (req == 1 && result == RESULT_OK) {
            c = draft(this);
            build();
        }
    }

    int axis() {
        return edge < 2 ? w : h;
    }

    int current() {
        return c.layout.manual(edge, axis());
    }

    void setMargin(int n) {
        c.layout.reference[edge] = axis();
        c.layout.margin[edge] = n;
        refresh();
    }

    void refresh() {
        if (value == null || slider == null) return;
        slider.setMax(axis());
        slider.setProgress(current());
        value.setText(
                Layout.EDGES[edge]
                        + " boundary   "
                        + current()
                        + " px   "
                        + Math.round(current() * 1000f / axis()) / 10f
                        + "%");
        try {
            Layout.Box a = c.layout.resolve(w, h);
            dimensions.setText(
                    w
                            + " × "
                            + h
                            + " physical   →   "
                            + a.width()
                            + " × "
                            + a.height()
                            + " logical\nLeft "
                            + a.l
                            + "  Right "
                            + (w - a.r)
                            + "  Top "
                            + a.t
                            + "  Bottom "
                            + (h - a.b)
                            + " px\nPortrait H:W "
                            + String.format(
                                    java.util.Locale.US, "%.4f", a.height() / (double) a.width())
                            + String.format(java.util.Locale.US,"   ·   %.1f%% of panel",100d*a.width()*a.height()/w/h)
                            + (confirmed==null?"":"\nPreviously saved "+confirmed.width()+" × "+confirmed.height()));
        } catch (IllegalArgumentException e) {
            dimensions.setText(e.getMessage());
        }
        sketch.invalidate();
    }

    void message(String s) {
        Toast.makeText(this, s, Toast.LENGTH_LONG).show();
    }

    static int integer(String s, int lo, int hi) {
        int n = Integer.parseInt(s.trim());
        if (n < lo || n > hi) throw new IllegalArgumentException();
        return n;
    }

    void number(String title, Object initial, java.util.function.Consumer<String> accept) {
        EditText input = new EditText(this);
        input.setSingleLine();
        input.setText(initial.toString());
        input.selectAll();
        AlertDialog d =
                new AlertDialog.Builder(this)
                        .setTitle(title)
                        .setView(input)
                        .setNegativeButton("Cancel", null)
                        .setPositiveButton("Set", null)
                        .create();
        d.setOnShowListener(
                v ->
                        d.getButton(-1)
                                .setOnClickListener(
                                        b -> {
                                            try {
                                                accept.accept(input.getText().toString().trim());
                                                d.dismiss();
                                            } catch (RuntimeException e) {
                                                input.setError(
                                                        "Enter a value in the displayed range");
                                            }
                                        }));
        d.show();
    }

    final class Sketch extends View {
        final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
        float scale, x, y;
        int drag = -1;

        Sketch() {
            super(BoundaryActivity.this);
            setContentDescription("Physical panel, drag a selected boundary to adjust");
        }

        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            scale = Math.min((getWidth() - 32f) / w, (getHeight() - 20f) / h);
            x = (getWidth() - w * scale) / 2;
            y = (getHeight() - h * scale) / 2;
            canvas.save();
            canvas.translate(x, y);
            canvas.scale(scale, scale);
            ink.setStyle(Paint.Style.FILL);
            ink.setColor(0xff15151d);
            canvas.drawRect(0, 0, w, h, ink);
            try {
                Layout.Box a = c.layout.resolve(w, h);
                ink.setColor(0xff325765);
                canvas.drawRect(a.l, a.t, a.r, a.b, ink);
            } catch (IllegalArgumentException ignored) {
            }
            ink.setColor(0xffff75cf);
            ink.setStrokeWidth(2 / scale);
            for (Layout.Defect d : c.layout.defects) {
                int n = d.edge < 2 ? w : h, at = d.start(n);
                if (d.edge < 2)
                    canvas.drawRect(at, 0, Math.max(at + 2 / scale, d.end(n) + 1), h, ink);
                else canvas.drawRect(0, at, w, Math.max(at + 2 / scale, d.end(n) + 1), ink);
            }
            ink.setStyle(Paint.Style.STROKE);
            ink.setColor(0xffa1a7aa);
            ink.setStrokeWidth(1 / scale);
            canvas.drawRect(0, 0, w, h, ink);
            ink.setColor(Color.WHITE);
            ink.setStrokeWidth(2 / scale);
            int n = current();
            if (edge < 2) {
                int at = edge == 0 ? n : w - n;
                canvas.drawLine(at, 0, at, h, ink);
            } else {
                int at = edge == 2 ? n : h - n;
                canvas.drawLine(0, at, w, at, ink);
            }
            canvas.restore();
        }

        public boolean onTouchEvent(MotionEvent e) {
            if (scale <= 0) return false;
            int action = e.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                drag = edge;
                getParent().requestDisallowInterceptTouchEvent(true);
            }
            if ((action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE)
                    && drag >= 0) {
                int v = Math.round(drag < 2 ? (e.getX() - x) / scale : (e.getY() - y) / scale);
                setMargin(Math.max(0, Math.min(axis(), drag % 2 == 0 ? v : axis() - v)));
                return true;
            }
            drag = -1;
            getParent().requestDisallowInterceptTouchEvent(false);
            return true;
        }
    }
}

// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Poelys
// Modified for Kintline Plus, December 2026.

package com.kumarsujita6.kintlineplus.engine;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.IBinder;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.SurfaceControl;

import com.kumarsujita6.kintlineplus.shared.Conf;
import com.kumarsujita6.kintlineplus.shared.Proto;

import java.io.File;
import java.nio.ByteBuffer;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * Moves the whole OS off the dead strip and puts a panel there.
 *
 * <p>How the shift works, without root: 1. "wm size" makes the logical display as large as the
 * healthy area, so every app, the status bar, the keyboard and the lock screen lay out at a 1:1
 * scale. 2. The display projection (which part of the panel the OS is drawn on) is set directly in
 * SurfaceFlinger, so that area lands next to the strip instead of in the center. The input
 * dispatcher takes its transform from SurfaceFlinger, so touches keep lining up. 3. The layer-stack
 * rect is widened over the strip so the engine's own panel layer shows there.
 *
 * <p>The system's touch filter still assumes centered content and ignores new touches that begin
 * outside it. The engine sees those in the raw touch stream and replays them (dead-zone fill).
 *
 * <p>Safety: the engine owns an OFF button at the far end of the strip (hold to turn off) that
 * works even when the app is gone; a crash or SIGTERM restores the normal screen; nothing is
 * written to system partitions, so a reboot (or "adb shell wm size reset") always gets the phone
 * back.
 */
final class Engine implements Link.Handler, TouchReader.Sink, ImeWatcher.Callback {
    private static final long SQUEEZE_MS = 320,
            STRETCH_MS = 220,
            SETTLE_MS = 420,
            FADE_MS = 180,
            HOLD_OFF_MS = 700;

    private final File dir;
    private final ExecutorService anim =
            Executors.newSingleThreadExecutor(r -> new Thread(r, "anim"));
    private final ScheduledExecutorService timer =
            Executors.newSingleThreadScheduledExecutor(r -> new Thread(r, "timer"));
    private final Object lock = new Object();

    private volatile Conf conf;
    private IBinder token;
    private Link link;
    private TouchReader touch;
    private ImeWatcher keyboardWatcher;

    // Guarded by `lock`.
    private Geometry geo;
    private Geometry.Proj cur;
    private Sf.Layer layer;
    private Bitmap frame;
    private float panelAlpha;
    private boolean enabled; // shift applied (or being applied)
    private boolean stretched; // keyboard "full" mode currently active
    private boolean animating;
    private boolean screenOn = true;
    private boolean dozing; // the screen shows the Always On Display
    private Bitmap aodFrame; // the app's dim strip for it
    private long dozeSince; // when the Always On Display came on (uptime ms)
    private long holdStart; // OFF button press time, 0 when not held
    private ScheduledFuture<?> holdTicker;

    private volatile boolean appFull;
    private long lastForegroundCheck;

    private boolean wantFull() {
        Geometry g = geo;
        return g != null
                && (appFull
                        || (conf.layout.fullLandscape && (g.rotation & 1) != 0)
                        || (imeVisible && Conf.KEYBOARD_FULL.equals(conf.keyboard)));
    }

    private volatile boolean imeVisible;
    private volatile boolean quit;
    private VideoBg video;
    private volatile Recorder recorder; // demo recording, when asked for
    private volatile boolean hot; // Android says the phone is warm: no video
    private String backScaleKey; // the back-gesture setting we widened, if any
    private String backScaleOrig;

    /**
     * Shell commands that undo our system changes; the start script runs them if the engine dies.
     */
    static final File UNDO = new File("/data/local/tmp/kintlineplus-undo.sh");

    Engine(File dir) {
        this.dir = dir;
    }

    void run() throws Exception {
        conf = Conf.load(dir);
        token = Sf.builtInToken();
        link = new Link(conf.port, this);
        link.start();
        touch = TouchReader.open(this);
        if (touch != null) touch.start();
        else Log.w("no touchscreen found; panel taps and dead-zone fill are off");
        try {
            keyboardWatcher = new ImeWatcher(this);
            if (!keyboardWatcher.start()) Log.w("keyboard mode switching is off");
        } catch (LinkageError unsupported) {
            Log.w("IME listener unavailable on this firmware");
        }

        Log.i(
                "engine up, "
                        + Sys.display()
                        + ", strip="
                        + conf.strip
                        + " band="
                        + conf.band
                        + " @"
                        + conf.ref
                        + " "
                        + conf.edge
                        + " enabled="
                        + conf.enabled);
        if (conf.enabled && conf.isConfigured()) runAnim(this::enable);
        else Log.i("waiting for the app (not calibrated, or switched off)");

        long lastAssert = 0;
        Sys.Disp last = null;
        while (!quit) {
            // Cheap check of the display state; slower while the screen is off so the phone can
            // idle.
            SystemClock.sleep(screenOn ? 100 : 250);
            if (shuttingDown()) {
                // Power off / reboot: put the screen back now so the phone starts up normal.
                Log.i("phone is shutting down, restoring");
                restoreNow();
                System.exit(0);
            }
            kickApp();
            if (enabled
                    && screenOn
                    && !trial
                    && !conf.layout.fullApps.isEmpty()
                    && SystemClock.elapsedRealtime() - lastForegroundCheck > 1000) {
                lastForegroundCheck = SystemClock.elapsedRealtime();
                String pkg = Sys.foregroundPackage();
                boolean full =
                        !pkg.isEmpty()
                                && ("," + conf.layout.fullApps + ",").contains("," + pkg + ",");
                if (full != appFull) {
                    appFull = full;
                    runAnim(() -> setStretched(wantFull()));
                }
            }
            Sys.Disp d;
            try {
                d = Sys.display();
            } catch (RuntimeException e) {
                continue;
            }
            synchronized (lock) {
                if (!enabled || animating) {
                    last = d;
                    continue;
                }
                boolean on = d.state == Sys.STATE_ON, doze = Sys.dozing(d.state);
                if (on != screenOn || doze != dozing) {
                    if (doze && !dozing) {
                        dozeSince = SystemClock.uptimeMillis();
                        if (aodFrame != null) {
                            aodFrame.recycle(); // from last time: wait for a fresh one from the app
                            aodFrame = null;
                        }
                    }
                    screenOn = on;
                    dozing = doze;
                    if (on) drawPanel(); // the layer may still hold the dim strip
                    showPanel(panelUp() && !stretched);
                    if (video != null) {
                        if (on && !hot) video.play();
                        else video.park();
                        video.setVisible(on); // nothing under the dim strip
                    }
                    sendGeometry();
                }
                if (geo == null
                        || d.rotation != geo.rotation
                        || d.natW != geo.natW
                        || d.natH != geo.natH) {
                    Log.i("display changed: " + d);
                    relayout(d);
                    last = d;
                    continue;
                }
                long now = SystemClock.uptimeMillis();
                if (!d.sameAs(last) || (screenOn && now - lastAssert > 2000)) {
                    // Something else (or nothing) touched the display: put our projection back.
                    if (!stretched
                            && (d.logicalW != geo.ui.width() || d.logicalH != geo.ui.height())) {
                        Log.i("logical size changed under us (" + d + "), re-forcing");
                        forceSize(geo);
                        waitForLogical(geo.ui.width(), geo.ui.height());
                        updateTouchFrame(geo);
                    }
                    apply(cur);
                    lastAssert = now;
                }
            }
            last = d;
        }
    }

    // ---------------------------------------------------------------- transitions (anim thread)

    private void runAnim(Runnable r) {
        anim.execute(
                () -> {
                    try {
                        r.run();
                    } catch (RuntimeException e) {
                        Log.e("transition", e);
                        calibratedPause = true;
                        trial = false;
                        trialResult = 3;
                        disable();
                    }
                });
    }

    private Recovery baseline;
    private Sf.Layer controls;
    private final java.util.List<Sf.Layer> maskLayers = new java.util.ArrayList<>();
    private volatile boolean trial;
    private volatile int trialResult;
    private long trialUntil;
    private ScheduledFuture<?> expiry;
    private volatile boolean calibratedPause;

    private void enable() {
        if (enabled || calibratedPause || !conf.isConfigured()) return;
        Sys.Disp d = Sys.display();
        Geometry g = new Geometry(conf, d.rotation, d.natW, d.natH);
        if (g.strip <= 0) return;
        synchronized (lock) {
            animating = true;
            geo = g;
            screenOn = d.state == Sys.STATE_ON;
        }
        try {
            baseline = Recovery.capture(d);
            baseline.journal(conf.layout.density != 0, dir);
            if (conf.layout.density != 0) {
                int dpi = conf.layout.density;
                if (dpi == -1)
                    dpi =
                            Math.max(
                                    120,
                                    Math.round(
                                            baseline.baseDpi
                                                    * Math.min(
                                                            (float) g.logicalNatW() / d.natW,
                                                            (float) g.logicalNatH() / d.natH)));
                Sys.exec("wm", "density", Integer.toString(dpi));
            }
            forceSize(g);
            waitForLogical(g.ui.width(), g.ui.height());
            updateTouchFrame(g);
            synchronized (lock) {
                enabled = true;
                stretched = false;
                apply(g.shifted());
                panelAlpha = 1f;
                rebuildLayer(d.layerStack);
                showPanel(panelUp());
                setExtras();
            }
            sendGeometry();
        } finally {
            synchronized (lock) {
                animating = false;
            }
        }
        if (wantFull()) setStretched(true);
    }

    private void updateTouchFrame(Geometry g) {
        if (touch != null) {
            touch.natW = g.natW;
            touch.natH = g.natH;
        }
        g.touchFrame.set(0, 0, g.ow, g.oh);
        if (!conf.deadZone) return;
        Rect f = Recovery.inputFrame(Sys.exec("dumpsys", "display"), g);
        if (f != null) g.touchFrame.set(f);
    }

    private void disable() {
        synchronized (lock) {
            animating = true;
            enabled = false;
            stretched = false;
            appFull = false;
            try {
                releaseVideo();
                if (layer != null) layer.release();
                layer = null;
                releaseExtras();
                if (baseline != null) Recovery.restore();
                baseline = null;
                cur = null;
            } finally {
                animating = false;
            }
        }
        sendGeometry();
    }

    /** IME changes are serialized; restore the user's original wm overrides while typing. */
    private void setStretched(boolean full) {
        synchronized (lock) {
            if (!enabled || baseline == null || full == stretched || calibratedPause) return;
            animating = true;
            try {
                if (full) {
                    Sys.exec("wm", "size", baseline.size);
                    if (conf.layout.density != 0) Sys.exec("wm", "density", baseline.density);
                    Sys.Disp d = Sys.display();
                    int w = geo.ow, h = geo.oh;
                    if (!baseline.size.equals("reset")) {
                        String[] size = baseline.size.split("x");
                        w = Integer.parseInt(size[d.rotation % 2]);
                        h = Integer.parseInt(size[1 - d.rotation % 2]);
                    }
                    waitForLogical(w, h);
                    Geometry.Proj original = Recovery.systemProjection(Sys.display());
                    if (original == null)
                        throw new IllegalStateException("IME projection unavailable");
                    stretched = true;
                    apply(original);
                } else {
                    if (conf.layout.density != 0) {
                        int dpi =
                                conf.layout.density == -1
                                        ? Math.max(
                                                120,
                                                Math.round(
                                                        baseline.baseDpi
                                                                * Math.min(
                                                                        (float) geo.logicalNatW()
                                                                                / geo.natW,
                                                                        (float) geo.logicalNatH()
                                                                                / geo.natH)))
                                        : conf.layout.density;
                        Sys.exec("wm", "density", Integer.toString(dpi));
                    }
                    forceSize(geo);
                    waitForLogical(geo.ui.width(), geo.ui.height());
                    updateTouchFrame(geo);
                    stretched = false;
                    apply(geo.shifted());
                }
                showPanel(!full && panelUp());
                setExtras();
            } finally {
                animating = false;
            }
        }
        sendGeometry();
    }

    private static RectF full(Geometry g) {
        return new RectF(0, 0, g.ow, g.oh);
    }

    private static RectF mix(RectF a, RectF b, float t) {
        return new RectF(
                a.left + (b.left - a.left) * t,
                a.top + (b.top - a.top) * t,
                a.right + (b.right - a.right) * t,
                a.bottom + (b.bottom - a.bottom) * t);
    }

    /** Puts a layer's whole buffer over oriented panel rect `r`, given the projection in force. */
    private static void place(SurfaceControl.Transaction t, Sf.Layer l, Geometry.Proj p, RectF r) {
        float kx = (float) p.layerStack.width() / p.display.width();
        float ky = (float) p.layerStack.height() / p.display.height();
        Refl.call(
                t,
                "setPosition",
                l.sc,
                p.layerStack.left + (r.left - p.display.left) * kx,
                p.layerStack.top + (r.top - p.display.top) * ky);
        Refl.call(t, "setMatrix", l.sc, r.width() / l.w * kx, 0f, 0f, r.height() / l.h * ky);
    }

    /** Rotation or resolution change: no animation, the system is already redrawing everything. */
    private void relayout(Sys.Disp d) {
        Geometry g = new Geometry(conf, d.rotation, d.natW, d.natH);
        boolean sizeChanged =
                geo == null
                        || g.logicalNatW() != geo.logicalNatW()
                        || g.logicalNatH() != geo.logicalNatH();
        geo = g;
        if (stretched) {
            Geometry.Proj original = Recovery.systemProjection(d);
            if (original == null)
                throw new IllegalStateException("Cannot determine original projection");
            apply(original);
        } else {
            if (sizeChanged) {
                forceSize(g);
                waitForLogical(g.ui.width(), g.ui.height());
            }
            updateTouchFrame(g);
            apply(g.shifted());
        }
        rebuildLayer(d.layerStack);
        showPanel(!stretched && panelUp());
        setExtras();
        sendGeometry();
        runAnim(() -> setStretched(wantFull()));
    }

    // ---------------------------------------------------------------- display + panel (hold lock)

    private void apply(Geometry.Proj p) {
        SurfaceControl.Transaction t = new SurfaceControl.Transaction();
        Sf.setProjection(t, token, p.rotation, p.layerStack, p.display);
        Recorder r = recorder;
        if (r != null && !r.done()) r.project(t, p);
        t.apply();
        cur = p;
    }

    /** Demo recording of the panel, strip included (see {@link Recorder}). */
    private void startRecording(String secs) {
        synchronized (lock) {
            Recorder old = recorder;
            if (old != null && !old.done()) return;
            Sys.Disp d = Sys.display();
            boolean sideways = (d.rotation & 1) == 1;
            int w = sideways ? d.natH : d.natW, h = sideways ? d.natW : d.natH;
            Geometry.Proj p = cur;
            if (p == null) {
                Rect full = new Rect(0, 0, w, h);
                p = new Geometry.Proj(d.rotation, new Rect(0, 0, d.logicalW, d.logicalH), full);
            }
            try {
                recorder = Recorder.start(w, h, Integer.parseInt(secs.trim()), p);
            } catch (Exception e) {
                Log.w("recording failed: " + e);
            }
        }
    }

    private long lastAppKick = -60_000;

    /** Starts the app's panel service if nobody is connected (it draws the strip's content). */
    private void kickApp() {
        long now = SystemClock.uptimeMillis();
        if (link.connected() || now - lastAppKick < 60_000) return;
        lastAppKick = now;
        Sys.execAsync("am", "start-foreground-service", "-n", Conf.PACKAGE + "/.app.PanelService");
    }

    private long lastShutdownCheck;

    private boolean shuttingDown() {
        long now = SystemClock.uptimeMillis();
        if (now - lastShutdownCheck < 300) return false;
        lastShutdownCheck = now;
        try {
            Object v =
                    Refl.callStatic(
                            Class.forName("android.os.SystemProperties"),
                            "get",
                            "sys.shutdown.requested");
            return v != null && !v.toString().isEmpty();
        } catch (Throwable t) {
            return false;
        }
    }

    private void forceSize(Geometry g) {
        Sys.exec("wm", "size", g.logicalNatW() + "x" + g.logicalNatH());
    }

    private void waitForLogical(int w, int h) {
        long until = SystemClock.uptimeMillis() + 2000;
        while (SystemClock.uptimeMillis() < until) {
            Sys.Disp d = Sys.display();
            if (d.logicalW == w && d.logicalH == h) return;
            SystemClock.sleep(4);
        }
        throw new IllegalStateException("Window Manager did not accept " + w + "x" + h);
    }

    private void rebuildLayer(int layerStack) {
        releaseVideo();
        if (layer != null) layer.release();
        layer =
                new Sf.Layer(
                        "KintlinePanel",
                        geo.panel.width(),
                        geo.panel.height(),
                        layerStack,
                        Integer.MAX_VALUE - 16);
        SurfaceControl.Transaction t = new SurfaceControl.Transaction();
        placePanel(t, 0f);
        t.apply();
        attachVideo();
        drawPanel();
        rebuildExtras(layerStack);
    }

    /**
     * (Re)creates the background video under the panel, if one is set. The old one stays underneath
     * until the new one has drawn its first frame, so switching videos never shows a gap. Caller
     * holds the lock.
     */
    private void attachVideo() {
        VideoBg old = video;
        video = null;
        if (old != null) old.sendBack();
        if (layer != null && geo != null && !conf.video.isEmpty() && !hot) {
            video =
                    VideoBg.attach(
                            layer.sc,
                            conf.video,
                            videoRect(),
                            conf.videoPos,
                            conf.videoLoop,
                            geo.rotation);
            if (video != null && screenOn && enabled && !animating) video.play();
            if (video != null && !screenOn) video.setVisible(false);
        }
        if (old != null) retire(old, video);
    }

    private void releaseVideo() {
        if (video != null) {
            VideoBg v = video;
            video = null;
            retire(v, null);
        }
    }

    /**
     * Stops a video on a thread of its own: stopping a decoder can take a few hundred ms, too long
     * to hold the lock (the screen-state checks and the dim strip wait on it). With a successor,
     * first waits (at most 1 s) for that one to be on screen.
     */
    private static void retire(VideoBg old, VideoBg next) {
        Thread t =
                new Thread(
                        () -> {
                            if (next != null) next.awaitFirstFrame(1000);
                            old.release();
                        },
                        "video-retire");
        t.setDaemon(true);
        t.start();
    }

    /** The strip minus the line band, panel-local: where the picture or video goes. */
    private Rect videoRect() {
        Rect r = new Rect(0, 0, geo.panel.width(), geo.panel.height());
        switch (geo.uiSide) {
            case Proto.SIDE_RIGHT:
                r.right -= geo.band;
                break;
            case Proto.SIDE_LEFT:
                r.left += geo.band;
                break;
            case Proto.SIDE_BOTTOM:
                r.bottom -= geo.band;
                break;
            default:
                r.top += geo.band;
        }
        return r;
    }

    /**
     * Positions the panel under the projection in force; `hidden` 0 = in place, 1 = off the edge.
     */
    private void placePanel(SurfaceControl.Transaction t, float hidden) {
        if (layer == null || geo == null || cur == null) return;
        RectF r = new RectF(geo.panel);
        float off = hidden * geo.strip;
        switch (geo.uiSide) { // slide toward the panel's outer edge
            case Proto.SIDE_RIGHT:
                r.offset(-off, 0);
                break;
            case Proto.SIDE_LEFT:
                r.offset(off, 0);
                break;
            case Proto.SIDE_BOTTOM:
                r.offset(0, -off);
                break;
            default:
                r.offset(0, off);
        }
        place(t, layer, cur, r);
        t.setAlpha(layer.sc, panelAlpha);
        t.setVisibility(layer.sc, panelUp() && panelAlpha > 0f && (!stretched || animating));
    }

    /**
     * Whether the panel should show: the screen is on, or it shows the Always On Display and the
     * app has sent the dim strip for it. Caller holds the lock.
     */
    private boolean panelUp() {
        return screenOn || (dozing && conf.aod && aodFrame != null);
    }

    private void showPanel(boolean show) {
        if (layer == null) return;
        SurfaceControl.Transaction t = new SurfaceControl.Transaction();
        t.setVisibility(layer.sc, show);
        setExtras();
        t.apply();
    }

    /** Side of the square at the far end of the strip that the OFF button owns. */
    private int offZone() {
        return geo == null ? 0 : Math.min(geo.panel.width(), geo.panel.height());
    }

    /**
     * OFF button square, panel-local: bottom end of a vertical strip, right end of a horizontal
     * one.
     */
    private RectF offRect(int w, int h) {
        int z = Math.min(w, h);
        return h >= w ? new RectF(0, h - z, w, h) : new RectF(w - z, 0, w, h);
    }

    private void drawPanel() {
        if (layer == null || geo == null) return;
        Bitmap src = screenOn ? frame : aodFrame; // screen off: only ever the dim strip
        if (!screenOn && src == null) return;
        Canvas c;
        try {
            c = layer.surface.lockCanvas(null);
        } catch (RuntimeException e) {
            Log.w("lockCanvas: " + e);
            return;
        }
        try {
            c.drawColor(0, android.graphics.PorterDuff.Mode.CLEAR);
            if (src != null && src.getWidth() == layer.w && src.getHeight() == layer.h) {
                c.drawBitmap(src, 0, 0, null);
            } else if (screenOn) {
                drawFallback(c, layer.w, layer.h);
            }
            if (screenOn) drawOffButton(c, layer.w, layer.h);
        } finally {
            layer.surface.unlockCanvasAndPost(c);
        }
    }

    /** Shown until the app connects: plain black, the line itself is the only accent. */
    private void drawFallback(Canvas c, int w, int h) {
        if (video == null) c.drawColor(Color.BLACK);
        else c.drawColor(0x8C000000); // let the video show, darkened
    }

    /** Power symbol as a 7x7 dot matrix, like the strip's clock. */
    private static final String[] POWER = {
        "...#...", ".#.#.#.", "#..#..#", "#.....#", "#.....#", ".#...#.", "..###..",
    };

    /**
     * The OFF button: a small, faint dot-matrix power symbol that stays out of the way. While it is
     * held, its dots light up from the bottom in the accent colour; when all are lit, the strip
     * turns off.
     */
    private void drawOffButton(Canvas c, int w, int h) {
        RectF z = offRect(w, h);
        float inset = geo.band; // keep it out of the line band
        switch (geo.uiSide) {
            case Proto.SIDE_RIGHT:
                z.right -= inset;
                break;
            case Proto.SIDE_LEFT:
                z.left += inset;
                break;
            case Proto.SIDE_BOTTOM:
                z.bottom -= inset;
                break;
            default:
                z.top += inset;
        }
        float pitch = Math.min(z.width(), z.height()) * 0.062f;
        float r = pitch * 0.3f;
        float x0 = z.centerX() - pitch * 3, y0 = z.centerY() - pitch * 3;
        float progress =
                holdStart == 0
                        ? 0f
                        : Math.min(
                                1f, (SystemClock.uptimeMillis() - holdStart) / (float) HOLD_OFF_MS);
        int total = 0;
        for (String row : POWER)
            for (int i = 0; i < row.length(); i++) if (row.charAt(i) == '#') total++;
        int lit = (int) Math.ceil(progress * total);
        int accent = conf.accent | 0xff000000;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        int n = 0;
        for (int row = POWER.length - 1; row >= 0; row--) { // light up from the bottom
            for (int col = 0; col < 7; col++) {
                if (POWER[row].charAt(col) != '#') continue;
                p.setColor(n < lit ? accent : 0x40FFFFFF);
                c.drawCircle(x0 + col * pitch, y0 + row * pitch, n < lit ? r * 1.15f : r, p);
                n++;
            }
        }
    }

    private void sendGeometry() {
        Geometry g;
        boolean on, shiftOn, aod;
        synchronized (lock) {
            g = geo;
            on = screenOn;
            shiftOn = enabled && !stretched;
            aod = !on && dozing && conf.aod && shiftOn;
        }
        if (g == null || link == null) return;
        link.sendGeometry(
                g.panel.width(),
                g.panel.height(),
                g.uiSide,
                g.rotation,
                on,
                shiftOn,
                Math.min(g.panel.width(), g.panel.height()),
                g.band,
                aod);
    }

    // ---------------------------------------------------------------- OFF button

    private void holdDown() {
        synchronized (lock) {
            holdStart = SystemClock.uptimeMillis();
            drawPanel();
            if (holdTicker != null) holdTicker.cancel(false);
            holdTicker = timer.scheduleAtFixedRate(this::holdTick, 30, 30, TimeUnit.MILLISECONDS);
        }
    }

    private void holdTick() {
        boolean fire;
        synchronized (lock) {
            if (holdStart == 0) return;
            fire = SystemClock.uptimeMillis() - holdStart >= HOLD_OFF_MS;
            drawPanel();
            if (fire) holdRelease();
        }
        if (fire) turnOffByUser();
    }

    private void holdRelease() {
        synchronized (lock) {
            holdStart = 0;
            if (holdTicker != null) holdTicker.cancel(false);
            holdTicker = null;
            drawPanel();
        }
    }

    private void turnOffByUser() {
        Log.i("OFF button held: turning the shift off");
        trial = false;
        calibratedPause = true;
        if (expiry != null) expiry.cancel(false);
        conf.enabled = false;
        if (link != null) link.sendTurnedOff();
        runAnim(this::disable);
    }

    // ---------------------------------------------------------------- touch routing (touch thread)

    private static final boolean DEBUG_TOUCH = false;
    private static final int ROUTE_NONE = 0,
            ROUTE_PANEL = 1,
            ROUTE_FILL = 2,
            ROUTE_NATIVE = 3,
            ROUTE_OFF = 4;
    private int route = ROUTE_NONE;
    private int primaryId = -1;
    private long downTime;
    private float lastX, lastY; // panel-local or logical, depending on route

    @Override
    public void onTouchFrame(int count, int[] ids, float[] xs, float[] ys) {
        Geometry g;
        Geometry.Proj p;
        boolean panelLive, on;
        synchronized (lock) {
            g = geo;
            p = cur;
            on = enabled;
            panelLive = enabled && !stretched && !animating && screenOn;
            if (touch != null && g != null) {
                touch.natW = g.natW;
                touch.natH = g.natH;
            }
        }
        if (count == 0) {
            finishGesture();
            return;
        }
        if (g == null || p == null || (!on && route == ROUTE_NONE)) return;

        if (route == ROUTE_NONE) {
            primaryId = ids[0];
            float[] o = g.toOriented(xs[0], ys[0]);
            if (DEBUG_TOUCH)
                Log.i(
                        "down nat="
                                + (int) xs[0]
                                + ","
                                + (int) ys[0]
                                + " o="
                                + (int) o[0]
                                + ","
                                + (int) o[1]
                                + " frame="
                                + g.touchFrame.toShortString()
                                + " panel="
                                + g.panel.toShortString());
            if (panelLive && controls != null && g.bottom.contains((int) o[0], (int) o[1])) {
                bottomIndex = controlIndex(g, o);
                if (bottomIndex == 3) {
                    route = ROUTE_OFF;
                    holdDown();
                } else route = ROUTE_BAR;
            } else if (panelLive && g.panel.contains((int) o[0], (int) o[1])) {
                lastX = o[0] - g.panel.left;
                lastY = o[1] - g.panel.top;
                if (offRect(g.panel.width(), g.panel.height()).contains(lastX, lastY)) {
                    route = ROUTE_OFF;
                    holdDown();
                } else {
                    route = ROUTE_PANEL;
                    link.sendTouch(MotionEvent.ACTION_DOWN, lastX, lastY);
                }
            } else if (conf.deadZone
                    && panelLive
                    && !imeVisible
                    && count == 1
                    && !g.touchFrame.contains((int) o[0], (int) o[1])) {
                float[] l = g.replayPoint(o[0], o[1], conf.layout);
                float edge =
                        Math.min(
                                Math.min(o[0] - g.ui.left, g.ui.right - 1 - o[0]),
                                Math.min(o[1] - g.ui.top, g.ui.bottom - 1 - o[1]));
                if (l != null && (conf.layout.edgeWidth == 0 || edge < conf.layout.edgeWidth)) {
                    route = ROUTE_FILL;
                    downTime = SystemClock.uptimeMillis();
                    lastX = l[0];
                    lastY = l[1];
                    Sys.touch(MotionEvent.ACTION_DOWN, downTime, lastX, lastY);
                    if (DEBUG_TOUCH)
                        Log.i("fill down at logical " + (int) lastX + "," + (int) lastY);
                } else {
                    route = ROUTE_NATIVE;
                }
            } else {
                route = ROUTE_NATIVE;
            }
            return;
        }

        if (!panelLive || imeVisible && route == ROUTE_FILL) {
            if (route == ROUTE_FILL) Sys.touch(MotionEvent.ACTION_CANCEL, downTime, lastX, lastY);
            if (route == ROUTE_OFF) holdRelease();
            route = ROUTE_NATIVE;
            return;
        }
        int i = indexOf(primaryId, count, ids);
        if (i < 0) { // primary finger lifted while others stay down
            finishGesture();
            route = ROUTE_NATIVE;
            return;
        }
        float[] o = g.toOriented(xs[i], ys[i]);
        if (route == ROUTE_BAR
                && (count != 1
                        || !g.bottom.contains((int) o[0], (int) o[1])
                        || controlIndex(g, o) != bottomIndex)) route = ROUTE_NATIVE;
        if (route == ROUTE_OFF) {
            if (!g.panel.contains((int) o[0], (int) o[1])
                    && !g.bottom.contains((int) o[0], (int) o[1])) { // slid off the button: cancel
                holdRelease();
                route = ROUTE_NATIVE;
            }
        } else if (route == ROUTE_PANEL) {
            lastX = o[0] - g.panel.left;
            lastY = o[1] - g.panel.top;
            link.sendTouch(MotionEvent.ACTION_MOVE, lastX, lastY);
        } else if (route == ROUTE_FILL) {
            if (count > 1 || g.touchFrame.contains((int) o[0], (int) o[1])) {
                // The system picks the touch up from here on; hand it over.
                Sys.touch(MotionEvent.ACTION_CANCEL, downTime, lastX, lastY);
                route = ROUTE_NATIVE;
                return;
            }
            float[] l = g.replayPoint(o[0], o[1], conf.layout);
            if (l == null) {
                Sys.touch(MotionEvent.ACTION_CANCEL, downTime, lastX, lastY);
                route = ROUTE_NATIVE;
                return;
            }
            lastX = l[0];
            lastY = l[1];
            Sys.touch(MotionEvent.ACTION_MOVE, downTime, lastX, lastY);
        }
    }

    private void finishGesture() {
        if (route == ROUTE_BAR && enabled && !stretched && !animating && screenOn)
            onAction(new String[] {Proto.A_BACK, Proto.A_HOME, Proto.A_RECENTS}[bottomIndex]);
        if (route == ROUTE_PANEL) link.sendTouch(MotionEvent.ACTION_UP, lastX, lastY);
        else if (route == ROUTE_FILL)
            Sys.touch(
                    enabled && !imeVisible && !animating
                            ? MotionEvent.ACTION_UP
                            : MotionEvent.ACTION_CANCEL,
                    downTime,
                    lastX,
                    lastY);
        else if (route == ROUTE_OFF) holdRelease();
        route = ROUTE_NONE;
        primaryId = -1;
    }

    private static int indexOf(int id, int count, int[] ids) {
        for (int i = 0; i < count; i++) if (ids[i] == id) return i;
        return -1;
    }

    // ---------------------------------------------------------------- keyboard (SF callback
    // thread)

    @Override
    public void onImeVisible(boolean visible) {
        imeVisible = visible;
        if (!Conf.KEYBOARD_FULL.equals(conf.keyboard)) return;
        timer.schedule(
                () ->
                        runAnim(
                                () -> {
                                    if (visible == imeVisible) setStretched(wantFull());
                                }),
                visible ? 80 : 350,
                TimeUnit.MILLISECONDS);
    }

    // ---------------------------------------------------------------- app link (link thread)

    @Override
    public String token() {
        return conf.token;
    }

    @Override
    public void onConnected() {
        Log.i("app connected");
        sendGeometry();
    }

    @Override
    public void onDisconnected() {
        if (link.connected()) return; // a short command connection ended; the panel's is still up
        Log.i("app disconnected");
        synchronized (lock) {
            if (frame != null) frame.recycle();
            frame = null;
            drawPanel();
        }
    }

    @Override
    public void onFrame(int w, int h, byte[] rgba) {
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        b.copyPixelsFromBuffer(ByteBuffer.wrap(rgba));
        synchronized (lock) {
            if (frame != null) frame.recycle();
            frame = b;
            drawPanel();
        }
    }

    @Override
    public void onAodFrame(int w, int h, byte[] rgba) {
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        b.copyPixelsFromBuffer(ByteBuffer.wrap(rgba));
        synchronized (lock) {
            if (aodFrame != null) aodFrame.recycle();
            aodFrame = b;
            if (screenOn || !dozing || !enabled || animating) return;
            drawPanel(); // picture first, then show it
            showPanel(panelUp() && !stretched);
        }
        // The display only takes new pictures while drawing (DOZE), not once it has frozen
        // (DOZE_SUSPEND).
        int state = -1;
        try {
            state = Sys.display().state;
        } catch (RuntimeException ignored) {
        }
        Log.i(
                "dim strip up, "
                        + (SystemClock.uptimeMillis() - dozeSince)
                        + " ms into Always On Display, display "
                        + (state == Sys.STATE_DOZE
                                ? "drawing"
                                : state == Sys.STATE_DOZE_SUSPEND
                                        ? "frozen (shows at its next refresh)"
                                        : "state " + state));
    }

    @Override
    public void onAction(String a) {
        switch (a) {
            case Proto.A_BACK:
                Sys.key(KeyEvent.KEYCODE_BACK);
                break;
            case Proto.A_HOME:
                Sys.key(KeyEvent.KEYCODE_HOME);
                break;
            case Proto.A_RECENTS:
                Sys.key(KeyEvent.KEYCODE_APP_SWITCH);
                break;
            case Proto.A_SCREENSHOT:
                Sys.key(KeyEvent.KEYCODE_SYSRQ);
                break;
            case Proto.A_LOCK:
                Sys.key(KeyEvent.KEYCODE_SLEEP);
                break;
            case Proto.A_WAKE:
                Sys.key(KeyEvent.KEYCODE_WAKEUP);
                break;
            case Proto.A_NOTIFICATIONS:
                Sys.execAsync("cmd", "statusbar", "expand-notifications");
                break;
            case Proto.A_QUICK_SETTINGS:
                Sys.execAsync("cmd", "statusbar", "expand-settings");
                break;
            case Proto.A_RECORD_STOP:
                {
                    Recorder r = recorder;
                    if (r != null) r.stop();
                    break;
                }
            case Proto.A_THERMAL_HOT:
                synchronized (lock) {
                    if (!hot) Log.i("phone is warm: video off");
                    hot = true;
                    releaseVideo();
                    drawPanel();
                }
                break;
            case Proto.A_THERMAL_OK:
                synchronized (lock) {
                    if (hot) {
                        Log.i("phone cooled down");
                        hot = false;
                        attachVideo();
                        drawPanel();
                    }
                }
                break;
            default:
                if (a.startsWith(Proto.A_RECORD)) {
                    startRecording(a.substring(Proto.A_RECORD.length()));
                    break;
                }
                if (a.startsWith(Proto.A_QS)) {
                    quickSetting(a.substring(Proto.A_QS.length()));
                } else if (a.startsWith(Proto.A_LAUNCH)) {
                    String pkg = a.substring(Proto.A_LAUNCH.length());
                    if (pkg.matches("[A-Za-z0-9_.]+")) {
                        Sys.execAsync(
                                "monkey", "-p", pkg, "-c", "android.intent.category.LAUNCHER", "1");
                    }
                } else {
                    Log.w("unknown action " + a);
                }
        }
    }

    /**
     * Quick-settings toggles for the strip's Quick settings theme. Only this fixed list of commands
     * can run; the tile name picks one, nothing from the message reaches a shell.
     */
    private static void quickSetting(String s) {
        int i = s.lastIndexOf(':');
        if (i < 0) return;
        String tile = s.substring(0, i);
        boolean on = s.substring(i + 1).equals("on");
        String[] cmd;
        switch (tile) {
            case "wifi":
                cmd = new String[] {"cmd", "wifi", "set-wifi-enabled", on ? "enabled" : "disabled"};
                break;
            case "bluetooth":
                cmd = new String[] {"cmd", "bluetooth_manager", on ? "enable" : "disable"};
                break;
            case "data":
                cmd = new String[] {"svc", "data", on ? "enable" : "disable"};
                break;
            case "airplane":
                cmd =
                        new String[] {
                            "cmd", "connectivity", "airplane-mode", on ? "enable" : "disable"
                        };
                break;
            case "location":
                cmd =
                        new String[] {
                            "cmd", "location", "set-location-enabled", on ? "true" : "false"
                        };
                break;
            case "dnd":
                cmd = new String[] {"cmd", "notification", "set_dnd", on ? "priority" : "off"};
                break;
            case "rotate":
                cmd =
                        new String[] {
                            "settings", "put", "system", "accelerometer_rotation", on ? "1" : "0"
                        };
                break;
            case "saver":
                cmd = new String[] {"cmd", "power", "set-mode", on ? "1" : "0"};
                break;
            case "autobright":
                cmd =
                        new String[] {
                            "settings", "put", "system", "screen_brightness_mode", on ? "1" : "0"
                        };
                break;
            default:
                Log.w("unknown quick setting " + tile);
                return;
        }
        Sys.execAsync(cmd);
    }

    @Override
    public void onPause() {
        calibratedPause = true;
        runAnim(this::disable);
    }

    @Override
    public void onReload() {
        runAnim(
                () -> {
                    calibratedPause = false;
                    if (trial) return;
                    Conf old = conf;
                    Conf next = Conf.load(dir);
                    boolean layoutChanged =
                            !next.edge.equals(old.edge)
                                    || next.strip != old.strip
                                    || !next.layout.signature().equals(old.layout.signature())
                                    || next.deadZone != old.deadZone
                                    || next.ref != old.ref
                                    || next.band != old.band;
                    boolean wasOn;
                    synchronized (lock) {
                        wasOn = enabled;
                    }
                    if (wasOn && (layoutChanged || !next.enabled)) disable();
                    boolean videoChanged = !next.video.equals(old.video);
                    boolean videoMoved = next.videoPos != old.videoPos,
                            loopChanged = next.videoLoop != old.videoLoop;
                    conf = next;
                    synchronized (lock) {
                        if (enabled && layer != null) {
                            if (videoChanged) attachVideo();
                            else if (video != null) {
                                if (videoMoved) {
                                    SurfaceControl.Transaction t = new SurfaceControl.Transaction();
                                    video.place(t, videoRect(), conf.videoPos);
                                    t.apply();
                                }
                                if (loopChanged) { // same video: no restart
                                    video.setLoop(conf.videoLoop);
                                    if (conf.videoLoop && screenOn && !hot) video.play();
                                }
                            }
                            drawPanel();
                        }
                    }
                    if (conf.enabled && conf.isConfigured()) enable();
                    setStretched(wantFull());
                });
    }

    @Override
    public void onQuit() {
        runAnim(
                () -> {
                    disable();
                    quit = true;
                    Log.i("quit requested");
                    System.exit(0);
                });
    }

    @Override
    public void onRestoreNow() {
        Log.i("phone shutting down: restoring now");
        restoreNow();
        System.exit(0);
    }

    // ---------------------------------------------------------------- emergency restore

    /** Called on SIGTERM, a crash, or shutdown: put the screen back without animating. */
    void restoreNow() {
        try {
            if (baseline != null) disable();
        } catch (Throwable e) {
            Log.e("restore", e);
        }
    }

    @Override
    public int trialState() {
        synchronized (lock) {
            return trial && enabled && !animating && SystemClock.elapsedRealtime() < trialUntil
                    ? 1
                    : trialResult;
        }
    }

    @Override
    public void onTrial(byte action) {
        runAnim(
                () -> {
                    if (action == Proto.PREVIEW) {
                        if (trial) return;
                        trialResult = 0;
                        Conf next = Conf.load(new File(dir, "candidate"));
                        if (!next.token.equals(conf.token) || !next.isConfigured()) return;
                        disable();
                        calibratedPause = false;
                        trial = true;
                        conf = next;
                        conf.enabled = true;
                        trialUntil = SystemClock.elapsedRealtime() + conf.layout.rollback * 1000L;
                        expiry = timer.schedule(() -> onTrial(Proto.REVERT), conf.layout.rollback, TimeUnit.SECONDS);
                        enable();
                    } else if (trial) {
                        if (expiry != null) expiry.cancel(false);
                        trial = false;
                        if (action == Proto.KEEP
                                && enabled
                                && SystemClock.elapsedRealtime() < trialUntil) {
                            try {
                                conf.save(dir);
                                trialResult = 2;
                            } catch (java.io.IOException e) {
                                throw new IllegalStateException(e);
                            }
                        } else {
                            trialResult = 0;
                            disable();
                            conf = Conf.load(dir);
                            calibratedPause = false;
                            if (conf.enabled) enable();
                        }
                    }
                });
    }

    private static final int ROUTE_BAR = 5;
    private int bottomIndex;

    private static int controlIndex(Geometry g, float[] o) {
        Rect r = g.bottom;
        return Math.min(
                3,
                (int)
                        (4
                                * (r.width() >= r.height()
                                        ? (o[0] - r.left) / r.width()
                                        : (o[1] - r.top) / r.height())));
    }

    private void releaseExtras() {
        if (controls != null) {
            controls.release();
            controls = null;
        }
        for (Sf.Layer l : maskLayers) l.release();
        maskLayers.clear();
    }

    private void rebuildExtras(int stack) {
        releaseExtras();
        if (!geo.bottom.isEmpty() && conf.layout.bottomBar) {
            Rect r = geo.bottom;
            controls =
                    new Sf.Layer(
                            "Kintline Plus navigation",
                            r.width(),
                            r.height(),
                            stack,
                            Integer.MAX_VALUE - 15);
            Canvas c = controls.surface.lockCanvas(null);
            try {
                c.drawColor(Color.BLACK);
                Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
                ink.setColor(Color.WHITE);
                ink.setStyle(Paint.Style.STROKE);
                ink.setStrokeCap(Paint.Cap.ROUND);
                boolean horizontal = r.width() >= r.height();
                float slot = (horizontal ? r.width() : r.height()) / 4f;
                float radius = Math.min(24f, Math.min(slot, Math.min(r.width(), r.height())) * .23f);
                ink.setStrokeWidth(Math.max(1f, radius * .14f));
                for (int i = 0; i < 4; i++) {
                    float x = horizontal ? (i + .5f) * slot : r.width() / 2f;
                    float y = horizontal ? r.height() / 2f : (i + .5f) * slot;
                    switch (i) {
                        case 0:
                            c.drawLine(x + radius / 2, y - radius, x - radius / 2, y, ink);
                            c.drawLine(x - radius / 2, y, x + radius / 2, y + radius, ink);
                            break;
                        case 1:
                            c.drawCircle(x, y, radius, ink);
                            break;
                        case 2:
                            c.drawRoundRect(x - radius, y - radius, x + radius, y + radius,
                                    radius / 4, radius / 4, ink);
                            break;
                        default:
                            c.drawArc(x - radius, y - radius, x + radius, y + radius,
                                    -56f, 292f, false, ink);
                            c.drawLine(x, y - radius * 1.2f, x, y, ink);
                    }
                }
            } finally {
                controls.surface.unlockCanvasAndPost(c);
            }
        }
        if (conf.layout.fullMask)
            for (int i=0;i<geo.masks.length;i++) {
                Sf.Layer l =
                        new Sf.Layer(
                                "Kintline Plus defect mask", 1, 1, stack, Integer.MAX_VALUE - 10);
                maskLayers.add(l);
                Canvas c = l.surface.lockCanvas(null);
                try {
                    c.drawColor(conf.layout.defects.get(i).maskColor);
                } finally {
                    l.surface.unlockCanvasAndPost(c);
                }
            }
        setExtras();
    }

    private void setExtras() {
        if (cur == null || geo == null) return;
        SurfaceControl.Transaction t = new SurfaceControl.Transaction();
        if (controls != null) {
            place(t, controls, cur, new RectF(geo.bottom));
            t.setVisibility(controls.sc, enabled && !stretched && screenOn);
        }
        for (int i = 0; i < maskLayers.size(); i++) {
            Sf.Layer l = maskLayers.get(i);
            place(t, l, cur, new RectF(geo.masks[i]));
            t.setVisibility(l.sc, enabled && screenOn && conf.layout.defects.get(i).maskOn);
        }
        t.apply();
    }
}

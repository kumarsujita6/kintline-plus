// SPDX-License-Identifier: Apache-2.0
package com.kumarsujita6.kintlineplus.shared;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Properties;

/**
 * Natural-orientation pixel boundaries. Defects include both end pixels. Rectangles exclude
 * right/bottom.
 */
public final class Layout {
    public static final String[] EDGES = {"left", "right", "top", "bottom"};
    public static final String[] PLACES = {
        "Top right", "Top left", "Bottom right", "Bottom left", "Centre", "Custom"
    };
    public static final String[] RATIOS = {
        "Original", "20:9", "19.5:9", "19:9", "18:9", "16:9", "4:3", "Custom", "Free"
    };
    public final int[] margin = new int[4], reference = new int[4];
    public final ArrayList<Defect> defects = new ArrayList<>();
    public int safety, place, ratio, xPercent = 50, yPercent = 50;
    public double custom = 2;
    public boolean fullMask, bottomBar = true;
    public int edgeWidth, offsetX, offsetY;
    public boolean fullLandscape;
    public String fullApps = "";
    public int rollback = 20;
    public int density; // zero keeps existing, -1 automatic, positive custom

    public static final class Defect {
        public final int edge, first, last, ref;

        public Defect(int edge, int a, int b, int ref) {
            if (edge < 0 || edge > 3 || ref < 1 || ref > 32768 || a < 0 || b < a || b >= ref)
                throw new IllegalArgumentException("Invalid defect endpoints");
            this.edge = edge;
            first = a;
            last = b;
            this.ref = ref;
        }

        public boolean maskOn=true;
        public int maskOffset,maskPadding,maskColor=0xff000000;
        public int maskStart(int n){return Math.max(0,Math.min(n-1,start(n)+maskOffset-maskPadding));}
        public int maskEnd(int n){return Math.max(maskStart(n)+1,Math.min(n,end(n)+1+maskOffset+maskPadding));}
        public int start(int n) {
            return Math.min(n - 1, (int) ((long) first * n / ref));
        }

        public int end(int n) {
            return Math.min(n - 1, (int) (((long) (last + 1) * n + ref - 1) / ref) - 1);
        }
    }

    public static final class Box {
        public final int l, t, r, b;

        public Box(int l, int t, int r, int b) {
            this.l = l;
            this.t = t;
            this.r = r;
            this.b = b;
        }

        public int width() {
            return r - l;
        }

        public int height() {
            return b - t;
        }

        public Box rotate(int rot, int w, int h) {
            switch (rot) {
                case 1:
                    return new Box(t, w - r, b, w - l);
                case 2:
                    return new Box(w - r, h - b, w - l, h - t);
                case 3:
                    return new Box(h - b, l, h - t, r);
                default:
                    return this;
            }
        }
    }

    public boolean configured() {
        if (!defects.isEmpty()) return true;
        for (int m : margin) if (m > 0) return true;
        return false;
    }

    public int manual(int i, int n) {
        return reference[i] > 0 ? (int) Math.round((double) margin[i] * n / reference[i]) : 0;
    }

    public Box resolve(int w, int h) {
        if (w < 1 || h < 1 || w > 32768 || h > 32768)
            throw new IllegalArgumentException("Unsupported panel size");
        int[] m = new int[4];
        for (int i = 0; i < 4; i++) m[i] = manual(i, i < 2 ? w : h);
        for (Defect d : defects) {
            int n = d.edge < 2 ? w : h;
            int extent = (d.edge % 2 == 0 ? d.end(n) + 1 : n - d.start(n));
            m[d.edge] = Math.max(m[d.edge], extent + safety);
        }
        int aw = w - m[0] - m[1], ah = h - m[2] - m[3];
        if (aw < 1 || ah < 1) throw new IllegalArgumentException("Opposite boundaries intersect");
        double target = 0;
        if (ratio == 0) target = (double) h / w;
        else if (ratio == 7) target = custom;
        else if (ratio != 8) {
            String[] v = RATIOS[ratio].split(":");
            target = Double.parseDouble(v[0]) / Double.parseDouble(v[1]);
        }
        int rw = aw, rh = ah;
        if (target > 0) {
            if ((double) ah / aw > target) rh = (int) Math.round(aw * target);
            else rw = (int) Math.round(ah / target);
        }
        if (rw < 200 || rh < 200)
            throw new IllegalArgumentException("Leave at least 200 pixels on each axis");
        int xp = place == 5 ? xPercent : place == 4 ? 50 : (place == 0 || place == 2 ? 100 : 0);
        int yp = place == 5 ? yPercent : place == 4 ? 50 : (place == 2 || place == 3 ? 100 : 0);
        int l = m[0] + Math.round((aw - rw) * xp / 100f),
                t = m[2] + Math.round((ah - rh) * yp / 100f);
        return new Box(l, t, l + rw, t + rh);
    }

    public static float[] rotatePixel(float x, float y, int rotation, int w, int h) {
        switch (rotation) {
            case 1:
                return new float[] {y, w - 1 - x};
            case 2:
                return new float[] {w - 1 - x, h - 1 - y};
            case 3:
                return new float[] {h - 1 - y, x};
            default:
                return new float[] {x, y};
        }
    }

    public static float[] mapInside(Box ui, float x, float y, int dx, int dy) {
        if (x < ui.l || x >= ui.r || y < ui.t || y >= ui.b) return null;
        return new float[] {
            Math.max(0, Math.min(ui.width() - 1, x - ui.l + dx)),
            Math.max(0, Math.min(ui.height() - 1, y - ui.t + dy))
        };
    }

    public static float axis(int raw, int min, int max, int pixels) {
        if (max <= min || pixels < 1) throw new IllegalArgumentException("Invalid touch axis");
        return (float)
                (Math.max(0, Math.min(1, ((double) raw - min) / ((double) max - min)))
                        * (pixels - 1));
    }

    public static int edge(String s) {
        return Arrays.asList(EDGES).indexOf(s);
    }

    public void store(Properties p) {
        p.setProperty("layoutVersion", "1");
        p.setProperty("rollback",Integer.toString(rollback));
        p.setProperty("fullLandscape", String.valueOf(fullLandscape));
        p.setProperty("fullApps", fullApps);
        p.setProperty("touchCalibration", edgeWidth + "," + offsetX + "," + offsetY);
        for (int i = 0; i < 4; i++) p.setProperty("margin." + i, margin[i] + "," + reference[i]);
        p.setProperty("defects", String.valueOf(defects.size()));
        for (int i = 0; i < defects.size(); i++) {
            Defect d = defects.get(i);
            p.setProperty("mask."+i,d.maskOn+","+d.maskOffset+","+d.maskPadding+","+Integer.toHexString(d.maskColor));
            p.setProperty("defect." + i, d.edge + "," + d.first + "," + d.last + "," + d.ref);
        }
        p.setProperty(
                "layout",
                safety + "," + place + "," + ratio + "," + xPercent + "," + yPercent + "," + custom
                        + "," + density + "," + fullMask + "," + bottomBar);
    }

    private static int bounded(String s, int lo, int hi) {
        int v = Integer.parseInt(s);
        if (v < lo || v > hi) throw new IllegalArgumentException("Value outside supported range");
        return v;
    }

    public void read(Properties p) {
        rollback=bounded(p.getProperty("rollback","20"),10,60);
        for (int i = 0; i < 4; i++) {
            String[] v = p.getProperty("margin." + i, "0,0").split(",");
            reference[i] = bounded(v[1], 0, 32768);
            margin[i] = bounded(v[0], 0, reference[i]);
        }
        for (int i = 0, n = bounded(p.getProperty("defects", "0"), 0, 32); i < n; i++) {
            String[] d = p.getProperty("defect." + i, "").split(",");
            defects.add(
                    new Defect(
                            Integer.parseInt(d[0]),
                            Integer.parseInt(d[1]),
                            Integer.parseInt(d[2]),
                            Integer.parseInt(d[3])));
            Defect band=defects.get(i);String[] mask=p.getProperty("mask."+i,"true,0,0,ff000000").split(",");
            if(mask.length!=4 || !mask[0].matches("true|false") || !mask[3].matches("[0-9a-fA-F]{8}"))throw new IllegalArgumentException("Invalid mask");
            band.maskOn=Boolean.parseBoolean(mask[0]);band.maskOffset=bounded(mask[1],-512,512);band.maskPadding=bounded(mask[2],0,256);band.maskColor=(int)Long.parseLong(mask[3],16)|0xff000000;
        }
        fullLandscape = Boolean.parseBoolean(p.getProperty("fullLandscape", "false"));
        fullApps = checkedApps(p.getProperty("fullApps", ""));
        String[] touch = p.getProperty("touchCalibration", "0,0,0").split(",");
        edgeWidth = bounded(touch[0], 0, 512);
        offsetX = bounded(touch[1], -64, 64);
        offsetY = bounded(touch[2], -64, 64);
        String[] a = p.getProperty("layout", "0,0,0,50,50,2,0,false,true").split(",");
        safety = bounded(a[0], 0, 256);
        place = bounded(a[1], 0, 5);
        ratio = bounded(a[2], 0, 8);
        xPercent = bounded(a[3], 0, 100);
        yPercent = bounded(a[4], 0, 100);
        custom = Double.parseDouble(a[5]);
        if (!Double.isFinite(custom) || custom < 0.25 || custom > 8)
            throw new IllegalArgumentException("Invalid aspect ratio");
        density = bounded(a[6], -1, 1000);
        if (density > 0 && density < 72) throw new IllegalArgumentException("Invalid density");
        fullMask = Boolean.parseBoolean(a[7]);
        bottomBar = Boolean.parseBoolean(a[8]);
    }

    public static String checkedApps(String value) {
        String text = value.trim();
        if (text.isEmpty()) return "";
        if (text.length() > 1536) throw new IllegalArgumentException("Too many packages");
        java.util.LinkedHashSet<String> apps = new java.util.LinkedHashSet<>();
        for (String part : text.split(",", -1)) {
            String app = part.trim();
            if (!app.matches("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)+"))
                throw new IllegalArgumentException("Invalid Android package");
            apps.add(app);
        }
        return String.join(",", apps);
    }

    public String signature() {
        Properties p = new Properties();
        store(p);
        return new java.util.TreeMap<>(p).toString();
    }
}

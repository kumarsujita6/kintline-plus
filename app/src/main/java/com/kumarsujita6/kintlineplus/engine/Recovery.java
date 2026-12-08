// SPDX-License-Identifier: Apache-2.0
package com.kumarsujita6.kintlineplus.engine;

import android.graphics.Rect;
import android.os.SystemClock;
import android.view.SurfaceControl;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.regex.*;

/** Journal and restore only the default built-in display. Shell fragments use validated numbers. */
public final class Recovery {
    static final File FILE = new File("/data/local/tmp/kintlineplus-undo.sh");
    private static final String RECT =
            "Rect\\((-?\\d+),\\s*(-?\\d+)\\s*-\\s*(-?\\d+),\\s*(-?\\d+)\\)";
    final String size, density;
    final int baseDpi, width, height, rotation;
    final Geometry.Proj projection;

    private Recovery(String size, String density, int baseDpi, Sys.Disp d, Geometry.Proj p) {
        this.size = size;
        this.density = density;
        this.baseDpi = baseDpi;
        width = d.natW;
        height = d.natH;
        rotation = d.rotation;
        projection = p;
    }

    static String value(String out, String key, String regex) {
        Matcher m = Pattern.compile("(?m)^\\s*" + key + ":\\s*(" + regex + ")\\s*$").matcher(out);
        return m.find() ? m.group(1) : null;
    }

    private static Rect rect(String block, String field) {
        Matcher m = Pattern.compile(field + "=" + RECT).matcher(block);
        if (!m.find()) return null;
        return new Rect(
                Integer.parseInt(m.group(1)),
                Integer.parseInt(m.group(2)),
                Integer.parseInt(m.group(3)),
                Integer.parseInt(m.group(4)));
    }

    static Geometry.Proj systemProjection(Sys.Disp d) {
        String dump = Sys.exec("dumpsys", "display");
        // The local adapter's unique id starts with local:. Match the current layer stack as well.
        for (String block : dump.split("(?m)^\\s*mAdapter=")) {
            if (!block.startsWith("LocalDisplayAdapter") || !block.contains("mUniqueId=local:"))
                continue;
            if (!Pattern.compile("(?m)^\\s*mCurrentLayerStack=" + d.layerStack + "\\s*$")
                    .matcher(block)
                    .find()) continue;
            Rect source = rect(block, "mCurrentLayerStackRect"),
                    dest = rect(block, "mCurrentDisplayRect");
            Matcher r = Pattern.compile("mCurrentOrientation=(\\d+)").matcher(block);
            if (source != null && dest != null && !source.isEmpty() && !dest.isEmpty() && r.find())
                return new Geometry.Proj(Integer.parseInt(r.group(1)), source, dest);
        }
        return null;
    }

    static Rect inputFrame(String dump, Geometry g) {
        Matcher m = Pattern.compile("DisplayViewport\\{[^}]+\\}").matcher(dump);
        while (m.find()) {
            String line = m.group();
            if (!line.contains("type=INTERNAL")
                    || !line.contains("valid=true")
                    || !line.matches(".*displayId=0[, ].*")
                    || !line.contains("orientation=" + g.rotation + ",")) continue;
            Rect r = rect(line, "physicalFrame"), logical = rect(line, "logicalFrame");
            if (r != null
                    && logical != null
                    && logical.width() == g.ui.width()
                    && logical.height() == g.ui.height()
                    && r.left >= 0
                    && r.top >= 0
                    && r.right <= g.ow
                    && r.bottom <= g.oh
                    && !r.isEmpty()) return r;
        }
        return null;
    }

    static Recovery capture(Sys.Disp d) {
        String sz = Sys.exec("wm", "size"), den = Sys.exec("wm", "density");
        String physical = value(sz, "Physical size", "[0-9]+x[0-9]+"),
                dpi = value(den, "Physical density", "[0-9]+");
        Geometry.Proj p = systemProjection(d);
        if (physical == null || dpi == null || p == null)
            throw new IllegalStateException(
                    "Cannot identify original display settings; calibration stopped");
        String size = value(sz, "Override size", "[0-9]+x[0-9]+"),
                density = value(den, "Override density", "[0-9]+");
        return new Recovery(
                size == null ? "reset" : size,
                density == null ? "reset" : density,
                Integer.parseInt(density == null ? dpi : density),
                d,
                p);
    }

    void journal(boolean changeDensity, File appDirectory) {
        File marker = new File(appDirectory, com.kumarsujita6.kintlineplus.shared.Conf.RECOVERY_MARKER);
        if (FILE.exists()) throw new IllegalStateException("Pending recovery");
        Rect a = projection.layerStack, b = projection.display;
        String args =
                width
                        + " "
                        + height
                        + " "
                        + rotation
                        + " "
                        + projection.rotation
                        + " "
                        + a.left
                        + " "
                        + a.top
                        + " "
                        + a.right
                        + " "
                        + a.bottom
                        + " "
                        + b.left
                        + " "
                        + b.top
                        + " "
                        + b.right
                        + " "
                        + b.bottom;
        String script =
                "#!/system/bin/sh\nset -e\nwm size "
                        + size
                        + "\n"
                        + (changeDensity ? "wm density " + density + "\n" : "")
                        + "CLASSPATH=/data/local/tmp/kintlineplus-engine.apk app_process"
                        + " /system/bin "
                        + Recovery.class.getName()
                        + " "
                        + args + " " + size + " " + (changeDensity ? density : "unchanged")
                        + "\nrm -f '" + marker.getAbsolutePath().replace("'", "'\\''") + "'\n";
        File tmp = new File(FILE.getPath() + ".tmp");
        try (FileOutputStream out = new FileOutputStream(tmp)) {
            out.write(script.getBytes(StandardCharsets.UTF_8));
            out.getFD().sync();
        } catch (IOException e) {
            throw new IllegalStateException("Cannot save recovery journal", e);
        }
        if (!tmp.renameTo(FILE)) throw new IllegalStateException("Cannot commit recovery journal");
        try {
            if (!marker.createNewFile() && !marker.isFile())
                throw new IOException("Invalid recovery marker");
        } catch (IOException e) {
            throw new IllegalStateException("Cannot mark the recovery state", e);
        }
    }

    public static void main(String[] args) throws Exception {
        SystemClock.sleep(300);
        int[] n = new int[12];
        for (int i = 0; i < n.length; i++) n[i] = Integer.parseInt(args[i]);
        Sys.Disp d = Sys.display();
        Geometry.Proj p =
                (n[0] == d.natW && n[1] == d.natH && n[2] == d.rotation)
                        ? new Geometry.Proj(
                                n[3],
                                new Rect(n[4], n[5], n[6], n[7]),
                                new Rect(n[8], n[9], n[10], n[11]))
                        : systemProjection(d);
        if (p == null) throw new IllegalStateException("Cannot recover current display projection");
        SurfaceControl.Transaction t = new SurfaceControl.Transaction();
        Sf.setProjection(t, Sf.builtInToken(), p.rotation, p.layerStack, p.display);
        try {
            Refl.call(t, "apply", true);
        } finally {
            t.close();
        }
        if (args.length >= 14) {
            verifyOverride("size", "[0-9]+x[0-9]+", args[12]);
            if (!"unchanged".equals(args[13])) verifyOverride("density", "[0-9]+", args[13]);
        }

        // Some system builds crash in services.jar native destructors at app_process shutdown.
        // Leave only after SurfaceFlinger acknowledged the transaction and WM matches the journal.
        android.system.Os.execv("/system/bin/sh", new String[] {"sh", "-c", "exit 0"});
    }

    private static void verifyOverride(String label, String pattern, String expected) {
        String state = Sys.exec("wm", label);
        String physical = value(state, "Physical " + label, pattern);
        String override = value(state, "Override " + label, pattern);
        if (physical == null || !expected.equals(override == null ? "reset" : override))
            throw new IllegalStateException("Recovery could not verify " + label);
    }

    static synchronized void restore() {
        if (!FILE.isFile()) return;
        try {
            Process p = new ProcessBuilder("sh", FILE.getPath()).redirectErrorStream(true).start();
            try (InputStream in = p.getInputStream()) {
                while (in.read() != -1) {}
            }
            if (p.waitFor() != 0 || !FILE.delete())
                throw new IOException("Display restoration incomplete");
        } catch (Exception e) {
            throw new IllegalStateException("Recovery journal retained", e);
        }
    }
}

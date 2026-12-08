// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Poelys
// Modified for Kintline Plus, December 2026.

package com.kumarsujita6.kintlineplus.engine;

import android.graphics.Bitmap;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** A screenshot of what the panel shows right now, via the stock screencap tool (raw RGBA). */
final class Shot {
    private Shot() {}

    static Bitmap capture() {
        long t0 = android.os.SystemClock.uptimeMillis();
        try {
            Process p = new ProcessBuilder("screencap").start();
            ByteArrayOutputStream out = new ByteArrayOutputStream(12 << 20);
            byte[] buf = new byte[1 << 16];
            try (InputStream in = p.getInputStream()) {
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            }
            p.waitFor();
            byte[] raw = out.toByteArray();
            if (raw.length < 16) return null;
            ByteBuffer bb = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN);
            int w = bb.getInt(0), h = bb.getInt(4), format = bb.getInt(8);
            // 1 = RGBA_8888, 2 = RGBX_8888. Anything else (e.g. 10-bit HDR) is skipped.
            if ((format != 1 && format != 2) || w <= 0 || h <= 0) return null;
            int header = raw.length - w * h * 4;
            if (header < 12 || header > 64) return null;
            Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            b.copyPixelsFromBuffer(ByteBuffer.wrap(raw, header, w * h * 4));
            Log.i("cover shot " + w + "x" + h + " in " + (android.os.SystemClock.uptimeMillis() - t0) + " ms");
            return b;
        } catch (Exception e) {
            Log.w("screencap failed: " + e);
            return null;
        }
    }
}

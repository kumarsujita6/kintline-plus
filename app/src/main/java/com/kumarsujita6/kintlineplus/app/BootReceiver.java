// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Poelys
// Modified for Kintline Plus, December 2026.

package com.kumarsujita6.kintlineplus.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.graphics.Point;
import android.hardware.display.DisplayManager;
import android.view.Display;

import com.kumarsujita6.kintlineplus.shared.Conf;

/**
 * After a restart: with root, start the engine again. Without root, check that the screen is its
 * normal size; if a crash left it narrowed, say how to fix it.
 */
public final class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent intent) {
        if (!Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) return;
        Starter.writeScript(c); // the APK path changes with updates; keep start.sh current
        Conf conf = Settings.conf(c);
        if (Starter.hasRoot() && conf.enabled && conf.isConfigured()) {
            PendingResult r = goAsync();
            new Thread(() -> {
                Starter.startWithRoot(c);
                r.finish();
            }).start();
            return;
        }
        PendingResult r = goAsync();
        new Thread(() -> {
            // Narrowed with no engine running means a restart cut the strip off mid-use.
            if (screenLeftNarrowed(c) && !EngineLink.alive(conf)) notifyNarrowed(c);
            r.finish();
        }).start();
    }

    static boolean screenLeftNarrowed(Context c) {
        Display d = c.getSystemService(DisplayManager.class).getDisplay(Display.DEFAULT_DISPLAY);
        if (d == null) return false;
        Point real = new Point();
        d.getRealSize(real);
        Display.Mode m = d.getMode();
        int a = Math.min(real.x, real.y), b = Math.max(real.x, real.y);
        int pa = Math.min(m.getPhysicalWidth(), m.getPhysicalHeight()), pb = Math.max(m.getPhysicalWidth(), m.getPhysicalHeight());
        // Resolution switches (FHD/QHD) scale both sides alike; a strip removes from one side only.
        return Math.abs(a * pb - b * pa) > pb; // aspect differs by more than ~1 px
    }

    private static void notifyNarrowed(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        NotificationChannel ch = new NotificationChannel("alerts", "Kintline alerts", NotificationManager.IMPORTANCE_HIGH);
        nm.createNotificationChannel(ch);
        PendingIntent open = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        if(android.os.Build.VERSION.SDK_INT>=33 && c.checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=android.content.pm.PackageManager.PERMISSION_GRANTED)return;
        nm.notify(2, new Notification.Builder(c, "alerts")
                .setSmallIcon(com.kumarsujita6.kintlineplus.R.drawable.ic_stat)
                .setContentTitle("Screen is still narrowed")
                .setContentText("Start Kintline's engine again, or run: adb shell wm size reset")
                .setStyle(new Notification.BigTextStyle().bigText("The phone restarted while Kintline was on. "
                        + "Start the engine again to bring the strip back, or restore the normal screen from a computer with: "
                        + "adb shell wm size reset"))
                .setContentIntent(open)
                .setAutoCancel(true)
                .build());
    }
}

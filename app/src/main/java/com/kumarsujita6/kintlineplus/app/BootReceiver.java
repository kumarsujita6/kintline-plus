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
            if (recoveryPending(c) && !EngineLink.alive(conf)) notifyNarrowed(c);
            r.finish();
        }).start();
    }

    static boolean recoveryPending(Context c) {
        return new java.io.File(Settings.dir(c), Conf.RECOVERY_MARKER).isFile();
    }

    private static void notifyNarrowed(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        NotificationChannel ch = new NotificationChannel("alerts", "Kintline alerts", NotificationManager.IMPORTANCE_HIGH);
        nm.createNotificationChannel(ch);
        PendingIntent open = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        if(android.os.Build.VERSION.SDK_INT>=33 && c.checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=android.content.pm.PackageManager.PERMISSION_GRANTED)return;
        nm.notify(2, new Notification.Builder(c, "alerts")
                .setSmallIcon(com.kumarsujita6.kintlineplus.R.drawable.ic_stat)
                .setContentTitle("Kintline Plus display recovery")
                .setContentText("Open Kintline Plus for the recovery command.")
                .setStyle(new Notification.BigTextStyle().bigText("A saved display recovery is pending. "
                        + "Use an authorised computer to run "
                        + Starter.recoveryCommand(c)))
                .setContentIntent(open)
                .setAutoCancel(true)
                .build());
    }
}

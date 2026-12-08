// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Poelys
// Modified for Kintline Plus, December 2026.

package com.kumarsujita6.kintlineplus.app;

import android.app.NotificationManager;
import android.content.ContentResolver;
import android.content.Context;
import android.location.LocationManager;
import android.net.wifi.WifiManager;
import android.os.PowerManager;
import android.telephony.TelephonyManager;

import java.util.HashSet;
import java.util.Set;

/**
 * Reads the state of the quick-settings tiles. Reading is allowed to any app; changing most of them
 * is not, so the engine flips them (see Engine.quickSetting). The torch is the app's own.
 */
final class QuickTiles {
    private QuickTiles() {}

    static Set<String> read(Context c) {
        Set<String> on = new HashSet<>();
        ContentResolver cr = c.getContentResolver();
        try {
            WifiManager w = c.getSystemService(WifiManager.class);
            if (w != null && w.isWifiEnabled()) on.add("wifi");
        } catch (RuntimeException ignored) {
        }
        if (global(cr, android.provider.Settings.Global.BLUETOOTH_ON) == 1) on.add("bluetooth");
        try {
            TelephonyManager t = c.getSystemService(TelephonyManager.class);
            if (t != null && t.isDataEnabled()) on.add("data");
        } catch (SecurityException unavailable) {
            // The data tile remains unselected.
        } catch (RuntimeException ignored) {
        }
        if (global(cr, android.provider.Settings.Global.AIRPLANE_MODE_ON) == 1) on.add("airplane");
        try {
            LocationManager l = c.getSystemService(LocationManager.class);
            if (l != null && l.isLocationEnabled()) on.add("location");
        } catch (RuntimeException ignored) {
        }
        try {
            int f = c.getSystemService(NotificationManager.class).getCurrentInterruptionFilter();
            if (f != NotificationManager.INTERRUPTION_FILTER_ALL && f != NotificationManager.INTERRUPTION_FILTER_UNKNOWN) on.add("dnd");
        } catch (RuntimeException ignored) {
        }
        if (system(cr, android.provider.Settings.System.ACCELEROMETER_ROTATION) == 1) on.add("rotate");
        try {
            if (c.getSystemService(PowerManager.class).isPowerSaveMode()) on.add("saver");
        } catch (RuntimeException ignored) {
        }
        if (system(cr, android.provider.Settings.System.SCREEN_BRIGHTNESS_MODE) == 1) on.add("autobright");
        return on;
    }

    private static int global(ContentResolver cr, String key) {
        try {
            return android.provider.Settings.Global.getInt(cr, key, 0);
        } catch (RuntimeException e) {
            return 0;
        }
    }

    private static int system(ContentResolver cr, String key) {
        try {
            return android.provider.Settings.System.getInt(cr, key, 0);
        } catch (RuntimeException e) {
            return 0;
        }
    }
}

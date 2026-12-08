// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Poelys
// Modified for Kintline Plus, December 2026.

package com.kumarsujita6.kintlineplus.app;

import android.content.Context;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;

/**
 * Starting the engine. Android only lets the adb shell user (or root) move the display, so the
 * app cannot start it by itself: it writes a launcher script that the user runs once per boot,
 * from a computer (adb), from an on-phone adb client, or automatically with root.
 */
public final class Starter {
    private Starter() {}

    public static final String SCRIPT = "start.sh";

    /** The command a user types on a computer with the phone connected. */
    public static String adbCommand(Context c) {
        return "adb shell sh " + scriptPathForShell(c);
    }

    /** /storage/emulated/0/... as seen by the shell user is the same as /sdcard/... */
    static String recoveryCommand(Context context) {
        return "adb shell sh " + new File(scriptPathForShell(context)).getParent() + "/recover.sh";
    }

    public static String scriptPathForShell(Context c) {
        String p = new File(Settings.dir(c), SCRIPT).getAbsolutePath();
        return p.replaceFirst("^/storage/emulated/0/", "/sdcard/");
    }

    public static void writeScript(Context c) {
        for(String name:new String[]{SCRIPT,"recover.sh"}){
            try(java.io.InputStream in=c.getAssets().open(name)){
                java.nio.file.Files.copy(in,new File(Settings.dir(c),name).toPath(),java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }catch(IOException e){throw new IllegalStateException("Cannot prepare "+name,e);}
        }
    }

    public static boolean hasRoot() {
        for (String p : new String[] {"/system/bin/su", "/system/xbin/su", "/sbin/su", "/debug_ramdisk/su"}) {
            if (new File(p).exists()) return true;
        }
        return false;
    }

    /** Starts the engine through su. Blocking; returns the script's output. */
    public static String startWithRoot(Context c) {
        writeScript(c);
        try {
            Process p = new ProcessBuilder("su", "-c", "sh " + scriptPathForShell(c)).redirectErrorStream(true).start();
            java.io.ByteArrayOutputStream bytes=new java.io.ByteArrayOutputStream();
            byte[] buffer=new byte[1024];int n;while((n=p.getInputStream().read(buffer))!=-1)bytes.write(buffer,0,n);
            byte[] b=bytes.toByteArray();
            p.waitFor();
            return new String(b).trim();
        } catch (Exception e) {
            return "Root start failed: " + e.getMessage();
        }
    }
}

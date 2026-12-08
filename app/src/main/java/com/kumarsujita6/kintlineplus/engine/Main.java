// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Poelys
// Modified for Kintline Plus, December 2026.

package com.kumarsujita6.kintlineplus.engine;

import java.io.File;
import java.net.InetAddress;
import java.net.Socket;

import com.kumarsujita6.kintlineplus.shared.Conf;

/**
 * Engine entry point. Runs as the adb shell user (or root) via app_process:
 *
 *   CLASSPATH=$(pm path PACKAGE | cut -d: -f2) app_process /system/bin --nice-name=kintlineplus_eng \
 *       com.kumarsujita6.kintlineplus.engine.Main [config dir]
 *
 * The app writes start.sh with exactly this into its files dir.
 */
public final class Main {
    private Main() {}

    public static void main(String[] args) {
        File dir = new File(args.length > 0 ? args[0] : Conf.DEFAULT_DIR);
        Conf conf = Conf.load(dir);
        Engine engine = new Engine(dir);
        Runtime.getRuntime().addShutdownHook(new Thread(engine::restoreNow, "restore"));
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            Log.e("crash in " + t.getName(), e);
            engine.restoreNow();
            System.exit(1);
        });
        try {
            // The upstream launcher probes this port before starting its engine.
            try(java.net.ServerSocket reservation=new java.net.ServerSocket(47474,8,InetAddress.getByName("127.0.0.1"))){
                Thread guard=new Thread(()->{
                    try{while(!reservation.isClosed())reservation.accept().close();}catch(java.io.IOException ignored){}
                },"upstream-exclusion");guard.setDaemon(true);guard.start();
                engine.run();
            }
        } catch (Throwable e) {
            Log.e("engine stopped", e);
            engine.restoreNow();
            System.exit(1);
        }
    }

}

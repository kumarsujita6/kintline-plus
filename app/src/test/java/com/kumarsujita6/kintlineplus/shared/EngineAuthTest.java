package com.kumarsujita6.kintlineplus.shared;

import static org.junit.Assert.*;

import org.junit.Test;

import java.io.*;
import java.net.*;
import java.util.concurrent.*;

public class EngineAuthTest {
    private static final String KEY = "0123456789abcdef0123456789abcdef";

    @Test
    public void authenticatedPair() throws Exception {
        exchange(KEY, true);
    }

    @Test
    public void wrongKeyRejected() throws Exception {
        exchange("00000000000000000000000000000000", false);
    }

    private void exchange(String clientKey, boolean expected) throws Exception {
        try (ServerSocket listener = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            FutureTask<Boolean> server =
                    new FutureTask<>(
                            () -> {
                                try (Socket s = listener.accept()) {
                                    DataInputStream in = new DataInputStream(s.getInputStream());
                                    EngineAuth.server(
                                            in,
                                            new DataOutputStream(s.getOutputStream()),
                                            KEY,
                                            in.readByte());
                                    return true;
                                } catch (IOException e) {
                                    return false;
                                }
                            });
            new Thread(server).start();
            try (Socket s = new Socket(InetAddress.getLoopbackAddress(), listener.getLocalPort())) {
                try {
                    EngineAuth.client(
                            new DataInputStream(s.getInputStream()),
                            new DataOutputStream(s.getOutputStream()),
                            clientKey,
                            (byte) 'H');
                    assertTrue(expected);
                } catch (IOException e) {
                    assertFalse(expected);
                }
            }
            assertEquals(expected, server.get(3, TimeUnit.SECONDS));
        }
    }
}

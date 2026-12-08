// SPDX-License-Identifier: Apache-2.0
package com.kumarsujita6.kintlineplus.shared;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.*;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** Mutual proof for a loopback session. Neither endpoint transmits its configuration secret. */
public final class EngineAuth {
    private static final SecureRandom RANDOM = new SecureRandom();

    private static byte[] nonce() {
        byte[] n = new byte[32];
        RANDOM.nextBytes(n);
        return n;
    }

    private static byte[] read(DataInputStream in) throws IOException {
        byte[] b = new byte[32];
        in.readFully(b);
        return b;
    }

    private static byte[] mac(String key, int role, int channel, byte[] a, byte[] b)
            throws IOException {
        if (key == null || !key.matches("[0-9a-f]{32}")) throw new IOException("Invalid pairing");
        try {
            Mac m = Mac.getInstance("HmacSHA256");
            m.init(new SecretKeySpec(key.getBytes(StandardCharsets.US_ASCII), "HmacSHA256"));
            m.update((byte) role);
            m.update((byte) channel);
            m.update(a);
            return m.doFinal(b);
        } catch (GeneralSecurityException e) {
            throw new IOException(e);
        }
    }

    public static void client(DataInputStream in, DataOutputStream out, String key, byte channel)
            throws IOException {
        byte[] a = nonce();
        out.writeByte(channel);
        out.write(a);
        out.flush();
        byte[] b = read(in);
        if (!MessageDigest.isEqual(read(in), mac(key, 1, channel, a, b)))
            throw new IOException("Unpaired engine");
        out.write(mac(key, 2, channel, a, b));
        out.flush();
    }

    public static void server(DataInputStream in, DataOutputStream out, String key, byte channel)
            throws IOException {
        byte[] a = read(in), b = nonce();
        out.write(b);
        out.write(mac(key, 1, channel, a, b));
        out.flush();
        if (!MessageDigest.isEqual(read(in), mac(key, 2, channel, a, b)))
            throw new IOException("Unpaired client");
    }
}

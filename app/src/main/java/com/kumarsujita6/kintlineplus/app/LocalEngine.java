// SPDX-License-Identifier: Apache-2.0
package com.kumarsujita6.kintlineplus.app;

import com.kumarsujita6.kintlineplus.shared.Conf;
import com.kumarsujita6.kintlineplus.shared.EngineAuth;

import java.io.*;
import java.net.*;

final class LocalEngine {
    static Socket connect(Conf c, byte channel) throws IOException {
        Socket s = new Socket();
        try {
            s.connect(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), c.port), 800);
            s.setSoTimeout(2000);
            EngineAuth.client(
                    new DataInputStream(s.getInputStream()),
                    new DataOutputStream(s.getOutputStream()),
                    c.token,
                    channel);
            s.setSoTimeout(0);
            return s;
        } catch (IOException e) {
            s.close();
            throw e;
        }
    }
}

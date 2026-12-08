// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Poelys

package android.window;

import android.view.InputWindowHandle;

/** Stub. Real class: frameworks/base/core/java/android/window/WindowInfosListener.java (hidden). */
public abstract class WindowInfosListener {
    public WindowInfosListener() {}

    public abstract void onWindowInfosChanged(InputWindowHandle[] windowHandles, DisplayInfo[] displayInfos);

    public void unregister() {}

    public static final class DisplayInfo {
        private DisplayInfo() {}
    }
}

package com.kumarsujita6.kintlineplus.engine;

import static org.junit.Assert.*;

import org.junit.Test;

public class TouchReaderTest {
    final String axes =
            "  ABS (0003): 0035  : value 0, min 10, max 8191, fuzz 0\n"
                + "              0036  : value 0, min 4, max 4095, fuzz 0\n"
                + "  input props:\n"
                + "    INPUT_PROP_DIRECT\n";

    @Test
    public void samsungDeniedSysfsFallback() {
        String pen = "add device 1: /dev/input/event2\n name: \"Wacom Pen\"\n" + axes;
        String finger = "add device 2: /dev/input/event4\n name: \"sec_touchscreen\"\n" + axes;
        assertEquals("/dev/input/event4", TouchReader.fromGetevent(pen + finger));
        assertArrayEquals(new int[] {10, 8191, 4, 4095}, TouchReader.axisRange(axes));
    }

    @Test
    public void noInventedRange() {
        assertArrayEquals(new int[] {0, -1, 0, -1}, TouchReader.axisRange("Permission denied"));
    }

    @Test
    public void missingTouchscreen() {
        assertNull(TouchReader.fromGetevent(""));
    }

    @Test
    public void overrideParsing() {
        String dump = "Physical size: 1440x3088\nOverride size: 1080x2316\n";
        assertEquals("1080x2316", Recovery.value(dump, "Override size", "[0-9]+x[0-9]+"));
        assertNull(Recovery.value("Override size: invalid", "Override size", "[0-9]+x[0-9]+"));
    }
}

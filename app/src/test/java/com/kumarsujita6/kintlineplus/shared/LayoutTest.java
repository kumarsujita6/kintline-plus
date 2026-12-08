package com.kumarsujita6.kintlineplus.shared;

import static org.junit.Assert.*;

import org.junit.Test;

import java.io.*;
import java.nio.file.Files;
import java.util.Properties;

public final class LayoutTest {
    private Layout sample() {
        Layout l = new Layout();
        l.defects.add(new Layout.Defect(0, 478, 479, 1440));
        return l;
    }

    private void box(Layout.Box b, int l, int t, int r, int bottom) {
        assertArrayEquals(new int[] {l, t, r, bottom}, new int[] {b.l, b.t, b.r, b.b});
    }

    @Test
    public void representativeGeometry() {
        box(sample().resolve(1440, 3088), 480, 0, 1440, 2059);
    }

    @Test
    public void displayModes() {
        box(sample().resolve(720, 1544), 240, 0, 720, 1029);
        box(sample().resolve(1080, 2316), 360, 0, 1080, 1544);
        box(sample().resolve(1440, 3088), 480, 0, 1440, 2059);
    }

    @Test
    public void everyCombination() {
        for (int mask = 0; mask < 16; mask++) {
            Layout l = new Layout();
            l.ratio = 8;
            for (int i = 0; i < 4; i++) {
                l.reference[i] = i < 2 ? 1440 : 3088;
                l.margin[i] = (mask & (1 << i)) != 0 ? 17 * (i + 1) : 0;
            }
            box(
                    l.resolve(1440, 3088),
                    l.margin[0],
                    l.margin[2],
                    1440 - l.margin[1],
                    3088 - l.margin[3]);
        }
    }

    @Test
    public void allRatiosAndPlacementsRespectEveryDefect() {
        Layout l = sample();
        l.defects.add(new Layout.Defect(0, 530, 531, 1440));
        l.defects.add(new Layout.Defect(3, 2800, 2803, 3088));
        l.safety = 2;
        for (int r = 0; r < 9; r++)
            for (int p = 0; p < 6; p++) {
                l.ratio = r;
                l.place = p;
                Layout.Box b = l.resolve(1440, 3088);
                assertTrue(b.l >= 534 && b.b <= 2798 && b.r <= 1440 && b.t >= 0);
            }
    }

    @Test
    public void rotations() {
        Layout.Box a = sample().resolve(1440, 3088);
        box(a.rotate(1, 1440, 3088), 0, 0, 2059, 960);
        box(a.rotate(2, 1440, 3088), 0, 1029, 960, 3088);
        box(a.rotate(3, 1440, 3088), 1029, 480, 3088, 1440);
    }

    @Test
    public void cornersAndAdjacentPixelsMapToVisibleTargetsInEveryRotation() {
        Layout.Box a = sample().resolve(1440, 3088);
        for (int rot = 0; rot < 4; rot++) {
            Layout.Box b = a.rotate(rot, 1440, 3088);
            for (int x : new int[] {a.l, a.l + 1, a.r - 2, a.r - 1})
                for (int y : new int[] {a.t, a.t + 1, a.b - 2, a.b - 1}) {
                    float[] p = Layout.rotatePixel(x, y, rot, 1440, 3088);
                    float[] result = Layout.mapInside(b, p[0], p[1], 0, 0);
                    assertArrayEquals(
                            Layout.rotatePixel(x - a.l, y - a.t, rot, a.width(), a.height()),
                            result,
                            0f);
                }
            assertNull(Layout.mapInside(b, b.r, b.t, 0, 0));
            assertNull(Layout.mapInside(b, b.l, b.b, 0, 0));
            assertArrayEquals(
                    new float[] {b.width() - 1, b.height() - 1},
                    Layout.mapInside(b, b.r - 1, b.b - 1, 20, 20),
                    0f);
        }
    }

    @Test
    public void touchRanges() {
        for (int n : new int[] {720, 1080, 1440, 1544, 2316, 3088}) {
            assertEquals(0, Layout.axis(21, 21, 9133, n), 0);
            assertEquals(n - 1, Layout.axis(9133, 21, 9133, n), 0);
            assertEquals(n - 1, Layout.axis(12000, 21, 9133, n), 0);
            assertEquals(0, Layout.axis(-1, 21, 9133, n), 0);
        }
    }

    @Test
    public void invalidInputs() {
        Layout l = sample();
        l.ratio = 8;
        l.margin[1] = 1300;
        l.reference[1] = 1440;
        assertThrows(IllegalArgumentException.class, () -> l.resolve(1440, 3088));
        assertThrows(IllegalArgumentException.class, () -> new Layout.Defect(0, -1, 0, 1440));
        assertThrows(IllegalArgumentException.class, () -> Layout.axis(1, 2, 2, 1440));
        Properties p = new Properties();
        p.setProperty("layout", "0,0,7,50,50,NaN,0,false,true");
        assertThrows(IllegalArgumentException.class, () -> new Layout().read(p));
    }

    @Test
    public void persistenceAndMigration() throws Exception {
        File dir = Files.createTempDirectory("conf").toFile();
        File file = new File(dir, Conf.FILE);
        Files.write(
                file.toPath(),
                "edge=right\nstrip=400\nref=1440\nband=2\nenabled=true\n".getBytes());
        Conf c = Conf.load(dir);
        box(c.layout.resolve(1440, 3088), 0, 0, 1040, 3088);
        assertEquals(8, c.layout.ratio);
        c.layout = sample();
        c.keyboard = Conf.KEYBOARD_FULL;
        for (int i = 0; i < 24; i++) {
            c.layout.safety = i;
            c.save(dir);
            Conf read = Conf.load(dir);
            assertEquals(c.layout.signature(), read.layout.signature());
            assertEquals(c.keyboard, read.keyboard);
        }
        Files.write(file.toPath(), "layoutVersion=1\nmargin.0=-9,1440\n".getBytes());
        assertFalse(Conf.load(dir).enabled);
        assertFalse(Conf.load(dir).isConfigured());
    }
}

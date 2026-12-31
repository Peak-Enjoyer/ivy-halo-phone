package com.ivy.halo;

import java.util.Arrays;

public final class LightTest {
    static void is(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }

    public static void main(String[] x) {
        is(Arrays.equals(Light.power(true), new byte[] {(byte) 0xCC, 0x23, 0x33}), "on");
        is(Arrays.equals(Light.power(false), new byte[] {(byte) 0xCC, 0x24, 0x33}), "off");
        is(Arrays.equals(Light.color(0x0180FF), new byte[] {0x56, 1, (byte) 0x80, (byte) 0xFF, 0, (byte) 0xF0, (byte) 0xAA}), "color");
        is(Arrays.equals(Light.signal(true, 0x1234), new byte[] {'I', 'V', 'Y', 'H', 1, 0x12, 0x34}) && Light.signal(false, 7)[4] == 0, "signal");
        // What the real strip answered.
        byte[] real = {0x66, (byte) 0xE3, 0x23, 0x41, 0x20, 1, 0, 0, (byte) 0xFF, 0, 3, (byte) 0x99};
        is(Light.answer(real).on && Light.answer(real).rgb == 0x0000FF, "answer");
        is(Light.answer(new byte[12]) == null && Light.answer(null) == null && Light.answer(new byte[3]) == null, "no answer");
        real[3] = 0x25;
        is(Light.answer(real).rgb == -1, "an effect is not one color");
        is(Light.wheel(0, 1) == 0xFF0000 && Light.wheel(120, 1) == 0x00FF00 && Light.wheel(240, 1) == 0x0000FF && Light.wheel(77, 0) == 0xFFFFFF && Light.wheel(-60, 1) == 0xFF00FF, "wheel");
        for (int h = 0; h < 360; h++) for (int s = 0; s <= 10; s++) {
            int c = Light.wheel(h, s / 10f), back = Light.wheel(Light.place(c)[0], Light.place(c)[1]);
            for (int k = 0; k <= 16; k += 8) is(Math.abs((c >> k & 255) - (back >> k & 255)) <= 1, "there and back " + h);
            int was = 0;
            for (int b = 1; b <= 100; b++) {
                int p = Light.peak(Light.dim(c, b));
                is(p >= was && p >= 3 && p <= 255, "never dark, never less");
                was = p;
                if (b >= 15) is(Math.abs(Light.bright(Light.dim(c, b)) - b) <= 2, "brightness read back " + b);
            }
            is(Light.dim(c, 100) == c && Light.full(c) == c, "full light");
        }
        is(Light.dim(0, 50) == 0 && Light.full(0) == 0, "black");
        System.out.println("color math and commands: all fine");
    }
}

package com.ivy.halo;

/** The bytes and the color math, the same as in IVY Toolbox (halo.rs). Needs no phone, so it is tested. */
final class Light {
    private Light() {}

    static final byte[] ASK = {(byte) 0xEF, 0x01, 0x77};

    static byte[] power(boolean on) {
        return new byte[] {(byte) 0xCC, (byte) (on ? 0x23 : 0x24), 0x33};
    }

    static byte[] color(int rgb) {
        return new byte[] {0x56, (byte) (rgb >> 16), (byte) (rgb >> 8), (byte) rgb, 0, (byte) 0xF0, (byte) 0xAA};
    }

    /** What IVY Toolbox on the PC listens for (`signal` in halo.rs): who gets the strip, and a number that is new for every call. */
    static byte[] signal(boolean phone, int id) {
        return new byte[] {'I', 'V', 'Y', 'H', (byte) (phone ? 1 : 0), (byte) (id >> 8), (byte) id};
    }

    /** What the strip says it shows; null if this is not such an answer. */
    static final class Answer {
        boolean on;
        /** the one fixed color, or -1 while it plays something else */
        int rgb;
    }

    static Answer answer(byte[] b) {
        if (b == null || b.length != 12 || b[0] != 0x66 || (b[11] & 255) != 0x99) return null;
        Answer a = new Answer();
        a.on = b[2] == 0x23;
        a.rgb = b[3] == 0x41 ? (b[6] & 255) << 16 | (b[7] & 255) << 8 | b[8] & 255 : -1;
        return a;
    }

    static int peak(int rgb) {
        return Math.max(rgb >> 16 & 255, Math.max(rgb >> 8 & 255, rgb & 255));
    }

    private static int scale(int rgb, double k) {
        int out = 0;
        for (int s = 16; s >= 0; s -= 8) out |= (int) Math.min(255, Math.round((rgb >> s & 255) * k)) << s;
        return out;
    }

    /** Brightness 1..100 by scaling the color. The dimmest step still shows something. */
    static int dim(int rgb, int bright) {
        int peak = peak(rgb);
        if (peak == 0) return 0;
        return scale(rgb, Math.max(Math.pow(Math.min(bright, 100) / 100.0, 1.8), Math.min(1, 3.0 / peak)));
    }

    /** The way back: the full color and the brightness of what the strip shows. */
    static int full(int rgb) {
        int peak = peak(rgb);
        return peak == 0 ? 0 : scale(rgb, 255.0 / peak);
    }

    static int bright(int rgb) {
        return Math.max(1, Math.min(100, (int) Math.round(Math.pow(peak(rgb) / 255.0, 1 / 1.8) * 100)));
    }

    /** hue 0..360, saturation 0..1, always at full light */
    static int wheel(float hue, float sat) {
        int out = 0;
        float h = ((hue % 360) + 360) % 360 / 60;
        for (int n : new int[] {5, 3, 1}) {
            float k = (n + h) % 6;
            out = out << 8 | Math.round(255 * (1 - sat * Math.max(0, Math.min(1, Math.min(k, 4 - k)))));
        }
        return out;
    }

    /** hue and saturation of a color */
    static float[] place(int rgb) {
        float r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
        float hi = Math.max(r, Math.max(g, b)), d = hi - Math.min(r, Math.min(g, b));
        float h = d == 0 ? 0 : hi == r ? ((g - b) / d + 6) % 6 : hi == g ? (b - r) / d + 2 : (r - g) / d + 4;
        return new float[] {h * 60, hi == 0 ? 0 : d / hi};
    }
}

package app.carhome.launcher;

/** Makes a photo of a car fit the round meter: takes a plain background away and trims the empty edges. Plain Java, checked by test/LogicTest.java. */
final class Cutout {
    private Cutout() {}

    /** x, y, width and height of the car in the picture. */
    static int[] box(int[] px, int w, int h) {
        int l = w, t = h, r = -1, b = -1;
        for (int y = 0, i = 0; y < h; y++) for (int x = 0; x < w; x++, i++) if (px[i] >>> 24 > 24) {
            if (x < l) l = x;
            if (x > r) r = x;
            if (y < t) t = y;
            b = y;
        }
        return r < 0 ? new int[] {0, 0, w, h} : new int[] {l, t, r - l + 1, b - t + 1};
    }

    /** Whether it has a clear background already. */
    static boolean clear(int[] px, int w, int h) {
        int n = 0, all = 0;
        for (int i = 0; i < px.length; i++) if (edge(i, w, h)) { all++; if (px[i] >>> 24 < 40) n++; }
        return n * 4 > all;
    }

    /** Clears a background of one even colour, from the edges inwards. Changes nothing and returns false when the edges are not even, as in a street photo. */
    static boolean clean(int[] px, int w, int h) {
        long r = 0, g = 0, b = 0;
        int n = 0;
        for (int i : new int[] {0, w - 1, (h - 1) * w, h * w - 1}) { r += px[i] >> 16 & 255; g += px[i] >> 8 & 255; b += px[i] & 255; }
        int back = (int) (r / 4) << 16 | (int) (g / 4) << 8 | (int) (b / 4), all = 0;
        for (int i = 0; i < px.length; i++) if (edge(i, w, h)) { all++; if (far(px[i], back) < 34) n++; }
        if (n < all * .9) return false;
        boolean[] out = new boolean[px.length];
        int[] todo = new int[px.length];
        int size = 0;
        for (int i = 0; i < px.length; i++) if (edge(i, w, h) && far(px[i], back) < 34) { out[i] = true; todo[size++] = i; }
        while (size > 0) {
            int i = todo[--size], x = i % w;
            for (int k = 0; k < 4; k++) {
                int j = k == 0 ? i - 1 : k == 1 ? i + 1 : k == 2 ? i - w : i + w;
                if (k == 0 && x == 0 || k == 1 && x == w - 1 || j < 0 || j >= px.length || out[j] || far(px[j], back) >= 34) continue;
                out[j] = true;
                todo[size++] = j;
            }
        }
        int left = 0;
        for (boolean o : out) if (!o) left++;
        if (left < px.length / 20) return false; // Nearly everything went: a car in the colour of its background.
        for (int i = 0; i < px.length; i++) {
            if (out[i]) { px[i] = 0; continue; }
            int x = i % w;
            boolean rim = x > 0 && out[i - 1] || x < w - 1 && out[i + 1] || i >= w && out[i - w] || i + w < px.length && out[i + w];
            if (rim) px[i] = px[i] & 0xFFFFFF | 0x90000000; // A soft edge.
        }
        return true;
    }

    private static boolean edge(int i, int w, int h) { int x = i % w, y = i / w; return x == 0 || y == 0 || x == w - 1 || y == h - 1; }

    private static int far(int a, int b) { return Math.max(Math.abs((a >> 16 & 255) - (b >> 16 & 255)), Math.max(Math.abs((a >> 8 & 255) - (b >> 8 & 255)), Math.abs((a & 255) - (b & 255)))); }
}

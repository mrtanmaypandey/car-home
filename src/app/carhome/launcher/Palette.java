package app.carhome.launcher;

/** Red on black for the night, olive on silver for the day. */
final class Palette {
    final boolean light;
    final int bg, panel, line, dot, lit, ink, soft, accent, alert, warn, warnInk, over;

    Palette(boolean light) {
        this.light = light;
        bg = light ? 0xFFC9CCC5 : 0xFF000000;
        panel = light ? 0xFFE6E8E2 : 0xFF1A1415;
        line = light ? 0xFFC3C7BE : 0xFF3A3032;
        dot = light ? 0xFFB0B4AA : 0xFF594E51;
        lit = light ? 0xFF5F5F2E : 0xFFE23642;
        ink = light ? 0xFF17190D : 0xFFF6F0EE;
        soft = light ? 0xFF45483A : 0xFFCBC0BC;
        accent = light ? 0xFF55562A : 0xFFD6BC80;
        alert = light ? 0xFFB3141D : 0xFFC0222D;
        warn = light ? 0xFF8A4A00 : 0xFFF5B14C;
        warnInk = light ? 0xFFFFFFFF : 0xFF17120A;
        over = light ? 0xFFB3141D : 0xFFFF6B66;
    }

    int lowDots() { return light ? 0xFFB56A10 : warn; }
}

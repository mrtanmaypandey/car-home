package app.carhome.launcher;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.View;
import android.view.animation.LinearInterpolator;

/**
 * Shown when the car starts: the driver's car rolls in, the dots light up and settle, and both move to their place on the home screen.
 * It lies over the finished home screen and only draws lines, circles and one kept picture, which slow displays can do.
 */
final class Intro extends View {
    static final float END = 3.6f;
    private static final float BIG = 1.42f, CX = 220, CY = 262, STEP = 224f / Logic.DOTS;
    private final Palette p;
    private final Gauge gauge;
    private final CarArt car;
    private final Typeface figures, words;
    private final String hello, below;
    private final Runnable done;
    /** Pixels for each unit of the layout, and where the meter ends up. */
    private final float unit, endX, endY;
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG), text = new Paint(Paint.ANTI_ALIAS_FLAG), picture = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    /** Five rows of dots, each dot a short line: x, y, x, y. */
    private final float[] dots = new float[5 * (Logic.DOTS + 1) * 4];
    private final Bitmap body;
    private ValueAnimator clock;
    private float t;

    Intro(Context c, Palette p, Gauge gauge, CarArt car, Typeface figures, Typeface words, String hello, String below, float unit, float endX, float endY, Runnable done) {
        super(c);
        this.p = p;
        this.gauge = gauge;
        this.car = car;
        this.figures = figures;
        this.words = words;
        this.hello = hello;
        this.below = below;
        this.unit = unit;
        this.endX = endX;
        this.endY = endY;
        this.done = done;
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(4.8f);
        text.setTextAlign(Paint.Align.CENTER);
        int n = 0;
        for (int row = 0; row < 5; row++) {
            float r = 192 - row * 9;
            for (int i = 0; i <= Logic.DOTS; i++) {
                double a = Math.toRadians(158 + i * STEP) + 2.4 / r;
                float x = CX + (float) Math.cos(a) * r, y = CY + (float) Math.sin(a) * r, dx = (float) -Math.sin(a) * 2.4f, dy = (float) Math.cos(a) * 2.4f;
                dots[n++] = x - dx; dots[n++] = y - dy; dots[n++] = x + dx; dots[n++] = y + dy;
            }
        }
        float k = BIG * unit;
        body = Bitmap.createBitmap(Math.max(1, Math.round(236 * k)), Math.max(1, Math.round(130 * k)), Bitmap.Config.ARGB_8888);
        Canvas b = new Canvas(body);
        b.scale(k, k);
        car.body(b, 0, 6, 255);
        setContentDescription("Skip");
        setOnClickListener(v -> finish());
        gauge.setAlpha(0);
    }

    void start() {
        clock = ValueAnimator.ofFloat(0, END);
        clock.setDuration(Math.round(END * 1000));
        clock.setInterpolator(new LinearInterpolator());
        clock.addUpdateListener(a -> at((float) a.getAnimatedValue()));
        clock.start();
    }

    /** Seconds since the start. */
    void at(float now) {
        t = now;
        gauge.setAlpha(part(3.4f, END)); // Comes in below, at the same place, so nothing is seen of the change.
        invalidate();
        if (t >= END) finish();
    }

    /** Also when it is skipped, or something else comes in front. */
    void finish() {
        if (clock != null && t < END) { clock.removeAllUpdateListeners(); clock.cancel(); }
        gauge.setAlpha(1);
        done.run();
    }

    private float part(float from, float to) { return Math.max(0, Math.min(1, (t - from) / (to - from))); }

    private static float soft(float v) { return v < .5f ? 4 * v * v * v : 1 - (float) Math.pow(2 - 2 * v, 3) / 2; }

    private static float mix(float a, float b, float v) { return a + (b - a) * v; }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), home = soft(part(2.75f, 3.4f)), top = (h - 660 * unit) / 2;
        c.drawColor(p.bg & 0xFFFFFF | Math.round(255 * (1 - part(2.85f, 3.3f))) << 24);
        float k = mix(BIG * unit, gauge.scale, home);
        c.save();
        c.translate(mix(w / 2 - CX * BIG * unit, endX, home), mix(top + (318 - CY * BIG) * unit, endY, home));
        c.scale(k, k);
        double level = soft(part(.85f, 1.55f)) * mix(1, (float) gauge.share(), soft(part(1.65f, 2.15f)));
        for (int row = 0; row < 5; row++) {
            int first = row * (Logic.DOTS + 1) * 4, lit = Logic.lit(level, row);
            if (lit == Logic.DOTS) lit++;
            colour(line, p.dot, part(0, .35f));
            c.drawLines(dots, first + lit * 4, (Logic.DOTS + 1 - lit) * 4, line);
            colour(line, gauge.low() ? p.lowDots() : p.lit, 1);
            c.drawLines(dots, first, lit * 4, line);
        }
        float still = 1 - (float) Math.pow(1 - part(.15f, 1.5f), 3), away = (1 - still) * Math.max(620, (w / unit / 2 + 130) / BIG);
        c.translate(102 + away, 160);
        float b = 1 / (BIG * unit);
        c.save();
        c.translate(0, -6);
        c.scale(b, b);
        c.drawBitmap(body, 0, 0, picture);
        c.restore();
        car.wheels(c, 0, 0, 255, away / 21); // It drives to the left, so they turn that way too.
        c.restore();

        float words = part(1.35f, 1.7f) * (1 - part(2.6f, 2.85f));
        if (words <= 0) return;
        colour(text, p.ink, words);
        text.setTypeface(figures);
        text.setTextSize(66 * unit);
        c.drawText(hello, w / 2, top + 530 * unit, text);
        colour(text, p.soft, words);
        text.setTypeface(this.words);
        text.setTextSize(27 * unit);
        c.drawText(below, w / 2, top + 574 * unit, text);
    }

    private static void colour(Paint k, int colour, float alpha) {
        k.setColor(colour);
        k.setAlpha(Math.round(Color.alpha(colour) * alpha));
    }
}

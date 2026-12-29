package app.carhome.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import java.io.File;

/** The driver's car: a plain drawing in the chosen shape and colour, or their own picture. Drawn in a 236 by 118 box. */
final class CarArt {
    static final String[] SHAPE = {"Hatchback", "SUV", "Sedan"}, COLOUR = {"White", "Silver", "Grey", "Black", "Red", "Blue", "Green", "Orange"};
    static final int[] PAINT = {0xFFF2F3F1, 0xFFB4B9BC, 0xFF6C7277, 0xFF2B2E31, 0xFFB9202B, 0xFF2A5C9A, 0xFF5E6B2A, 0xFFD9772B};
    private static final int GLASS = 0xFF1C2226, TYRE = 0xFF17181A, RIM = 0xFFC9CDCF;

    private final int shape, colour;
    private final Bitmap own;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Path body = new Path(), glass = new Path(), sill = new Path(), front = new Path(), rear = new Path();

    CarArt(int shape, int colour, Bitmap own) {
        this.shape = shape;
        this.colour = colour;
        this.own = own;
        shapes();
    }

    static File file(Context c) { return new File(c.getFilesDir(), "car.png"); }

    static CarArt chosen(Context c) {
        int shape = Store.prefs(c).getInt("car shape", 0);
        Bitmap own = shape < 0 ? BitmapFactory.decodeFile(file(c).getPath()) : null;
        return new CarArt(Math.max(0, shape), Store.prefs(c).getInt("car colour", 1), own);
    }

    private void shapes() {
        float left, right;
        if (shape == 1) {
            left = 7; right = 230;
            body.moveTo(7, 90); body.lineTo(7, 64); body.cubicTo(7, 54, 11, 49, 20, 47); body.cubicTo(36, 43, 50, 41, 66, 40); body.lineTo(90, 15); body.cubicTo(95, 10, 100, 8, 108, 8);
            body.lineTo(198, 8); body.cubicTo(208, 8, 213, 11, 216, 19); body.lineTo(225, 43); body.cubicTo(229, 50, 230, 57, 230, 66); body.lineTo(230, 90);
            glass.moveTo(80, 41); glass.lineTo(98, 21); glass.cubicTo(101, 17, 104, 16, 109, 16); glass.lineTo(137, 16); glass.lineTo(137, 41); glass.close();
            glass.moveTo(143, 16); glass.lineTo(180, 16); glass.lineTo(183, 41); glass.lineTo(143, 41); glass.close();
            glass.moveTo(187, 16); glass.lineTo(199, 16); glass.cubicTo(204, 16, 206, 18, 208, 22); glass.lineTo(214, 38); glass.lineTo(190, 41); glass.close();
        } else if (shape == 2) {
            left = 4; right = 232;
            body.moveTo(4, 90); body.lineTo(4, 76); body.cubicTo(4, 66, 9, 61, 19, 58); body.cubicTo(36, 53, 52, 51, 68, 49); body.cubicTo(80, 40, 90, 32, 100, 27); body.cubicTo(108, 23, 116, 22, 126, 22);
            body.cubicTo(150, 22, 164, 25, 178, 34); body.cubicTo(186, 39, 192, 43, 198, 46); body.lineTo(222, 49); body.cubicTo(230, 51, 232, 58, 232, 67); body.lineTo(232, 90);
            glass.moveTo(84, 50); glass.cubicTo(92, 42, 100, 36, 107, 33); glass.cubicTo(113, 31, 119, 30, 126, 30); glass.lineTo(134, 30); glass.lineTo(134, 50); glass.close();
            glass.moveTo(140, 30); glass.cubicTo(155, 31, 164, 34, 174, 41); glass.cubicTo(179, 44, 182, 46, 185, 48); glass.lineTo(180, 50); glass.lineTo(140, 50); glass.close();
        } else {
            left = 9; right = 228;
            body.moveTo(9, 90); body.lineTo(9, 71); body.cubicTo(9, 60, 14, 55, 24, 52); body.cubicTo(38, 48, 52, 46, 66, 44); body.cubicTo(76, 34, 86, 25, 95, 20); body.cubicTo(103, 16, 110, 14, 120, 14);
            body.lineTo(172, 14); body.cubicTo(188, 14, 199, 16, 206, 22); body.lineTo(217, 43); body.cubicTo(225, 50, 228, 58, 228, 68); body.lineTo(228, 90);
            glass.moveTo(80, 45); glass.cubicTo(88, 36, 95, 30, 102, 26); glass.cubicTo(108, 23, 113, 22, 120, 22); glass.lineTo(140, 22); glass.lineTo(140, 46); glass.close();
            glass.moveTo(146, 22); glass.lineTo(172, 22); glass.cubicTo(183, 22, 190, 23, 195, 28); glass.lineTo(202, 40); glass.cubicTo(196, 44, 190, 46, 182, 46); glass.lineTo(146, 46); glass.close();
        }
        body.cubicTo(right, 95, right - 3, 98, right - 9, 98); body.lineTo(left + 9, 98); body.cubicTo(left + 3, 98, left, 95, left, 90); body.close();
        sill.moveTo(left, 89); sill.lineTo(right, 89); sill.cubicTo(right, 95, right - 3, 98, right - 9, 98); sill.lineTo(left + 9, 98); sill.cubicTo(left + 3, 98, left, 95, left, 90); sill.close();
        // Headlamp and tail lamp, swept back.
        float f = shape == 1 ? 51 : shape == 2 ? 62 : 56, b = shape == 1 ? 47 : shape == 2 ? 53 : 48;
        front.moveTo(left + 5, f + 7); front.cubicTo(left + 8, f + 1, left + 18, f - 2, left + 34, f - 4); front.cubicTo(left + 30, f + 4, left + 18, f + 8, left + 5, f + 7); front.close();
        rear.moveTo(right - 1, b + 12); rear.cubicTo(right - 2, b + 6, right - 5, b + 1, right - 9, b); rear.cubicTo(right - 18, b + 1, right - 21, b + 4, right - 22, b + 7); rear.cubicTo(right - 14, b + 11, right - 8, b + 13, right - 1, b + 12); rear.close();
    }

    private void fill(int colour, int alpha) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(colour);
        p.setAlpha((colour >>> 24) * alpha / 255);
    }

    private void line(Canvas c, float x1, float y1, float x2, float y2, float width, int colour, int alpha) {
        fill(colour, alpha);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(width);
        c.drawLine(x1, y1, x2, y2, p);
    }

    void draw(Canvas c, float x, float y, int alpha) {
        body(c, x, y, alpha);
        wheels(c, x, y, alpha, 0);
    }

    /** Everything but the wheels. The driver's own picture is one piece, so there it is the whole car. */
    void body(Canvas c, float x, float y, int alpha) {
        if (alpha <= 0) return;
        c.save();
        c.translate(x, y);
        if (own != null) {
            float k = Math.min(236f / own.getWidth(), 130f / own.getHeight()), w = own.getWidth() * k, h = own.getHeight() * k;
            p.setAlpha(alpha);
            c.drawBitmap(own, null, new RectF(118 - w / 2, 59 - h / 2, 118 + w / 2, 59 + h / 2), p);
            c.restore();
            return;
        }
        fill(PAINT[colour], alpha);
        c.drawPath(body, p);
        fill(GLASS, alpha);
        c.drawPath(glass, p);
        fill(0xFF33373A, alpha);
        c.drawPath(sill, p);
        int seam = colour == 3 ? 0x40FFFFFF : 0x40000000, waist = shape == 1 ? 41 : shape == 2 ? 50 : 46, post = shape == 1 ? 140 : shape == 2 ? 137 : 143;
        line(c, post, waist, post, 89, 1.4f, seam, alpha);
        line(c, post + 7, waist + 9, post + 21, waist + 9, 2.6f, seam, alpha);
        line(c, post - 45, waist + 9, post - 31, waist + 9, 2.6f, seam, alpha);
        line(c, 78, 80, 162, 78, 1.4f, seam, alpha);
        if (shape == 1) line(c, 106, 4.5f, 200, 4.5f, 2.6f, 0xFF7C8286, alpha);
        fill(0xFFFFF6DC, alpha);
        c.drawPath(front, p);
        fill(0xFFD02A2F, alpha);
        c.drawPath(rear, p);
        c.restore();
    }

    /** turned: how far they have rolled, in radians. */
    void wheels(Canvas c, float x, float y, int alpha, float turned) {
        if (alpha <= 0 || own != null) return;
        c.save();
        c.translate(x, y);
        float r = shape == 1 ? 23 : 21;
        for (float wheel : new float[] {shape == 2 ? 50 : 52, shape == 2 ? 187 : 185}) {
            fill(0xFF23262A, alpha);
            c.drawCircle(wheel, 93, r + 3.5f, p);
            fill(TYRE, alpha);
            c.drawCircle(wheel, 95, r, p);
            fill(RIM, alpha);
            c.drawCircle(wheel, 95, r * .7f, p);
            for (int i = 0; i < 5; i++) {
                double a = Math.toRadians(i * 72 - 90) + turned;
                line(c, wheel + (float) Math.cos(a) * 4, 95 + (float) Math.sin(a) * 4, wheel + (float) Math.cos(a) * r * .64f, 95 + (float) Math.sin(a) * r * .64f, 2.6f, 0xFF6F767A, alpha);
            }
            fill(0xFF6F767A, alpha);
            c.drawCircle(wheel, 95, 3.4f, p);
        }
        c.restore();
    }
}

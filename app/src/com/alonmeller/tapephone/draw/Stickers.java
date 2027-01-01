package com.alonmeller.tapephone.draw;

import android.graphics.*;

/** Die-cut stickers, each drawn in a 100 x 100 square centred on (0,0). */
public final class Stickers {
    private Stickers() {}
    public static final String[] NAMES = {"לב", "ברק", "כוכב", "שמש", "שלום", "פרח", "קשת", "חתול", "סברס", "תפוז", "אוזניות", "תוף", "גיטרה", "פטרייה", "כוכב לכת", "תגביר", "חיוך", "להבה"};

    static void heart(Canvas c, float x, float y, float s, int col) { c.save(); c.translate(x, y); c.scale(s / 40f, s / 40f); c.drawPath(heartPath(), Ink.fill(col)); c.restore(); }
    private static Path heartPath() { Path p = new Path(); p.moveTo(0, 38); p.cubicTo(-50, 4, -44, -36, -20, -36); p.cubicTo(-8, -36, -2, -28, 0, -20); p.cubicTo(2, -28, 8, -36, 20, -36); p.cubicTo(44, -36, 50, 4, 0, 38); p.close(); return p; }
    static Path star(int n, float r1, float r2, float a0) { Path p = new Path(); for (int i = 0; i < n * 2; i++) { double a = Math.toRadians(a0) + Math.PI * i / n; float r = i % 2 == 0 ? r1 : r2, x = (float) Math.cos(a) * r, y = (float) Math.sin(a) * r; if (i == 0) p.moveTo(x, y); else p.lineTo(x, y); } p.close(); return p; }
    private static Path circle(float x, float y, float r) { Path p = new Path(); p.addCircle(x, y, r, Path.Direction.CW); return p; }
    private static Path poly(float... v) { Path p = new Path(); p.moveTo(v[0], v[1]); for (int i = 2; i < v.length; i += 2) p.lineTo(v[i], v[i + 1]); p.close(); return p; }

    /** Draws sticker i at (x,y), size = full width in px. */
    public static void draw(Canvas c, int i, float x, float y, float size, float rot) {
        c.save(); c.translate(x, y); c.rotate(rot); float k = size / 100f; c.scale(k, k);
        Path o = outline(i); Paint w = Ink.round(0xFFFCFCFA, 11); w.setStyle(Paint.Style.FILL_AND_STROKE);
        Paint s = Ink.round(0x66000000, 11); s.setStyle(Paint.Style.FILL_AND_STROKE); s.setMaskFilter(new BlurMaskFilter(4, BlurMaskFilter.Blur.NORMAL)); c.save(); c.translate(1.5f, 3.5f); c.drawPath(o, s); c.restore();
        c.drawPath(o, w); art(c, i); c.save(); c.clipPath(o); c.drawRect(-60, -60, 60, 60, Ink.lin(-40, -45, 35, 45, new int[]{0x46FFFFFF, 0x0CFFFFFF, 0x00FFFFFF, 0x16000000}, new float[]{0, .42f, .43f, 1})); c.restore(); c.restore();
    }
    private static Path outline(int i) {
        switch (i) {
            case 0: return heartPath();
            case 1: return bolt();
            case 2: return star(5, 44, 19, -90);
            case 3: return star(12, 45, 33, 0);
            case 5: return flower(0, 0, 20, 23);
            case 6: { Path p = new Path(); p.addArc(new RectF(-42, -30, 42, 54), 180, 180); p.lineTo(42, 24); p.lineTo(-42, 24); p.close(); return p; }
            case 7: return cat();
            case 8: { Path p = new Path(); p.addOval(new RectF(-17, -14, 19, 42), Path.Direction.CW); p.op(oval(-40, -34, -6, 8, -24), Path.Op.UNION); p.op(oval(6, -40, 38, 0, 22), Path.Op.UNION); return p; }
            case 9: return circle(0, 3, 38);
            case 10: { Path p = new Path(); p.addRoundRect(new RectF(-44, -40, 44, 38), 36, 36, Path.Direction.CW); return p; }
            case 11: { Path p = new Path(); p.addRoundRect(new RectF(-40, -26, 40, 34), 12, 12, Path.Direction.CW); p.op(poly(-34, -44, -28, -47, 12, -16, 6, -12), Path.Op.UNION); p.op(poly(34, -44, 28, -47, -12, -16, -6, -12), Path.Op.UNION); return p; }
            case 12: return guitar();
            case 13: { Path p = new Path(); p.addArc(new RectF(-42, -40, 42, 34), 180, 180); p.quadTo(40, 8, 16, 6); p.lineTo(20, 40); p.quadTo(0, 48, -20, 40); p.lineTo(-16, 6); p.quadTo(-40, 8, -42, -3); p.close(); return p; }
            case 14: { Path p = circle(0, 0, 27); Matrix m = new Matrix(); m.setRotate(-20); Path r = new Path(); r.addOval(new RectF(-47, -12, 47, 12), Path.Direction.CW); r.transform(m); p.op(r, Path.Op.UNION); return p; }
            case 15: return star(14, 47, 37, 6);
            case 17: return flame(1);
            default: return circle(0, 0, 40);
        }
    }
    private static Path oval(float l, float t, float r, float b, float rot) { Path p = new Path(); p.addOval(new RectF(l, t, r, b), Path.Direction.CW); Matrix m = new Matrix(); m.setRotate(rot, (l + r) / 2, (t + b) / 2); p.transform(m); return p; }
    private static Path bolt() { return poly(10, -46, -30, 6, -6, 6, -14, 46, 30, -12, 5, -12, 20, -46); }
    private static Path flower(float x, float y, float r, float d) { Path p = circle(x, y, 18); for (int i = 0; i < 6; i++) { double a = Math.PI * i / 3; p.op(circle(x + (float) Math.cos(a) * d, y + (float) Math.sin(a) * d, r), Path.Op.UNION); } return p; }
    private static Path cat() { Path p = new Path(); p.moveTo(-36, -40); p.lineTo(-16, -26); p.quadTo(0, -31, 16, -26); p.lineTo(36, -40); p.quadTo(42, -14, 38, 4); p.quadTo(30, 36, 0, 38); p.quadTo(-30, 36, -38, 4); p.quadTo(-42, -14, -36, -40); p.close(); return p; }
    private static Path guitar() { Path p = new Path(); p.moveTo(-34, 44); p.cubicTo(-54, 24, -30, 14, -26, 2); p.cubicTo(-24, -8, -14, -12, -6, -4); p.lineTo(28, -40); p.lineTo(34, -47); p.lineTo(46, -36); p.lineTo(39, -29); p.lineTo(4, 6); p.cubicTo(13, 14, 8, 24, -2, 26); p.cubicTo(-14, 30, -16, 52, -34, 44); p.close(); return p; }
    private static Path flame(float k) { Path p = new Path(); p.moveTo(0, 44 * k); p.cubicTo(-34 * k, 44 * k, -38 * k, 10 * k, -22 * k, -8 * k); p.cubicTo(-20 * k, 2 * k, -14 * k, 6 * k, -10 * k, 4 * k); p.cubicTo(-16 * k, -18 * k, -6 * k, -34 * k, 8 * k, -46 * k); p.cubicTo(6 * k, -28 * k, 34 * k, -12 * k, 32 * k, 14 * k); p.cubicTo(31 * k, 34 * k, 18 * k, 44 * k, 0, 44 * k); p.close(); return p; }

    private static void art(Canvas c, int i) {
        Path o = outline(i);
        switch (i) {
            case 0: c.drawPath(o, Ink.lin(-30, -30, 30, 40, new int[]{0xFFF0505A, 0xFFC2203C}, null)); c.drawOval(new RectF(-29, -28, -11, -14), Ink.fill(0x77FFFFFF)); break;
            case 1: c.drawPath(o, Ink.vert(-46, 46, 0xFFFFD84A, 0xFFF49A1E)); c.drawPath(o, Ink.stroke(0xFF26242A, 3.4f)); break;
            case 2: c.drawPath(o, Ink.vert(-44, 40, 0xFF3F7FE0, 0xFF2A4FA8)); c.drawPath(star(5, 26, 11.5f, -90), Ink.fill(0xFFFDF6E3)); break;
            case 3: c.drawPath(o, Ink.fill(0xFFF7B52C)); c.drawCircle(0, 0, 25, Ink.fill(0xFFFFD968)); c.drawCircle(-8, -4, 2.8f, Ink.fill(0xFF3A2A18)); c.drawCircle(8, -4, 2.8f, Ink.fill(0xFF3A2A18)); c.drawArc(new RectF(-10, -6, 10, 11), 20, 140, false, Ink.round(0xFF3A2A18, 2.8f)); break;
            case 4: c.drawCircle(0, 0, 40, Ink.fill(0xFF6C4BB4)); { Paint p = Ink.stroke(0xFFFBE9B7, 7); c.drawCircle(0, 0, 29, p); c.drawLine(0, -29, 0, 29, p); c.drawLine(0, 0, -20.5f, 20.5f, p); c.drawLine(0, 0, 20.5f, 20.5f, p); } break;
            case 5: c.drawPath(o, Ink.fill(0xFFF0743E)); c.drawPath(flower(0, 0, 12, 21), Ink.fill(0xFFF79C62)); c.drawCircle(0, 0, 13, Ink.fill(0xFFFFE08A)); break;
            case 6: { c.save(); c.clipPath(o); int[] cs = {0xFFE2483D, 0xFFF08A34, 0xFFF6C945, 0xFF4BA66B, 0xFF3D7CC9}; for (int k = 0; k < 5; k++) c.drawCircle(0, 12, 42 - k * 7, Ink.fill(cs[k])); c.drawCircle(0, 12, 8, Ink.fill(0xFFFCFCFA)); for (float[] q : new float[][]{{-34, 20, 10}, {-24, 22, 9}, {-42, 24, 8}, {34, 20, 10}, {24, 22, 9}, {42, 24, 8}}) c.drawCircle(q[0], q[1], q[2], Ink.fill(0xFFF3F8FB)); c.restore(); } break;
            case 7: c.drawPath(o, Ink.fill(0xFF222428)); c.drawOval(new RectF(-24, -10, -8, 8), Ink.fill(0xFFF3D34A)); c.drawOval(new RectF(8, -10, 24, 8), Ink.fill(0xFFF3D34A)); c.drawOval(new RectF(-18, -9, -14, 7), Ink.fill(0xFF16171A)); c.drawOval(new RectF(14, -9, 18, 7), Ink.fill(0xFF16171A)); c.drawPath(poly(-4, 12, 4, 12, 0, 17), Ink.fill(0xFFF08FA0)); { Paint p = Ink.round(0xFFD8DADF, 1.5f); for (int k = -1; k <= 1; k++) { c.drawLine(-13, 17 + k * 2, -38, 15 + k * 7, p); c.drawLine(13, 17 + k * 2, 38, 15 + k * 7, p); } } break;
            case 8: c.drawPath(o, Ink.lin(-30, -30, 30, 40, new int[]{0xFF6FB05A, 0xFF3C7C44}, null)); { Paint p = Ink.round(0xFFEFF3C9, 2.2f); for (float[] q : new float[][]{{-26, -18}, {-18, -4}, {-30, -6}, {0, 4}, {8, 16}, {-6, 20}, {4, 32}, {20, -24}, {28, -14}, {18, -10}}) { c.drawLine(q[0] - 2.5f, q[1] - 2.5f, q[0] + 2.5f, q[1] + 2.5f, p); c.drawLine(q[0] + 2.5f, q[1] - 2.5f, q[0] - 2.5f, q[1] + 2.5f, p); } } c.drawOval(new RectF(-36, -46, -20, -30), Ink.fill(0xFFE8593C)); c.drawOval(new RectF(12, -48, 27, -32), Ink.fill(0xFFF08A34)); c.drawOval(new RectF(-6, -24, 8, -10), Ink.fill(0xFFE8593C)); break;
            case 9: c.drawCircle(0, 3, 38, Ink.rad(-10, -10, 52, new int[]{0xFFFFB648, 0xFFF1861C}, null)); { java.util.Random r = new java.util.Random(2); for (int k = 0; k < 60; k++) { double a = r.nextDouble() * 6.28; float d = (float) Math.sqrt(r.nextFloat()) * 34; c.drawCircle((float) Math.cos(a) * d, 3 + (float) Math.sin(a) * d, 1, Ink.fill(0x33A54A00)); } } { Path l = new Path(); l.moveTo(0, -30); l.quadTo(20, -52, 38, -36); l.quadTo(20, -20, 0, -30); c.drawPath(l, Ink.fill(0xFF3F8F4A)); c.drawLine(3, -31, 30, -37, Ink.round(0xFF2C6B36, 1.6f)); } break;
            case 10: c.drawPath(o, Ink.fill(0xFF2FA39A)); { Paint p = Ink.round(0xFF1E2126, 8); c.drawArc(new RectF(-28, -28, 28, 30), 180, 180, false, p); c.drawRoundRect(-36, -4, -18, 26, 7, 7, Ink.fill(0xFF1E2126)); c.drawRoundRect(18, -4, 36, 26, 7, 7, Ink.fill(0xFF1E2126)); c.drawRoundRect(-22, -1, -16, 23, 3, 3, Ink.fill(0xFFF0624D)); c.drawRoundRect(16, -1, 22, 23, 3, 3, Ink.fill(0xFFF0624D)); } break;
            case 11: { Paint st = Ink.round(0xFFD9A15B, 6); c.drawRoundRect(-38, -14, 38, 32, 8, 8, Ink.horz(-38, 38, 0xFFB3202F, 0xFFE24150, 0xFFA81B2A)); for (int k = -2; k <= 2; k++) { c.drawRoundRect(k * 16 - 2, -6, k * 16 + 2, 24, 2, 2, Ink.fill(0xFFDDE1E6)); } c.drawRect(-38, 24, 38, 31, Ink.fill(0xFFC9CED5)); c.drawOval(new RectF(-38, -26, 38, -4), Ink.fill(0xFFC9CED5)); c.drawOval(new RectF(-34, -24, 34, -7), Ink.fill(0xFFF6F3EA)); c.drawLine(-31, -45, 6, -17, st); c.drawLine(31, -45, -6, -17, st); c.drawCircle(6, -17, 4, Ink.fill(0xFFF0C486)); c.drawCircle(-6, -17, 4, Ink.fill(0xFFF0C486)); } break;
            case 12: c.drawPath(o, Ink.lin(-40, 0, 10, 44, new int[]{0xFF2C9BC7, 0xFF1B5E93}, null)); { Path n = poly(-2, 2, 30, -32, 36, -26, 4, 8); c.drawPath(n, Ink.fill(0xFFD9A868)); Path hd = poly(28, -40, 34, -47, 46, -36, 39, -29); c.drawPath(hd, Ink.fill(0xFF2A2321)); c.save(); c.rotate(45, -16, 20); c.drawRoundRect(-25, 9, -7, 14, 2, 2, Ink.fill(0xFF17191D)); c.drawRoundRect(-25, 19, -7, 24, 2, 2, Ink.fill(0xFF17191D)); c.drawRoundRect(-26, 31, -6, 35, 1, 1, Ink.fill(0xFFDDE1E6)); c.restore(); for (int k = -1; k <= 1; k++) c.drawLine(-28 + k * 2.4f, 33 + k * 2.4f, 38 + k * 2.2f, -35 + k * 2.2f, Ink.stroke(0xCCF3F4F6, .9f)); } break;
            case 13: c.drawPath(o, Ink.fill(0xFFF6EBD3)); { Path cap = new Path(); cap.addArc(new RectF(-42, -40, 42, 34), 180, 180); cap.quadTo(40, 8, 0, 7); cap.quadTo(-40, 8, -42, -3); cap.close(); c.drawPath(cap, Ink.fill(0xFFD8352F)); c.save(); c.clipPath(cap); for (float[] q : new float[][]{{-22, -14, 8}, {4, -26, 7}, {24, -8, 8}, {-2, -4, 5}, {-38, -2, 5}}) c.drawCircle(q[0], q[1], q[2], Ink.fill(0xFFFBF3E4)); c.restore(); } break;
            case 14: c.drawCircle(0, 0, 27, Ink.lin(-20, -20, 20, 20, new int[]{0xFFF2A15C, 0xFFB5476B}, null)); c.save(); c.rotate(-20); { Paint p = Ink.stroke(0xFFFFE6B8, 5); RectF r = new RectF(-44, -9, 44, 9); c.drawArc(r, 0, 180, false, p); c.drawArc(r, 180, 38, false, p); c.drawArc(r, 322, 38, false, p); } c.restore(); break;
            case 15: c.drawPath(o, Ink.fill(0xFFF6D33C)); c.drawPath(star(14, 41, 32, 6), Ink.stroke(0xFFD32F2F, 2.4f)); { Paint p = Ink.text(Fonts.print(1), 31, 0xFFD32F2F); c.save(); c.rotate(-9); Ink.draw(c, "תגביר!", 0, 11, p, Paint.Align.CENTER); c.restore(); } break;
            case 17: c.drawPath(o, Ink.vert(-46, 44, 0xFFF25C2A, 0xFFD92B2B)); c.save(); c.translate(0, 14); c.drawPath(flame(.66f), Ink.fill(0xFFF9A331)); c.translate(0, 11); c.drawPath(flame(.38f), Ink.fill(0xFFFFE17A)); c.restore(); break;
            default: c.drawCircle(0, 0, 40, Ink.fill(0xFFFFD43B)); c.drawOval(new RectF(-17, -18, -8, -2), Ink.fill(0xFF26242A)); c.drawOval(new RectF(8, -18, 17, -2), Ink.fill(0xFF26242A)); c.drawArc(new RectF(-24, -18, 24, 24), 18, 144, false, Ink.round(0xFF26242A, 4.5f)); break;
        }
    }
}

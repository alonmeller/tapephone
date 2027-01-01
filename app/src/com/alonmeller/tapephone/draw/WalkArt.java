package com.alonmeller.tapephone.draw;

import android.graphics.*;

/** The old pocket player that fills the whole phone. Measures are millimetres on a case 72 mm wide, like the phone itself. */
public final class WalkArt {
    private WalkArt() {}
    public static final int PREV = 0, PLAY = 1, PAUSE = 2, NEXT = 3, EJECT = 4;
    public static final float W = 72, TALL = 187.2f, SHORT = 148.4f, S = .84f, DOOR = 75.5f;
    /** Plain stretches of metal; a shorter phone gets a shorter piece of each. */
    private static final float[][] PLAIN = {{14.5f, 27.5f}, {124.5f, 137.5f}, {146.5f, 159.5f}};
    /** What part of the whole case each picture shows: left, top, right, bottom in millimetres. */
    public static final RectF KEYS = new RectF(0, .845f * TALL, W, .985f * TALL), SHUT = new RectF(0, .118f * TALL, W, .69f * TALL), SWING = new RectF(0, .08f * TALL, W, .73f * TALL), KNOB = new RectF(.02f * W, .025f * TALL, .42f * W, .075f * TALL);
    /** How far the door is open in each of its pictures, in degrees; the first is shut. */
    public static final float[] ANGLE = {0, 7, 16, 27, 40, 54, 69, 84, 97, 108};

    /** Where everything sits on a screen of a given size. */
    public static final class Plan {
        public final float w, h, mm, x0, y0, cut; public final RectF window = new RectF(), tape = new RectF(), slot = new RectF(), label = new RectF(), card = new RectF(), all = new RectF(); public final RectF[] keys = new RectF[5]; public final float ledX, ledY, hubX, hubA, hubB;
        public Plan(float w, float h) {
            this.w = w; this.h = h; float m = w / W; if (h < SHORT * m) m = h / SHORT; mm = m; float t = Math.min(h / m, TALL); cut = Math.max(0, (TALL - t) / 3); x0 = (w - W * m) / 2; y0 = (h - t * m) / 2; all.set(x0, y0, x0 + W * m, y0 + t * m);
            window.set(x(36 - 28.1f), y(DOOR - 43.6f), x(36 + 28.1f), y(DOOR + 43.6f)); float tw = TapeArt.H * S / 2, th = TapeArt.W * S / 2; tape.set(x(36 - tw), y(DOOR - th), x(36 + tw), y(DOOR + th)); slot.set(x(7), y(9.3f - 1.3f), x(25), y(9.3f + 1.3f)); label.set(x(4.5f), y(137.6f), x(67.5f), y(146.4f)); card.set(x(4.2f), y(DOOR - 46.8f), x(67.8f), y(DOOR + 46.8f));
            for (int i = 0; i < 5; i++) { float cx = 36 + (i - 2) * 13.1f; keys[i] = new RectF(x(cx - 6.25f), y(162), x(cx + 6.25f), y(181)); } ledX = x(36 + 9.8f); ledY = y(9.3f); hubX = tape.left + (TapeArt.H - TapeArt.HY) * S * m; hubA = tape.top + TapeArt.LX * S * m; hubB = tape.top + TapeArt.RX * S * m;
        }
        public float x(float v) { return x0 + v * mm; }
        public float y(float v) { float c = 0; for (float[] g : PLAIN) { float m = (g[0] + g[1]) / 2; if (v >= m + cut / 2) c += cut; else if (v > m - cut / 2) c += v - (m - cut / 2); } return y0 + (v - c) * mm; }
        /** Screen place of a picture that moves as one piece with the door. */
        public RectF atDoor(RectF r) { float c = y(DOOR); return new RectF(x(r.left), c + (r.top - DOOR) * mm, x(r.right), c + (r.bottom - DOOR) * mm); }
    }
    private static Bitmap bmp(float w, float h) { return Bitmap.createBitmap(Math.max(1, Math.round(w)), Math.max(1, Math.round(h)), Bitmap.Config.ARGB_8888); }
    private static Rect part(Bitmap b, float l, float t, float r, float e, float w, float h) { return new Rect(Math.round(l / w * b.getWidth()), Math.round(t / h * b.getHeight()), Math.round(r / w * b.getWidth()), Math.round(e / h * b.getHeight())); }

    /** Lays the picture of the case out for this screen: the plain stretches are shortened and the joins melt into each other. */
    public static Bitmap body(Plan L, Bitmap src, int back) {
        Bitmap b = bmp(L.w, L.h); Canvas c = new Canvas(b); if (back != 0) c.drawColor(back); Paint p = Ink.fill(0xFF000000); float from = 0; float[] join = new float[3];
        for (int i = 0; i <= 3; i++) { float m = i < 3 ? (PLAIN[i][0] + PLAIN[i][1]) / 2 : 0, to = i < 3 ? m - L.cut / 2 : TALL; c.drawBitmap(src, part(src, 0, from, W, to, W, TALL), new RectF(L.x0, Math.round(L.y(from + (i == 0 ? 0 : .001f))), L.x0 + W * L.mm, Math.round(i < 3 ? L.y(to) : L.all.bottom)), p); if (i < 3) { join[i] = to; from = m + L.cut / 2; } }
        if (L.cut > .2f) for (float a : join) { float z = 5.5f, y = Math.round(L.y(a)); RectF d = new RectF(L.x0, y, L.x0 + W * L.mm, y + z * L.mm); int s = c.saveLayer(d, null); c.drawBitmap(src, part(src, 0, a, W, a + z, W, TALL), d, p); Paint f = Ink.vert(d.top, d.bottom, 0xFF000000, 0x00000000); f.setBlendMode(BlendMode.DST_IN); c.drawRect(d, f); c.restoreToCount(s); }
        return b;
    }
    /** Colours the metal. The mask is white where there is metal. */
    public static void paint(Bitmap body, Bitmap mask, int col) {
        int w = body.getWidth(), h = body.getHeight(), r = (col >> 16) & 255, g = (col >> 8) & 255, b = col & 255; int[] a = new int[w], m = new int[w];
        for (int y = 0; y < h; y++) { body.getPixels(a, 0, w, 0, y, w, 1); mask.getPixels(m, 0, w, 0, y, w, 1); for (int x = 0; x < w; x++) { int k = m[x] & 255; if (k == 0) continue; int c = a[x], cr = (c >> 16) & 255, cg = (c >> 8) & 255, cb = c & 255, l = (cr * 77 + cg * 150 + cb * 29) >> 8; int nr = l * r / 225 + Math.max(0, l - 190) * 5 / 4, ng = l * g / 225 + Math.max(0, l - 190) * 5 / 4, nb = l * b / 225 + Math.max(0, l - 190) * 5 / 4; a[x] = 0xFF000000 | Math.min(255, cr + (nr - cr) * k / 255) << 16 | Math.min(255, cg + (ng - cg) * k / 255) << 8 | Math.min(255, cb + (nb - cb) * k / 255); } body.setPixels(a, 0, w, 0, y, w, 1); }
    }
    /** The cassette standing on its side: its label faces right, so it reads well when the phone is turned to the left. */
    public static Bitmap tape(Plan L, Tapes.Style s, TapeArt.Label lb, float pos, boolean hubs) { Bitmap b = bmp(L.tape.width(), L.tape.height()); Canvas c = new Canvas(b); c.translate(b.getWidth(), 0); c.rotate(90); TapeArt.draw(c, new RectF(0, 0, b.getHeight(), b.getWidth()), s, lb, pos, hubs); return b; }
    /** Shade that the window frame throws on the cassette behind it. */
    public static Bitmap frameShade(Plan L) { Bitmap b = bmp(L.window.width(), L.window.height()); RectF r = new RectF(0, 0, b.getWidth(), b.getHeight()); Canvas c = new Canvas(b); float m = L.mm; Path p = Ink.rr(Ink.in(r, 1.2f * m), 3 * m); Path o = Ink.rr(r, 4 * m); c.save(); c.clipPath(o); Ink.inner(c, o, r, 2.0f * m, 2.8f * m, 1.9f * m, 0xC8000000); Ink.inner(c, p, r, .2f * m, .3f * m, .8f * m, 0x50000000); c.restore(); return b; }
    /** A blurred dark card, small, to be stretched under things that hang above the case. */
    public static Bitmap shade(float w, float h, float r, float blur, int col, int k) { int m = (int) Math.ceil(blur * 2.4f / k); Bitmap b = bmp(w / k + 2 * m, h / k + 2 * m); new Canvas(b).drawRoundRect(new RectF(m, m, m + w / k, m + h / k), r / k, r / k, Ink.blur(col, Math.max(.5f, blur / k))); return b; }

    /** Icon printed on a key. press moves it with the key. */
    public static void icon(Canvas c, RectF k, int icon, float press, float mm) { float x = k.centerX(), y = k.centerY() + press * .35f * mm, z = 4.7f * mm; DeckArt.icon(c, icon, x, y + .14f * mm, z, Ink.fill(0x70000000), mm * .35f); DeckArt.icon(c, icon, x, y, z, Ink.fill(Ink.mix(0xFFEDE7DA, 0xFFD6CFC1, press)), mm * .35f); }
    public static void lamp(Canvas c, Plan L, float on) { float m = L.mm, x = L.ledX, y = L.ledY; c.drawCircle(x, y, 5.2f * m, Ink.rad(x, y, 5.2f * m, new int[]{Ink.a(0xFFFF4A2A, .46f * on), Ink.a(0xFFFF3A1E, .14f * on), 0x00FF3A1E}, new float[]{0, .42f, 1})); c.drawCircle(x, y, 1.16f * m, Ink.rad(x - .2f * m, y - .25f * m, 1.5f * m, new int[]{Ink.a(0xFFFFE9D8, on), Ink.a(0xFFFF6A45, on), Ink.a(0xFFD81F10, on)}, new float[]{0, .38f, 1})); }

    /** Strip of embossed label tape with a name on it, centred in the box. Returns the strip itself so that it can be moved. */
    public static Bitmap dymo(Plan L, String s, int col) {
        float m = L.mm, h = 8.6f * m, max = L.label.width(), pad = 2.6f * m, e = 2 * m; Paint p = Ink.text(Fonts.print(0), h * .60f, 0xFFF6F4EF); p.setTypeface(Fonts.get("label")); p.setLetterSpacing(.085f); String t = Ink.fit(s.toUpperCase(java.util.Locale.ROOT), p, max - 2 * pad, h * .33f); float tw = Math.max(Ink.width(t, p), 8 * m), w = Math.min(max, tw + 2 * pad); Bitmap b = bmp(w + 2 * e, h + 2 * e); Canvas c = new Canvas(b); RectF r = new RectF(e, e, e + w, e + h); float q = .25f * m;
        Ink.shadow(c, r, q, .35f * m, .6f * m, .55f * m, 0x9A000000); c.drawRoundRect(r, q, q, Ink.lin(r.left, r.top, r.left, r.bottom, new int[]{Ink.light(col, .30f), Ink.light(col, .08f), col, Ink.dark(col, .10f), Ink.dark(col, .34f)}, new float[]{0, .10f, .42f, .84f, 1}));
        c.drawRect(r.left, r.top + h * .085f, r.right, r.top + h * .13f, Ink.fill(0x2A000000)); c.drawRect(r.left, r.bottom - h * .13f, r.right, r.bottom - h * .09f, Ink.fill(0x26FFFFFF)); c.save(); c.clipRect(r); c.drawRect(r, Ink.tex(Ink.grain(), .30f * m, .32f)); c.drawRect(r.left + w * .08f, r.top, r.left + w * .46f, r.bottom, Ink.horz(r.left + w * .08f, r.left + w * .46f, 0x00FFFFFF, 0x1EFFFFFF, 0x00FFFFFF)); c.restore();
        float x = r.centerX() + Ink.size(p) * .03f, y = r.centerY() + Ink.size(p) * .355f; Paint g = new Paint(p); g.setColor(0x58FFFFFF); g.setMaskFilter(new BlurMaskFilter(Math.max(.5f, h * .060f) * 12, BlurMaskFilter.Blur.NORMAL)); Ink.draw(c, t, x, y, g, Paint.Align.CENTER); Paint d = new Paint(p); d.setColor(0x6A000000); Ink.draw(c, t, x + .13f * m, y + .17f * m, d, Paint.Align.CENTER); Ink.draw(c, t, x, y, p, Paint.Align.CENTER); Paint l = new Paint(p); l.setColor(0x66FFFFFF); Ink.draw(c, t, x - .05f * m, y - .06f * m, l, Paint.Align.CENTER); Ink.bevel(c, r, q, .16f * m, 0x70FFFFFF, 0x60000000); return b;
    }
}

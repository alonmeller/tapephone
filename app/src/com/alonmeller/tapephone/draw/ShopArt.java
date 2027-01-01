package com.alonmeller.tapephone.draw;

import android.graphics.*;

/** The record shop: wooden boards, the bin with a card for every artist, and the shelf with the sleeves. */
public final class ShopArt {
    private ShopArt() {}
    public static final int CREAM = 0xFFF3E8CF, INK = 0xFF211913, REPEAT = 6; public static final float ROW = .1583f, SHELF = .57255f;
    private static Rect cut(Bitmap b, float l, float t, float r, float e) { return new Rect(Math.round(l * b.getWidth()), Math.round(t * b.getHeight()), Math.round(r * b.getWidth()), Math.round(e * b.getHeight())); }

    // ---- wood -----------------------------------------------------------------------
    /** A board of the given size. from says how far down the picture it starts, so two boards never look the same. */
    public static void board(Canvas c, RectF r, Bitmap wood, float from, int shade) {
        float k = wood.getWidth() / r.width(), h = r.height() * k / wood.getHeight(); if (h > 1) { k = wood.getHeight() / r.height(); float w = r.width() * k / wood.getWidth(); c.drawBitmap(wood, cut(wood, (1 - w) / 2, 0, (1 + w) / 2, 1), r, Ink.fill(0xFF000000)); } else { float t = Math.min(from, 1 - h); c.drawBitmap(wood, cut(wood, 0, t, 1, t + h), r, Ink.fill(0xFF000000)); } if (shade != 0) c.drawRect(r, Ink.fill(shade));
    }
    /** An upright board: the same wood with its grain standing. */
    public static void post(Canvas c, RectF r, Bitmap wood, int shade) { c.save(); c.clipRect(r); c.translate(r.right, r.top); c.rotate(90); float h = r.width(), w = r.height(), k = Math.max(w / wood.getWidth(), h / wood.getHeight() * 2.2f); c.drawBitmap(wood, null, new RectF(0, 0, wood.getWidth() * k, wood.getHeight() * k), Ink.fill(0xFF000000)); c.restore(); if (shade != 0) c.drawRect(r, Ink.fill(shade)); }
    /** Words painted on wood: the grain shows through a little. */
    public static void painted(Canvas c, String s, float x, float y, float size, Paint.Align al, int col, float d) { Paint p = Ink.text(Fonts.print(1), size, 0x66000000); Ink.draw(c, s, x + .7f * d, y + 1.2f * d, p, al); p.setColor(col); Ink.draw(c, s, x, y, p, al); }

    /** A key of the old player lying on the wood: orange play, dark pause. */
    public static void key(Canvas c, RectF r, boolean pause, float press, float d) { float q = 4 * d; c.drawRoundRect(Ink.in(r, -3 * d), q + 2 * d, q + 2 * d, Ink.fill(0xB0120A05)); RectF k = Ink.off(r, 0, press * 2 * d); int col = pause ? 0xFF2B2825 : 0xFFD24A1C; c.drawRoundRect(k, q, q, Ink.vert(k.top, k.bottom, Ink.light(col, .20f - press * .1f), col, Ink.dark(col, .16f))); Ink.bevel(c, k, q, 1.2f * d, 0x80FFFFFF, 0x66000000); DeckArt.icon(c, pause ? DeckArt.I_PAUSE : DeckArt.I_PLAY, k.centerX(), k.centerY() + .8f * d, k.width() * .36f, Ink.fill(0x66000000), d); DeckArt.icon(c, pause ? DeckArt.I_PAUSE : DeckArt.I_PLAY, k.centerX(), k.centerY(), k.width() * .36f, Ink.fill(0xFFF6EFE0), d); }

    // ---- the bin -----------------------------------------------------------------------
    public static void row(Canvas c, float w, float h, Bitmap pic, int index) { int n = Math.floorMod(index, REPEAT); c.drawBitmap(pic, cut(pic, 0, n / (float) REPEAT, 1, (n + 1) / (float) REPEAT), new RectF(0, 0, w, h), Ink.fill(0xFF000000)); }
    /** Name printed on a card. It starts from the side its language starts from. */
    public static void name(Canvas c, float w, float h, String s, String side, float d, boolean playing) {
        boolean rt = Ink.rtl(s); float m = w * .075f, top = h * .30f, size = Math.min(h * .50f, 36 * d), l = m, r = w - m; if (side != null && !side.isEmpty()) { Paint q = Ink.text(Fonts.ui(), 13 * d, 0xB3211913); float sw = Ink.width(side, q); Ink.draw(c, side, rt ? l : r, top + 4.6f * d, q, rt ? Paint.Align.LEFT : Paint.Align.RIGHT); if (rt) l += sw + 10 * d; else r -= sw + 10 * d; }
        if (playing) { float x = rt ? l + 4 * d : r - 4 * d; c.drawCircle(x, top, 4.2f * d, Ink.fill(0xFFC8321F)); if (rt) l += 16 * d; else r -= 16 * d; } Paint p = Ink.text(Fonts.print(1), size, 0xEB1C1510); String t = Ink.fit(s, p, r - l, size * .58f); Ink.draw(c, t, rt ? r : l, top + Ink.size(p) * .30f, p, rt ? Paint.Align.RIGHT : Paint.Align.LEFT);
    }
    public static void letter(Canvas c, float w, float h, String s, float d, boolean right) { float size = Math.min(h * .66f, 48 * d); Paint p = Ink.text(Fonts.print(1), size, 0x55000000); float x = right ? w - w * .075f : w * .075f, y = h * .36f + size * .30f; Ink.draw(c, s, x + .6f * d, y + 1.1f * d, p, right ? Paint.Align.RIGHT : Paint.Align.LEFT); p.setColor(0xF7FBF4E2); Ink.draw(c, s, x, y, p, right ? Paint.Align.RIGHT : Paint.Align.LEFT); }

    // ---- the shelf ----------------------------------------------------------------------
    /** Where the sleeves stand in each picture: middle and tilt of the left one, then of the right one. */
    private static final float[][] STAND = {{-1.86f, 0, 1.86f, -1.3f}, {-1.88f, 1.0f, 1.84f, 0}, {-1.84f, -.7f, 1.88f, .8f}}; private static final float BOTTOM = .8715f, TAG = .9492f, VIEW = 7.8f, SIDE = 3.15f;
    public static float tilt(int v, boolean right) { return STAND[v][right ? 3 : 1]; }
    /** The front of a sleeve before it is tilted around the middle of its lower edge. */
    public static RectF face(float w, float h, int v, boolean right) { float x = (STAND[v][right ? 2 : 0] / VIEW + .5f) * w, z = SIDE / VIEW * w, y = BOTTOM * h; return new RectF(x - z / 2, y - z, x + z / 2, y); }
    public static RectF tag(float w, float h, int v, boolean right) { float x = (STAND[v][right ? 2 : 0] / VIEW + .5f) * w, z = 3.05f / VIEW * w / 2, t = .0352f * h; return new RectF(x - z, TAG * h - t, x + z, TAG * h + t); }
    /** One half of a picture of two sleeves. */
    public static void half(Canvas c, float w, float h, Bitmap pic, boolean right) { c.drawBitmap(pic, cut(pic, right ? .5f : 0, 0, right ? 1 : .5f, 1), new RectF(right ? w / 2 : 0, 0, right ? w : w / 2, h), Ink.fill(0xFF000000)); }
    /** Prints a cover on the white sleeve that is already drawn; the light on the sleeve stays. */
    public static void print(Canvas c, RectF f, float tilt, Bitmap art, float alpha) {
        c.save(); c.rotate(tilt, f.centerX(), f.bottom); Paint p = Ink.fill(0xFF000000); p.setAlpha((int) (255 * alpha)); p.setBlendMode(BlendMode.MULTIPLY); c.drawBitmap(art, TapeArt.square(art), f, p); gloss(c, f, alpha); c.restore();
    }
    private static void gloss(Canvas c, RectF f, float a) { float w = f.width(), z = Math.max(1, w * .004f), o = z / 2; c.drawRect(f, Ink.lin(f.left, f.top, f.right, f.bottom, new int[]{Ink.a(0xFFFFFFFF, .15f * a), Ink.a(0xFFFFFFFF, .03f * a), 0x00FFFFFF, Ink.a(0xFFFFFFFF, .05f * a)}, new float[]{0, .32f, .6f, 1})); Paint e = Ink.stroke(Ink.a(0xFFFFFFFF, .20f * a), z); c.drawLine(f.left, f.top + o, f.right, f.top + o, e); c.drawLine(f.left + o, f.top, f.left + o, f.bottom, e); e.setColor(Ink.a(0xFF000000, .22f * a)); c.drawLine(f.right - o, f.top, f.right - o, f.bottom, e); }
    /** A plain sleeve for an album whose cover is not here (yet): coloured card with the name printed on it. */
    public static Bitmap plain(String title, String artist, int seed, int px) {
        Bitmap b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888); Canvas c = new Canvas(b); Pal q = Pal.of(null, seed); float w = px; c.drawColor(q.base); c.drawCircle(w * .5f, w * .62f, w * .27f, Ink.stroke(Ink.a(q.accent, .9f), w * .035f)); c.drawCircle(w * .5f, w * .62f, w * .17f, Ink.stroke(Ink.a(q.accent, .6f), w * .02f)); c.drawCircle(w * .5f, w * .62f, w * .05f, Ink.fill(q.accent));
        Paint p = Ink.text(Fonts.print(1), w * .15f, 0xFFF6EFDF); String t = Ink.fit(title, p, w * .86f, w * .075f); boolean rt = Ink.rtl(title); Ink.draw(c, t, rt ? w * .93f : w * .07f, w * .17f, p, rt ? Paint.Align.RIGHT : Paint.Align.LEFT); Paint s = Ink.text(Fonts.ui(), w * .058f, 0xCCF6EFDF); boolean ra = Ink.rtl(artist); Ink.draw(c, Ink.fit(artist, s, w * .86f, w * .04f), ra ? w * .93f : w * .07f, w * .26f, s, ra ? Paint.Align.RIGHT : Paint.Align.LEFT); c.drawRect(0, 0, w, w, Ink.tex(Ink.paper(), w / 300f, .7f)); return b;
    }
    /** Name and year on the paper strip under a sleeve. */
    public static void label(Canvas c, RectF r, String title, int year, float d) {
        float m = r.height() * .34f, l = r.left + m, e = r.right - m, size = r.height() * .98f; boolean rt = Ink.rtl(title); String y = year > 0 ? String.valueOf(year) : ""; Paint q = Ink.text(Fonts.print(1), size * .84f, 0xB2442F1E); if (!y.isEmpty()) { float yw = Ink.width(y, q); Ink.draw(c, y, rt ? l : e, r.centerY() + Ink.size(q) * .30f, q, rt ? Paint.Align.LEFT : Paint.Align.RIGHT); if (rt) l += yw + m; else e -= yw + m; }
        Paint p = Ink.text(Fonts.print(1), size, 0xF01E1712); String t = Ink.fit(title, p, e - l, size * .72f); Ink.draw(c, t, rt ? e : l, r.centerY() + Ink.size(p) * .30f, p, rt ? Paint.Align.RIGHT : Paint.Align.LEFT);
    }
    /** A sleeve held in the hand, in front of everything. lift 0 stands on the shelf, 1 is close to the eye. */
    public static void held(Canvas c, RectF f, float tilt, float lift, Bitmap art, float d) {
        c.save(); c.rotate(tilt, f.centerX(), f.centerY()); float s = (4 + 20 * lift) * d; Ink.shadow(c, f, 2 * d, s * .35f, s * .8f, s, Ink.a(0xFF000000, .55f)); float t = (1 + 2.2f * lift) * d; c.drawRect(f.right, f.top + t * .5f, f.right + t, f.bottom + t * .4f, Ink.horz(f.right, f.right + t, 0xFFDDD6C8, 0xFF8F887B)); c.drawBitmap(art, TapeArt.square(art), f, Ink.fill(0xFF000000)); gloss(c, f, 1); c.restore();
    }
}

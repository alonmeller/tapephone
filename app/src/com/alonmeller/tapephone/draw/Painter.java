package com.alonmeller.tapephone.draw;

import android.graphics.*;

/** Turns the drawings into finished layers. The widget and the full screen view are built from the same layers. */
public final class Painter {
    private Painter() {}
    private static Bitmap bmp(float w, float h) { return Bitmap.createBitmap(Math.max(1, (int) Math.ceil(w)), Math.max(1, (int) Math.ceil(h)), Bitmap.Config.ARGB_8888); }

    public static Bitmap base(DeckLayout L, Look k) { Bitmap b = bmp(L.w, L.h); Canvas c = new Canvas(b); DeckArt.base(c, L, k); DeckArt.light(c, k, L, 0, 0, L.w, L.h); return b; }
    /** Covers the window only. */
    public static Bitmap glass(DeckLayout L, Look k) { RectF r = L.window; Bitmap b = bmp(r.width(), r.height()); Canvas c = new Canvas(b); c.translate(-r.left, -r.top); DeckArt.glass(c, L, k); return b; }
    /** The cassette as seen through the window; window-sized. */
    public static Bitmap tape(DeckLayout L, Look k, Tapes.Style s, TapeArt.Label l, float pos, boolean hubs) {
        RectF r = L.window; Bitmap b = bmp(r.width(), r.height()); Canvas c = new Canvas(b); c.translate(-r.left, -r.top); TapeArt.draw(c, L.tape, s, l, pos, hubs); c.translate(r.left, r.top); DeckArt.light(c, k, L, r.left, r.top, b.getWidth(), b.getHeight()); return b;
    }
    public static Bitmap key(DeckLayout L, Look k, int i, int icon, float press) { RectF r = L.keys[i]; Bitmap b = bmp(r.width(), r.height()); Canvas c = new Canvas(b); DeckArt.key(c, new RectF(0, 0, r.width(), r.height()), k.style(), i, icon, press, L.d); DeckArt.light(c, k, L, r.left, r.top, b.getWidth(), b.getHeight()); return b; }
    public static float stripPad(DeckLayout L) { return 2 * L.d; }
    public static Bitmap strip(DeckLayout L, Look k, boolean open) { float p = stripPad(L); RectF r = Ink.in(L.strip, -p); Bitmap b = bmp(r.width(), r.height()); Canvas c = new Canvas(b); c.translate(-r.left, -r.top); DeckArt.strip(c, L, k.style(), open); c.translate(r.left, r.top); DeckArt.light(c, k, L, r.left, r.top, b.getWidth(), b.getHeight()); return b; }
    public static float lampR(DeckLayout L) { return L.ledR * 2.7f; }
    public static Bitmap lamp(DeckLayout L, Look k) { float q = lampR(L); Bitmap b = bmp(q * 2, q * 2); Canvas c = new Canvas(b); c.translate(q - L.ledX, q - L.ledY); DeckArt.lamp(c, L, k.style(), true); return b; }
    public static Bitmap drawer(DeckLayout L, Look k, LcdArt.Info i, LcdArt.Layout y) { Bitmap b = bmp(L.drawer.width(), L.drawer.height()); Canvas c = new Canvas(b); LcdArt.draw(c, L.drawer.width(), L.drawer.height(), k.style(), i, y); return b; }
    public static Bitmap card(DeckLayout L, CardArt.Info i, CardArt.Layout y) { Bitmap b = bmp(L.card.width(), L.card.height()); CardArt.draw(new Canvas(b), L.card.width(), L.card.height(), i, y, Math.max(4 * L.d, L.bodyR - 2 * L.d)); return b; }

    /** A strip with the title twice, so that it can roll round without a seam. Null when the title fits. */
    public static Bitmap marquee(DeckLayout L, Look k, String title, LcdArt.Layout y) {
        Paint p = LcdArt.titlePaint(k.style(), y); float w = Ink.width(title, p), h = y.title.height(); if (w <= y.title.width()) return null; float gap = h * 1.6f, one = Math.min(w, h * 60) + gap; Bitmap b = bmp(one * 2, h); Canvas c = new Canvas(b); String t = w > h * 60 ? Ink.fit(title, p, h * 60, Ink.size(p)) : title; Ink.draw(c, t, 0, h * .80f, p, Paint.Align.LEFT); Ink.draw(c, t, one, h * .80f, p, Paint.Align.LEFT); return b;
    }
    /** White reel used by the widget; the launcher tints it to the colour of the tape. */
    public static Bitmap reel(int size, boolean big) { Bitmap b = bmp(size, size); Canvas c = new Canvas(b); float r = big ? TapeArt.BIG : TapeArt.HUB, k = size / (2 * r); c.scale(k, k); TapeArt.hub(c, r, r, r, 0xFFFFFFFF, 0); return b; }
}

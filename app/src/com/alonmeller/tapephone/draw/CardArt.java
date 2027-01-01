package com.alonmeller.tapephone.draw;

import android.graphics.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** The paper card from the tape box, with the songs on it. Printed, or written by hand on a yellow pad. */
public final class CardArt {
    private CardArt() {}
    public static final class Item { public String title, sub; public boolean now; public long id; public Item(String t, String s, boolean n, long id) { title = t == null ? "" : t; sub = s == null ? "" : s; now = n; this.id = id; } }
    public static final class Info { public String title = "", artist = "", album = "", note = ""; public Bitmap art; public Pal pal; public List<Item> items = new ArrayList<>(); public int page; public boolean hand; public int seed; }
    public static final class Layout {
        public final RectF side = new RectF(), list = new RectF(), up = new RectF(), down = new RectF(), close = new RectF(); public final List<RectF> rows = new ArrayList<>(); public final int perPage, pages; final float d, head; final boolean wide;
        public Layout(float w, float h, int count, float d) {
            this.d = d; wide = w / h > 1.5f; float u = Math.min(w / (330 * d), h / ((wide ? 165 : 262) * d)); head = Ink.clamp(wide ? 0 : h * .27f, 0, 150 * d); float foot = Ink.clamp(25 * d * u, 20 * d, 40 * d);
            if (wide) { side.set(0, 0, Math.min(w * .33f, h * .95f), h); list.set(side.right + 9 * d, 7 * d, w - 9 * d, h - foot - 2 * d); } else { side.set(0, 0, w, head); list.set(12 * d, head + 5 * d, w - 12 * d, h - foot - 3 * d); }
            float rh = Ink.clamp(26 * d * u, 22 * d, 46 * d); perPage = Math.max(1, Math.min(10, (int) (list.height() / rh))); rh = list.height() / perPage; pages = Math.max(1, (count + perPage - 1) / perPage); for (int i = 0; i < perPage; i++) rows.add(new RectF(list.left, list.top + i * rh, list.right, list.top + (i + 1) * rh));
            float fy = h - foot, bw = foot * 1.5f; up.set(list.left, fy, list.left + bw, h - 2 * d); down.set(list.left + bw + 4 * d, fy, list.left + 2 * bw + 4 * d, h - 2 * d); close.set(w - foot * 2.6f - 8 * d, fy, w - 8 * d, h - 2 * d);
        }
    }

    public static void draw(Canvas c, float w, float h, Info i, Layout y, float R) {
        RectF r = new RectF(0, 0, w, h); Path p = Ink.rr(r, R); if (i.pal == null) i.pal = Pal.of(i.art, i.seed); c.save(); c.clipPath(p); if (i.hand) hand(c, r, i, y); else print(c, r, i, y); c.restore(); Ink.bevel(c, r, R, .9f * y.d, 0x66FFFFFF, 0x55000000);
    }
    private static boolean mostlyRtl(Info i) { int n = 0; for (Item t : i.items) if (Ink.rtl(t.title)) n++; return i.items.isEmpty() ? Ink.rtl(i.title) : n * 2 >= i.items.size(); }
    private static void put(Canvas c, String s, float l, float r, float y, Paint p, boolean right) { Ink.draw(c, s, right ? r : l, y, p, right ? Paint.Align.RIGHT : Paint.Align.LEFT); }

    // ---- printed card: takes its colours from the cover -------------------------
    private static void print(Canvas c, RectF r, Info i, Layout y) {
        float d = y.d, w = r.width(), h = r.height(); int bg = i.pal.base, ac = i.pal.accent, fg = 0xFFF5F3EC; c.drawRect(r, Ink.fill(bg)); boolean rt = mostlyRtl(i); RectF s = y.side;
        if (y.wide) { RectF a = new RectF(s.left, s.top, s.right, s.top + Math.min(s.width(), h * .64f)); cover(c, a, i, d); float ty = a.bottom + (h - a.bottom) * .42f; Paint p = Ink.text(Fonts.print(1), Math.min(21 * d, (h - a.bottom) * .40f), fg); boolean tr = Ink.rtl(i.title); put(c, Ink.fit(i.title, p, s.width() - 14 * d, 10 * d), s.left + 7 * d, s.right - 7 * d, ty, p, tr); Paint q = Ink.text(Fonts.print(0), Math.min(10.5f * d, (h - a.bottom) * .22f), ac); put(c, Ink.fit(i.artist, q, s.width() - 14 * d, 7 * d), s.left + 7 * d, s.right - 7 * d, ty + (h - a.bottom) * .30f, q, tr); fold(c, s.right + 1.5f * d, 0, s.right + 1.5f * d, h, d, true); }
        else { float a = s.height(); RectF q = rt ? new RectF(w - a, 0, w, a) : new RectF(0, 0, a, a); cover(c, q, i, d); float l = rt ? 12 * d : a + 12 * d, e = rt ? w - a - 12 * d : w - 12 * d; Paint p = Ink.text(Fonts.print(1), a * .36f, fg); String t = Ink.fit(i.title, p, e - l, a * .20f); put(c, t, l, e, a * .42f, p, rt); Paint v = Ink.text(Fonts.print(0), a * .155f, ac); put(c, Ink.fit(i.artist, v, e - l, a * .11f), l, e, a * .64f, v, rt); if (!i.album.isEmpty()) { Paint b = Ink.text(Fonts.print(0), a * .12f, Ink.a(fg, .62f)); put(c, Ink.fit(i.album, b, e - l, a * .09f), l, e, a * .83f, b, rt); } fold(c, 0, s.bottom, w, s.bottom, d, false); }
        rows(c, i, y, rt, fg, ac, bg, false); foot(c, i, y, fg, Ink.a(fg, .16f), false); c.drawRect(r, Ink.tex(Ink.paper(), .5f * d, .8f)); c.drawRect(r, Ink.lin(0, 0, w, h, new int[]{0x22FFFFFF, 0x00FFFFFF, 0x1A000000}, null));
    }
    private static void cover(Canvas c, RectF a, Info i, float d) {
        if (i.art != null) { Rect s = TapeArt.square(i.art); float k = a.height() / a.width(); if (k < 1) { int cut = (int) (s.height() * (1 - k) / 2); s.top += cut; s.bottom -= cut; } c.drawBitmap(i.art, s, a, Ink.fill(0xFF000000)); return; }
        c.drawRect(a, Ink.fill(Ink.mix(i.pal.base, i.pal.accent, .30f))); c.save(); c.clipRect(a); for (int k = 0; k < 7; k++) c.drawCircle(a.left + a.width() * .30f, a.bottom - a.height() * .18f, a.width() * (.14f + k * .145f), Ink.stroke(k % 2 == 0 ? i.pal.accent : Ink.light(i.pal.base, .35f), a.width() * .05f)); c.restore();
    }
    private static void fold(Canvas c, float x0, float y0, float x1, float y1, float d, boolean v) { c.drawLine(x0, y0, x1, y1, Ink.stroke(0x50000000, 1.2f * d)); float o = 1.1f * d; c.drawLine(x0 + (v ? o : 0), y0 + (v ? 0 : o), x1 + (v ? o : 0), y1 + (v ? 0 : o), Ink.stroke(0x38FFFFFF, .9f * d)); }

    private static void rows(Canvas c, Info i, Layout y, boolean rt, int fg, int ac, int bg, boolean hand) {
        float d = y.d; int from = i.page * y.perPage; if (i.items.isEmpty()) { Paint p = Ink.text(hand ? Fonts.marker() : Fonts.print(0), hand ? 16 * d : 12 * d, Ink.a(fg, .8f)); put(c, Ink.fit(i.note, p, y.list.width(), 9 * d), y.list.left, y.list.right, y.list.top + 20 * d, p, Ink.rtl(i.note)); return; }
        for (int k = 0; k < y.perPage && from + k < i.items.size(); k++) { Item t = i.items.get(from + k); RectF r = y.rows.get(k); float s = r.height() * (hand ? .66f : .47f), base = r.centerY() + s * (hand ? .26f : .35f), nw = s * 1.75f, l = rt ? r.left + 2 * d : r.left + nw, e = rt ? r.right - nw : r.right - 2 * d; String no = String.valueOf(from + k + 1); int col = fg;
            if (hand) { if (t.now) { Path m = new Path(); float a = r.top + r.height() * .20f, b = r.bottom - r.height() * .10f; m.moveTo(r.left - 3 * d, a + 2 * d); m.lineTo(r.right + 2 * d, a); m.lineTo(r.right + 4 * d, b - 1 * d); m.lineTo(r.left - 1 * d, b); m.close(); c.drawPath(m, Ink.fill(0x70FF6F91)); } }
            else if (t.now) { c.drawRoundRect(Ink.in(r, -3 * d, 1.5f * d), 2 * d, 2 * d, Ink.fill(ac)); col = Ink.inkOn(ac); } else if (k > 0 && !(from + k > 0 && i.items.get(from + k - 1).now)) c.drawLine(r.left, r.top, r.right, r.top, Ink.stroke(Ink.a(fg, .13f), .7f * d));
            Paint n = Ink.text(hand ? Fonts.marker() : Fonts.print(1), hand ? s * .92f : s * 1.15f, hand ? Ink.a(0xFFC23B3B, .9f) : t.now ? Ink.a(col, .75f) : ac); put(c, hand ? no + "." : no, r.left + 1 * d, r.right - 1 * d, base, n, rt);
            Paint p = Ink.text(hand ? Fonts.marker() : Fonts.print(0), s, col); float tw = e - l, sw = 0; String title = t.title, sub = t.sub; if (!sub.isEmpty()) { Paint q = Ink.text(hand ? Fonts.marker() : Fonts.print(0), s * .78f, Ink.a(col, .62f)); float want = Ink.width(title, p); float room = tw - want - 10 * d; if (room > tw * .22f) { String z = Ink.fit(sub, q, Math.min(room, tw * .48f), s * .7f); put(c, z, l, e, base, q, !rt); sw = Ink.width(z, q) + 10 * d; } }
            put(c, Ink.fit(title, p, tw - sw, s * .8f), l, e, base, p, rt); }
    }
    private static void foot(Canvas c, Info i, Layout y, int fg, int chip, boolean hand) {
        float d = y.d; if (y.pages > 1) { for (int k = 0; k < 2; k++) { RectF b = Ink.in(k == 0 ? y.up : y.down, 0, 2.5f * d); boolean on = k == 0 ? i.page > 0 : i.page < y.pages - 1; c.drawRoundRect(b, b.height() / 2, b.height() / 2, Ink.fill(Ink.a(chip, (chip >>> 24) / 255f * (on ? 1 : .45f)))); float z = b.height() * .20f; Path v = new Path(); float s = k == 0 ? -1 : 1; v.moveTo(b.centerX() - z * 1.4f, b.centerY() - s * z * .7f); v.lineTo(b.centerX(), b.centerY() + s * z * .7f); v.lineTo(b.centerX() + z * 1.4f, b.centerY() - s * z * .7f); c.drawPath(v, Ink.round(Ink.a(fg, on ? .95f : .35f), 1.9f * d)); } }
        RectF b = Ink.in(y.close, 0, 2.5f * d); c.drawRoundRect(b, b.height() / 2, b.height() / 2, Ink.fill(chip)); Paint p = Ink.text(hand ? Fonts.marker() : Fonts.print(0), b.height() * (hand ? .78f : .54f), fg); Ink.draw(c, "לסגור", b.centerX(), b.centerY() + b.height() * (hand ? .22f : .19f), p, Paint.Align.CENTER);
        if (!i.note.isEmpty() && !i.items.isEmpty()) { float l = y.pages > 1 ? y.down.right + 6 * d : y.list.left, e = y.close.left - 6 * d; if (e - l > 50 * d) { Paint q = Ink.text(hand ? Fonts.marker() : Fonts.print(0), b.height() * (hand ? .58f : .42f), Ink.a(fg, .62f)); Ink.draw(c, Ink.fit(i.note, q, e - l, 6.5f * d), (l + e) / 2, b.centerY() + b.height() * .15f, q, Paint.Align.CENTER); } }
    }

    // ---- handwritten card ---------------------------------------------------------
    private static void hand(Canvas c, RectF r, Info i, Layout y) {
        float d = y.d, w = r.width(), h = r.height(); c.drawRect(r, Ink.fill(0xFFF9E98F)); c.drawRect(r, Ink.tex(Ink.paper(), .5f * d, .9f)); int pen = Math.floorMod(i.seed, 3) == 0 ? 0xFF25272E : 0xFF20409A; boolean rt = mostlyRtl(i);
        Paint ln = Ink.stroke(0x665C86B8, .8f * d); for (RectF k : y.rows) c.drawLine(0, k.bottom, w, k.bottom, ln); float rh = y.rows.get(0).height(); for (float z = y.list.top; z > 0; z -= rh) c.drawLine(0, z, w, z, ln); for (float z = y.list.bottom + rh; z < h; z += rh) c.drawLine(0, z, w, z, ln); float mx = rt ? y.list.right - rh * .98f : y.list.left + rh * .98f; if (!y.wide) { c.drawLine(mx, 0, mx, h, Ink.stroke(0x8CD9534F, .9f * d)); } else c.drawLine(y.side.right + 2 * d, 0, y.side.right + 2 * d, h, Ink.stroke(0x8CD9534F, .9f * d));
        RectF s = y.side; float a = y.wide ? Math.min(s.width() * .74f, h * .56f) : s.height() * .78f; float ax = y.wide ? s.centerX() : rt ? 14 * d + a / 2 : w - 14 * d - a / 2, ay = y.wide ? 10 * d + a / 2 : s.height() * .52f; c.save(); c.rotate(rt ? -4 : 4, ax, ay); RectF ph = new RectF(ax - a / 2, ay - a / 2, ax + a / 2, ay + a / 2); Ink.shadow(c, ph, 1, 1 * d, 2 * d, 3 * d, 0x55000000); c.drawRect(ph, Ink.fill(0xFFF4F4F1)); RectF in = Ink.in(ph, a * .05f); if (i.art != null) { ColorMatrix g = new ColorMatrix(); g.setSaturation(0); float[] m = g.getArray(); for (int k = 0; k < 3; k++) { for (int j = 0; j < 3; j++) m[k * 5 + j] *= 1.45f; m[k * 5 + 4] = -38; } Paint ip = Ink.fill(0xFF000000); ip.setColorFilter(new ColorMatrixColorFilter(m)); c.drawBitmap(i.art, TapeArt.square(i.art), in, ip); } else { c.drawRect(in, Ink.fill(0xFFDADAD4)); Stickers.draw(c, 10, in.centerX(), in.centerY(), a * .62f, 0); } Paint tp = Ink.fill(0x96F2EBD2); c.save(); c.rotate(-38, ph.left, ph.top); c.drawRect(ph.left - a * .20f, ph.top - a * .07f, ph.left + a * .20f, ph.top + a * .07f, tp); c.restore(); c.save(); c.rotate(-38, ph.right, ph.bottom); c.drawRect(ph.right - a * .20f, ph.bottom - a * .07f, ph.right + a * .20f, ph.bottom + a * .07f, tp); c.restore(); c.restore();
        boolean tr = Ink.rtl(i.title); if (y.wide) { Paint p = Ink.text(Fonts.marker(), h * .15f, pen); Ink.draw(c, Ink.fit(i.title, p, s.width() - 10 * d, h * .09f), s.centerX(), ph.bottom + h * .18f, p, Paint.Align.CENTER); Paint q = Ink.text(Fonts.marker(), h * .105f, Ink.a(pen, .8f)); Ink.draw(c, Ink.fit(i.artist, q, s.width() - 10 * d, h * .07f), s.centerX(), ph.bottom + h * .30f, q, Paint.Align.CENTER); }
        else { float l = rt ? ph.right + 12 * d : 14 * d + (rt ? 0 : rh * .55f), e = rt ? w - 14 * d - rh * .55f : ph.left - 12 * d, hh = s.height(); Paint p = Ink.text(Fonts.marker(), hh * .36f, pen); String t = Ink.fit(i.title, p, e - l, hh * .22f); float tw = Ink.width(t, p), ty = hh * .47f; put(c, t, l, e, ty, p, rt); Path u = new Path(); float ux = rt ? e - tw : l, uy = ty + hh * .10f; u.moveTo(ux, uy); u.quadTo(ux + tw * .5f, uy + 3.5f * d, ux + tw, uy - 1 * d); c.drawPath(u, Ink.round(0xCCC23B3B, 1.7f * d)); Paint q = Ink.text(Fonts.marker(), hh * .225f, Ink.a(pen, .85f)); put(c, Ink.fit(i.artist, q, e - l, hh * .15f), l, e, hh * .82f, q, rt); }
        rows(c, i, y, rt, pen, 0, 0, true); foot(c, i, y, pen, 0x2220409A, true);
    }
}

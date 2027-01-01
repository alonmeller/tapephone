package com.alonmeller.tapephone.draw;

import android.graphics.*;
import java.util.Random;

/** Draws one cassette. Everything inside is measured in millimetres of a real shell (100.4 x 63.8). */
public final class TapeArt {
    private TapeArt() {}
    public static final float W = 100.4f, H = 63.8f, HY = 29.8f, LX = 28.95f, RX = 71.45f, HUB = 5.5f, BIG = 10.6f;
    private static final float R0 = 11.2f, R1 = 22.6f;

    /** What is written on the label. */
    public static final class Label {
        public String title = "", artist = ""; public int mode = 0; public Bitmap art; public int seed; public boolean artSticker;
        public static final int AUTO = 0, MARKER = 1, PRINT = 2;
    }

    /** Radius of the tape wound on the left / right reel, in mm, for a song position 0..1. */
    public static float pack(boolean left, float pos) { float p = Ink.clamp(left ? 1 - pos : pos, 0, 1); p = .06f + p * .94f; return (float) Math.sqrt(R0 * R0 + (R1 * R1 - R0 * R0) * p); }
    public static boolean bigHub(Tapes.Style s) { return s.clear > 0 && s.clear < .6f; }
    public static float hubRadius(Tapes.Style s) { return bigHub(s) ? BIG : HUB; }

    public static void draw(Canvas c, RectF r, Tapes.Style s, Label lb, float pos, boolean hubs) {
        float k = r.width() / W; c.save(); c.translate(r.left, r.top); c.scale(k, k);
        RectF body = new RectF(0, 0, W, H); Path shell = Ink.rr(body, 2.8f); boolean clear = s.clear > 0;
        Ink.shadow(c, Ink.in(body, .6f), 2.8f, .5f, 1.3f, 1.7f, 0xA0000000);

        if (clear) { c.save(); c.clipPath(shell); insides(c, s, pos); c.restore(); }
        int top = Ink.light(s.shell, .16f), mid = s.shell, bot = Ink.dark(s.shell, .17f); float al = clear ? s.clear : 1;
        c.drawPath(shell, Ink.vert(0, H, Ink.a(top, al), Ink.a(mid, al), Ink.a(bot, Math.min(1, al * 1.15f))));
        c.save(); c.clipPath(shell); c.drawRect(body, Ink.tex(Ink.grain(), .11f, clear ? .12f : .42f)); c.restore();
        // moulded edge and groove
        Ink.bevel(c, body, 2.8f, .62f, 0x88FFFFFF, 0x88000000);
        RectF g = Ink.in(body, 1.75f); Paint gp = Ink.stroke(0x38000000, .28f); c.drawRoundRect(g, 1.8f, 1.8f, gp); gp.setColor(0x26FFFFFF); c.drawRoundRect(Ink.off(g, .26f, .26f), 1.8f, 1.8f, gp);
        if (clear) for (int i = 0; i < 7; i++) { Paint p = Ink.stroke(0x1AFFFFFF, .5f); c.drawLine(3.5f, 49.6f + i * 1.9f, 19.5f - i * .5f, 49.6f + i * 1.9f, p); c.drawLine(W - 3.5f, 49.6f + i * 1.9f, W - 19.5f + i * .5f, 49.6f + i * 1.9f, p); }

        foot(c, s, clear);
        screw(c, 3.9f, 3.9f, s.shell, 18); screw(c, W - 3.9f, 3.9f, s.shell, 61); screw(c, 3.9f, H - 3.9f, s.shell, 40); screw(c, W - 3.9f, H - 3.9f, s.shell, 5); screw(c, W / 2, 54.1f, s.shell, 77);
        label(c, s, lb, pos, clear);
        if (hubs) { tinted(c, LX, HY, hubRadius(s), s.hub, 8); tinted(c, RX, HY, hubRadius(s), s.hub, 31); }

        // broad sheen across the plastic
        c.save(); c.clipPath(shell); Path sh = new Path(); sh.moveTo(-4, -2); sh.lineTo(40, -2); sh.lineTo(8, H + 2); sh.lineTo(-20, H + 2); sh.close();
        c.drawPath(sh, Ink.lin(-4, 0, 30, 22, new int[]{0x1EFFFFFF, 0x05FFFFFF}, null)); c.restore();
        c.restore();
    }

    // ---- shell details ---------------------------------------------------
    private static void foot(Canvas c, Tapes.Style s, boolean clear) {
        Path p = new Path(); p.moveTo(21.8f, H); p.lineTo(25.7f, 51.3f); p.quadTo(26.1f, 50.1f, 27.4f, 50.1f); p.lineTo(W - 27.4f, 50.1f); p.quadTo(W - 26.1f, 50.1f, W - 25.7f, 51.3f); p.lineTo(W - 21.8f, H); p.close();
        float al = clear ? Math.max(.10f, s.clear * .45f) : 1;
        c.drawPath(p, Ink.blur(0x50000000, .7f)); c.drawPath(p, Ink.vert(50, H, Ink.a(Ink.light(s.shell, .15f), al), Ink.a(Ink.dark(s.shell, .05f), al)));
        Paint e = Ink.stroke(0x5CFFFFFF, .34f); c.save(); c.clipRect(0, 49.6f, W, H - .3f); c.drawPath(p, e); c.restore();
        hole(c, 36.4f, 57.9f, 2.0f, s.shell); hole(c, W - 36.4f, 57.9f, 2.0f, s.shell); hole(c, 44.1f, 59.4f, 1.25f, s.shell); hole(c, W - 44.1f, 59.4f, 1.25f, s.shell);
    }
    private static void hole(Canvas c, float x, float y, float r, int shell) {
        c.drawCircle(x, y, r + .45f, Ink.lin(x - r, y - r, x + r, y + r, new int[]{0x66000000, 0x55FFFFFF}, null)); c.drawCircle(x, y, r, Ink.fill(0xFF0B0B0D)); c.drawCircle(x + .25f, y + .4f, r * .72f, Ink.fill(0xFF1D1E22));
    }
    private static void screw(Canvas c, float x, float y, int shell, float ang) {
        c.drawCircle(x, y, 2.0f, Ink.lin(x - 2, y - 2, x + 2, y + 2, new int[]{0x70000000, 0x30FFFFFF}, null));
        c.drawCircle(x, y, 1.55f, Ink.lin(x - 1.5f, y - 1.5f, x + 1.5f, y + 1.5f, new int[]{0xFFD9DCE0, 0xFF868B92}, null));
        c.save(); c.rotate(ang, x, y); Paint p = Ink.round(0xFF3E4248, .42f); c.drawLine(x - .95f, y, x + .95f, y, p); c.drawLine(x, y - .95f, x, y + .95f, p); c.restore();
    }

    /** What you see through a transparent shell. */
    private static void insides(Canvas c, Tapes.Style s, float pos) {
        float rl = pack(true, pos), rr = pack(false, pos);
        c.drawRect(0, 0, W, H, Ink.fill(0x14FFFFFF));
        // guide rollers and the tape run
        Paint t = Ink.round(0xFF4A3022, .55f); float ry = 54.6f, lx = 9.2f, rx = W - 9.2f;
        Path run = new Path(); run.moveTo(LX - rl * .985f, HY + rl * .17f); run.lineTo(lx - 2.6f, ry); run.quadTo(lx - 2.2f, ry + 4.2f, lx + 2.5f, 61.2f); run.lineTo(rx - 2.5f, 61.2f); run.quadTo(rx + 2.2f, ry + 4.2f, rx + 2.6f, ry); run.lineTo(RX + rr * .985f, HY + rr * .17f); c.drawPath(run, t);
        for (float x : new float[]{lx, rx}) { c.drawCircle(x, ry, 3.0f, Ink.lin(x - 3, ry - 3, x + 3, ry + 3, new int[]{0xFFF4F4F0, 0xFFB9BDC0}, null)); c.drawCircle(x, ry, 1.0f, Ink.fill(0xFF6E747A)); }
        c.drawRoundRect(46, 57.6f, 54.4f, 59.1f, .4f, .4f, Ink.fill(0xFFC07A3C)); c.drawRoundRect(48, 58.6f, 52.4f, 60.9f, .4f, .4f, Ink.fill(0xFFE6DCC6));
        for (int i = 0; i < 2; i++) { float x = i == 0 ? LX : RX, r = i == 0 ? rl : rr; wound(c, x, HY, r); core(c, x, HY, s.hub); }
    }
    private static void wound(Canvas c, float x, float y, float r) {
        c.drawCircle(x + .3f, y + .7f, r + .2f, Ink.blur(0x80000000, 1.1f));
        c.drawCircle(x, y, r, Ink.rad(x, y, r, new int[]{0xFF35221A, 0xFF4B3226, 0xFF3A271E, 0xFF523729, 0xFF3C2920}, new float[]{0, .55f, .68f, .84f, 1}));
        Paint p = Ink.stroke(0x22000000, .16f); for (float q = R0; q < r; q += 1.15f) { p.setColor(((int) (q * 7) % 3 == 0) ? 0x30FFFFFF : 0x2A000000); c.drawCircle(x, y, q, p); }
        Paint sh = Ink.fill(0xFF000000); sh.setShader(new SweepGradient(x, y, new int[]{0x00FFFFFF, 0x2CFFFFFF, 0x00FFFFFF, 0x00FFFFFF, 0x24FFFFFF, 0x00FFFFFF, 0x00FFFFFF}, new float[]{0, .08f, .17f, .5f, .60f, .69f, 1})); c.drawCircle(x, y, r, sh);
    }
    private static void core(Canvas c, float x, float y, int col) {
        c.drawCircle(x, y, R0, Ink.lin(x - R0, y - R0, x + R0, y + R0, new int[]{Ink.light(col, .25f), Ink.dark(col, .18f)}, null)); c.drawCircle(x, y, R0, Ink.stroke(0x44000000, .3f));
    }

    public static void tinted(Canvas c, float x, float y, float r, int col, float ang) { Paint p = new Paint(); p.setColorFilter(new PorterDuffColorFilter(col, PorterDuff.Mode.MULTIPLY)); c.saveLayer(new RectF(x - r - 1, y - r - 1, x + r + 1, y + r + 1), p); hub(c, x, y, r, 0xFFFFFFFF, ang); c.restore(); }
    /** The turning part: a ring with six teeth, or the whole reel when the shell is clear. */
    public static void hub(Canvas c, float x, float y, float r, int col, float ang) {
        c.save(); c.translate(x, y); c.rotate(ang); boolean big = r > 8; float in = HUB * (r / (big ? BIG : HUB));
        if (big) {
            c.drawCircle(0, 0, r, Ink.rad(0, 0, r, new int[]{Ink.light(col, .1f), col, Ink.dark(col, .10f)}, new float[]{0, .85f, 1}));
            for (int i = 0; i < 3; i++) { c.save(); c.rotate(i * 120); Path w = new Path(); w.addArc(new RectF(-r * .88f, -r * .88f, r * .88f, r * .88f), -35, 70); w.arcTo(new RectF(-r * .64f, -r * .64f, r * .64f, r * .64f), 35, -70); w.close(); c.drawPath(w, Ink.fill(Ink.dark(col, .42f))); c.drawPath(w, Ink.stroke(0x40000000, .3f)); c.restore(); }
            Path notch = new Path(); notch.moveTo(-1.1f, -r); notch.lineTo(1.1f, -r); notch.lineTo(.8f, -r + 1.5f); notch.lineTo(-.8f, -r + 1.5f); notch.close(); c.save(); c.rotate(60); c.drawPath(notch, Ink.fill(Ink.dark(col, .55f))); c.restore();
            c.drawCircle(0, 0, in + .5f, Ink.fill(Ink.dark(col, .25f)));
        }
        c.drawCircle(0, 0, in, Ink.fill(col)); float ho = in * .74f; c.drawCircle(0, 0, ho, Ink.fill(0xFF101114));
        // drive spindle of the player
        c.drawCircle(0, 0, in * .40f, Ink.fill(0xFF6B7076)); for (int i = 0; i < 3; i++) { c.save(); c.rotate(i * 120 + 30); c.drawRoundRect(-in * .10f, -in * .60f, in * .10f, 0, in * .08f, in * .08f, Ink.fill(0xFF8D9299)); c.restore(); }
        c.drawCircle(0, 0, in * .25f, Ink.fill(0xFFB7BBC0)); c.drawCircle(0, 0, in * .10f, Ink.fill(0xFF55595F));
        for (int i = 0; i < 6; i++) { c.save(); c.rotate(i * 60); Path t = new Path(); t.moveTo(-in * .135f, -in * .80f); t.lineTo(in * .135f, -in * .80f); t.lineTo(in * .105f, -in * .50f); t.lineTo(-in * .105f, -in * .50f); t.close(); c.drawPath(t, Ink.fill(col)); c.restore(); }
        c.drawCircle(0, 0, in, Ink.stroke(0x55000000, .25f)); c.restore();
    }

    // ---- label -----------------------------------------------------------
    private static RectF labelRect(Tapes.Style s) { switch (s.shape) { case Tapes.HALF: return new RectF(6.2f, 4.4f, W - 6.2f, 19.4f); case Tapes.STRIP: return new RectF(8.5f, 5.0f, W - 8.5f, 16.8f); case Tapes.TAPED: return new RectF(7.5f, 5.2f, W - 8.6f, 18.2f); default: return new RectF(6.0f, 4.3f, W - 6.0f, 47.8f); } }

    private static void label(Canvas c, Tapes.Style s, Label lb, float pos, boolean clear) {
        RectF r = labelRect(s); Path p; int seed = lb == null ? 0 : lb.seed;
        if (s.shape == Tapes.TAPED) { p = torn(r, seed); c.save(); c.rotate(-.9f, W / 2, 12); }
        else { p = Ink.rr(r, s.shape == Tapes.FULL ? 2.1f : 1.3f); c.save(); }
        c.drawPath(p, Ink.blur(0x55000000, .5f));
        c.save(); c.clipPath(p); pattern(c, r, s, seed); c.drawRect(r, Ink.tex(Ink.paper(), .13f, .55f)); c.restore();
        if (s.shape != Tapes.TAPED) { c.drawPath(p, Ink.stroke(0x30000000, .22f)); }
        c.restore();
        if (s.shape == Tapes.FULL) centre(c, s, pos, false);
        writing(c, r, s, lb);
    }

    private static Path torn(RectF r, int seed) {
        Path p = new Path(); Random q = new Random(seed + 3); int n = 9; p.moveTo(r.left, r.top); p.lineTo(r.right, r.top + .2f);
        for (int i = 1; i <= n; i++) p.lineTo(r.right - q.nextFloat() * 1.1f + (i % 2) * .7f, r.top + r.height() * i / n); p.lineTo(r.left + .4f, r.bottom + .2f);
        for (int i = n - 1; i >= 0; i--) p.lineTo(r.left + q.nextFloat() * 1.1f - (i % 2) * .7f, r.top + r.height() * i / n); p.close(); return p;
    }

    /** The opening in the label with the reels and the little window. */
    private static void centre(Canvas c, Tapes.Style s, float pos, boolean clear) {
        float rl = pack(true, pos), rr = pack(false, pos); RectF pill = new RectF(20.4f, 21.2f, W - 20.4f, 38.4f); Path pp = Ink.rr(pill, 8.6f);
        if (!clear) {
            c.drawPath(pp, Ink.vert(21, 38.4f, Ink.dark(s.shell, .10f), Ink.light(s.shell, .07f))); c.save(); c.clipPath(pp); c.drawRect(pill, Ink.tex(Ink.grain(), .11f, .42f)); c.restore();
            Ink.inner(c, pp, pill, .2f, .7f, .8f, 0x90000000); c.drawPath(pp, Ink.stroke(0x38FFFFFF, .25f));
        } else c.drawPath(pp, Ink.stroke(0x40FFFFFF, .3f));
        RectF w; float q; if (s.window == Tapes.WIDE) { w = new RectF(36.0f, 23.4f, W - 36.0f, 36.2f); q = 1.4f; } else if (s.window == Tapes.SLOT) { w = Ink.in(pill, 1.5f); q = 7.1f; } else { w = new RectF(37.6f, 24.6f, W - 37.6f, 35.0f); q = 1.0f; }
        Path wp = Ink.rr(w, q);
        if (!clear) {
            c.save(); c.clipPath(wp); c.drawRect(w, Ink.vert(w.top, w.bottom, 0xFF241C18, 0xFF3B322C)); c.drawRect(w, Ink.fill(0x22D8D2C4)); wound(c, LX, HY, rl); wound(c, RX, HY, rr);
            if (s.window == Tapes.SLOT) { core(c, LX, HY, s.hub); core(c, RX, HY, s.hub); }
            Path gl = new Path(); gl.moveTo(w.left, w.top); gl.lineTo(w.left + w.width() * .55f, w.top); gl.lineTo(w.left + w.width() * .32f, w.bottom); gl.lineTo(w.left, w.bottom); gl.close(); c.drawPath(gl, Ink.lin(w.left, w.top, w.left + w.width() * .5f, w.bottom, new int[]{0x3CFFFFFF, 0x0AFFFFFF}, null)); c.restore();
            Ink.inner(c, wp, w, .15f, .5f, .6f, 0xB0000000); c.drawPath(wp, Ink.stroke(0x4CFFFFFF, .22f));
        }
        // scale under the window
        int tk = Ink.a(Ink.inkOn(clear ? 0xFF404040 : s.shell), .55f); Paint t = Ink.stroke(tk, .22f); if (s.window != Tapes.SLOT) for (int i = 0; i <= 10; i++) { float x = w.left + 1.2f + (w.width() - 2.4f) * i / 10f; float yy = w.bottom + .55f; if (yy < pill.bottom - .8f) c.drawLine(x, yy, x, yy + (i % 5 == 0 ? 1.2f : .7f), t); }
        for (float x : new float[]{LX, RX}) { c.drawCircle(x, HY, HUB + .95f, Ink.lin(x - 6, HY - 6, x + 6, HY + 6, new int[]{0x80000000, 0x50FFFFFF}, null)); c.drawCircle(x, HY, HUB + .5f, Ink.fill(Ink.dark(s.shell, .5f))); }
    }

    private static void writing(Canvas c, RectF r, Tapes.Style s, Label lb) {
        if (lb == null) return; boolean full = s.shape == Tapes.FULL;
        int mode = lb.mode == Label.AUTO ? ((lb.seed & 1) == 0 || s.shape == Tapes.TAPED || s.pattern == Tapes.LINED || s.pattern == Tapes.GRID ? Label.MARKER : Label.PRINT) : lb.mode;
        float l = r.left + (full ? 9.6f : 3.2f), rt = r.right - 3.2f, bh = full ? 15.2f : s.shape == Tapes.HALF ? 10.8f : s.shape == Tapes.STRIP ? 10.3f : 13f, top = r.top, z = Math.min(1, bh / 14f);
        boolean darkBand = Ink.luma(full ? s.band : s.l1) < .5f; String title = lb.title == null ? "" : lb.title, artist = lb.artist == null ? "" : lb.artist; boolean one = artist.isEmpty() || title.isEmpty(); if (title.isEmpty()) title = artist;
        if (lb.artSticker && lb.art != null) { float d = bh * .86f; RectF a = new RectF(r.right - d - 2.4f, top + bh * .09f, r.right - 2.4f, top + bh * .09f + d); artSticker(c, a, lb.art, 2.5f); rt = a.left - 1.6f; }
        if (mode == Label.MARKER) {
            int[] inks = darkBand ? new int[]{0xFFF6F4EA, 0xFFFFE08A, 0xFFBDE7FF} : new int[]{0xFF1E2230, 0xFF1F3C96, 0xFF24262B, 0xFFB0202A, 0xFF1B5A3C}; int col = inks[Math.floorMod(lb.seed / 3, inks.length)];
            Typeface f = Fonts.marker(); float tilt = ((Math.floorMod(lb.seed, 7)) - 3) * .28f; c.save(); c.rotate(tilt, (l + rt) / 2, top + bh / 2);
            Paint p = Ink.text(f, (one ? 9.4f : 8.0f) * z, Ink.a(col, .93f)); String t = Ink.fit(title, p, rt - l, 5.2f * z); Ink.line(c, t, l, rt, top + bh * (one ? .69f : s.shape == Tapes.TAPED ? .50f : .54f), p);
            if (!one) { Paint q = Ink.text(f, 5.5f * z, Ink.a(col, .86f)); Ink.line(c, Ink.fit(artist, q, rt - l, 4.0f * z), l, rt, top + bh * (s.shape == Tapes.TAPED ? .83f : .90f), q); } c.restore();
        } else {
            int col = darkBand ? s.ink : full ? Ink.inkOn(s.band) : s.ink; Typeface f = Fonts.print(s.font); float bs = (s.font == 1 ? 8.6f : 6.6f) * z;
            Paint p = Ink.text(f, one ? bs * 1.15f : bs, col); String t = Ink.fit(title, p, rt - l, 4.2f * z); Ink.line(c, t, l, rt, top + bh * (one ? .66f : .50f), p);
            if (!one) { Paint q = Ink.text(Fonts.print(0), 4.1f * z, Ink.a(col, .82f)); Ink.line(c, Ink.fit(artist, q, rt - l, 3.3f * z), l, rt, top + bh * .84f, q); }
        }
    }
    static void artSticker(Canvas c, RectF a, Bitmap art, float rot) {
        c.save(); c.rotate(rot, a.centerX(), a.centerY()); Ink.shadow(c, a, .8f, .2f, .5f, .7f, 0x70000000); c.drawRoundRect(a, .8f, .8f, Ink.fill(0xFFFBFBF8)); RectF i = Ink.in(a, a.width() * .055f); c.drawBitmap(art, square(art), i, Ink.fill(0xFF000000)); c.drawRect(i, Ink.lin(i.left, i.top, i.right, i.bottom, new int[]{0x40FFFFFF, 0x00FFFFFF, 0x14000000}, null)); c.restore();
    }
    static Rect square(Bitmap b) { int w = b.getWidth(), h = b.getHeight(), d = Math.min(w, h); return new Rect((w - d) / 2, (h - d) / 2, (w + d) / 2, (h + d) / 2); }

    // ---- label designs -----------------------------------------------------
    private static void rect(Canvas c, float l, float t, float r, float b, int col) { c.drawRect(l, t, r, b, Ink.fill(col)); }

    private static void pattern(Canvas c, RectF r, Tapes.Style s, int seed) {
        float L = r.left, T = r.top, R = r.right, B = r.bottom, w = r.width(), h = r.height(), by = T + 15.2f; Random q = new Random(91); rect(c, L, T, R, B, s.l1); int pr = s.shape == Tapes.FULL ? s.ink : s.l4; boolean side = s.shape == Tapes.FULL;
        switch (s.pattern) {
            case Tapes.LINED: { rect(c, L, by, R, by + 1.5f, s.l2); rect(c, L, B - 6.4f, R, B, s.l2); Paint p = Ink.stroke(Ink.a(s.l3, .75f), .22f); c.drawLine(L + 9, T + 9.1f, R - 2.5f, T + 9.1f, p); c.drawLine(L + 9, T + 14.2f, R - 2.5f, T + 14.2f, p); small(c, "הקלטה ביתית", R - 3, B - 2.1f, 3.3f, 0xFFFFFFFF, true); small(c, "60 דקות", L + 3, B - 2.1f, 3.3f, 0xFFFFFFFF, false); break; }
            case Tapes.SUNSET: { int[] cs = {0xFFF6C95A, s.l2, 0xFFEB8A35, s.l3, 0xFFBE4448, s.l4}; float y = by, st = (B - by) / cs.length; for (int i = 0; i < cs.length; i++) rect(c, L, y + i * st, R, y + (i + 1) * st + .1f, cs[i]); c.save(); c.clipRect(L, by, R, B); c.drawCircle(W - 17, by + 1.5f, 8.5f, Ink.fill(Ink.a(0xFFFFF0C8, .95f))); c.restore(); rect(c, L, by - .1f, R, by + .45f, s.ink); break; }
            case Tapes.NUMERAL: { rect(c, L, by, R, B, s.l2); Path d = new Path(); d.moveTo(L + 40, B); d.lineTo(L + 62, by); d.lineTo(R, by); d.lineTo(R, B); d.close(); c.drawPath(d, Ink.fill(s.l3)); Paint p = Ink.text(Fonts.print(1), 25, 0xFFF6F4EE); Ink.draw(c, s.tag, L + 1.6f, B - 1.2f, p, Paint.Align.LEFT); Ink.draw(c, "דקות", R - 3, B - 2.6f, Ink.text(Fonts.print(1), 6.5f, s.l4), Paint.Align.RIGHT); break; }
            case Tapes.FOIL: { c.drawRect(r, Ink.lin(L, T, R, B, new int[]{s.l2, s.l3, s.l1, s.l2, s.l1, s.l3, s.l2}, new float[]{0, .17f, .32f, .5f, .66f, .8f, 1})); c.drawRect(r, Ink.tex(Ink.brush(), .10f, .12f, .55f, BlendMode.OVERLAY)); rect(c, L, by, R, by + .5f, s.ink); rect(c, L, B - 7.4f, R, B, s.ink); small(c, "סטריאו", R - 3, B - 2.5f, 3.6f, s.l3, true); small(c, s.tag, L + 3, B - 2.1f, 5f, s.l3, false); break; }
            case Tapes.WAVES: { int[] cs = {s.l3, s.l2, Ink.mix(s.l2, s.l4, .5f), s.l4}; for (int i = 0; i < 4; i++) { Path p = new Path(); float y = by + 3 + i * 7.2f; p.moveTo(L - 2, y); float a = 3.1f - i * .2f; for (float x = L - 2; x < R + 12; x += 12) { p.cubicTo(x + 3, y - a * 1.6f, x + 7.5f, y - a * 1.5f, x + 6.5f, y + .2f); p.quadTo(x + 9, y + a * .8f, x + 12, y); } p.lineTo(R + 12, B + 2); p.lineTo(L - 2, B + 2); p.close(); c.drawPath(p, Ink.fill(cs[i])); c.drawPath(p, Ink.stroke(0x66FFFFFF, .35f)); } break; }
            case Tapes.CHECK: { float d = 4.05f; for (int j = 0; j < 9; j++) for (int i = 0; i < 24; i++) if (((i + j) & 1) == 0) rect(c, L + i * d, by + j * d, L + i * d + d, by + j * d + d, s.l2); rect(c, L, by - .2f, R, by + 1.1f, s.l3); break; }
            case Tapes.CONFETTI: { int[] cs = {s.l2, s.l3, s.l4, 0xFF37A98F}; for (int i = 0; i < 46; i++) { float x = L + q.nextFloat() * w, y = by + 1 + q.nextFloat() * (B - by); c.save(); c.rotate(q.nextInt(360), x, y); Paint f = Ink.fill(cs[i % 4]); switch (i % 5) { case 0: c.drawCircle(x, y, 1.5f, f); break; case 1: c.drawRect(x - 2.4f, y - .7f, x + 2.4f, y + .7f, f); break; case 2: { Path t = new Path(); t.moveTo(x, y - 2); t.lineTo(x + 1.9f, y + 1.3f); t.lineTo(x - 1.9f, y + 1.3f); t.close(); c.drawPath(t, f); break; } case 3: { Path z = new Path(); z.moveTo(x - 3.3f, y); z.lineTo(x - 1.6f, y - 1.6f); z.lineTo(x, y); z.lineTo(x + 1.6f, y - 1.6f); z.lineTo(x + 3.3f, y); c.drawPath(z, Ink.round(cs[i % 4], .8f)); break; } default: c.drawArc(new RectF(x - 2, y - 2, x + 2, y + 2), 0, 180, false, Ink.round(cs[i % 4], .8f)); } c.restore(); } break; }
            case Tapes.SPACE: { c.drawRect(r, Ink.lin(L, T, R, B, new int[]{s.l1, 0xFF232A63, 0xFF3A2468, s.l1}, null)); for (int i = 0; i < 120; i++) c.drawCircle(L + q.nextFloat() * w, T + q.nextFloat() * h, .10f + q.nextFloat() * .28f, Ink.fill(Ink.a(0xFFFFFFFF, .35f + q.nextFloat() * .6f))); float px = R - 13, py = B - 3; c.drawCircle(px, py, 9.5f, Ink.lin(px - 8, py - 8, px + 6, py + 6, new int[]{s.l3, 0xFF9C3F62}, null)); c.save(); c.rotate(-18, px, py); c.drawOval(new RectF(px - 16, py - 3.4f, px + 16, py + 3.4f), Ink.stroke(Ink.a(0xFFF8D9B0, .9f), .8f)); c.restore(); c.drawCircle(L + 9, B - 8, 2.5f, Ink.fill(s.l2)); break; }
            case Tapes.GRID: { Paint p = Ink.stroke(Ink.a(s.l2, .8f), .16f); for (float x = L + 2; x < R; x += 3) c.drawLine(x, T, x, B, p); for (float y = T + 2.1f; y < B; y += 3) c.drawLine(L, y, R, y, p); c.drawLine(L + 8.4f, T, L + 8.4f, B, Ink.stroke(s.l3, .3f)); for (int i = 0; i < 3; i++) c.drawCircle(L + 4, T + 7 + i * 15, 1.3f, Ink.fill(0xFFBDB9AC)); Paint d = Ink.round(Ink.a(s.ink, .7f), .4f); Path z = new Path(); float x = R - 15, y = B - 4.6f; z.moveTo(x, y); for (int i = 0; i < 5; i++) { z.quadTo(x + 1, y - 2.6f, x + 2, y); z.quadTo(x + 1.2f, y + 1.8f, x + 2, y); x += 2; } c.drawPath(z, d); break; }
            case Tapes.DENIM: { Paint p = Ink.stroke(0x2EFFFFFF, .18f), p2 = Ink.stroke(0x38000E26, .2f); for (float x = L - h; x < R; x += .62f) { c.drawLine(x, B, x + h, T, ((int) (x * 3) & 1) == 0 ? p : p2); } c.drawRect(r, Ink.rad(W / 2, B, 46, new int[]{0x34FFFFFF, 0x00FFFFFF}, null)); Paint st = Ink.round(s.l2, .5f); st.setPathEffect(new DashPathEffect(new float[]{1.7f, 1.05f}, 0)); c.drawRoundRect(Ink.in(r, 1.4f), 1.2f, 1.2f, st); RectF bl = new RectF(L + 7.8f, T + 2.2f, R - 2.4f, by - .6f); c.drawRoundRect(bl, .8f, .8f, Ink.blur(0x60000000, .5f)); c.drawRoundRect(bl, .8f, .8f, Ink.fill(s.band)); break; }
            case Tapes.HEARTS: { for (int i = 0; i < 9; i++) Stickers.heart(c, L + 6 + i * 10.4f, B - 2.2f, 2.1f, i % 2 == 0 ? s.l2 : s.l3); break; }
            case Tapes.BLOCKS: { rect(c, L, by, R, B, s.l2); rect(c, L, by, L + 15, B, s.l3); rect(c, R - 11, by, R, B, s.l4); c.drawCircle(R - 11, B, 10, Ink.fill(s.l3)); rect(c, L, by - .1f, R, by + .5f, s.l3); break; }
            case Tapes.MELON: { c.drawRect(r, Ink.vert(by, B, 0xFFF5666B, 0xFFE8404D)); rect(c, L, B - 6, R, B, 0xFFF9F1DD); rect(c, L, B - 4.3f, R, B, s.l3); rect(c, L, B - 2.7f, R, B, s.l2); for (int i = 0; i < 26; i++) { float x = L + 3 + q.nextFloat() * (w - 6), y = by + 2.5f + q.nextFloat() * (B - by - 11); c.save(); c.rotate(q.nextInt(60) - 30, x, y); c.drawOval(new RectF(x - .62f, y - 1.05f, x + .62f, y + 1.05f), Ink.fill(0xFF2A1715)); c.drawOval(new RectF(x - .35f, y - .75f, x - .05f, y - .1f), Ink.fill(0x66FFFFFF)); c.restore(); } rect(c, L, T, R, by, s.band); break; }
            case Tapes.LEOPARD: { for (int j = 0; j < 7; j++) for (int i = 0; i < 17; i++) { float x = L + i * 5.6f + (j % 2) * 2.8f + q.nextFloat() * 1.4f, y = by + 2 + j * 4.5f + q.nextFloat() * 1.3f, a = 1.2f + q.nextFloat() * .6f; c.drawOval(new RectF(x - a, y - a * .8f, x + a, y + a * .8f), Ink.fill(s.l3)); Paint p = Ink.round(s.l2, .85f); int g = q.nextInt(360); RectF o = new RectF(x - a * 1.25f, y - a * 1.05f, x + a * 1.25f, y + a * 1.05f); c.drawArc(o, g, 92, false, p); c.drawArc(o, g + 130, 75, false, p); c.drawArc(o, g + 235, 70, false, p); } rect(c, L, T, R, by, s.band); rect(c, L, by - .2f, R, by + .5f, s.l2); break; }
            case Tapes.ARCS: { int[] cs = {s.l2, 0xFFEE8434, s.l3, 0xFF7BB36B, s.l4}; c.save(); c.clipRect(L, by, R, B); for (int k = 0; k < 2; k++) { float x = k == 0 ? L + 4 : R - 4, y = B + 1; for (int i = 0; i < 5; i++) c.drawCircle(x, y, 31 - i * 4.1f, Ink.stroke(cs[i], 3.1f)); } c.restore(); break; }
            case Tapes.NEON: { c.drawRect(r, Ink.vert(T, B, 0xFF120C22, 0xFF2A1248)); float hz = B - 12; float sx = R - 16; c.save(); c.clipRect(L, T, R, hz); c.drawCircle(sx, hz, 11, Ink.vert(hz - 11, hz, s.l4, s.l2)); for (int i = 0; i < 4; i++) rect(c, sx - 12, hz - 1.6f - i * 2.3f, sx + 12, hz - 1.6f - i * 2.3f + 1.05f - i * .16f, 0xFF24103F); c.restore(); Paint p = Ink.stroke(s.l3, .3f), g = Ink.stroke(Ink.a(s.l3, .5f), 1.1f); g.setMaskFilter(new BlurMaskFilter(.8f, BlurMaskFilter.Blur.NORMAL)); for (int i = 0; i < 5; i++) { float y = hz + i * i * .72f; c.drawLine(L, y, R, y, g); c.drawLine(L, y, R, y, p); } for (int i = -9; i <= 9; i++) { c.drawLine(W / 2 + i * 5, hz, W / 2 + i * 17, B + 2, p); } break; }
            case Tapes.KRAFT: { for (int i = 0; i < 90; i++) { float x = L + q.nextFloat() * w, y = T + q.nextFloat() * h; c.save(); c.rotate(q.nextInt(180), x, y); c.drawLine(x, y, x + .8f + q.nextFloat() * 1.5f, y, Ink.stroke(Ink.a(i % 3 == 0 ? 0xFFF0D9B4 : s.l3, .35f), .16f)); c.restore(); } Paint p = Ink.stroke(Ink.a(s.l3, .8f), .35f); c.drawRoundRect(Ink.in(r, 1.3f), 1, 1, p); c.save(); c.rotate(-12, R - 14, B - 7.5f); RectF o = new RectF(R - 23.5f, B - 12, R - 4.5f, B - 3.2f); Paint st = Ink.stroke(0xA0A3302A, .7f); c.drawRoundRect(o, 1, 1, st); Paint x = Ink.text(Fonts.print(0), 4.6f, 0xA8A3302A); Ink.draw(c, "מאסטר", o.centerX(), o.centerY() + 1.7f, x, Paint.Align.CENTER); c.restore(); break; }
            case Tapes.PALMS: { c.drawRect(new RectF(L, by, R, B), Ink.vert(by, B, 0xFFFFD9A8, s.l3)); c.drawCircle(W / 2, B + 1, 9, Ink.fill(0xFFFFF0C9)); palm(c, L + 9, B + 2, 21, 7, s.l2); palm(c, L + 20, B + 3, 15, -6, s.l2); palm(c, R - 9, B + 2, 22, -7, s.l2); palm(c, R - 21, B + 3, 14, 6, s.l2); rect(c, L, by - .1f, R, by + .5f, s.l2); break; }
            case Tapes.GLOW: { Paint p = Ink.stroke(s.l2, .35f); for (int i = 0; i < 9; i++) { c.drawCircle(W / 2, B + 6, 10 + i * 4.6f, p); } rect(c, L, T, R, by, s.band); rect(c, L, by - .1f, R, by + .5f, s.l2); small(c, "זוהר", R - 3, B - 2.4f, 5f, s.l2, true); break; }
            case Tapes.RAYS: { c.save(); c.clipRect(L, by, R, B); for (int i = 0; i < 18; i++) { Path p = new Path(); double a0 = Math.PI + i * Math.PI / 18, a1 = a0 + Math.PI / 18; p.moveTo(W / 2, B + 2); p.lineTo((float) (W / 2 + 70 * Math.cos(a0)), (float) (B + 2 + 70 * Math.sin(a0))); p.lineTo((float) (W / 2 + 70 * Math.cos(a1)), (float) (B + 2 + 70 * Math.sin(a1))); p.close(); c.drawPath(p, Ink.fill(i % 2 == 0 ? s.l2 : (i % 4 == 1 ? s.l3 : s.l1))); } c.restore(); rect(c, L, by - .1f, R, by + .6f, s.ink); break; }
            case Tapes.TILES: { float d = 8.15f; for (int j = 0; j < 5; j++) for (int i = 0; i < 12; i++) { float x = L + i * d - 2, y = by + j * d; rect(c, x, y, x + d, y + d, (i + j) % 2 == 0 ? 0xFFF1E9D6 : 0xFFE4DAC2); Path p = new Path(); p.moveTo(x + d / 2, y + .5f); p.quadTo(x + d / 2, y + d / 2, x + d - .5f, y + d / 2); p.quadTo(x + d / 2, y + d / 2, x + d / 2, y + d - .5f); p.quadTo(x + d / 2, y + d / 2, x + .5f, y + d / 2); p.quadTo(x + d / 2, y + d / 2, x + d / 2, y + .5f); c.drawPath(p, Ink.fill(s.l2)); c.drawPath(p, Ink.stroke(s.l2, 1.3f)); c.drawCircle(x + d / 2, y + d / 2, 1.15f, Ink.fill(s.l3)); for (int k = 0; k < 4; k++) c.drawArc(new RectF(x + (k % 2) * d - 2.3f, y + (k / 2) * d - 2.3f, x + (k % 2) * d + 2.3f, y + (k / 2) * d + 2.3f), k == 0 ? 0 : k == 1 ? 90 : k == 2 ? 270 : 180, 90, true, Ink.fill(s.l4)); c.drawRect(x, y, x + d, y + d, Ink.stroke(0x30504020, .16f)); } rect(c, L, by - .1f, R, by + .9f, s.l2); rect(c, L, T, R, by, s.l1); break; }
            case Tapes.DIAL: { c.drawRect(new RectF(L, by, R, B), Ink.rad(W / 2, by + 16, 48, new int[]{0xFF3B3324, 0xFF1A2133}, null)); Paint p = Ink.stroke(s.l2, .26f); float y0 = B - 7.2f; for (int i = 0; i <= 44; i++) { float x = L + 4 + i * (w - 8) / 44f; c.drawLine(x, y0, x, y0 + (i % 4 == 0 ? 2.4f : 1.3f), p); } String[] f = {"88", "92", "96", "100", "104", "108"}; for (int i = 0; i < 6; i++) { Paint t = Ink.text(Fonts.print(0), 2.9f, s.l2); Ink.draw(c, f[i], L + 6 + i * (w - 12) / 5f, B - 1.6f, t, Paint.Align.CENTER); } rect(c, L + 63, by + 2.2f, L + 63.6f, B - 1, s.l3); rect(c, L, by - .1f, R, by + .4f, s.l2); break; }
            case Tapes.KNIT: break;
            default: { if (s.shape == Tapes.TAPED) { for (int i = 0; i < 26; i++) { float x = L + q.nextFloat() * w; c.drawLine(x, T, x + .3f, B, Ink.stroke(Ink.a(i % 2 == 0 ? 0xFFFFFFFF : s.l3, .10f), .3f + q.nextFloat() * .5f)); } c.drawRect(r, Ink.vert(T, B, 0x22FFFFFF, 0x00FFFFFF, 0x1E000000)); } else { rect(c, L, B - 1.5f, R, B, s.l2); } }
        }
        if (side) { // side mark
            int bandInk = s.band == s.l1 || s.pattern == Tapes.FOIL ? pr : Ink.inkOn(s.band); RectF k = new RectF(L + 2.1f, T + 3.1f, L + 7.7f, T + 9.9f); if (s.pattern == Tapes.DENIM) { bandInk = 0xFFEFEDE4; }
            c.drawRoundRect(k, 1.1f, 1.1f, Ink.fill(bandInk)); Paint p = Ink.text(Fonts.print(0), 5.6f, s.pattern == Tapes.FOIL ? s.l3 : s.pattern == Tapes.DENIM ? s.l1 : s.band); Ink.draw(c, "א", k.centerX(), k.centerY() + 2.0f, p, Paint.Align.CENTER);
        }
    }
    private static void small(Canvas c, String t, float x, float y, float size, int col, boolean right) { Paint p = Ink.text(Fonts.print(0), size, col); Ink.draw(c, t, x, y, p, right ? Paint.Align.RIGHT : Paint.Align.LEFT); }
    private static void palm(Canvas c, float x, float y, float h, float lean, int col) {
        Path t = new Path(); t.moveTo(x - .8f, y); t.quadTo(x + lean * .2f, y - h * .6f, x + lean - .3f, y - h); t.lineTo(x + lean + .5f, y - h); t.quadTo(x + lean * .35f + .9f, y - h * .55f, x + 1, y); t.close(); c.drawPath(t, Ink.fill(col)); float cx = x + lean, cy = y - h;
        for (int i = 0; i < 7; i++) { double a = Math.toRadians(200 + i * 24); float ex = cx + (float) Math.cos(a) * 8.5f, ey = cy + (float) Math.sin(a) * 5f + 3.4f; Path l = new Path(); l.moveTo(cx, cy); l.quadTo((cx + ex) / 2, Math.min(cy, ey) - 3.0f, ex, ey); l.quadTo((cx + ex) / 2, Math.min(cy, ey) - .9f, cx, cy); l.close(); c.drawPath(l, Ink.fill(col)); }
    }
}

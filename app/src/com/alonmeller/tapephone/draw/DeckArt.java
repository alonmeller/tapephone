package com.alonmeller.tapephone.draw;

import android.graphics.*;
import java.util.Random;

/** Paints the player itself: body, tape bay, glass, keys, strip and lamp. */
public final class DeckArt {
    private DeckArt() {}

    // ---- room light -------------------------------------------------------
    /** Tints a finished layer so that all layers sit in the same light. (ox, oy) is the layer's place in the player. */
    public static void light(Canvas c, Look k, DeckLayout L, float ox, float oy, float w, float h) {
        if (k.light == 0 && k.lightAmt < .02f) return; float x = L.body.left + L.body.width() * .12f - ox, y = L.body.top - L.body.height() * .05f - oy, r = (float) Math.hypot(L.body.width(), L.body.height()) * 1.05f;
        Paint p = Ink.rad(x, y, r, new int[]{k.lit(), k.lit(), k.far()}, new float[]{0, .22f, 1}); p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.MULTIPLY)); c.drawRect(0, 0, w, h, p);
    }

    // ---- body -------------------------------------------------------------
    public static void base(Canvas c, DeckLayout L, Look k) {
        Decks.Style s = k.style(); float d = L.d; RectF b = L.body; float R = L.bodyR; Path face = Ink.rr(b, R);
        Ink.shadow(c, Ink.off(b, 0, L.lip), R, 0, 1.6f * d, 2.4f * d, 0x8A000000); Ink.shadow(c, Ink.in(Ink.off(b, 0, L.lip), 1.5f * d), R, 0, 2.2f * d, 4.2f * d, 0x66000000);
        if (s.mat != Decks.CLEAR) { c.drawRoundRect(Ink.off(b, 0, L.lip), R, R, Ink.horz(b.left, b.right, Ink.dark(s.body, .42f), Ink.dark(s.body, .55f), Ink.dark(s.body, .46f), Ink.dark(s.body, .62f))); c.drawRoundRect(Ink.off(b, 0, L.lip * .55f), R, R, Ink.fill(Ink.dark(s.body, .32f))); }
        else { c.drawRoundRect(Ink.off(b, 0, L.lip), R, R, Ink.fill(0xC8A9C4CE)); c.drawRoundRect(Ink.off(b, 0, L.lip), R, R, Ink.stroke(0x88FFFFFF, 1 * d)); }
        c.save(); c.clipPath(face); material(c, b, s, d, R); c.restore();
        // edge of the case
        Ink.bevel(c, b, R, 1.5f * d, s.mat == Decks.GLOSS || s.mat == Decks.BRUSHED ? 0xD0FFFFFF : 0x80FFFFFF, 0x70000000);
        if (s.mat != Decks.LEATHER) { RectF i = Ink.in(b, 3.4f * d); float r = Math.max(1, R - 3.4f * d); c.drawRoundRect(i, r, r, Ink.stroke(0x2A000000, .8f * d)); c.drawRoundRect(Ink.off(i, .7f * d, .7f * d), r, r, Ink.stroke(Ink.a(0xFFFFFFFF, Ink.luma(s.body) > .6f ? .5f : .13f), .7f * d)); }
        if (s.glow != 0) { RectF i = Ink.in(b, 3.4f * d); float r = Math.max(1, R - 3.4f * d); Paint g = Ink.stroke(Ink.a(s.glow, .75f), 3.2f * d); g.setMaskFilter(new BlurMaskFilter(3.5f * d, BlurMaskFilter.Blur.NORMAL)); c.drawRoundRect(i, r, r, g); c.drawRoundRect(i, r, r, Ink.stroke(Ink.light(s.glow, .55f), 1.1f * d)); }
        bay(c, L, s); strip(c, L, s, false); brand(c, L, s); fullButton(c, L, s, false); lamp(c, L, s, false);
        if (L.grille != null) grille(c, L.grille, s, d);
        tray(c, L, s);
        c.save(); c.clipPath(face); stickers(c, L, k); c.restore();
    }

    public static void stickers(Canvas c, DeckLayout L, Look k) { RectF b = L.body; for (Look.Sticker t : k.stickers) Stickers.draw(c, t.id, b.left + b.width() * t.x, b.top + b.height() * t.y, stickerUnit(L) * t.size, t.rot); }
    public static float stickerUnit(DeckLayout L) { return Math.min(L.body.width(), L.body.height() * 1.25f); }

    private static void material(Canvas c, RectF b, Decks.Style s, float d, float R) {
        float w = b.width(), h = b.height(); int col = s.body; float lu = Ink.luma(col);
        switch (s.mat) {
            case Decks.GLOSS: {
                c.drawRect(b, Ink.lin(b.left, b.top, b.left + w * .35f, b.bottom, new int[]{Ink.light(col, .16f), col, Ink.dark(col, .16f)}, new float[]{0, .45f, 1}));
                c.drawRect(b, Ink.rad(b.left + w * .18f, b.top + h * .04f, w * .75f, new int[]{Ink.a(0xFFFFFFFF, .34f), 0x00FFFFFF}, null));
                Path g = new Path(); g.moveTo(b.left, b.top); g.lineTo(b.right, b.top); g.lineTo(b.right, b.top + h * .10f); g.cubicTo(b.left + w * .7f, b.top + h * .17f, b.left + w * .28f, b.top + h * .22f, b.left, b.top + h * .46f); g.close(); c.drawPath(g, Ink.lin(b.left, b.top, b.left + w * .3f, b.top + h * .4f, new int[]{Ink.a(0xFFFFFFFF, lu > .6f ? .55f : .30f), Ink.a(0xFFFFFFFF, .03f)}, null));
                c.drawRect(b, Ink.vert(b.bottom - h * .22f, b.bottom, 0x00FFFFFF, Ink.a(0xFFFFFFFF, .13f))); break; }
            case Decks.BRUSHED: {
                c.drawRect(b, Ink.lin(b.left, b.top, b.right, b.bottom, new int[]{Ink.light(col, .42f), Ink.dark(col, .05f), Ink.light(col, .30f), Ink.dark(col, .14f), Ink.light(col, .20f), Ink.dark(col, .20f)}, new float[]{0, .22f, .40f, .62f, .78f, 1}));
                c.drawRect(b, Ink.tex(Ink.brush(), .62f * d, .5f * d, .62f, BlendMode.OVERLAY)); break; }
            case Decks.WOOD: {
                c.drawRect(b, Ink.lin(b.left, b.top, b.right, b.bottom, new int[]{Ink.light(col, .10f), col, Ink.dark(col, .18f)}, null)); c.drawRect(b, Ink.tex(Ink.wood(), 1.25f * d, .62f * d, .95f, BlendMode.OVERLAY)); c.drawRect(b, Ink.tex(Ink.wood(), 1.25f * d, .62f * d, .26f, BlendMode.MULTIPLY));
                c.drawRect(b, Ink.rad(b.left + w * .2f, b.top, w * .8f, new int[]{0x3CFFE9C4, 0x00FFE9C4}, null)); break; }
            case Decks.LEATHER: {
                c.drawRect(b, Ink.rad(b.left + w * .32f, b.top + h * .2f, w * .95f, new int[]{Ink.light(col, .13f), col, Ink.dark(col, .30f)}, new float[]{0, .45f, 1})); c.drawRect(b, Ink.tex(Ink.leather(), .30f * d, .80f));
                RectF i = Ink.in(b, 5.2f * d); float r = Math.max(1, R - 5.2f * d); c.drawRoundRect(i, r, r, Ink.stroke(0x55000000, 2.4f * d)); Paint st = Ink.round(0xFFF0D9AE, 1.35f * d); st.setPathEffect(new DashPathEffect(new float[]{4.6f * d, 3.1f * d}, 0)); c.save(); c.translate(0, .9f * d); Paint sh = new Paint(st); sh.setColor(0x80000000); c.drawRoundRect(i, r, r, sh); c.restore(); c.drawRoundRect(i, r, r, st); break; }
            case Decks.CLEAR: works(c, b, s, d); break;
            case Decks.RUBBER: {
                c.drawRect(b, Ink.lin(b.left, b.top, b.right, b.bottom, new int[]{Ink.light(col, .10f), col, Ink.dark(col, .20f)}, null)); c.drawRect(b, Ink.tex(Ink.leather(), .22f * d, .45f)); c.drawRect(b, Ink.tex(Ink.grain(), .6f * d, .5f));
                float q = Math.min(w, h) * .135f; for (int i = 0; i < 4; i++) { float x = i % 2 == 0 ? b.left : b.right, y = i < 2 ? b.top : b.bottom, sx = i % 2 == 0 ? 1 : -1, sy = i < 2 ? 1 : -1; Path p = new Path(); p.moveTo(x, y); p.lineTo(x + sx * q * 1.5f, y); p.lineTo(x, y + sy * q * 1.5f); p.close(); c.drawPath(p, Ink.fill(Ink.dark(s.trim, .05f))); c.drawLine(x + sx * q * 1.5f, y, x, y + sy * q * 1.5f, Ink.stroke(0x44FFFFFF, .9f * d)); bolt(c, x + sx * q * .47f, y + sy * q * .47f, 3.0f * d); } break; }
            default: {
                c.drawRect(b, Ink.lin(b.left, b.top, b.left + w * .7f, b.bottom, new int[]{Ink.light(col, .13f), col, Ink.dark(col, .15f)}, new float[]{0, .42f, 1})); c.drawRect(b, Ink.tex(Ink.grain(), .55f * d, .62f)); c.drawRect(b, Ink.rad(b.left + w * .15f, b.top, w * .7f, new int[]{Ink.a(0xFFFFFFFF, .15f), 0x00FFFFFF}, null));
            }
        }
    }
    private static void bolt(Canvas c, float x, float y, float r) {
        c.drawCircle(x, y + r * .15f, r * 1.25f, Ink.fill(0x66000000)); c.drawCircle(x, y, r, Ink.lin(x - r, y - r, x + r, y + r, new int[]{0xFFC4C8C2, 0xFF6C7068}, null)); Path p = new Path(); for (int i = 0; i < 6; i++) { double a = Math.PI * i / 3 + .3; float px = x + (float) Math.cos(a) * r * .55f, py = y + (float) Math.sin(a) * r * .55f; if (i == 0) p.moveTo(px, py); else p.lineTo(px, py); } p.close(); c.drawPath(p, Ink.fill(0xFF25271F));
    }
    /** Circuit board, belts and gears behind a transparent case. */
    private static void works(Canvas c, RectF b, Decks.Style s, float d) {
        float w = b.width(), h = b.height(); c.drawRect(b, Ink.fill(0xFF1F2C31)); RectF pcb = new RectF(b.left + w * .03f, b.top + h * .05f, b.right - w * .03f, b.bottom - h * .05f); c.drawRoundRect(pcb, 6 * d, 6 * d, Ink.vert(pcb.top, pcb.bottom, 0xFF1E6B5B, 0xFF155044)); Random q = new Random(12);
        Paint t = Ink.stroke(0xFF2F9079, 1.1f * d); for (int i = 0; i < 34; i++) { float x = pcb.left + q.nextFloat() * pcb.width(), y = pcb.top + q.nextFloat() * pcb.height(), e = (12 + q.nextFloat() * 46) * d; Path p = new Path(); p.moveTo(x, y); p.lineTo(x + e, y); p.lineTo(x + e + 8 * d, y + (q.nextBoolean() ? 8 : -8) * d); p.lineTo(x + e + 8 * d + e * .5f, y + (q.nextBoolean() ? 8 : 8) * d); c.drawPath(p, t); c.drawCircle(x, y, 1.9f * d, Ink.fill(0xFFD8B36A)); c.drawCircle(x, y, .8f * d, Ink.fill(0xFF12352D)); }
        for (int i = 0; i < 16; i++) { float x = pcb.left + q.nextFloat() * pcb.width() * .95f, y = (i % 2 == 0 ? pcb.top + q.nextFloat() * h * .09f : pcb.bottom - h * .05f - q.nextFloat() * h * .28f), a = (5 + q.nextInt(9)) * d, e = (4 + q.nextInt(5)) * d; int k = i % 4; RectF r = new RectF(x, y, x + a, y + e); if (k == 0) { c.drawRect(r, Ink.fill(0xFF14171A)); for (float z = r.left + d; z < r.right; z += 2.4f * d) { c.drawRect(z, r.top - 1.6f * d, z + d, r.top, Ink.fill(0xFFC9CED2)); c.drawRect(z, r.bottom, z + d, r.bottom + 1.6f * d, Ink.fill(0xFFC9CED2)); } } else if (k == 1) { c.drawCircle(x, y, 4.4f * d, Ink.fill(0xFF2A4FA0)); c.drawCircle(x, y, 3.3f * d, Ink.fill(0xFFC7CCD2)); } else if (k == 2) { c.drawRoundRect(r, e / 2, e / 2, Ink.fill(0xFFD9B98A)); c.drawRect(x + a * .3f, y, x + a * .42f, y + e, Ink.fill(0xFFB23A2E)); c.drawRect(x + a * .56f, y, x + a * .66f, y + e, Ink.fill(0xFF2C2C2C)); } else c.drawRect(r, Ink.fill(0xFFE2A93A)); }
        // belt and wheels along the lower half
        float y0 = b.bottom - h * .13f, x1 = b.left + w * .17f, x2 = b.right - w * .2f; c.drawLine(x1, y0 - 15 * d, x2, y0 - 9 * d, Ink.round(0xFF0E1012, 1.8f * d)); c.drawLine(x1, y0 + 15 * d, x2, y0 + 9 * d, Ink.round(0xFF0E1012, 1.8f * d)); gear(c, x1, y0, 15 * d, 0xFFF0EDE2, 22, d); gear(c, x2, y0, 9 * d, 0xFFE8C66B, 14, d); gear(c, x2 + 15 * d, y0 - 8 * d, 7 * d, 0xFFF0EDE2, 12, d);
        c.drawRect(b, Ink.lin(b.left, b.top, b.right, b.bottom, new int[]{Ink.a(Ink.light(s.body, .5f), .34f), Ink.a(s.body, .14f), Ink.a(Ink.dark(s.body, .15f), .30f)}, null));
        Path g = new Path(); g.moveTo(b.left, b.top); g.lineTo(b.left + w * .46f, b.top); g.lineTo(b.left + w * .16f, b.bottom); g.lineTo(b.left, b.bottom); g.close(); c.drawPath(g, Ink.fill(0x1EFFFFFF));
    }
    private static void gear(Canvas c, float x, float y, float r, int col, int n, float d) { c.drawPath(teeth(x + .8f * d, y + 1.4f * d, r, n), Ink.blur(0x80000000, 1.6f * d)); c.drawPath(teeth(x, y, r, n), Ink.fill(col)); c.drawCircle(x, y, r * .62f, Ink.fill(Ink.dark(col, .14f))); for (int i = 0; i < 4; i++) { double a = i * Math.PI / 2 + .4; c.drawCircle(x + (float) Math.cos(a) * r * .38f, y + (float) Math.sin(a) * r * .38f, r * .13f, Ink.fill(0xFF1F2C31)); } c.drawCircle(x, y, r * .16f, Ink.fill(0xFF9EA4AA)); }
    private static Path teeth(float x, float y, float r, int n) { Path p = new Path(); for (int i = 0; i < n * 4; i++) { double a = Math.PI * 2 * i / (n * 4); float q = (i % 4 < 2) ? r : r * .86f; float px = x + (float) Math.cos(a) * q, py = y + (float) Math.sin(a) * q; if (i == 0) p.moveTo(px, py); else p.lineTo(px, py); } p.close(); return p; }

    private static Paint trim(RectF r, Decks.Style s) { int t = s.trim; return s.metalTrim ? Ink.lin(r.left, r.top, r.right, r.bottom, new int[]{Ink.light(t, .55f), t, Ink.dark(t, .28f), Ink.light(t, .30f), Ink.dark(t, .34f)}, new float[]{0, .28f, .52f, .74f, 1}) : Ink.lin(r.left, r.top, r.right, r.bottom, new int[]{Ink.light(t, .18f), t, Ink.dark(t, .20f)}, null); }

    /** The tape bay without a tape in it. */
    private static void bay(Canvas c, DeckLayout L, Decks.Style s) {
        float d = L.d, f = Math.max(2.6f * d, L.windowR * .55f); RectF o = Ink.in(L.window, -f); float R = L.windowR + f; c.drawRoundRect(Ink.off(o, 0, .9f * d), R, R, Ink.fill(0x40FFFFFF)); c.drawRoundRect(Ink.off(o, 0, -.5f * d), R, R, Ink.fill(0x50000000));
        c.drawRoundRect(o, R, R, trim(o, s)); Ink.bevel(c, o, R, .9f * d, 0x90FFFFFF, 0x66000000); RectF g = Ink.in(L.window, -.8f * d); c.drawRoundRect(g, L.windowR + .8f * d, L.windowR + .8f * d, Ink.fill(0xC0000000));
        Path w = Ink.rr(L.window, L.windowR); c.drawPath(w, Ink.vert(L.window.top, L.window.bottom, 0xFF101114, 0xFF1D1F23, 0xFF15161A)); c.save(); c.clipPath(w);
        Paint rib = Ink.stroke(0x12FFFFFF, .8f * d); for (float y = L.window.top + 5 * d; y < L.window.bottom; y += 5 * d) c.drawLine(L.window.left, y, L.window.right, y, rib);
        float m = L.mm(), hy = L.hubY(); // drive spindles, head and pinch roller
        for (int i = 0; i < 2; i++) { float x = L.hubX(i == 0); c.drawCircle(x, hy, 8.2f * m, Ink.rad(x, hy, 8.2f * m, new int[]{0xFF33373D, 0xFF1C1E22}, null)); c.drawCircle(x, hy, 2.5f * m, Ink.fill(0xFF6B7076)); for (int j = 0; j < 3; j++) { c.save(); c.rotate(j * 120 + 18, x, hy); c.drawRoundRect(x - .6f * m, hy - 3.5f * m, x + .6f * m, hy, .5f * m, .5f * m, Ink.fill(0xFF8D9299)); c.restore(); } c.drawCircle(x, hy, 1.4f * m, Ink.fill(0xFFB7BBC0)); }
        float cx = L.window.centerX(), by = L.tape.bottom; c.drawRoundRect(cx - 9 * m, by - 9 * m, cx + 9 * m, by + 6 * m, 1.5f * m, 1.5f * m, Ink.horz(cx - 9 * m, cx + 9 * m, 0xFF50555C, 0xFFAEB4BB, 0xFF50555C)); c.drawCircle(cx + 20 * m, by - 3 * m, 5 * m, Ink.fill(0xFF26282C)); c.drawCircle(cx + 20 * m, by - 3 * m, 1.6f * m, Ink.fill(0xFF9297A0));
        c.restore(); Ink.inner(c, w, L.window, .8f * d, 2.4f * d, 3.6f * d, 0xE6000000);
    }

    /** The narrow front of the hidden compartment. */
    public static void strip(Canvas c, DeckLayout L, Decks.Style s, boolean open) {
        float d = L.d; RectF r = L.strip; float h = r.height(), q = s.keyShape == Decks.RECT ? Math.min(3.2f * d, h * .3f) : h / 2; Path p = Ink.rr(r, q); c.drawRoundRect(Ink.in(r, -1.1f * d), q + 1.1f * d, q + 1.1f * d, Ink.lin(0, r.top, 0, r.bottom, new int[]{0x8C000000, 0x48FFFFFF}, null)); int col = open ? Ink.dark(s.strip, .14f) : s.strip; if (s.mat == Decks.CLEAR) col = Ink.a(col, .82f);
        c.drawPath(p, Ink.vert(r.top, r.bottom, Ink.light(col, .22f), col, Ink.dark(col, .16f))); c.save(); c.clipPath(p); float cx = r.centerX(), hole = h * .85f;
        switch (s.stripKind) {
            case Decks.RIDGE: for (float x = r.left + 4 * d; x < r.right - 2 * d; x += 3.5f * d) { if (Math.abs(x - cx) < hole) continue; c.drawLine(x, r.top + 2.2f * d, x, r.bottom - 2.2f * d, Ink.round(0x66000000, 1.3f * d)); c.drawLine(x + 1.2f * d, r.top + 2.2f * d, x + 1.2f * d, r.bottom - 2.2f * d, Ink.round(0x36FFFFFF, .9f * d)); } break;
            case Decks.DOTS: for (float y = r.top + h * .5f - 4.2f * d; y < r.bottom - 1.5f * d; y += 4.2f * d) for (float x = r.left + 6 * d; x < r.right - 4 * d; x += 4.2f * d) { if (Math.abs(x - cx) < hole || y < r.top + 1.8f * d) continue; c.drawCircle(x, y + .6f * d, 1.15f * d, Ink.fill(0x50FFFFFF)); c.drawCircle(x, y, 1.1f * d, Ink.fill(Ink.dark(s.strip, .72f))); } break;
            case Decks.LINES: for (float y = r.top + 3.2f * d; y < r.bottom - 2 * d; y += 3f * d) for (int i = 0; i < 2; i++) { float a = i == 0 ? r.left + 5 * d : cx + hole, b = i == 0 ? cx - hole : r.right - 5 * d; c.drawLine(a, y, b, y, Ink.round(0x5A000000, 1.0f * d)); c.drawLine(a, y + 1 * d, b, y + 1 * d, Ink.round(0x36FFFFFF, .8f * d)); } break;
            case Decks.CLOTH: for (float x = r.left - h; x < r.right + h; x += 1.7f * d) { c.drawLine(x, r.top, x + h, r.bottom, Ink.stroke(0x2A3A2410, .7f * d)); c.drawLine(x + h, r.top, x, r.bottom, Ink.stroke(0x34FFFFFF, .6f * d)); } c.drawRoundRect(cx - hole, r.top, cx + hole, r.bottom, q, q, Ink.fill(s.strip)); break;
            default:
        }
        c.restore(); Ink.bevel(c, r, q, .9f * d, 0x80FFFFFF, 0x50000000); int ik = Ink.a(Ink.luma(s.strip) > .5f ? 0xFF000000 : 0xFFFFFFFF, .62f); Paint a = Ink.round(ik, 1.5f * d); float z = Math.min(4.2f * d, h * .22f), y = r.centerY() + (open ? -z * .45f : z * .45f), sgn = open ? 1 : -1; Path v = new Path(); v.moveTo(cx - z * 1.5f, y); v.lineTo(cx, y + sgn * z); v.lineTo(cx + z * 1.5f, y); c.drawPath(v, a);
    }

    private static void brand(Canvas c, DeckLayout L, Decks.Style s) {
        RectF r = L.brand; if (r.width() < 20 * L.d) return; float z = Math.min(r.height() * .56f, 13.5f * L.d); Paint p = Ink.text(Fonts.print(1), z * 1.32f, s.text); String t = "טייפון"; float w = Ink.width(t, p); if (w > r.width()) { p = Ink.text(Fonts.print(1), z * 1.32f * r.width() / w, s.text); w = Ink.width(t, p); }
        float x = r.left, y = r.centerY() + Ink.size(p) * .30f; int hi = Ink.luma(s.body) > .55f ? 0x70FFFFFF : 0x50000000; Paint q = Ink.text(Fonts.print(1), Ink.size(p), hi); Ink.draw(c, t, x, y + .9f * L.d, q, Paint.Align.LEFT); Ink.draw(c, t, x, y, p, Paint.Align.LEFT);
    }

    public static void fullButton(Canvas c, DeckLayout L, Decks.Style s, boolean down) {
        float d = L.d; RectF r = Ink.in(L.full, 1.2f * d); float q = s.keyShape == Decks.RECT ? 3.4f * d : r.width() / 2; int col = s.key[0]; c.drawRoundRect(Ink.in(r, -1.3f * d), q + 1.3f * d, q + 1.3f * d, Ink.lin(0, r.top, 0, r.bottom, new int[]{0x90000000, 0x40FFFFFF}, null)); RectF f = new RectF(r); if (!down) { c.drawRoundRect(r, q, q, Ink.fill(Ink.dark(col, .42f))); f.bottom -= 1.5f * d; } c.drawRoundRect(f, q, q, Ink.vert(f.top, f.bottom, Ink.light(col, .16f), Ink.dark(col, .07f))); Ink.bevel(c, f, q, .8f * d, 0x88FFFFFF, 0x3A000000);
        float e = f.width() * .25f, l = e * .72f; Paint p = Ink.round(Ink.a(s.icon[0], .92f), Math.max(1.1f * d, f.width() * .066f)); for (int i = 0; i < 4; i++) { float sx = i % 2 == 0 ? -1 : 1, sy = i < 2 ? -1 : 1, x = f.centerX() + sx * e, y = f.centerY() + sy * e; c.drawLine(x, y, x - sx * l, y, p); c.drawLine(x, y, x, y - sy * l, p); }
    }
    public static void lamp(Canvas c, DeckLayout L, Decks.Style s, boolean on) {
        float x = L.ledX, y = L.ledY, r = L.ledR; if (on) c.drawCircle(x, y, r * 2.6f, Ink.rad(x, y, r * 2.6f, new int[]{Ink.a(s.led, .75f), Ink.a(s.led, 0)}, null)); c.drawCircle(x, y, r * 1.45f, Ink.lin(x, y - r, x, y + r, new int[]{0xA0000000, 0x60FFFFFF}, null)); c.drawCircle(x, y, r * 1.1f, Ink.rad(x - r * .3f, y - r * .35f, r * 1.4f, on ? new int[]{0xFFFFFFFF, s.led, Ink.dark(s.led, .15f)} : new int[]{Ink.dark(s.led, .35f), Ink.dark(s.led, .66f)}, null));
    }
    private static void grille(Canvas c, RectF r, Decks.Style s, float d) {
        float g = 7.2f * d; int nx = (int) (r.width() / g), ny = Math.max(1, (int) (r.height() / g)); float x0 = r.centerX() - (nx - 1) * g / 2, y0 = r.centerY() - (ny - 1) * g / 2; int dk = s.mat == Decks.CLEAR ? 0xFF1A2428 : Ink.dark(s.body, .74f);
        for (int j = 0; j < ny; j++) for (int i = 0; i < nx; i++) { float x = x0 + i * g, y = y0 + j * g, q = 1.95f * d; float ex = (x - r.centerX()) / (r.width() / 2), ey = (y - r.centerY()) / (r.height() / 2); if (s.keyShape != Decks.RECT && Math.pow(Math.abs(ex), 4) + Math.pow(Math.abs(ey), 4) > 1.02) continue; c.drawCircle(x, y + .9f * d, q, Ink.fill(0x4CFFFFFF)); c.drawCircle(x, y, q, Ink.fill(dk)); }
    }
    private static void tray(Canvas c, DeckLayout L, Decks.Style s) {
        if (s.keyShape == Decks.ROUND || s.keyShape == Decks.PILL) { for (RectF k : L.keys) { float q = Math.min(k.width(), k.height()) / 2; RectF o = s.keyShape == Decks.ROUND ? new RectF(k.centerX() - q, k.centerY() - q, k.centerX() + q, k.centerY() + q) : k; o = Ink.in(o, -1.6f * L.d); float z = q + 1.6f * L.d; c.drawRoundRect(Ink.off(o, 0, 1 * L.d), z, z, Ink.fill(0x40FFFFFF)); c.drawRoundRect(o, z, z, Ink.vert(o.top, o.bottom, Ink.dark(s.body, .62f), Ink.dark(s.body, .45f))); Ink.inner(c, Ink.rr(o, z), o, 0, 1.5f * L.d, 2 * L.d, 0x99000000); } return; }
        float q = s.keyShape == Decks.CHUNKY ? 11 * L.d : 4.5f * L.d; RectF r = L.tray; c.drawRoundRect(Ink.off(r, 0, 1 * L.d), q, q, Ink.fill(0x46FFFFFF)); Path p = Ink.rr(r, q); c.drawPath(p, Ink.vert(r.top, r.bottom, 0xFF0D0E10, 0xFF1B1D20)); Ink.inner(c, p, r, 0, 2 * L.d, 2.6f * L.d, 0xE0000000);
    }

    // ---- keys ---------------------------------------------------------------
    public static final int I_PREV = 0, I_PLAY = 1, I_PAUSE = 2, I_NEXT = 3, I_BACK15 = 4, I_FWD15 = 5, I_EJECT = 6;
    /** One key inside r. press: 0 is up, 1 is fully down. */
    public static void key(Canvas c, RectF r, Decks.Style s, int i, int icon, float press, float d) {
        int col = s.key[i], ic = s.icon[i]; float lip = Math.min(5.2f * d, r.height() * .13f), dn = press * (lip * .72f), q; RectF cell = r;
        if (s.keyShape == Decks.ROUND) { float z = Math.min(r.width(), r.height()) / 2; cell = new RectF(r.centerX() - z, r.centerY() - z, r.centerX() + z, r.centerY() + z); q = z; } else if (s.keyShape == Decks.PILL) q = Math.min(r.width(), r.height()) / 2; else if (s.keyShape == Decks.CHUNKY) q = 8.5f * d; else q = 2.6f * d;
        c.save(); c.clipPath(Ink.rr(Ink.in(cell, -.4f * d), q + .4f * d)); RectF all = new RectF(cell.left, cell.top + dn, cell.right, cell.bottom), f = new RectF(cell.left, cell.top + dn, cell.right, cell.bottom - lip + dn); float a = s.keyMat == Decks.K_LIT && s.mat == Decks.CLEAR ? .80f : 1; int base = Ink.dark(col, press * .10f);
        c.drawRoundRect(all, q, q, Ink.vert(f.bottom - q, all.bottom, Ink.a(Ink.dark(base, .34f), a), Ink.a(Ink.dark(base, .58f), a)));
        if (s.keyMat == Decks.K_METAL) { c.drawRoundRect(f, q, q, Ink.lin(f.left, f.top, f.right, f.bottom, new int[]{Ink.light(base, .55f), base, Ink.light(base, .28f), Ink.dark(base, .22f)}, new float[]{0, .36f, .58f, 1})); c.save(); c.clipPath(Ink.rr(f, q)); c.drawRect(f, Ink.tex(Ink.brush(), .5f * d, .45f * d, .40f, BlendMode.OVERLAY)); c.restore(); }
        else { c.drawRoundRect(f, q, q, Ink.vert(f.top, f.bottom, Ink.a(Ink.light(base, s.keyMat == Decks.K_RUBBER ? .10f : .20f), a), Ink.a(base, a), Ink.a(Ink.dark(base, .12f), a))); if (s.keyMat == Decks.K_RUBBER) { c.save(); c.clipPath(Ink.rr(f, q)); c.drawRect(f, Ink.tex(Ink.grain(), .5f * d, .7f)); c.restore(); } }
        if (s.keyMat != Decks.K_RUBBER) { RectF g = new RectF(f.left + 1.4f * d, f.top + 1.2f * d, f.right - 1.4f * d, f.top + f.height() * .46f); float gq = Math.max(1, q - 1.4f * d); c.drawRoundRect(g, gq, gq, Ink.vert(g.top, g.bottom, Ink.a(0xFFFFFFFF, (Ink.luma(col) > .6f ? .55f : .20f) * (1 - press * .5f)), 0x00FFFFFF)); }
        Ink.bevel(c, f, q, 1.0f * d, Ink.a(0xFFFFFFFF, .62f - press * .3f), 0x50000000); c.drawRoundRect(f, q, q, Ink.stroke(0x24000000, .6f * d));
        if (press > .01f) { c.drawRect(cell.left, cell.top, cell.right, cell.top + 9 * d, Ink.vert(cell.top, cell.top + 9 * d, Ink.a(0xFF000000, .46f * press), 0x00000000)); }
        float z = Math.min(f.width() * .30f, f.height() * .40f), x = f.centerX(), y = f.centerY(); if (s.keyMat == Decks.K_LIT && s.mat != Decks.CLEAR) { Paint gl = Ink.blur(Ink.a(ic, .55f + press * .35f), 3.6f * d); icon(c, icon, x, y, z, gl, d); } else { Paint e = Ink.fill(Ink.luma(col) > .5f ? 0x66FFFFFF : 0x59000000); icon(c, icon, x, y + .9f * d, z, e, d); }
        icon(c, icon, x, y, z, Ink.fill(ic), d); c.restore();
    }
    private static void tri(Path p, float x, float y, float w, float h, int dir) { p.moveTo(x - dir * w / 2, y - h / 2); p.lineTo(x + dir * w / 2, y); p.lineTo(x - dir * w / 2, y + h / 2); p.close(); }
    static void icon(Canvas c, int i, float x, float y, float z, Paint p, float d) {
        Path q = new Path(); switch (i) {
            case I_PLAY: tri(q, x + z * .06f, y, z * .92f, z * 1.06f, 1); break;
            case I_PAUSE: q.addRoundRect(new RectF(x - z * .42f, y - z * .5f, x - z * .12f, y + z * .5f), z * .06f, z * .06f, Path.Direction.CW); q.addRoundRect(new RectF(x + z * .12f, y - z * .5f, x + z * .42f, y + z * .5f), z * .06f, z * .06f, Path.Direction.CW); break;
            case I_PREV: tri(q, x - z * .06f, y, z * .56f, z * .86f, -1); tri(q, x + z * .46f, y, z * .56f, z * .86f, -1); q.addRect(x - z * .56f, y - z * .43f, x - z * .40f, y + z * .43f, Path.Direction.CW); break;
            case I_NEXT: tri(q, x - z * .46f, y, z * .56f, z * .86f, 1); tri(q, x + z * .06f, y, z * .56f, z * .86f, 1); q.addRect(x + z * .40f, y - z * .43f, x + z * .56f, y + z * .43f, Path.Direction.CW); break;
            case I_EJECT: q.moveTo(x, y - z * .50f); q.lineTo(x + z * .52f, y + z * .12f); q.lineTo(x - z * .52f, y + z * .12f); q.close(); q.addRect(x - z * .52f, y + z * .27f, x + z * .52f, y + z * .45f, Path.Direction.CW); break;
            default: { boolean b = i == I_BACK15; float r = z * .62f; Paint s = new Paint(p); s.setStyle(Paint.Style.STROKE); s.setStrokeWidth(z * .13f); s.setStrokeCap(Paint.Cap.ROUND); c.drawArc(new RectF(x - r, y - r, x + r, y + r), b ? -62 : -118, b ? 300 : -300, false, s); tri(q, x + (b ? -z * .10f : z * .10f), y - r, z * .36f, z * .44f, b ? -1 : 1); Paint tt = Ink.text(Fonts.print(0), z * .62f, p.getColor()); Ink.draw(c, "15", x, y + z * .23f, tt, Paint.Align.CENTER); }
        } c.drawPath(q, p);
    }

    // ---- glass ---------------------------------------------------------------
    /** Door glass with its reflections and whatever dirt the owner wants on it. */
    public static void glass(Canvas c, DeckLayout L, Look k) {
        float d = L.d; RectF r = L.window; float w = r.width(), h = r.height(); Path p = Ink.rr(r, L.windowR); c.save(); c.clipPath(p);
        c.drawRect(r, Ink.lin(r.left, r.top, r.right, r.bottom, new int[]{0x20FFFFFF, 0x06FFFFFF, 0x00FFFFFF, 0x0CFFFFFF}, new float[]{0, .35f, .6f, 1}));
        Path a = new Path(); a.moveTo(r.left + w * .05f, r.top); a.lineTo(r.left + w * .33f, r.top); a.lineTo(r.left + w * .13f, r.bottom); a.lineTo(r.left - w * .15f, r.bottom); a.close(); c.drawPath(a, Ink.vert(r.top, r.bottom, 0x36FFFFFF, 0x08FFFFFF)); Path b = new Path(); b.moveTo(r.left + w * .37f, r.top); b.lineTo(r.left + w * .41f, r.top); b.lineTo(r.left + w * .21f, r.bottom); b.lineTo(r.left + w * .17f, r.bottom); b.close(); c.drawPath(b, Ink.vert(r.top, r.bottom, 0x2AFFFFFF, 0x05FFFFFF));
        Random q = new Random(77); if (k.smudge > .01f) for (int i = 0; i < 1 + (int) (k.smudge * 5); i++) { float x = r.left + w * (.18f + q.nextFloat() * .7f), y = r.top + h * (.2f + q.nextFloat() * .65f), z = (13 + q.nextFloat() * 6) * d; c.save(); c.rotate(q.nextInt(70) - 35, x, y); c.drawOval(new RectF(x - z * .72f, y - z, x + z * .72f, y + z), Ink.blur(Ink.a(0xFFFFFFFF, .05f + .07f * k.smudge), 3 * d)); Paint f = Ink.stroke(Ink.a(0xFFFFFFFF, .06f + .16f * k.smudge), .55f * d); for (float e = 2 * d; e < z; e += 1.75f * d) { float ph = q.nextInt(40); c.drawArc(new RectF(x - e * .72f, y - e, x + e * .72f, y + e), 190 + ph * .5f, 150 + ph, false, f); c.drawArc(new RectF(x - e * .72f, y - e * .9f, x + e * .72f, y + e * 1.1f), 20 + ph, 90, false, f); } c.restore(); }
        q = new Random(41); int n = (int) (k.dust * k.dust * 420 * w * h / (300 * 190 * d * d)); for (int i = 0; i < n; i++) { float x = r.left + q.nextFloat() * w, y = r.top + q.nextFloat() * h, z = (.25f + q.nextFloat() * q.nextFloat() * .75f) * d; c.drawCircle(x, y, z, Ink.fill(Ink.a(0xFFFFFFFF, .18f + q.nextFloat() * .45f))); } for (int i = 0; i < (int) (k.dust * 9); i++) { float x = r.left + q.nextFloat() * w, y = r.top + q.nextFloat() * h; Path t = new Path(); t.moveTo(x, y); t.quadTo(x + (q.nextFloat() * 12 - 6) * d, y + (q.nextFloat() * 10) * d, x + (q.nextFloat() * 16 - 4) * d, y + (q.nextFloat() * 8) * d); c.drawPath(t, Ink.round(Ink.a(0xFFFFFFFF, .30f), .5f * d)); }
        q = new Random(19); for (int i = 0; i < (int) (k.scratch * 30); i++) { float x = r.left + q.nextFloat() * w, y = r.top + q.nextFloat() * h, l = (10 + q.nextFloat() * 52) * d; double g = Math.toRadians(-64 + q.nextInt(44) + (i % 5 == 0 ? 70 : 0)); float ex = x + (float) Math.cos(g) * l, ey = y + (float) Math.sin(g) * l; int al = (int) (40 + q.nextInt(90)); Paint t = Ink.lin(x, y, ex, ey, new int[]{0x00FFFFFF, (al << 24) | 0xFFFFFF, ((al / 2) << 24) | 0xFFFFFF, 0x00FFFFFF}, null); t.setStyle(Paint.Style.STROKE); t.setStrokeWidth((.35f + q.nextFloat() * .45f) * d); c.drawLine(x, y, ex, ey, t); }
        stickers(c, L, k); c.restore(); Ink.inner(c, p, r, .5f * d, 1.6f * d, 2.4f * d, 0x80000000); c.drawPath(p, Ink.stroke(0x50000000, .8f * d)); c.save(); c.clipRect(r.left, r.bottom - L.windowR, r.right, r.bottom); c.drawRoundRect(Ink.in(r, .9f * d), L.windowR, L.windowR, Ink.stroke(0x48FFFFFF, .8f * d)); c.restore();
    }
}

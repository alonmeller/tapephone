package com.alonmeller.tapephone.draw;

import android.graphics.*;
import java.util.List;

/** The hidden compartment: a small display, a seek bar and shortcuts to the music apps. */
public final class LcdArt {
    private LcdArt() {}
    public static final class Info { public String title = "", artist = ""; public long pos, dur; public int battery = 100; public boolean charging, playing, titleOutside; public List<Bitmap> apps; }
    public static final class Layout {
        public final RectF lcd = new RectF(), title = new RectF(), bar = new RectF(); public final RectF[] app; final float d, u;
        public Layout(float w, float h, int apps, float d) {
            this.d = d; u = Ink.clamp(h / (83 * d), .62f, 2.2f); float p = 7 * d * u, g = 5 * d * u, e = Math.min((h - 2 * p - g) / 2, 44 * d * u); app = new RectF[Math.min(apps, 4)]; int cols = app.length == 0 ? 0 : app.length <= 2 ? 1 : 2; float aw = cols == 0 ? 0 : cols * e + (cols - 1) * g;
            if (w - aw < 120 * d && cols == 2) { cols = 1; aw = e; } float x = w - p - aw; for (int i = 0; i < app.length; i++) { int cx = cols == 2 ? i % 2 : 0, cy = cols == 2 ? i / 2 : i; app[i] = cy > 1 ? new RectF() : new RectF(x + cx * (e + g), h / 2 - e - g / 2 + cy * (e + g), x + cx * (e + g) + e, h / 2 - g / 2 + cy * (e + g)); }
            if (app.length == 1) app[0].offset(0, (e + g) / 2); lcd.set(p, p, (aw > 0 ? x - g * 1.3f : w - p), h - p); float m = 7 * d * u; title.set(lcd.left + m, lcd.top + 3.5f * d * u, lcd.right - m, lcd.top + lcd.height() * .37f); bar.set(lcd.left + m, lcd.bottom - 14.5f * d * u, lcd.right - m, lcd.bottom - 6 * d * u);
        }
    }
    public static String time(long ms) { if (ms < 0) ms = 0; long s = ms / 1000, h = s / 3600; return h > 0 ? String.format(java.util.Locale.US, "%d:%02d:%02d", h, s / 60 % 60, s % 60) : String.format(java.util.Locale.US, "%d:%02d", s / 60, s % 60); }
    public static Paint titlePaint(Decks.Style s, Layout y) { return Ink.text(Fonts.lcd(), y.title.height() * .98f, Ink.a(s.lcdInk, .92f)); }

    public static void draw(Canvas c, float w, float h, Decks.Style s, Info i, Layout y) {
        float d = y.d, u = y.u; RectF r = new RectF(0, 0, w, h); float q = 5 * d; Path p = new Path(); p.addRoundRect(r, new float[]{q, q, q, q, 0, 0, 0, 0}, Path.Direction.CW); int col = s.mat == Decks.CLEAR ? 0xFF8FA9B2 : Ink.dark(s.strip, .10f);
        c.drawPath(p, Ink.vert(0, h, Ink.light(col, .16f), col, Ink.dark(col, .22f))); c.save(); c.clipPath(p); c.drawRect(r, Ink.tex(Ink.grain(), .5f * d, .5f)); c.drawRect(0, 0, w, 1.3f * d, Ink.fill(0x96FFFFFF)); c.restore();
        // display
        RectF l = y.lcd; float lr = 3.5f * d; c.drawRoundRect(Ink.in(l, -1.8f * d), lr + 1.8f * d, lr + 1.8f * d, Ink.vert(l.top, l.bottom, 0xFF0C0D0F, 0xFF2A2C30)); Path lp = Ink.rr(l, lr); boolean neg = Ink.luma(s.lcd) < .35f; c.drawPath(lp, Ink.lin(l.left, l.top, l.right, l.bottom, new int[]{Ink.light(s.lcd, neg ? .10f : .20f), s.lcd, Ink.dark(s.lcd, .12f)}, null));
        c.save(); c.clipPath(lp); Paint dot = Ink.fill(Ink.a(s.lcdInk, .035f)); for (float gy = l.top; gy < l.bottom; gy += 2.2f * d) c.drawRect(l.left, gy, l.right, gy + 1 * d, dot);
        int ink = Ink.a(s.lcdInk, .92f), ghost = Ink.a(s.lcdInk, .09f);
        if (!i.titleOutside) { Paint t = titlePaint(s, y); String tt = i.title.isEmpty() ? "אין שיר" : i.title; Ink.line(c, Ink.fit(tt, t, y.title.width(), Ink.size(t) * .8f), y.title.left, y.title.right, y.title.top + y.title.height() * .80f, t); }
        float ty = l.top + l.height() * .655f, ts = l.height() * .315f; Paint t = Ink.text(Fonts.lcd(), ts, ghost); String a = time(i.pos), b = i.dur > 0 ? time(i.dur) : "--:--"; Ink.draw(c, a.replaceAll("[0-9]", "8"), y.title.left, ty, t, Paint.Align.LEFT); t = Ink.text(Fonts.lcd(), ts, ink); Ink.draw(c, a, y.title.left, ty, t, Paint.Align.LEFT); float ax = y.title.left + Ink.width(a, t) + 4 * d * u; Paint t2 = Ink.text(Fonts.lcd(), ts * .66f, Ink.a(s.lcdInk, .66f)); Ink.draw(c, "/ " + b, ax, ty, t2, Paint.Align.LEFT); ax += Ink.width("/ " + b, t2);
        // play mark + battery
        float bw = 17 * d * u, bh = 8.5f * d * u, bx = y.title.right - bw - 1.6f * d, by = ty - bh * 1.02f; if (bx > ax + 6 * d) { c.drawRoundRect(bx, by, bx + bw, by + bh, 1 * d, 1 * d, Ink.stroke(ink, 1.1f * d * u)); c.drawRect(bx + bw + .6f * d, by + bh * .28f, bx + bw + 2.2f * d, by + bh * .72f, Ink.fill(ink)); int n = Math.round(i.battery / 20f); for (int k = 0; k < 5; k++) { float z = (bw - 3.4f * d * u) / 5; c.drawRect(bx + 1.9f * d * u + k * z, by + 1.9f * d * u, bx + 1.9f * d * u + (k + .74f) * z, by + bh - 1.9f * d * u, Ink.fill(k < n ? ink : ghost)); }
            String pc = i.battery + "%"; Paint pt = Ink.text(Fonts.lcd(), ts * .60f, ink); float pw = Ink.width(pc, pt); if (bx - pw - 4 * d > ax + 5 * d) Ink.draw(c, pc, bx - 3.5f * d * u, ty, pt, Paint.Align.RIGHT); }
        // seek bar made of segments
        RectF z = y.bar; int n = Math.max(12, (int) (z.width() / (5.2f * d * u))); float sw = z.width() / n, f = i.dur > 0 ? Ink.clamp(i.pos / (float) i.dur, 0, 1) : 0; for (int k = 0; k < n; k++) c.drawRect(z.left + k * sw, z.top, z.left + (k + .70f) * sw, z.bottom, Ink.fill(k < f * n ? ink : Ink.a(s.lcdInk, .14f)));
        c.restore(); Ink.inner(c, lp, l, .6f * d, 1.8f * d, 2.4f * d, 0x90000000); Path gl = new Path(); gl.moveTo(l.left, l.top); gl.lineTo(l.left + l.width() * .5f, l.top); gl.lineTo(l.left + l.width() * .34f, l.bottom); gl.lineTo(l.left, l.bottom); gl.close(); c.save(); c.clipPath(lp); c.drawPath(gl, Ink.fill(0x12FFFFFF)); c.restore();
        // app buttons
        for (int k = 0; k < y.app.length; k++) { RectF b2 = y.app[k]; if (b2.isEmpty()) continue; float br = b2.width() * .26f; c.drawRoundRect(Ink.in(b2, -1.4f * d), br + 1.4f * d, br + 1.4f * d, Ink.vert(b2.top, b2.bottom, 0x99000000, 0x44FFFFFF)); c.drawRoundRect(b2, br, br, Ink.fill(Ink.dark(s.key[0], .45f))); RectF top = new RectF(b2.left, b2.top, b2.right, b2.bottom - 1.8f * d); c.drawRoundRect(top, br, br, Ink.vert(top.top, top.bottom, Ink.light(s.key[0], .16f), Ink.dark(s.key[0], .05f))); Ink.bevel(c, top, br, .8f * d, 0x80FFFFFF, 0x38000000); if (i.apps != null && k < i.apps.size() && i.apps.get(k) != null) { Bitmap ic = i.apps.get(k); float m = b2.width() * .15f; c.drawBitmap(ic, null, Ink.in(top, m, m * .92f), Ink.fill(0xFF000000)); } }
    }
}

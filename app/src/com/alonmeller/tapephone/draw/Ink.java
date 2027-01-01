package com.alonmeller.tapephone.draw;

import android.graphics.*;
import java.util.Random;

/** Colour, light and material helpers shared by every drawing in the app. */
public final class Ink {
    private Ink() {}

    // ---- colour ----------------------------------------------------------
    public static int mix(int a, int b, float t) {
        t = clamp(t, 0, 1);
        int aa = a >>> 24, ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255;
        int ba = b >>> 24, br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255;
        return ((int) (aa + (ba - aa) * t + .5f) << 24) | ((int) (ar + (br - ar) * t + .5f) << 16)
                | ((int) (ag + (bg - ag) * t + .5f) << 8) | (int) (ab + (bb - ab) * t + .5f);
    }
    public static int light(int c, float t) { return mix(c, (c & 0xFF000000) | 0xFFFFFF, t); }
    public static int dark(int c, float t) { return mix(c, (c & 0xFF000000), t); }
    public static int a(int c, float alpha) { return (c & 0xFFFFFF) | ((int) (clamp(alpha, 0, 1) * 255 + .5f) << 24); }
    public static float clamp(float v, float lo, float hi) { return v < lo ? lo : v > hi ? hi : v; }
    public static float luma(int c) { return (0.299f * ((c >> 16) & 255) + 0.587f * ((c >> 8) & 255) + 0.114f * (c & 255)) / 255f; }
    public static int inkOn(int bg) { return luma(bg) > 0.56f ? 0xFF1B1D21 : 0xFFF3F4F2; }

    // ---- paints ----------------------------------------------------------
    public static Paint fill(int c) { Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG); p.setColor(c); return p; }
    public static Paint stroke(int c, float w) { Paint p = fill(c); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(w); p.setStrokeJoin(Paint.Join.ROUND); return p; }
    public static Paint round(int c, float w) { Paint p = stroke(c, w); p.setStrokeCap(Paint.Cap.ROUND); return p; }
    public static Paint lin(float x0, float y0, float x1, float y1, int[] cs, float[] ps) {
        Paint p = fill(0xFF000000); if (x0 == x1 && y0 == y1) y1 += 0.01f;
        p.setShader(new LinearGradient(x0, y0, x1, y1, cs, ps, Shader.TileMode.CLAMP)); return p;
    }
    public static Paint vert(float y0, float y1, int... cs) { return lin(0, y0, 0, y1, cs, null); }
    public static Paint horz(float x0, float x1, int... cs) { return lin(x0, 0, x1, 0, cs, null); }
    public static Paint rad(float x, float y, float r, int[] cs, float[] ps) {
        Paint p = fill(0xFF000000); p.setShader(new RadialGradient(x, y, Math.max(r, .01f), cs, ps, Shader.TileMode.CLAMP)); return p;
    }
    public static Paint blur(int c, float r) { Paint p = fill(c); if (r > 0.02f) p.setMaskFilter(new BlurMaskFilter(r, BlurMaskFilter.Blur.NORMAL)); return p; }

    public static Path rr(RectF r, float q) { Path p = new Path(); p.addRoundRect(r, q, q, Path.Direction.CW); return p; }
    public static RectF in(RectF r, float d) { return new RectF(r.left + d, r.top + d, r.right - d, r.bottom - d); }
    public static RectF in(RectF r, float dx, float dy) { return new RectF(r.left + dx, r.top + dy, r.right - dx, r.bottom - dy); }
    public static RectF off(RectF r, float dx, float dy) { return new RectF(r.left + dx, r.top + dy, r.right + dx, r.bottom + dy); }

    /** Soft shadow under a rounded rectangle. */
    public static void shadow(Canvas c, RectF r, float q, float dx, float dy, float blur, int col) { c.drawRoundRect(off(r, dx, dy), q, q, blur(col, blur)); }

    /** Shadow that falls inside a shape, as if its edge stands above the surface. */
    public static void inner(Canvas c, Path shape, RectF b, float dx, float dy, float blur, int col) {
        c.save(); c.clipPath(shape);
        Path hole = new Path(); float m = blur * 3 + Math.abs(dx) + Math.abs(dy) + 2;
        hole.addRect(new RectF(b.left - m, b.top - m, b.right + m, b.bottom + m), Path.Direction.CW);
        hole.addPath(shape, dx, dy); hole.setFillType(Path.FillType.EVEN_ODD);
        c.drawPath(hole, blur(col, blur)); c.restore();
    }

    /** Thin lit edge: bright towards the top left, dark towards the bottom right. */
    public static void bevel(Canvas c, RectF r, float q, float w, int hi, int lo) {
        RectF i = in(r, w / 2); float d = Math.min(r.width(), r.height());
        Paint p = lin(i.left, i.top, i.left + d * .9f, i.bottom, new int[]{hi, a(hi, 0), a(lo, 0), lo}, new float[]{0, .38f, .62f, 1});
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(w);
        c.drawRoundRect(i, Math.max(0, q - w / 2), Math.max(0, q - w / 2), p);
    }

    // ---- materials ---------------------------------------------------------
    private static Bitmap grain, brush, wood, leather, paper;
    private static float hash(int x, int y, int s) { int h = x * 374761393 + y * 668265263 + s * 1274126177; h = (h ^ (h >>> 13)) * 1274126177; return ((h ^ (h >>> 16)) & 0xFFFFFF) / (float) 0xFFFFFF; }
    private static float sm(float t) { return t * t * (3 - 2 * t); }
    /** Value noise that repeats every (wx, wy) cells. */
    private static float vn(float x, float y, int wx, int wy, int s) {
        int x0 = (int) Math.floor(x), y0 = (int) Math.floor(y); float fx = sm(x - x0), fy = sm(y - y0);
        int xa = Math.floorMod(x0, wx), xb = Math.floorMod(x0 + 1, wx), ya = Math.floorMod(y0, wy), yb = Math.floorMod(y0 + 1, wy);
        float p = hash(xa, ya, s), q = hash(xb, ya, s), r = hash(xa, yb, s), t = hash(xb, yb, s);
        return (p + (q - p) * fx) + ((r + (t - r) * fx) - (p + (q - p) * fx)) * fy;
    }
    private static Bitmap tile(int w, int h, float[] v) {
        int[] px = new int[w * h]; for (int i = 0; i < px.length; i++) { int g = (int) clamp(v[i] * 255, 0, 255); px[i] = 0xFF000000 | g * 0x010101; }
        return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888);
    }
    public static synchronized Bitmap grain() {
        if (grain == null) { int n = 192; Random r = new Random(7); float[] v = new float[n * n]; for (int i = 0; i < v.length; i++) v[i] = .5f + (float) r.nextGaussian() * .085f; grain = tile(n, n, v); } return grain;
    }
    public static synchronized Bitmap brush() {
        if (brush == null) { int w = 512, h = 192; Random r = new Random(3); float[] v = new float[w * h];
            for (int y = 0; y < h; y++) { float row = (float) r.nextGaussian() * .055f; float[] n = new float[w]; for (int x = 0; x < w; x++) n[x] = (float) r.nextGaussian();
                float acc = 0; int k = 46; for (int x = -k; x < k; x++) acc += n[Math.floorMod(x, w)];
                for (int x = 0; x < w; x++) { acc += n[Math.floorMod(x + k, w)] - n[Math.floorMod(x - k, w)]; v[y * w + x] = .5f + row + acc / (float) Math.sqrt(2 * k) * .075f; } }
            brush = tile(w, h, v); } return brush;
    }
    public static synchronized Bitmap wood() {
        if (wood == null) { int w = 512, h = 384; float[] v = new float[w * h];
            for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
                float u = x / (float) w, t = y / (float) h;
                float warp = (vn(u * 2, t * 4, 2, 4, 11) - .5f) * .16f + (vn(u * 4, t * 10, 4, 10, 12) - .5f) * .05f;
                float ring = (float) Math.sin((t + warp) * 2 * Math.PI * 13) * .5f + .5f; ring = ring * ring;
                float fib = vn(u * 9, t * 192, 9, 192, 14) * .62f + vn(u * 26, t * 384, 26, 384, 15) * .38f;
                float pore = vn(u * 34, t * 384, 34, 384, 16); pore = pore > .80f ? (pore - .80f) * 1.3f : 0;
                v[y * w + x] = .30f + ring * .17f + fib * .27f - pore; }
            wood = tile(w, h, v); } return wood;
    }
    public static synchronized Bitmap leather() {
        if (leather == null) { int n = 256, g = 26; float[] d = new float[n * n], v = new float[n * n];
            for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) { float u = x * g / (float) n, t = y * g / (float) n; int cx = (int) u, cy = (int) t; float a = 9, b = 9;
                for (int j = -1; j <= 1; j++) for (int i = -1; i <= 1; i++) { int gx = Math.floorMod(cx + i, g), gy = Math.floorMod(cy + j, g); float px = cx + i + hash(gx, gy, 21), py = cy + j + hash(gx, gy, 22); float q = (float) Math.hypot(px - u, py - t); if (q < a) { b = a; a = q; } else if (q < b) b = q; }
                d[y * n + x] = Math.min(1, (b - a) * 2.1f); }
            for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) { float s = d[y * n + x], e = d[Math.floorMod(y + 1, n) * n + Math.floorMod(x + 1, n)]; v[y * n + x] = .5f + (s - e) * .62f - (1 - s) * .10f + .02f; }
            leather = tile(n, n, v); } return leather;
    }
    public static synchronized Bitmap paper() {
        if (paper == null) { int n = 256; Random r = new Random(5); float[] v = new float[n * n]; for (int y = 0; y < n; y++) for (int x = 0; x < n; x++) v[y * n + x] = .5f + (vn(x / 8f, y / 8f, 32, 32, 31) - .5f) * .10f + (vn(x / 2f, y / 3f, 128, 86, 32) - .5f) * .09f + (float) r.nextGaussian() * .025f; paper = tile(n, n, v); } return paper;
    }
    /** A tile laid over what is already drawn; mid grey leaves the colour alone. */
    public static Paint tex(Bitmap b, float scale, float alpha) { return tex(b, scale, scale, alpha, BlendMode.OVERLAY); }
    public static Paint tex(Bitmap b, float sx, float sy, float alpha, BlendMode m) {
        Paint p = fill(0xFF000000); BitmapShader s = new BitmapShader(b, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT); Matrix k = new Matrix(); k.setScale(sx, sy); s.setLocalMatrix(k);
        p.setShader(s); p.setAlpha((int) (clamp(alpha, 0, 1) * 255)); p.setBlendMode(m); return p;
    }

    // ---- text ----------------------------------------------------------------
    /** Text is laid out this much larger and scaled back, so letter spacing stays even at any drawing scale. */
    private static final float Z = 12f;
    public static Paint text(Typeface t, float size, int c) { Paint p = fill(c); p.setTypeface(t); p.setTextSize(size * Z); p.setSubpixelText(true); p.setLinearText(true); return p; }
    public static float width(String s, Paint p) { return p.measureText(s) / Z; }
    public static float size(Paint p) { return p.getTextSize() / Z; }
    public static void draw(Canvas c, String s, float x, float y, Paint p) { c.save(); c.translate(x, y); c.scale(1 / Z, 1 / Z); c.drawText(s, 0, 0, p); c.restore(); }
    public static void draw(Canvas c, String s, float x, float y, Paint p, Paint.Align al) { p.setTextAlign(al); draw(c, s, x, y, p); }
    public static boolean rtl(String s) {
        for (int i = 0; i < s.length(); i++) { char k = s.charAt(i); if ((k >= 0x590 && k < 0x700) || (k >= 0xFB1D && k < 0xFE00)) return true; if (Character.isLetter(k)) return false; } return false;
    }
    /** Shrinks the text down to min size, then cuts it with an ellipsis. Returns what to draw; the paint is updated. */
    public static String fit(String s, Paint p, float maxW, float minSize) {
        if (s == null) return ""; float w = width(s, p); if (w <= maxW) return s;
        float z = Math.max(minSize, size(p) * maxW / w); p.setTextSize(z * Z); w = width(s, p); if (w <= maxW * 1.005f) return s;
        int lo = 0, hi = s.length(); while (lo < hi) { int m = (lo + hi + 1) / 2; if (width(s.substring(0, m).trim() + "…", p) <= maxW) lo = m; else hi = m - 1; }
        return s.substring(0, lo).trim() + "…";
    }
    /** Draws a line that starts from the side its language starts from. */
    public static void line(Canvas c, String s, float l, float r, float y, Paint p) {
        if (rtl(s)) draw(c, s, r, y, p, Paint.Align.RIGHT); else draw(c, s, l, y, p, Paint.Align.LEFT);
    }
}

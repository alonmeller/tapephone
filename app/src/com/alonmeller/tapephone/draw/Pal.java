package com.alonmeller.tapephone.draw;

import android.graphics.Bitmap;
import android.graphics.Color;

/** Two printing colours taken from a cover. */
public final class Pal {
    public final int base, accent;
    public Pal(int b, int a) { base = b; accent = a; }
    public static Pal of(Bitmap art, int seed) {
        if (art == null) { float h = Math.floorMod(seed * 47, 360); return new Pal(Color.HSVToColor(new float[]{h, .55f, .30f}), Color.HSVToColor(new float[]{(h + 150) % 360, .55f, .95f})); }
        int n = 28; Bitmap s = Bitmap.createScaledBitmap(art, n, n, true); int[] px = new int[n * n]; s.getPixels(px, 0, n, 0, 0, n, n); float[] w = new float[512]; float[][] sum = new float[512][3]; float[] hsv = new float[3];
        for (int c : px) { int r = Color.red(c), g = Color.green(c), b = Color.blue(c), k = (r >> 5) << 6 | (g >> 5) << 3 | (b >> 5); w[k]++; sum[k][0] += r; sum[k][1] += g; sum[k][2] += b; }
        int best = 0; float bs = -1; for (int i = 0; i < 512; i++) if (w[i] > 0) { int c = mean(sum[i], w[i]); Color.colorToHSV(c, hsv); float q = w[i] * (.45f + hsv[1]); if (q > bs) { bs = q; best = c; } }
        int acc = 0xFFF2B441; float as = -1; for (int i = 0; i < 512; i++) if (w[i] > 1) { int c = mean(sum[i], w[i]); Color.colorToHSV(c, hsv); float dist = (Math.abs(Color.red(c) - Color.red(best)) + Math.abs(Color.green(c) - Color.green(best)) + Math.abs(Color.blue(c) - Color.blue(best))) / 765f; float q = (float) Math.sqrt(w[i]) * hsv[1] * hsv[2] * (.1f + dist); if (q > as) { as = q; acc = c; } }
        Color.colorToHSV(best, hsv); hsv[2] = Ink.clamp(hsv[2], .16f, .42f); hsv[1] = Math.min(hsv[1], .72f); int base = Color.HSVToColor(hsv); Color.colorToHSV(acc, hsv); hsv[2] = Math.max(hsv[2], .84f); hsv[1] = Ink.clamp(hsv[1], .25f, .80f); return new Pal(base, Color.HSVToColor(hsv));
    }
    private static int mean(float[] s, float n) { return Color.rgb((int) (s[0] / n), (int) (s[1] / n), (int) (s[2] / n)); }
}

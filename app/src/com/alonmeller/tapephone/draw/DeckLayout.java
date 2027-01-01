package com.alonmeller.tapephone.draw;

import android.graphics.RectF;

/** Where every part of the player sits, for any widget or screen size. All values are pixels. */
public final class DeckLayout {
    public static final int PREV = 0, PLAY = 1, PAUSE = 2, NEXT = 3;
    public final float w, h, d; public boolean wide;
    public RectF body = new RectF(), window = new RectF(), tape = new RectF(), strip = new RectF(), full = new RectF(), tray = new RectF(), brand = new RectF(), drawer = new RectF(), grille, card = new RectF(); public final RectF[] keys = {new RectF(), new RectF(), new RectF(), new RectF()};
    public float bodyR, windowR, ledX, ledY, ledR, lip;

    /** @param d pixels per dp */
    public DeckLayout(float w, float h, float d, float round) {
        this.w = w; this.h = h; this.d = d; float m = 5 * d; lip = 3.2f * d;
        float bw = w - 2 * m, bh = h - m * 2.1f - lip; if (bw / bh > 2.3f) bw = bh * 2.3f; if (bw / bh < .72f) bh = bw / .72f;
        float x = (w - bw) / 2, y = (h - lip - bh) / 2 - m * .2f; body.set(x, y, x + bw, y + bh); bodyR = Math.min(Math.min(bw, bh) * round, 34 * d);
        wide = bw / bh > 1.66f; float u = Math.min(bw / 330f, bh / (wide ? 165f : 270f)); // size of this player against the reference one
        float pad = Ink.clamp(10.5f * u, 6 * d, 20 * d), gap = Ink.clamp(5.5f * u, 3.5f * d, 11 * d), row = Ink.clamp(21 * u, 15 * d, 38 * d), A = TapeArt.H / TapeArt.W;
        float inset = Ink.clamp(4.6f * u, 3 * d, 9 * d);
        if (!wide) {
            float keysH = Ink.clamp(48 * u, 34 * d, bw * .24f), ww = bw - 2 * pad, avail = bh - pad - gap - row - gap - keysH - pad, need = (ww - 2 * inset) * A + 2 * inset;
            float winH = Math.min(avail, need), winW = Math.min(ww, (winH - 2 * inset) / A + 2 * inset), extra = avail - winH; float gr = 0;
            if (extra > 1) { float k = Math.min(extra * .34f, bw * .27f - keysH); if (k > 0) { keysH += k; extra -= k; } if (extra > 26 * d) { gr = extra - gap; } else { pad += extra * .0f; gap += extra / 3; } }
            float cx = body.centerX(), t = body.top + pad; window.set(cx - winW / 2, t, cx + winW / 2, t + winH); t += winH + gap; float l = body.left + pad, r = body.right - pad;
            float side = Ink.clamp(ww * .17f, 34 * d, 90 * d); strip.set(l + side, t + row * .08f, r - side, t + row * .92f); brand.set(l, t, l + side - gap, t + row); float fb = Math.min(row * 1.12f, side - gap); full.set(r - fb, t + row / 2 - fb / 2, r, t + row / 2 + fb / 2);
            ledR = Ink.clamp(2.3f * u, 1.8f * d, 4.5f * d); ledX = r - fb - gap * 1.2f - ledR; ledY = t + row / 2; t += row + gap;
            if (gr > 0) { grille = new RectF(l, t, r, t + gr); t += gr + gap; }
            tray.set(l, t, r, body.bottom - pad); cells(4, 1, u);
        } else {
            float winH = bh - 2 * pad - gap - row, tw = (winH - 2 * inset) / A, winW = tw + 2 * inset, col = bw - 3 * pad - winW, min = 76 * d; if (col < min) { winW -= min - col; col = min; winH = (winW - 2 * inset) * A + 2 * inset; } float mx = bh * .86f; if (col > mx) { float e = (col - mx); pad += e / 3; col = mx; }
            float l = body.left + pad, t = body.top + Math.max(0, (bh - (winH + gap + row)) / 2); window.set(l, t, l + winW, t + winH); strip.set(l + winW * .0f, t + winH + gap + row * .06f, l + winW, t + winH + gap + row * .94f);
            float r = body.right - pad, cl = r - col, fb = row * 1.08f; full.set(r - fb, t, r, t + fb); ledR = Ink.clamp(2.3f * u, 1.8f * d, 4f * d); ledX = r - fb - gap * 1.4f - ledR; ledY = t + fb / 2; brand.set(cl, t, ledX - ledR - gap, t + fb); tray.set(cl, t + fb + gap, r, t + winH + gap + row); cells(2, 2, u);
        }
        windowR = Ink.clamp(5.5f * u, 4 * d, 12 * d); tape.set(Ink.in(window, inset)); float th = tape.width() * A; tape.top = window.centerY() - th / 2; tape.bottom = tape.top + th;
        float dh = Ink.clamp(window.height() * .46f, 58 * d, Math.max(60 * d, 150 * d)); dh = Math.min(dh, window.height() * .80f); drawer.set(window.left, window.bottom - dh, window.right, window.bottom); card.set(Ink.in(body, 1.5f * d));
    }
    private void cells(int nx, int ny, float u) {
        float p = Ink.clamp(3f * u, 2.2f * d, 5 * d), g = Ink.clamp(2.6f * u, 2 * d, 5 * d), cw = (tray.width() - 2 * p - g * (nx - 1)) / nx, ch = (tray.height() - 2 * p - g * (ny - 1)) / ny; int[] order = nx == 4 ? new int[]{PREV, PLAY, PAUSE, NEXT} : new int[]{PLAY, PAUSE, PREV, NEXT};
        for (int i = 0; i < 4; i++) { float x = tray.left + p + (i % nx) * (cw + g), y = tray.top + p + (i / nx) * (ch + g); keys[order[i]].set(x, y, x + cw, y + ch); }
    }
    public float hubX(boolean left) { return tape.left + tape.width() * (left ? TapeArt.LX : TapeArt.RX) / TapeArt.W; }
    public float hubY() { return tape.top + tape.width() * TapeArt.HY / TapeArt.W; }
    public float mm() { return tape.width() / TapeArt.W; }
}

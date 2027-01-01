package com.alonmeller.tapephone;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import com.alonmeller.tapephone.draw.Ink;
import com.alonmeller.tapephone.draw.ShopArt;
import com.alonmeller.tapephone.draw.Fonts;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/** Pictures and small controls of the record shop. */
final class Shop {
    private Shop() {}
    // ---- pictures ---------------------------------------------------------------
    static final class Pics { Bitmap wood, bin, letters, shelf; final Bitmap[] sleeves = new Bitmap[3]; int w; }
    private static Pics pics; private static int want; private static final List<Runnable> then = new ArrayList<>(); private static final Handler ui = new Handler(Looper.getMainLooper());
    static Pics pics() { return pics; } static void drop() { pics = null; want = 0; }
    private static Bitmap load(Context c, String n, int w) throws IOException { BitmapFactory.Options o = new BitmapFactory.Options(); o.inPreferredConfig = Bitmap.Config.ARGB_8888; Bitmap b; try (InputStream in = c.getAssets().open("shop/" + n + ".webp")) { b = BitmapFactory.decodeStream(in, null, o); } if (b == null) throw new IOException(n); if (w >= b.getWidth()) return b; Bitmap s = Bitmap.createScaledBitmap(b, w, Math.round(b.getHeight() * w / (float) b.getWidth()), true); b.recycle(); return s; }
    static void load(Context x, int w, Runnable done) {
        if (pics != null && pics.w == w) { if (done != null) done.run(); return; } if (done != null) then.add(done); if (want == w) return; want = w; final Context c = x.getApplicationContext();
        new Thread(() -> { Pics p = new Pics(); p.w = w; try { p.wood = load(c, "board", w); p.bin = load(c, "bin", w); p.letters = load(c, "letters", w); p.shelf = load(c, "shelf", w); for (int i = 0; i < 3; i++) p.sleeves[i] = load(c, "s" + i, w); } catch (IOException | RuntimeException | OutOfMemoryError e) { android.util.Log.e("Tapephone", "shop", e); p = null; } final Pics r = p; ui.post(() -> { if (want != w) return; if (r == null) { want = 0; return; } pics = r; List<Runnable> d = new ArrayList<>(then); then.clear(); for (Runnable q : d) q.run(); }); }, "shop").start();
    }

    // ---- controls: every one of them answers with a small vibration ------------------------
    abstract static class Piece extends View {
        final float d; Piece(Context c, String says, Runnable r) { super(c); d = getResources().getDisplayMetrics().density; setContentDescription(says); setClickable(true); setFocusable(true); setOnClickListener(v -> { Sounds.get(getContext()).tick(); r.run(); }); setDefaultFocusHighlightEnabled(true); }
        @Override public void drawableStateChanged() { super.drawableStateChanged(); invalidate(); } @Override public void setSelected(boolean b) { super.setSelected(b); invalidate(); }
    }
    /** Small enamel plate with a word on it; the chosen one stands out. */
    static final class Plate extends Piece {
        private final String s; Plate(Context c, String s, String says, Runnable r) { super(c, says, r); this.s = s; }
        @Override protected void onMeasure(int w, int h) { setMeasuredDimension((int) (78 * d), (int) (48 * d)); }
        @Override protected void onDraw(Canvas g) {
            boolean on = isSelected(); float dn = isPressed() ? 1.2f * d : 0; RectF r = new RectF(4 * d, 5 * d + dn, getWidth() - 4 * d, getHeight() - 6 * d + dn); float q = 4 * d; if (on) { Ink.shadow(g, r, q, .8f * d, 2 * d, 2.6f * d, 0x99000000); g.drawRoundRect(r, q, q, Ink.vert(r.top, r.bottom, 0xFFFBF4E3, 0xFFEFE3C8, 0xFFDCCDAB)); g.drawRoundRect(Ink.in(r, 2.6f * d), 2.4f * d, 2.4f * d, Ink.stroke(0x40211913, 1 * d)); } else { g.drawRoundRect(r, q, q, Ink.fill(0x4D120A05)); g.drawRoundRect(Ink.in(r, .6f * d), q, q, Ink.stroke(0x66F3E8CF, 1.1f * d)); }
            Paint p = Ink.text(Fonts.print(1), 27 * d, on ? ShopArt.INK : ShopArt.CREAM); Ink.draw(g, s, r.centerX(), r.centerY() + Ink.size(p) * .29f, p, Paint.Align.CENTER);
        }
    }
    /** Icon painted on the wood. */
    static final class Glyph extends Piece {
        static final int FIND = 0, BRUSH = 1, BACK = 2, CLOSE = 3; private final int kind; Glyph(Context c, int kind, String says, Runnable r) { super(c, says, r); this.kind = kind; }
        @Override protected void onMeasure(int w, int h) { setMeasuredDimension((int) (48 * d), (int) (48 * d)); }
        @Override protected void onDraw(Canvas g) {
            float x = getWidth() / 2f, y = getHeight() / 2f, z = 9.5f * d; if (isPressed()) g.drawCircle(x, y, 21 * d, Ink.fill(0x33000000)); for (int k = 0; k < 2; k++) { g.save(); if (k == 0) g.translate(.6f * d, 1.1f * d); Paint p = Ink.round(k == 0 ? 0x66000000 : ShopArt.CREAM, 2.5f * d);
                switch (kind) {
                    case FIND: g.drawCircle(x - z * .16f, y - z * .16f, z * .70f, p); g.drawLine(x + z * .38f, y + z * .38f, x + z, y + z, p); break;
                    case BACK: g.drawLine(x - z, y, x + z, y, p); g.drawLine(x + z, y, x + z * .25f, y - z * .75f, p); g.drawLine(x + z, y, x + z * .25f, y + z * .75f, p); break;
                    case CLOSE: g.drawLine(x - z * .75f, y - z * .75f, x + z * .75f, y + z * .75f, p); g.drawLine(x - z * .75f, y + z * .75f, x + z * .75f, y - z * .75f, p); break;
                    default: { g.save(); g.rotate(45, x, y); Paint f = Ink.fill(p.getColor()); g.drawRoundRect(new RectF(x - 2.1f * d, y - z * 1.25f, x + 2.1f * d, y + z * .10f), 2 * d, 2 * d, f); g.drawRect(x - 3.4f * d, y + z * .20f, x + 3.4f * d, y + z * .46f, f); android.graphics.Path q = new android.graphics.Path(); q.moveTo(x - 3.4f * d, y + z * .56f); q.lineTo(x + 3.4f * d, y + z * .56f); q.quadTo(x + 3.2f * d, y + z * 1.05f, x, y + z * 1.42f); q.quadTo(x - 3.2f * d, y + z * 1.05f, x - 3.4f * d, y + z * .56f); q.close(); g.drawPath(q, f); g.restore(); }
                } g.restore(); }
        }
    }
    /** The letters on the side post. A finger that slides over them flips through the bin. */
    static final class Index extends View {
        interface On { void letter(String s, boolean done); } private final float d; private List<String> l = new ArrayList<>(); private final On on; private int at = -1; Index(Context c, On on) { super(c); this.on = on; d = getResources().getDisplayMetrics().density; setContentDescription(c.getString(R.string.shop_index)); }
        void letters(List<String> s) { l = s; at = -1; invalidate(); } private float top() { return 8 * d; } private float step() { return l.isEmpty() ? 1 : Math.min(34 * d, (getHeight() - 16 * d) / l.size()); } private float from() { return top() + Math.max(0, (getHeight() - 16 * d - step() * l.size()) / 2); }
        @Override protected void onDraw(Canvas g) { Pics p = pics; if (p != null) ShopArt.post(g, new RectF(0, 0, getWidth(), getHeight()), p.wood, 0x2E000000); g.drawRect(0, 0, getWidth(), getHeight(), Ink.horz(0, getWidth(), 0x22000000, 0x00000000, 0x22000000)); float s = step(), y = from(); Paint q = Ink.text(Fonts.print(1), Math.min(22 * d, s * .92f), ShopArt.CREAM); for (int i = 0; i < l.size(); i++) { q.setColor(i == at ? 0xFFFFC46B : ShopArt.CREAM); Ink.draw(g, l.get(i), getWidth() / 2f, y + s * (i + .5f) + Ink.size(q) * .29f, q, Paint.Align.CENTER); } }
        @Override public boolean onTouchEvent(MotionEvent e) { switch (e.getActionMasked()) { case MotionEvent.ACTION_DOWN: getParent().requestDisallowInterceptTouchEvent(true); case MotionEvent.ACTION_MOVE: { int i = (int) Ink.clamp((e.getY() - from()) / step(), 0, l.size() - 1); if (!l.isEmpty() && i != at) { at = i; Sounds.get(getContext()).light(); on.letter(l.get(i), false); invalidate(); } return true; } case MotionEvent.ACTION_UP: case MotionEvent.ACTION_CANCEL: at = -1; on.letter(null, true); invalidate(); return true; default: return true; } }
    }
}

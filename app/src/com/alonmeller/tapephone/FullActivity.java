package com.alonmeller.tapephone;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.window.OnBackInvokedDispatcher;
import com.alonmeller.tapephone.draw.DeckLayout;
import com.alonmeller.tapephone.draw.Fonts;
import com.alonmeller.tapephone.draw.Ink;
import com.alonmeller.tapephone.draw.Look;
import java.io.InputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Just the player, the tape and the music: on a desk, a beach, a street, plain black, or floating over the home screen. */
public final class FullActivity extends Activity {
    static final int DESK = 0, BEACH = 1, STREET = 2, BLACK = 3, HOME = 4, COUNT = 5; private static final int[] LIGHT = {1, 0, 4, -1, -1};
    private Stage stage; private boolean blur; private int behind = -1;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); Window w = getWindow(); w.setDecorFitsSystemWindows(false); WindowManager.LayoutParams a = w.getAttributes(); a.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES; w.setAttributes(a); stage = new Stage(this); setContentView(stage); bars();
        if (android.os.Build.VERSION.SDK_INT >= 33) getOnBackInvokedDispatcher().registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::back);
    }
    private void bars() { WindowInsetsController k = getWindow().getInsetsController(); if (k != null) { k.hide(WindowInsets.Type.systemBars()); k.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE); } }
    private void back() { if (!stage.deck.closeCard()) finish(); } @SuppressWarnings("deprecation") @Override public void onBackPressed() { back(); }
    @Override public void onWindowFocusChanged(boolean f) { super.onWindowFocusChanged(f); if (f) bars(); }
    @Override protected void onStart() { super.onStart(); stage.deck.start(); awake(); } @Override protected void onStop() { super.onStop(); stage.deck.stop(); }
    private void awake() { if (Store.get(this).awake()) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); }
    /** Shows the home screen, softened, behind the player. Phones that cannot do this get the album cover instead. */
    private void behind(boolean on) { if (behind == (on ? 1 : 0)) return; behind = on ? 1 : 0; Window w = getWindow(); blur = on && getWindowManager().isCrossWindowBlurEnabled(); WindowManager.LayoutParams a = w.getAttributes(); if (blur) { w.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND); a.setBlurBehindRadius((int) (34 * getResources().getDisplayMetrics().density)); } else { w.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND); a.setBlurBehindRadius(0); } w.setAttributes(a); }

    private final class Stage extends View implements LiveDeck.Host {
        final LiveDeck deck; private final Bitmap[] pic = new Bitmap[COUNT]; private final boolean[] asked = new boolean[COUNT]; private final ExecutorService io = Executors.newSingleThreadExecutor(); private final Paint p = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG); private final Matrix m = new Matrix(); private final float d; private int scene; private float drag, ox, oy, sx, sy; private boolean swiping, settling, held; private long setFrom; private float setStart, setEnd; private int setTo; private VelocityTracker vt; private Bitmap shade; private int shadeFor = -1; private float shadeX, shadeY, shadeK = 1; private long hintAt; private Bitmap coverSoft, coverOf;
        Stage(Context c) { super(c); d = getResources().getDisplayMetrics().density; deck = new LiveDeck(c, this); scene = Math.floorMod(Store.get(c).scene(), COUNT); behind(scene == HOME); light(); hintAt = Store.get(c).p.getInt("hint", 0) < 3 ? SystemClock.uptimeMillis() : 0; if (hintAt > 0) Store.get(c).p.edit().putInt("hint", Store.get(c).p.getInt("hint", 0) + 1).apply(); setContentDescription(getString(R.string.full)); }
        private void light() { Look k = Store.get(getContext()).lookCopy(); if (LIGHT[scene] >= 0) { k.light = LIGHT[scene]; k.lightAmt = scene == BEACH ? .2f : scene == DESK ? .55f : .62f; } deck.look(k); }
        @Override protected void onSizeChanged(int w, int h, int ow, int oh) { float dw, dh; if (h > w) { dw = Math.min(w * .945f, 620 * d); dh = Math.min(h * .70f, dw / .80f); } else { dh = h * .90f; dw = Math.min(w * .93f, dh * 2.02f); } ox = (w - dw) / 2; oy = (h - dh) / 2 - (h > w ? h * .012f : 0); shade = null; shadeFor = -1; deck.size(dw, dh, Math.min(d * 1.12f, d * dw / (350 * d))); load(scene); }
        private void load(int s) { if (s > STREET || pic[s] != null || asked[s]) return; asked[s] = true; io.execute(() -> { Bitmap b = null; try (InputStream in = getAssets().open("scenes/" + new String[]{"desk", "beach", "street"}[s] + ".webp")) { b = BitmapFactory.decodeStream(in); } catch (Exception ignored) { } final Bitmap r = b; post(() -> { pic[s] = r; invalidate(); }); }); }

        private void scene(Canvas g, int s, float dx) {
            int w = getWidth(), h = getHeight(); g.save(); g.translate(dx, 0); g.clipRect(0, 0, w, h);
            if (s <= STREET) { Bitmap b = pic[s]; if (b == null) { load(s); g.drawColor(new int[]{0xFF4A3020, 0xFFCDB58A, 0xFF15121E}[s]); } else { m.reset(); boolean side = w > h; float bw = side ? b.getHeight() : b.getWidth(), bh = side ? b.getWidth() : b.getHeight(), k = Math.max(w / bw, h / bh); if (side) { m.postRotate(-90); m.postTranslate(0, b.getWidth()); } m.postScale(k, k); m.postTranslate((w - bw * k) / 2, (h - bh * k) / 2); g.drawBitmap(b, m, p); } }
            else if (s == BLACK) g.drawColor(0xFF000000); else if (blur) g.drawColor(0x52000000);
            else { Bitmap a = MediaHub.get(getContext()).track().art; if (a != null && a != coverOf) { coverOf = a; Bitmap q = Bitmap.createScaledBitmap(a, 12, 12, true); coverSoft = Bitmap.createScaledBitmap(Bitmap.createScaledBitmap(q, 48, 48, true), 220, 220, true); } if (a == null || coverSoft == null) g.drawColor(0xFF2B3A44); else { float k = Math.max(w, h) * 1.15f; g.drawBitmap(coverSoft, null, new RectF((w - k) / 2, (h - k) / 2, (w + k) / 2, (h + k) / 2), p); g.drawColor(0x66000000); } } g.restore();
        }
        /** Shadow that the player throws on the surface: short and hard in the sun, wide and soft indoors. */
        private void shade(Canvas g) {
            DeckLayout L = deck.layout(); if (L == null || scene == BLACK) return; if (shade == null || shadeFor != scene) { shadeFor = scene; boolean sun = scene == BEACH; float bl = (sun ? 7 : 24) * d, off = (sun ? 20 : 15) * d; shadeK = 4; int m = (int) ((bl * 2.2f) / shadeK) + 2; shade = Bitmap.createBitmap((int) (L.body.width() / shadeK) + 2 * m, (int) (L.body.height() / shadeK) + 2 * m, Bitmap.Config.ARGB_8888); Paint q = Ink.fill(sun ? 0xA8142A3C : scene == STREET ? 0xD0000008 : 0xB4100804); q.setMaskFilter(new BlurMaskFilter(Math.max(.6f, bl / shadeK), BlurMaskFilter.Blur.NORMAL)); float r = L.bodyR / shadeK; new Canvas(shade).drawRoundRect(new RectF(m, m, m + L.body.width() / shadeK, m + L.body.height() / shadeK), r, r, q); shadeX = L.body.left - m * shadeK + off * .72f; shadeY = L.body.top - m * shadeK + off; }
            g.drawBitmap(shade, null, new RectF(ox + shadeX, oy + shadeY, ox + shadeX + shade.getWidth() * shadeK, oy + shadeY + shade.getHeight() * shadeK), p);
        }
        @Override protected void onDraw(Canvas g) {
            int w = getWidth(); if (settling) { float t = Math.min(1, (SystemClock.uptimeMillis() - setFrom) / 260f), e = 1 - (1 - t) * (1 - t) * (1 - t); drag = setStart + (setEnd - setStart) * e; if (t >= 1) settled(); invalidate(); }
            scene(g, scene, drag); if (drag != 0) { int s = Math.floorMod(scene + (drag < 0 ? 1 : -1), COUNT); scene(g, s, drag < 0 ? drag + w : drag - w); } if (deck.ready()) shade(g); g.save(); g.translate(ox, oy); deck.draw(g); g.restore(); if (hintAt > 0) hint(g);
        }
        private void hint(Canvas g) { float t = (SystemClock.uptimeMillis() - hintAt) / 1000f; if (t > 5) { hintAt = 0; return; } float a = Math.min(1, Math.min(t / .4f, (5 - t) / .5f)); Paint q = Ink.text(Fonts.marker(), 19 * d, Ink.a(0xFF23262B, a)); String s = getString(R.string.swipe_hint); float tw = Ink.width(s, q), cx = getWidth() / 2f, cy = getHeight() > getWidth() ? getHeight() - 74 * d : getHeight() - 24 * d; RectF r = new RectF(cx - tw / 2 - 18 * d, cy - 21 * d, cx + tw / 2 + 18 * d, cy + 13 * d); g.save(); g.rotate(-1.2f, cx, cy); g.drawRect(r, Ink.fill(Ink.a(0xFFE9D79F, a * .94f))); Ink.draw(g, s, cx, cy + 2 * d, q, Paint.Align.CENTER); g.restore(); invalidate(); }

        private void settled() { settling = false; drag = 0; if (setTo != scene) { scene = setTo; Store.get(getContext()).p.edit().putInt("scene", scene).apply(); shade = null; behind(scene == HOME); light(); load((scene + 1) % COUNT); } }
        private void follow(MotionEvent e) { float dx = e.getX() - sx, slop = 9 * d; if (!swiping && Math.abs(dx) > slop && Math.abs(dx) > Math.abs(e.getY() - sy)) { swiping = true; sx += Math.signum(dx) * slop; hintAt = 0; } if (swiping) { drag = e.getX() - sx; if ((scene == HOME - 1 && drag < 0) || (scene == 0 && drag > 0)) behind(true); invalidate(); } }
        private void letGo(MotionEvent e) { held = false; MotionEvent c = MotionEvent.obtain(e); c.setAction(MotionEvent.ACTION_CANCEL); deck.touch(c, ox, oy); c.recycle(); }
        @Override public boolean onTouchEvent(MotionEvent e) {
            if (!swiping && e.getActionMasked() != MotionEvent.ACTION_DOWN && vt == null) { deck.touch(e, ox, oy); return true; }
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN: if (settling) settled(); held = deck.touch(e, ox, oy); if (held && !deck.loose()) { vt = null; return true; } vt = VelocityTracker.obtain(); vt.addMovement(e); sx = e.getX(); sy = e.getY(); swiping = false; return true;
                case MotionEvent.ACTION_MOVE: if (vt == null) return true; vt.addMovement(e); follow(e); if (held) { if (swiping) letGo(e); else deck.touch(e, ox, oy); } return true;
                case MotionEvent.ACTION_UP: case MotionEvent.ACTION_CANCEL: {
                    if (vt == null) return true; boolean up = e.getActionMasked() == MotionEvent.ACTION_UP; vt.addMovement(e); if (up) follow(e); vt.computeCurrentVelocity(1000); float v = vt.getXVelocity(); vt.recycle(); vt = null; if (!swiping) { if (held) deck.touch(e, ox, oy); else deck.closeCard(); held = false; return true; } if (held) letGo(e); swiping = false;
                    boolean go = up && drag != 0 && (Math.abs(drag) > getWidth() * .30f || (Math.abs(v) > 420 * d && Math.signum(v) == Math.signum(drag))); setStart = drag; setEnd = go ? Math.signum(drag) * getWidth() : 0; setTo = go ? Math.floorMod(scene + (drag < 0 ? 1 : -1), COUNT) : scene; setFrom = SystemClock.uptimeMillis(); settling = true; if (!go) behind(scene == HOME); invalidate(); return true; }
                default: return true;
            }
        }
        @Override public void redraw() { postInvalidateOnAnimation(); } @Override public void fullKey() { if (!MediaHub.allowed(getContext())) startActivity(new Intent(getContext(), MainActivity.class)); finish(); } @Override public void openApp(String k) { Intent i = getPackageManager().getLaunchIntentForPackage(k); if (i != null) { startActivity(i); finish(); } } @Override public void stickersMoved(Look k) { } @Override public void stickerPicked(int i) { }
        @Override protected void onDetachedFromWindow() { super.onDetachedFromWindow(); io.shutdown(); }
    }
}

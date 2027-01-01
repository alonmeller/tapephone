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

/** Just the player and the music: the phone itself as an old Walkman, or the deck on a desk, a beach, a street, plain black, or floating over the home screen. */
public final class FullActivity extends Activity {
    static final int WALK = 0, DESK = 1, BEACH = 2, STREET = 3, BLACK = 4, HOME = 5, COUNT = 6; private static final int[] LIGHT = {-1, 1, 0, 4, -1, -1};
    private Stage stage; private boolean blur, fromShop; private int behind = -1; private static Library.Album album; private static String albumApp; private static FullActivity shown;
    /** Opens the Walkman and puts an album into it. */
    static void insert(Activity a, Library.Album b, String pkg) { album = b; albumApp = pkg; a.startActivity(new Intent(a, FullActivity.class).putExtra("shop", true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); a.overridePendingTransition(R.anim.fade_in, R.anim.hold); }
    /** The music has started in its own app: back to the player. */
    static void front(Context c) { if (shown == null) return; try { c.startActivity(new Intent(c, FullActivity.class).putExtra("back", true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT | Intent.FLAG_ACTIVITY_SINGLE_TOP)); } catch (RuntimeException ignored) { } shown.stage.postDelayed(() -> { if (shown == null || !shown.small()) return; try { for (android.app.ActivityManager.AppTask t : ((android.app.ActivityManager) c.getSystemService(ACTIVITY_SERVICE)).getAppTasks()) if (t.getTaskInfo().taskId == shown.getTaskId()) t.moveToFront(); } catch (RuntimeException ignored) { } }, 900); }
    /** While the music app is in front, the Walkman waits as a small window in the corner. */
    private void shrink() { if (stage.scene != WALK || isInMultiWindowMode() || !getPackageManager().hasSystemFeature(android.content.pm.PackageManager.FEATURE_PICTURE_IN_PICTURE)) return; try { int w = stage.getWidth(), h = Math.min(stage.getHeight(), (int) (w * 2.38f)); pip = enterPictureInPictureMode(new android.app.PictureInPictureParams.Builder().setAspectRatio(new android.util.Rational(w, h)).build()); } catch (RuntimeException ignored) { } }
    /** Nobody waits for the small window any more. */
    static void tidy() { if (shown != null && shown.small()) shown.finish(); }
    private boolean pip; private boolean small() { return isInPictureInPictureMode() || (pip && stage.wide > 0 && stage.getWidth() < stage.wide * .6f); } @Override public void onPictureInPictureModeChanged(boolean in, android.content.res.Configuration k) { super.onPictureInPictureModeChanged(in, k); stage.invalidate(); if (!in) { pip = false; bars(); } }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); shown = this; fromShop = getIntent().getBooleanExtra("shop", false); setVolumeControlStream(android.media.AudioManager.STREAM_MUSIC); Window w = getWindow(); w.setDecorFitsSystemWindows(false); WindowManager.LayoutParams a = w.getAttributes(); a.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES; w.setAttributes(a); stage = new Stage(this); setContentView(stage); bars(); turn(stage.scene); if (b != null) album = null; take();
        if (android.os.Build.VERSION.SDK_INT >= 33) getOnBackInvokedDispatcher().registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::back);
    }
    private void bars() { WindowInsetsController k = getWindow().getInsetsController(); if (k != null) { k.hide(WindowInsets.Type.systemBars()); k.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE); } }
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); setIntent(i); if (i.getBooleanExtra("shop", false)) fromShop = true; take(); }
    private void take() { if (album == null) return; final Library.Album a = album; final String k = albumApp; album = null; stage.insert(a, k); }
    /** The Walkman is held upright, like the real one; the other places turn with the phone. */
    private void turn(int scene) { setRequestedOrientation(scene == WALK ? android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT : android.content.pm.ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR); }
    private void leave() { if (fromShop) startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)); finish(); overridePendingTransition(R.anim.hold, R.anim.fade_out); }
    @Override protected void onDestroy() { super.onDestroy(); if (shown != this) return; shown = null; Starter s = Starter.current(); if (s != null && s.state != Starter.PLAYING && !isChangingConfigurations()) s.stop(); }
    private void back() { if (!(stage.scene == WALK ? stage.walk.closeCard() : stage.deck.closeCard())) leave(); } @SuppressWarnings("deprecation") @Override public void onBackPressed() { back(); }
    @Override public void onWindowFocusChanged(boolean f) { super.onWindowFocusChanged(f); if (f) bars(); }
    @Override protected void onStart() { super.onStart(); stage.walk.start(); stage.live = true; if (stage.scene != WALK) stage.wakeDeck(); awake(); } @Override protected void onStop() { super.onStop(); stage.live = false; if (stage.deckOn) stage.deck.stop(); stage.deckOn = false; stage.walk.stop(); }
    private void awake() { if (Store.get(this).awake()) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); }
    /** Shows the home screen, softened, behind the player. Phones that cannot do this get the album cover instead. */
    private void behind(boolean on) { if (behind == (on ? 1 : 0)) return; behind = on ? 1 : 0; setTranslucent(on); Window w = getWindow(); blur = on && getWindowManager().isCrossWindowBlurEnabled(); WindowManager.LayoutParams a = w.getAttributes(); if (blur) { w.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND); a.setBlurBehindRadius((int) (34 * getResources().getDisplayMetrics().density)); } else { w.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND); a.setBlurBehindRadius(0); } w.setAttributes(a); }

    private final class Stage extends View implements LiveDeck.Host, Walkman.Host {
        final LiveDeck deck; final Walkman walk; private final Bitmap[] pic = new Bitmap[COUNT]; private final boolean[] asked = new boolean[COUNT]; private final ExecutorService io = Executors.newSingleThreadExecutor(); private final Paint p = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG); private final Matrix m = new Matrix(); private final float d; private int scene; private float drag, ox, oy, sx, sy; private boolean swiping, settling, held; private long setFrom; private float setStart, setEnd; private int setTo; private VelocityTracker vt; private Bitmap shade; private int shadeFor = -1; private float shadeX, shadeY, shadeK = 1; private long hintAt; private Bitmap coverSoft, coverOf;
        Stage(Context c) { super(c); d = getResources().getDisplayMetrics().density; deck = new LiveDeck(c, this); walk = new Walkman(c, this); scene = Math.floorMod(Store.get(c).scene(), COUNT); behind(scene == HOME); light(); hintAt = Store.get(c).p.getInt("hint", 0) < 3 ? SystemClock.uptimeMillis() : 0; if (hintAt > 0) Store.get(c).p.edit().putInt("hint", Store.get(c).p.getInt("hint", 0) + 1).apply(); setContentDescription(getString(R.string.full)); }
        /** The deck is built only when its turn comes; until then the Walkman has the memory to itself. */
        boolean live, deckOn; void wakeDeck() { if (deckOn || !live) return; deckOn = true; deck.start(); fit(); }
        private int side; private int turned() { android.view.Display q = getDisplay(); int r = q == null ? 0 : q.getRotation(); return isInMultiWindowMode() ? 0 : r == android.view.Surface.ROTATION_90 ? 1 : r == android.view.Surface.ROTATION_270 ? 2 : 0; }
        private void upright(Canvas g) { if (side == 1) { g.translate(0, getHeight()); g.rotate(-90); } else if (side == 2) { g.translate(getWidth(), 0); g.rotate(90); } }
        private MotionEvent upright(MotionEvent e) { if (side == 0) return e; MotionEvent c = MotionEvent.obtain(e); Matrix q = new Matrix(); if (side == 1) { q.setRotate(90); q.postTranslate(getHeight(), 0); } else { q.setRotate(-90); q.postTranslate(0, getWidth()); } c.transform(q); return c; }
        private void light() { Look k = Store.get(getContext()).lookCopy(); if (LIGHT[scene] >= 0) { k.light = LIGHT[scene]; k.lightAmt = scene == BEACH ? .2f : scene == DESK ? .55f : .62f; } deck.look(k); }
        private int wide, high; private boolean tiny() { return small() && wide > 0 && getWidth() < wide * .75f; }
        @Override protected void onSizeChanged(int w, int h, int ow, int oh) { if (small() && wide > 0) { invalidate(); return; } if (w == wide && h == high) return; wide = w; high = h; side = h >= w ? 0 : turned(); if (side == 0) walk.size(w, h); else walk.size(h, w); fit(); load(scene); }
        private void fit() { int w = getWidth(), h = getHeight(); if (w == 0 || h == 0) return; float dw, dh; if (h > w) { dw = Math.min(w * .945f, 620 * d); dh = Math.min(h * .70f, dw / .80f); } else { dh = h * .90f; dw = Math.min(w * .93f, dh * 2.02f); } ox = (w - dw) / 2; oy = (h - dh) / 2 - (h > w ? h * .012f : 0); shade = null; shadeFor = -1; if (deckOn) deck.size(dw, dh, Math.min(d * 1.12f, d * dw / (350 * d))); }
        private void load(int s) { if (s > STREET || s < DESK || pic[s] != null || asked[s]) return; asked[s] = true; io.execute(() -> { Bitmap b = null; try (InputStream in = getAssets().open("scenes/" + new String[]{"", "desk", "beach", "street"}[s] + ".webp")) { b = BitmapFactory.decodeStream(in); } catch (Exception ignored) { } final Bitmap r = b; post(() -> { pic[s] = r; invalidate(); }); }); }

        private void scene(Canvas g, int s, float dx) {
            int w = getWidth(), h = getHeight(); g.save(); g.translate(dx, 0); g.clipRect(0, 0, w, h);
            if (s == WALK) { upright(g); walk.draw(g); }
            else if (s <= STREET) { Bitmap b = pic[s]; if (b == null) { load(s); g.drawColor(new int[]{0, 0xFF4A3020, 0xFFCDB58A, 0xFF15121E}[s]); } else { m.reset(); boolean side = w > h; float bw = side ? b.getHeight() : b.getWidth(), bh = side ? b.getWidth() : b.getHeight(), k = Math.max(w / bw, h / bh); if (side) { m.postRotate(-90); m.postTranslate(0, b.getWidth()); } m.postScale(k, k); m.postTranslate((w - bw * k) / 2, (h - bh * k) / 2); g.drawBitmap(b, m, p); } }
            else if (s == BLACK) g.drawColor(0xFF000000); else if (blur) g.drawColor(0x52000000);
            else { Bitmap a = MediaHub.get(getContext()).track().art; if (a != null && a != coverOf) { coverOf = a; Bitmap q = Bitmap.createScaledBitmap(a, 12, 12, true); coverSoft = Bitmap.createScaledBitmap(Bitmap.createScaledBitmap(q, 48, 48, true), 220, 220, true); } if (a == null || coverSoft == null) g.drawColor(0xFF2B3A44); else { float k = Math.max(w, h) * 1.15f; g.drawBitmap(coverSoft, null, new RectF((w - k) / 2, (h - k) / 2, (w + k) / 2, (h + k) / 2), p); g.drawColor(0x66000000); } } g.restore();
        }
        /** Shadow that the player throws on the surface: short and hard in the sun, wide and soft indoors. */
        private void shade(Canvas g) {
            DeckLayout L = deck.layout(); int at = deckAt(); if (L == null || at == BLACK) return; if (shade == null || shadeFor != at) { shadeFor = at; int scene = at; boolean sun = scene == BEACH; float bl = (sun ? 7 : 24) * d, off = (sun ? 20 : 15) * d; shadeK = 4; int m = (int) ((bl * 2.2f) / shadeK) + 2; shade = Bitmap.createBitmap((int) (L.body.width() / shadeK) + 2 * m, (int) (L.body.height() / shadeK) + 2 * m, Bitmap.Config.ARGB_8888); Paint q = Ink.fill(sun ? 0xA8142A3C : scene == STREET ? 0xD0000008 : 0xB4100804); q.setMaskFilter(new BlurMaskFilter(Math.max(.6f, bl / shadeK), BlurMaskFilter.Blur.NORMAL)); float r = L.bodyR / shadeK; new Canvas(shade).drawRoundRect(new RectF(m, m, m + L.body.width() / shadeK, m + L.body.height() / shadeK), r, r, q); shadeX = L.body.left - m * shadeK + off * .72f; shadeY = L.body.top - m * shadeK + off; }
            g.drawBitmap(shade, null, new RectF(ox + shadeX, oy + shadeY, ox + shadeX + shade.getWidth() * shadeK, oy + shadeY + shade.getHeight() * shadeK), p);
        }
        @Override protected void onDraw(Canvas g) {
            if (tiny()) { g.drawColor(0xFF050505); float z = Math.min(getWidth() / (float) wide, getHeight() / (float) high); g.translate((getWidth() - wide * z) / 2, (getHeight() - high * z) / 2); g.scale(z, z); walk.draw(g); return; }
            int w = getWidth(); if (settling) { float t = Math.min(1, (SystemClock.uptimeMillis() - setFrom) / 260f), e = 1 - (1 - t) * (1 - t) * (1 - t); drag = setStart + (setEnd - setStart) * e; if (t >= 1) settled(); invalidate(); }
            scene(g, scene, drag); if (drag != 0) { int s = Math.floorMod(scene + (drag < 0 ? 1 : -1), COUNT); scene(g, s, drag < 0 ? drag + w : drag - w); } int at = deckAt(); if (at != WALK) { float dx = scene == WALK ? (drag < 0 ? drag + w : drag - w) : drag != 0 && Math.floorMod(scene + (drag < 0 ? 1 : -1), COUNT) == WALK ? drag : 0; g.save(); g.translate(dx, 0); if (deck.ready()) shade(g); g.translate(ox, oy); deck.draw(g); g.restore(); } if (hintAt > 0) hint(g);
        }
        private void hint(Canvas g) { float t = (SystemClock.uptimeMillis() - hintAt) / 1000f; if (t > 5) { hintAt = 0; return; } float a = Math.min(1, Math.min(t / .4f, (5 - t) / .5f)); Paint q = Ink.text(Fonts.marker(), 19 * d, Ink.a(0xFF23262B, a)); String s = getString(R.string.swipe_hint); float tw = Ink.width(s, q), cx = getWidth() / 2f, cy = scene == WALK ? getHeight() * .56f : getHeight() > getWidth() ? getHeight() - 74 * d : getHeight() - 24 * d; RectF r = new RectF(cx - tw / 2 - 18 * d, cy - 21 * d, cx + tw / 2 + 18 * d, cy + 13 * d); g.save(); g.rotate(-1.2f, cx, cy); g.drawRect(r, Ink.fill(Ink.a(0xFFE9D79F, a * .94f))); Ink.draw(g, s, cx, cy + 2 * d, q, Paint.Align.CENTER); g.restore(); invalidate(); }

        /** The place the deck stands in now: while the Walkman slides away, the one that comes after it. */
        private int deckAt() { return scene != WALK ? scene : drag == 0 ? WALK : Math.floorMod(scene + (drag < 0 ? 1 : -1), COUNT); }
        private void settled() { settling = false; drag = 0; if (setTo != scene) { scene = setTo; Store.get(getContext()).p.edit().putInt("place", scene).apply(); shade = null; behind(scene == HOME); light(); turn(scene); if (scene != WALK) wakeDeck(); load((scene + 1) % COUNT); } }
        private void follow(MotionEvent e) { float dx = e.getX() - sx, slop = 9 * d; if (!swiping && Math.abs(dx) > slop && Math.abs(dx) > Math.abs(e.getY() - sy)) { swiping = true; sx += Math.signum(dx) * slop; hintAt = 0; } if (swiping) { wakeDeck(); drag = e.getX() - sx; if ((scene == HOME - 1 && drag < 0) || (scene == 0 && drag > 0)) behind(true); invalidate(); } }
        private boolean tap(MotionEvent e) { if (scene != WALK) return deck.touch(e, ox, oy); MotionEvent u = upright(e); boolean r = walk.touch(u, 0, 0); if (u != e) u.recycle(); return r; } private boolean loose() { return scene == WALK ? walk.loose() : deck.loose(); }
        private void letGo(MotionEvent e) { held = false; MotionEvent c = MotionEvent.obtain(e); c.setAction(MotionEvent.ACTION_CANCEL); tap(c); c.recycle(); }
        @Override public boolean onTouchEvent(MotionEvent e) { if (tiny()) return false;
            if (!swiping && e.getActionMasked() != MotionEvent.ACTION_DOWN && vt == null) { tap(e); return true; }
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN: if (settling) settled(); held = tap(e); if (held && !loose()) { vt = null; return true; } vt = VelocityTracker.obtain(); vt.addMovement(e); sx = e.getX(); sy = e.getY(); swiping = false; return true;
                case MotionEvent.ACTION_MOVE: if (vt == null) return true; vt.addMovement(e); follow(e); if (held) { if (swiping) letGo(e); else tap(e); } return true;
                case MotionEvent.ACTION_UP: case MotionEvent.ACTION_CANCEL: {
                    if (vt == null) return true; boolean up = e.getActionMasked() == MotionEvent.ACTION_UP; vt.addMovement(e); if (up) follow(e); vt.computeCurrentVelocity(1000); float v = vt.getXVelocity(); vt.recycle(); vt = null; if (!swiping) { if (held) tap(e); else if (scene == WALK) walk.closeCard(); else deck.closeCard(); held = false; return true; } if (held) letGo(e); swiping = false;
                    boolean go = up && drag != 0 && (Math.abs(drag) > getWidth() * .30f || (Math.abs(v) > 420 * d && Math.signum(v) == Math.signum(drag))); setStart = drag; setEnd = go ? Math.signum(drag) * getWidth() : 0; setTo = go ? Math.floorMod(scene + (drag < 0 ? 1 : -1), COUNT) : scene; setFrom = SystemClock.uptimeMillis(); settling = true; if (!go) behind(scene == HOME); invalidate(); return true; }
                default: return true;
            }
        }
        /** An album arrives from the shelf: the lid is open, the cassette falls in, the lid shuts and the music starts. */
        void insert(Library.Album a, String pkg) {
            if (scene != WALK) { scene = WALK; drag = 0; settling = false; Store.get(getContext()).p.edit().putInt("place", WALK).apply(); behind(false); turn(WALK); } hintAt = 0; walk.await(); final Starter[] s = {null}; final boolean[] in = {false}; if (pkg != null) s[0] = Starter.play(getContext(), a, pkg, (st, k) -> { if (st == Starter.NEEDED && in[0]) openPlayer(); invalidate(); });
            Covers.get(getContext()).want(a, b -> { MediaHub.get(getContext()).insert(a, pkg, b); walk.insert(a, b, () -> { in[0] = true; if (s[0] != null && s[0].state == Starter.NEEDED) openPlayer(); else if (pkg == null) android.widget.Toast.makeText(getContext(), R.string.no_player, android.widget.Toast.LENGTH_LONG).show(); }); });
        }
        /** The music app did not answer the play key: put its album on again. */
        @Override public void again() { MediaHub m = MediaHub.get(getContext()); Library.Album a = m.inside(); String k = m.track().pkg; if (!Apps.has(getContext(), k)) k = Apps.player(getContext()); if (a == null || k == null) return; final String p = k; Starter.play(getContext(), a, p, (st, x) -> { if (st == Starter.NEEDED) openPlayer(); invalidate(); }); }
        @Override public void openPlayer() { Starter s = Starter.current(); if (s == null) return; shrink(); s.open(); } @Override public void ejected() { if (!fromShop) fromShop = true; leave(); } @Override public void access() { startActivity(new Intent(getContext(), MainActivity.class).putExtra("setup", true)); finish(); }
        @Override public void redraw() { postInvalidateOnAnimation(); } @Override public void fullKey() { if (!MediaHub.allowed(getContext())) startActivity(new Intent(getContext(), MainActivity.class)); finish(); } @Override public void openApp(String k) { Intent i = getPackageManager().getLaunchIntentForPackage(k); if (i != null) { startActivity(i); finish(); } } @Override public void stickersMoved(Look k) { } @Override public void stickerPicked(int i) { }
        @Override protected void onDetachedFromWindow() { super.onDetachedFromWindow(); io.shutdown(); }
    }
}

package com.alonmeller.tapephone;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Bundle;
import android.os.SystemClock;
import android.graphics.PixelFormat;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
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
    static void front(Context c) { if (shown == null || shown.gone) return; shown.wanted = true; if (shown.resumed && !shown.pip && !shown.small()) { shown.lift(300); return; } long w = shown.pip ? Math.max(0, 1500 - (SystemClock.elapsedRealtime() - shown.pipAt)) : shown.veil != null ? 300 : 0; if (w > 0) ui.postDelayed(() -> bring(c), w); else bring(c); /* a window that is still shrinking cannot be called back, and who pressed home this very moment wants to be home */ }
    private static void bring(Context c) { if (shown == null || shown.gone) return; try { c.startActivity(new Intent(c, FullActivity.class).putExtra("back", true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_NO_ANIMATION)); } catch (RuntimeException ignored) { } ui.postDelayed(() -> { if (shown == null || !shown.small()) return; try { for (android.app.ActivityManager.AppTask t : ((android.app.ActivityManager) c.getSystemService(ACTIVITY_SERVICE)).getAppTasks()) if (t.getTaskInfo().taskId == shown.getTaskId()) t.moveToFront(); } catch (RuntimeException ignored) { } }, 900); }
    /** While the music app is in front, the Walkman waits as a small window in the corner. */
    private void shrink() { if (stage.scene != WALK || isInMultiWindowMode() || !getPackageManager().hasSystemFeature(android.content.pm.PackageManager.FEATURE_PICTURE_IN_PICTURE)) return; try { int w = stage.getWidth(), h = Math.min(stage.getHeight(), (int) (w * 2.38f)); pipAt = SystemClock.elapsedRealtime(); pip = enterPictureInPictureMode(new android.app.PictureInPictureParams.Builder().setAspectRatio(new android.util.Rational(w, h)).build()); } catch (RuntimeException ignored) { } }
    /** Nobody waits for the small window any more. */
    static void tidy() { if (shown != null && shown.small()) shown.finish(); }
    /** The music app may run behind the Walkman once the owner allowed this app to stay on top. */
    static boolean over(Context c) { return android.provider.Settings.canDrawOverlays(c); }
    /** gone: the owner went home or took a call while the music app was starting, so nothing of ours jumps to the front. */
    private boolean gone, wanted, resumed, started, leaving; private Veil veil; private FrameLayout root, sheet; private static final android.os.Handler ui = new android.os.Handler(android.os.Looper.getMainLooper()); private void lift(long ms) { final Veil v = veil; if (v != null) ui.postDelayed(v::drop, ms); }
    private boolean pip; private long pipAt; private boolean small() { return isInPictureInPictureMode() || (pip && stage.wide > 0 && stage.getWidth() < stage.wide * .6f); } @Override public void onPictureInPictureModeChanged(boolean in, android.content.res.Configuration k) { super.onPictureInPictureModeChanged(in, k); stage.invalidate(); if (!in) { pip = false; bars(); } }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); shown = this; fromShop = getIntent().getBooleanExtra("shop", false); setVolumeControlStream(android.media.AudioManager.STREAM_MUSIC); Window w = getWindow(); w.setDecorFitsSystemWindows(false); WindowManager.LayoutParams a = w.getAttributes(); a.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES; w.setAttributes(a); stage = new Stage(this); root = new FrameLayout(this); root.addView(stage); setContentView(root); bars(); turn(stage.scene); if (b != null) { album = null; getIntent().removeExtra("again"); } take();
        if (android.os.Build.VERSION.SDK_INT >= 33) getOnBackInvokedDispatcher().registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::back);
    }
    private void bars() { WindowInsetsController k = getWindow().getInsetsController(); if (k != null) { k.hide(WindowInsets.Type.systemBars()); k.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE); } }
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); setIntent(i); if (i.getBooleanExtra("shop", false)) fromShop = true; take(); }
    private void take() { if (getIntent().getBooleanExtra("again", false)) { getIntent().removeExtra("again"); if (album == null) { stage.postDelayed(stage::again, 350); return; } } if (album == null) return; shut(); final Library.Album a = album; final String k = albumApp; album = null; stage.insert(a, k); }
    /** The Walkman is held upright, like the real one; the other places turn with the phone. */
    private void turn(int scene) { setRequestedOrientation(scene == WALK ? android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT : android.content.pm.ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR); }
    private void leave() { leaving = true; if (fromShop) startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)); finish(); overridePendingTransition(R.anim.hold, R.anim.fade_out); }
    @Override protected void onDestroy() { super.onDestroy(); if (veil != null) { if (leaving) lift(500); else veil.drop(); } if (shown != this) return; shown = null; Starter s = Starter.current(); if (s != null && s.state != Starter.PLAYING && !isChangingConfigurations()) s.stop(); }
    private void back() { if (sheet != null) shut(); else if (!(stage.scene == WALK ? stage.walk.closeCard() : stage.deck.closeCard())) leave(); } @SuppressWarnings("deprecation") @Override public void onBackPressed() { back(); }
    @Override public void onWindowFocusChanged(boolean f) { super.onWindowFocusChanged(f); if (f) bars(); }
    @Override protected void onStart() { super.onStart(); started = true; live(true); awake(); String k = MediaHub.get(this).insidePkg(); warm(this, k.isEmpty() ? Apps.player(this) : k); } @Override protected void onStop() { super.onStop(); started = false; if (veil == null) live(false); Tie.looseAll(20000); }
    /** The player the next album will be asked from is woken while the owner is still choosing. */
    static void warm(Context c, String k) { if (k != null && !k.equals(Apps.SPOTIFY) && !k.equals(Apps.YOUTUBE) && (MediaHub.full(c) || k.equals(Apps.APPLE))) Tie.hold(c, k); }
    private void live(boolean on) { if (on) { stage.walk.start(); stage.live = true; if (stage.scene != WALK) stage.wakeDeck(); } else { stage.live = false; if (stage.deckOn) stage.deck.stop(); stage.deckOn = false; stage.walk.stop(); } }
    @Override protected void onResume() { super.onResume(); resumed = true; gone = false; if (veil != null && wanted) lift(500); if (sheet != null && asks == ALLOW && over(this)) { shut(); stage.start(asked, askedOf, false); } } @Override protected void onPause() { super.onPause(); resumed = false; }
    private void awake() { if (Store.get(this).awake()) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); }
    /** Shows the home screen, softened, behind the player. Phones that cannot do this get the album cover instead. */
    private void behind(boolean on) { if (behind == (on ? 1 : 0)) return; behind = on ? 1 : 0; setTranslucent(on); Window w = getWindow(); blur = on && getWindowManager().isCrossWindowBlurEnabled(); WindowManager.LayoutParams a = w.getAttributes(); if (blur) { w.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND); a.setBlurBehindRadius((int) (34 * getResources().getDisplayMetrics().density)); } else { w.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND); a.setBlurBehindRadius(0); } w.setAttributes(a); }

    // ---- what the owner has to decide -----------------------------------------------------
    private static final int ALLOW = 1, SHY = 2, SPOT = 3; private int asks; private Library.Album asked; private String askedOf;
    private boolean shut() { if (sheet == null) return false; root.removeView(sheet); sheet = null; asks = 0; return true; }
    private void line(LinearLayout b, String s, float size, int col, boolean bold, int below) { int d = (int) getResources().getDisplayMetrics().density; b.addView(Ui.margin(Ui.text(this, s, size, col, bold), 0, 0, 0, below * d)); }
    /** A note under the Walkman, instead of a music app that suddenly fills the screen. */
    private void ask(int why, Library.Album a, String k) {
        shut(); asks = why; asked = a; askedOf = k; float d = getResources().getDisplayMetrics().density; Ui.Tone t = new Ui.Tone(this); String n = Apps.label(this, k); LinearLayout b = new LinearLayout(this); b.setOrientation(LinearLayout.VERTICAL); b.setLayoutDirection(View.LAYOUT_DIRECTION_RTL); b.setBackgroundColor(t.tray); b.setClickable(true); int p = (int) (20 * d); b.setPadding(p, p, p, p + (int) (14 * d));
        line(b, getString(why == ALLOW ? R.string.over_title : why == SPOT ? R.string.spot_title : R.string.shy_title, n), 20, t.ink, true, 5); line(b, getString(why == ALLOW ? R.string.over_text : why == SPOT ? R.string.spot_why : MediaHub.full(this) ? R.string.shy_text : R.string.shy_light, n), 15.5f, t.soft, false, 14);
        b.addView(new Ui.Button(this, t, getString(why == ALLOW ? R.string.over_go : why == SPOT ? R.string.spot_go : R.string.shy_again), true, () -> { if (why == ALLOW) Setup.over(this); else if (why == SPOT) { shut(); startActivity(new Intent(this, SpotActivity.class)); } else { shut(); Starter.forgive(this, k); stage.start(a, k, false); } }), Ui.lp(-1, -2, 0));
        b.addView(Ui.margin(new Ui.Button(this, t, getString(why == SHY ? R.string.shy_open : R.string.over_once, n), false, () -> { shut(); stage.start(a, k, true); }), 0, (int) (7 * d), 0, 0)); sheet = new FrameLayout(this); sheet.setBackgroundColor(0x73000000); sheet.setOnClickListener(v -> shut()); sheet.addView(b, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM)); root.addView(sheet, new FrameLayout.LayoutParams(-1, -1)); b.setTranslationY(260 * d); b.animate().translationY(0).setDuration(240).start();
    }

    /**
     * The same picture in a window over everything, for the few seconds in which a music app has to be open to start. The owner goes on seeing the Walkman,
     * and its keys work. It goes away when the Walkman itself is in front again, and at once when the owner goes home or the phone rings.
     */
    private final class Veil extends View {
        private final WindowManager wm; private final WindowManager.LayoutParams p; private Runnable first; private boolean up; private final long from = SystemClock.elapsedRealtime(); private final android.media.AudioManager audio = (android.media.AudioManager) FullActivity.this.getSystemService(AUDIO_SERVICE);
        private final BroadcastReceiver home = new BroadcastReceiver() { @Override public void onReceive(Context c, Intent i) { away(); } };
        private final Runnable watch = new Runnable() { @Override public void run() { if (!up) return; int m = audio.getMode(); if (m == android.media.AudioManager.MODE_RINGTONE || m == android.media.AudioManager.MODE_IN_CALL || SystemClock.elapsedRealtime() - from > 22000) away(); else postDelayed(this, 400); } };
        Veil() {
            super(createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null)); wm = (WindowManager) getContext().getSystemService(WINDOW_SERVICE); int f = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED | (Store.get(FullActivity.this).awake() ? WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON : 0);
            p = new WindowManager.LayoutParams(-1, -1, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, f, PixelFormat.OPAQUE); p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS; p.setFitInsetsTypes(0); p.screenOrientation = getRequestedOrientation(); p.setTitle("Tapephone"); setContentDescription(getString(R.string.full));
        }
        boolean show(Runnable r) { first = r; wanted = false; try { wm.addView(this, p); } catch (RuntimeException e) { Diary.add("cannot stay on top: " + e.getMessage()); return false; } up = true; IntentFilter f = new IntentFilter("android.intent.action.CLOSE_SYSTEM_DIALOGS"); if (android.os.Build.VERSION.SDK_INT >= 33) FullActivity.this.getApplicationContext().registerReceiver(home, f, Context.RECEIVER_NOT_EXPORTED); else FullActivity.this.getApplicationContext().registerReceiver(home, f); postDelayed(watch, 400); return true; }
        void drop() { if (!up) return; up = false; removeCallbacks(watch); try { getApplicationContext().unregisterReceiver(home); } catch (RuntimeException ignored) { } try { wm.removeViewImmediate(this); } catch (RuntimeException ignored) { } if (veil == this) veil = null; if (!started) live(false); }
        private void away() { if (!up) return; Diary.add("the owner went away"); gone = true; drop(); }
        private void hide() { WindowInsetsController k = getWindowInsetsController(); if (k != null) { k.hide(WindowInsets.Type.systemBars()); k.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE); } }
        @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); hide(); if (android.os.Build.VERSION.SDK_INT >= 33) { android.window.OnBackInvokedDispatcher o = findOnBackInvokedDispatcher(); if (o != null) o.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, FullActivity.this::back); } } @Override public void onWindowFocusChanged(boolean f) { super.onWindowFocusChanged(f); if (f) hide(); }
        @Override public boolean dispatchKeyEvent(KeyEvent e) { if (e.getKeyCode() == KeyEvent.KEYCODE_BACK) { if (e.getAction() == KeyEvent.ACTION_UP) back(); return true; } return super.dispatchKeyEvent(e); }
        private float zoom() { return stage.wide <= 0 ? 1 : Math.max(getWidth() / (float) stage.wide, getHeight() / (float) stage.high); } private float dx() { return (getWidth() - stage.wide * zoom()) / 2; } private float dy() { return (getHeight() - stage.high * zoom()) / 2; }
        @Override protected void onDraw(Canvas g) { g.drawColor(0xFF0B0A09); g.save(); g.translate(dx(), dy()); g.scale(zoom(), zoom()); stage.draw(g); g.restore(); if (first != null) { Runnable r = first; first = null; postDelayed(r, 120); } }
        @Override public boolean onTouchEvent(MotionEvent e) { MotionEvent c = MotionEvent.obtain(e); Matrix q = new Matrix(); q.setScale(1 / zoom(), 1 / zoom()); q.preTranslate(-dx(), -dy()); c.transform(q); stage.onTouchEvent(c); c.recycle(); return true; }
    }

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
            if (scene != WALK) { scene = WALK; drag = 0; settling = false; Store.get(getContext()).p.edit().putInt("place", WALK).apply(); behind(false); turn(WALK); } hintAt = 0; walk.await(); in = false; if (pkg != null) { mine = a; minePkg = pkg; Starter.play(getContext(), a, pkg, false, this::state); }
            Covers.get(getContext()).want(a, b -> { MediaHub.get(getContext()).insert(a, pkg, b); walk.insert(a, b, () -> { in = true; Starter s = Starter.current(); if (s != null) state(s.state); else if (pkg == null) android.widget.Toast.makeText(getContext(), R.string.no_player, android.widget.Toast.LENGTH_LONG).show(); }); });
        }
        /** The cassette is in and the lid is shut. */ private boolean in = true; private Library.Album mine; private String minePkg;
        void start(Library.Album a, String k, boolean seen) { if (a == null || k == null) return; in = true; mine = a; minePkg = k; Starter.play(getContext(), a, k, seen, this::state); invalidate(); }
        private void state(int st) { if (st == Starter.NEEDED && in) openPlayer(); else if (st == Starter.FAILED) { ask(SHY, mine, minePkg); if (!resumed) front(getContext()); else lift(200); } invalidate(); }
        @Override public void invalidate() { super.invalidate(); if (veil != null) veil.invalidate(); }
        /** The music app did not answer the play key: put its album on again. */
        @Override public void again() { MediaHub m = MediaHub.get(getContext()); Library.Album a = m.inside(); String k = m.insidePkg(); if (!Apps.has(getContext(), k)) k = Apps.player(getContext()); if (!m.track().playing()) start(a, k, false); }
        /** The music app has to be open to start: behind the Walkman where that is allowed, in view only when the owner says so. */
        @Override public void openPlayer() {
            Starter s = Starter.current(); if (s == null || s.state == Starter.BEHIND || veil != null) return; if (s.seen || s.pkg.equals(Apps.YOUTUBE) || (!MediaHub.full(getContext()) && !Starter.auto(getContext()) && !s.pkg.equals(Apps.SPOTIFY))) { shrink(); s.open(false); return; }
            boolean can = s.blind(); if (can && over(getContext()) && !isInMultiWindowMode()) { veil = new Veil(); if (veil.show(() -> { if (Starter.current() == s) s.open(true); else lift(0); })) return; veil = null; } s.stop(); ask(s.pkg.equals(Apps.SPOTIFY) ? SPOT : can && !over(getContext()) ? ALLOW : SHY, s.album, s.pkg);
        }
        @Override public void ejected() { if (!fromShop) fromShop = true; Starter.cancel(getContext()); leave(); } @Override public void access() { startActivity(new Intent(getContext(), MainActivity.class).putExtra("setup", true)); finish(); }
        @Override public void redraw() { postInvalidateOnAnimation(); } @Override public void fullKey() { if (!MediaHub.allowed(getContext())) startActivity(new Intent(getContext(), MainActivity.class)); finish(); } @Override public void openApp(String k) { Intent i = getPackageManager().getLaunchIntentForPackage(k); if (i != null) { startActivity(i); finish(); } } @Override public void stickersMoved(Look k) { } @Override public void stickerPicked(int i) { }
        @Override protected void onDetachedFromWindow() { super.onDetachedFromWindow(); io.shutdown(); }
    }
}

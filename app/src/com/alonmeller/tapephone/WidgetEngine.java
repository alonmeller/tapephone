package com.alonmeller.tapephone;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.RectF;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Process;
import android.os.SystemClock;
import android.util.DisplayMetrics;
import android.util.Log;
import android.util.TypedValue;
import android.view.View;
import android.widget.RemoteViews;
import com.alonmeller.tapephone.draw.CardArt;
import com.alonmeller.tapephone.draw.DeckArt;
import com.alonmeller.tapephone.draw.DeckLayout;
import com.alonmeller.tapephone.draw.LcdArt;
import com.alonmeller.tapephone.draw.Look;
import com.alonmeller.tapephone.draw.Painter;
import com.alonmeller.tapephone.draw.TapeArt;
import com.alonmeller.tapephone.draw.Tapes;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Draws the widget and keeps it in step with the music. Drawing happens on its own thread; only small parts are sent after the first full picture. */
public final class WidgetEngine implements MediaHub.Listener, Store.Change {
    private static final String TAG = "Tapephone"; static final String ACT = "com.alonmeller.tapephone.TAP"; private static final int DIP = TypedValue.COMPLEX_UNIT_DIP, SWAP = 640;
    private static WidgetEngine me; public static synchronized WidgetEngine get(Context c) { if (me == null) me = new WidgetEngine(c.getApplicationContext()); return me; }

    private static final int[] KEY = {R.id.k0, R.id.k1, R.id.k2, R.id.k3}, KBOX = {R.id.k0box, R.id.k1box, R.id.k2box, R.id.k3box}, TAPE = {R.id.tape0, R.id.tape1};
    private static final int[][] REEL = {{R.id.r_small_l_0, R.id.r_small_l_1, R.id.r_small_l_2, R.id.r_small_l_3, R.id.r_small_l_4, R.id.r_small_r_0, R.id.r_small_r_1, R.id.r_small_r_2, R.id.r_small_r_3, R.id.r_small_r_4}, {R.id.r_big_l_0, R.id.r_big_l_1, R.id.r_big_l_2, R.id.r_big_l_3, R.id.r_big_l_4, R.id.r_big_r_0, R.id.r_big_r_1, R.id.r_big_r_2, R.id.r_big_r_3, R.id.r_big_r_4}};
    private static final int[] ROLL = {R.id.roll_l0, R.id.roll_l1, R.id.roll_l2, R.id.roll_r0, R.id.roll_r1, R.id.roll_r2}, ROLLI = {R.id.roll_l0_img, R.id.roll_l1_img, R.id.roll_l2_img, R.id.roll_r0_img, R.id.roll_r1_img, R.id.roll_r2_img}; private static final float[] ROLLS = {9, 16, 28};
    private static final int[] SEEK = {R.id.s0, R.id.s1, R.id.s2, R.id.s3, R.id.s4, R.id.s5, R.id.s6, R.id.s7, R.id.s8, R.id.s9, R.id.s10, R.id.s11, R.id.s12, R.id.s13, R.id.s14, R.id.s15, R.id.s16, R.id.s17, R.id.s18, R.id.s19, R.id.s20, R.id.s21, R.id.s22, R.id.s23, R.id.s24, R.id.s25, R.id.s26, R.id.s27, R.id.s28, R.id.s29};
    private static final int[] APP = {R.id.app0, R.id.app1, R.id.app2, R.id.app3}, ROW = {R.id.row0, R.id.row1, R.id.row2, R.id.row3, R.id.row4, R.id.row5, R.id.row6, R.id.row7, R.id.row8, R.id.row9};

    /** One widget on one home screen. Touched only on the drawing thread. */
    private static final class W { final int id; float dw, dh, px; DeckLayout L; Look k; LcdArt.Layout lcd; CardArt.Layout cl; CardArt.Info ci; final Bitmap[] up = new Bitmap[4], dn = new Bitmap[4]; int child, latched = -2, reels = -1, icons = -1; String song = "", tape = ""; Bitmap art; List<Track.Q> queue; float pack = -1; boolean drawer, card, ready, allowed, alive; long drawerAt, swapTill, windTill; boolean windBack; String rollFor; W(int i) { id = i; } boolean rolling(Track t) { return rollFor != null && rollFor.equals(t.title); } }

    private final Context c; private final AppWidgetManager awm; private final MediaHub hub; private final Store store; private final Handler h; private final Map<Integer, W> ws = new HashMap<>(); private volatile boolean screen = true;
    private WidgetEngine(Context c) {
        this.c = c; awm = AppWidgetManager.getInstance(c); hub = MediaHub.get(c); store = Store.get(c); HandlerThread t = new HandlerThread("deck", Process.THREAD_PRIORITY_DISPLAY); t.start(); h = new Handler(t.getLooper()); hub.listen(this); store.listen(this); IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_OFF); f.addAction(Intent.ACTION_SCREEN_ON);
        c.registerReceiver(new BroadcastReceiver() { @Override public void onReceive(Context x, Intent i) { screen = Intent.ACTION_SCREEN_ON.equals(i.getAction()); h.post(() -> { if (screen) for (W w : ws.values()) if (w.ready) moving(w, true); schedule(); }); } }, f);
    }

    // ---- entry points (any thread) -------------------------------------------------
    public int[] ids() { int[] r = awm.getAppWidgetIds(new ComponentName(c, DeckWidget.class)); return r == null ? new int[0] : r; }
    public void refreshAll() { refresh(ids(), false, null); }
    public void refresh(int[] ids, boolean onlyIfResized, Runnable done) { h.post(() -> { try { for (int id : ids) { W w = ws.get(id); if (w == null) ws.put(id, w = new W(id)); float a = w.dw, b = w.dh; size(w); if (onlyIfResized && w.ready && Math.abs(a - w.dw) < 1 && Math.abs(b - w.dh) < 1) continue; full(w); } schedule(); } catch (RuntimeException e) { Log.e(TAG, "widget", e); } finally { if (done != null) done.run(); } }); }
    public void removed(int[] ids) { h.post(() -> { for (int id : ids) ws.remove(id); schedule(); }); }
    @Override public void onStoreChange() { h.removeCallbacks(all); h.postDelayed(all, 220); } private final Runnable all = () -> { for (int id : ids()) { W w = ws.get(id); if (w == null) ws.put(id, w = new W(id)); size(w); full(w); } schedule(); };
    @Override public void onTrack(Track was, Track now) { h.post(() -> { for (W w : ws.values()) if (w.ready) follow(w, now); schedule(); }); }

    // ---- timing ---------------------------------------------------------------------
    private final Runnable tick = this::tick; private long packAt;
    private void schedule() { h.removeCallbacks(tick); if (!screen || ws.isEmpty() || !hub.track().playing()) return; boolean fast = false; long n = SystemClock.elapsedRealtime(); for (W w : ws.values()) if (w.drawer && n - w.drawerAt < 300000) fast = true; h.postDelayed(tick, fast ? 1000 - hub.track().position() % 1000 + 15 : 5000); }
    private void tick() { long n = SystemClock.elapsedRealtime(); boolean packs = n - packAt > 4500; if (packs) packAt = n; for (W w : ws.values()) if (w.ready) moving(w, packs); schedule(); }

    // ---- geometry ---------------------------------------------------------------------
    private void size(W w) {
        Bundle o = awm.getAppWidgetOptions(w.id); Configuration g = c.getResources().getConfiguration(); boolean side = g.smallestScreenWidthDp >= 590 && g.orientation == Configuration.ORIENTATION_LANDSCAPE; float dw = o == null ? 0 : o.getInt(side ? AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH : AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH), dh = o == null ? 0 : o.getInt(side ? AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT : AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT);
        if (dw < 40 || dh < 40) { dw = 330; dh = 280; } w.dw = Math.max(110, Math.min(900, dw)); w.dh = Math.max(84, Math.min(900, dh)); DisplayMetrics m = c.getResources().getDisplayMetrics(); double room = 1.5 * m.widthPixels * m.heightPixels * 4 * .56, need = w.dw * w.dh * 4 * 3.6; w.px = (float) Math.min(Math.min(m.density, 3.3), Math.sqrt(room / need));
    }
    private void at(RemoteViews v, int id, W w, RectF r, float ox, float oy) { float k = w.px; v.setViewLayoutMargin(id, RemoteViews.MARGIN_LEFT, (r.left - ox) / k, DIP); v.setViewLayoutMargin(id, RemoteViews.MARGIN_TOP, (r.top - oy) / k, DIP); v.setViewLayoutWidth(id, r.width() / k, DIP); v.setViewLayoutHeight(id, r.height() / k, DIP); }
    private RemoteViews views() { return new RemoteViews(c.getPackageName(), R.layout.w_deck); }
    private void send(W w, RemoteViews v) { try { awm.partiallyUpdateAppWidget(w.id, v); } catch (RuntimeException e) { Log.w(TAG, "partial", e); } }
    private PendingIntent tap(W w, String cmd, int arg) { Intent i = new Intent(c, TapReceiver.class).setAction(ACT).setData(Uri.parse("tape://w/" + w.id + "/" + cmd + "/" + arg)).putExtra("id", w.id).putExtra("cmd", cmd).putExtra("arg", arg).addFlags(Intent.FLAG_RECEIVER_FOREGROUND); return PendingIntent.getBroadcast(c, 0, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT); }
    private PendingIntent open(W w, Intent i, String key) { i.setData(i.getData() == null && i.getComponent() != null && i.getComponent().getPackageName().equals(c.getPackageName()) ? Uri.parse("tape://open/" + w.id + "/" + key) : i.getData()); i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); return PendingIntent.getActivity(c, key.hashCode() ^ w.id, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT); }

    // ---- the whole picture ----------------------------------------------------------------
    private void full(W w) { for (int i = 0; i < 4; i++) { try { build(w); return; } catch (IllegalArgumentException | OutOfMemoryError e) { Log.w(TAG, "too large, drawing smaller", e); w.px *= .78f; } catch (RuntimeException e) { Log.e(TAG, "draw", e); return; } } }
    private void build(W w) {
        Look k = w.k = store.lookCopy(); Track t = hub.track(); w.allowed = MediaHub.allowed(c); DeckLayout L = w.L = new DeckLayout(w.dw * w.px, w.dh * w.px, w.px, k.style().round); RemoteViews v = views(); w.drawer = w.card = false; w.ci = null; w.child = 0; w.windTill = w.swapTill = 0; w.latched = -2; w.reels = -1; w.icons = -1;
        v.setViewLayoutWidth(R.id.stage, w.dw, DIP); v.setViewLayoutHeight(R.id.stage, w.dh, DIP); v.setImageViewBitmap(R.id.base, Painter.base(L, k)); at(v, R.id.bay, w, L.window, 0, 0); at(v, R.id.glass, w, L.window, 0, 0); v.setImageViewBitmap(R.id.glass, Painter.glass(L, k)); at(v, R.id.tapTape, w, L.window, 0, 0);
        for (int big = 0; big < 2; big++) for (int i = 0; i < 10; i++) { float r = (big == 1 ? TapeArt.BIG : TapeArt.HUB) * L.mm(), x = L.hubX(i < 5), y = L.hubY(); at(v, REEL[big][i], w, new RectF(x - r, y - r, x + r, y + r), L.window.left, L.window.top); }
        float sp = Painter.stripPad(L); at(v, R.id.strip, w, new RectF(L.strip.left - sp, L.strip.top - sp, L.strip.right + sp, L.strip.bottom + sp), 0, 0); v.setImageViewBitmap(R.id.strip, Painter.strip(L, k, false)); float q = Painter.lampR(L); at(v, R.id.lamp, w, new RectF(L.ledX - q, L.ledY - q, L.ledX + q, L.ledY + q), 0, 0); v.setImageViewBitmap(R.id.lamp, Painter.lamp(L, k));
        for (int i = 0; i < 4; i++) at(v, KBOX[i], w, L.keys[i], 0, 0); at(v, R.id.tapBrand, w, L.brand, 0, 0); float m = 5 * L.d; at(v, R.id.tapFull, w, new RectF(L.full.left - m, L.full.top - m, L.full.right + m, L.full.bottom + m), 0, 0);
        // compartment
        List<String> sc = Apps.shortcuts(c); w.lcd = new LcdArt.Layout(L.drawer.width(), L.drawer.height(), sc.size(), L.d); at(v, R.id.drawerBox, w, L.drawer, 0, 0); at(v, R.id.rollBox, w, w.lcd.title, 0, 0); RectF bar = new RectF(w.lcd.bar); bar.top -= 9 * L.d; bar.bottom = Math.min(L.drawer.height(), bar.bottom + 7 * L.d); at(v, R.id.seekBox, w, bar, 0, 0); for (int i = 0; i < SEEK.length; i++) v.setOnClickPendingIntent(SEEK[i], tap(w, "seek", i));
        for (int i = 0; i < 4; i++) { boolean on = i < w.lcd.app.length && !w.lcd.app[i].isEmpty(); v.setViewVisibility(APP[i], on ? View.VISIBLE : View.GONE); if (on) { at(v, APP[i], w, w.lcd.app[i], 0, 0); Intent li = c.getPackageManager().getLaunchIntentForPackage(sc.get(i)); if (li != null) v.setOnClickPendingIntent(APP[i], open(w, li, sc.get(i))); v.setContentDescription(APP[i], Apps.label(c, sc.get(i))); } }
        v.setDisplayedChild(R.id.drawerFlip, 0); at(v, R.id.cardBox, w, L.card, 0, 0); v.setDisplayedChild(R.id.cardFlip, 0); v.setOnClickPendingIntent(R.id.cardUp, tap(w, "up", 0)); v.setOnClickPendingIntent(R.id.cardDown, tap(w, "down", 0)); v.setOnClickPendingIntent(R.id.cardClose, tap(w, "close", 0)); for (int i = 0; i < ROW.length; i++) v.setOnClickPendingIntent(ROW[i], tap(w, "row", i));
        v.setOnClickPendingIntent(R.id.strip, tap(w, "strip", 0)); v.setOnClickPendingIntent(KEY[0], tap(w, "prev", 0)); v.setOnClickPendingIntent(KEY[2], tap(w, "pause", 0)); v.setOnClickPendingIntent(KEY[3], tap(w, "next", 0)); v.setOnClickPendingIntent(R.id.tapFull, open(w, new Intent(c, FullActivity.class), "full")); v.setOnClickPendingIntent(R.id.tapBrand, open(w, new Intent(c, MainActivity.class), "bench"));
        v.setOnClickPendingIntent(R.id.tapTape, w.allowed ? tap(w, "tape", 0) : open(w, new Intent(c, MainActivity.class), "bench"));
        w.ready = true; tapeInto(w, v, t, false); state(w, v, t); awm.updateAppWidget(w.id, v);
    }

    // ---- parts ----------------------------------------------------------------------------
    private void tapeInto(W w, RemoteViews v, Track t, boolean slide) {
        Tapes.Style s = Play.tape(w.k, t); w.song = t.songKey(); w.tape = t.tapeKey(); w.art = t.art; float f = w.pack = t.fraction(); if (slide) { w.child = 1 - w.child; w.swapTill = SystemClock.elapsedRealtime() + SWAP; }
        v.setImageViewBitmap(TAPE[w.child], Painter.tape(w.L, w.k, s, Play.label(c, w.k, t, w.allowed), f, true)); v.setDisplayedChild(R.id.flip, w.child); if (slide) { w.reels = -1; for (int[] b : REEL) for (int id : b) v.setViewVisibility(id, View.GONE); h.postDelayed(() -> { if (w.ready && SystemClock.elapsedRealtime() >= w.swapTill - 15) { RemoteViews n = views(); if (reels(w, n, hub.track())) send(w, n); } }, SWAP); }
        v.setContentDescription(R.id.tapTape, t.empty() ? c.getString(R.string.app_name) : t.title + (t.artist.isEmpty() ? "" : ", " + t.artist));
    }
    /** Lamp, latched keys and turning reels. Returns true when something had to change. */
    private boolean state(W w, RemoteViews v, Track t) {
        boolean ch = false; int icons = t.jump ? 1 : 0; if (icons != w.icons) { w.icons = icons; int[] ic = {icons == 1 ? DeckArt.I_BACK15 : DeckArt.I_PREV, DeckArt.I_PLAY, DeckArt.I_PAUSE, icons == 1 ? DeckArt.I_FWD15 : DeckArt.I_NEXT}; for (int i = 0; i < 4; i++) { w.up[i] = Painter.key(w.L, w.k, i, ic[i], 0); w.dn[i] = Painter.key(w.L, w.k, i, ic[i], 1); } v.setImageViewBitmap(KEY[0], w.up[0]); v.setImageViewBitmap(KEY[3], w.up[3]); w.latched = -2; ch = true; }
        int latch = t.state == Track.PLAYING ? 1 : t.state == Track.PAUSED && t.alive ? 2 : 0; if (latch != w.latched) { w.latched = latch; v.setImageViewBitmap(KEY[1], latch == 1 ? w.dn[1] : w.up[1]); v.setImageViewBitmap(KEY[2], latch == 2 ? w.dn[2] : w.up[2]); v.setViewVisibility(R.id.lamp, latch == 1 ? View.VISIBLE : View.GONE); ch = true; }
        if (ch || w.alive != t.alive) { w.alive = t.alive; v.setOnClickPendingIntent(KEY[1], t.alive ? tap(w, "play", 0) : open(w, new Intent(c, WakeActivity.class), "wake")); ch = true; } return reels(w, v, t) | ch;
    }
    private boolean reels(W w, RemoteViews v, Track t) {
        long n = SystemClock.elapsedRealtime(); Tapes.Style s = Play.tape(w.k, t); int big = TapeArt.bigHub(s) ? 1 : 0, l = -1, r = -1; if (n < w.swapTill - 15) { } else if (n < w.windTill) l = r = w.windBack ? 4 : 3; else if (t.playing()) { l = speed(TapeArt.pack(true, t.fraction())); r = speed(TapeArt.pack(false, t.fraction())); }
        int key = l < 0 ? 0 : 1 + big * 100 + l * 10 + r + s.hub * 1000; if (key == w.reels) return false; w.reels = key; float bw = w.L.body.width(), bh = w.L.body.height(), fy = (w.L.hubY() - w.L.body.top) / bh;
        for (int b = 0; b < 2; b++) for (int i = 0; i < 10; i++) { boolean on = b == big && l >= 0 && (i < 5 ? i == l : i - 5 == r); v.setViewVisibility(REEL[b][i], on ? View.VISIBLE : View.GONE); if (on) v.setColorStateList(REEL[b][i], "setIndeterminateTintList", ColorStateList.valueOf(Look.times(s.hub, w.k.at((w.L.hubX(i < 5) - w.L.body.left) / bw, fy, bw, bh)))); } return true;
    }
    /** A full reel turns slowly and an almost empty one fast. */
    private static int speed(float r) { return r > 19.2f ? 0 : r > 14.4f ? 1 : 2; }

    private void follow(W w, Track t) {
        RemoteViews v = views(); boolean song = !t.songKey().equals(w.song), tape = !t.tapeKey().equals(w.tape), art = t.art != w.art, ch = false; if (tape || song || (art && w.k.cover)) { tapeInto(w, v, t, tape && screen); ch = true; } ch |= state(w, v, t); w.art = t.art;
        if (w.drawer) { if (song) roll(w, v, t); lcd(w, v, t); ch = true; } if (w.card && (song || art || t.queue != w.queue)) { int at = Play.active(t); card(w, v, t, song && at >= 0 && w.cl != null ? at / w.cl.perPage : w.ci.page); ch = true; } if (ch) send(w, v);
    }
    private void moving(W w, boolean packs) {
        Track t = hub.track(); RemoteViews v = views(); boolean ch = false; if (w.drawer) { lcd(w, v, t); ch = true; }
        if (packs && SystemClock.elapsedRealtime() > w.swapTill) { float f = t.fraction(), d = Math.max(Math.abs(TapeArt.pack(true, f) - TapeArt.pack(true, w.pack)), Math.abs(TapeArt.pack(false, f) - TapeArt.pack(false, w.pack))) * w.L.mm(); if (d > .6f) { w.pack = f; v.setImageViewBitmap(TAPE[w.child], Painter.tape(w.L, w.k, Play.tape(w.k, t), Play.label(c, w.k, t, w.allowed), f, true)); ch = true; } ch |= state(w, v, t); } if (ch) send(w, v);
    }
    private void lcd(W w, RemoteViews v, Track t) { LcdArt.Info i = Play.lcd(c, t, 96); i.titleOutside = w.rolling(t); v.setImageViewBitmap(R.id.lcd, Painter.drawer(w.L, w.k, i, w.lcd)); }
    private void roll(W w, RemoteViews v, Track t) {
        Bitmap b = Painter.marquee(w.L, w.k, t.title, w.lcd); w.rollFor = b == null ? null : t.title; v.setViewVisibility(R.id.rollBox, b == null ? View.GONE : View.VISIBLE); if (b == null) return; boolean rt = com.alonmeller.tapephone.draw.Ink.rtl(t.title); float one = b.getWidth() / 2f, sec = one / w.px / 30; int q = sec < 12 ? 0 : sec < 21 ? 1 : 2, on = rt ? 3 + q : q; for (int i = 0; i < 6; i++) v.setViewVisibility(ROLL[i], i == on ? View.VISIBLE : View.GONE);
        v.setImageViewBitmap(ROLLI[on], b); v.setViewLayoutWidth(ROLLI[on], b.getWidth() / w.px, DIP); float gap = w.lcd.title.height() * 1.6f; v.setViewLayoutMargin(ROLLI[on], RemoteViews.MARGIN_LEFT, rt ? (w.lcd.title.width() - (b.getWidth() - gap)) / w.px : 0, DIP); v.setDisplayedChild(ROLL[on], 0);
    }
    private void card(W w, RemoteViews v, Track t, int page) {
        CardArt.Info i = w.ci = Play.card(c, w.k, t); w.queue = t.queue; CardArt.Layout y = w.cl = new CardArt.Layout(w.L.card.width(), w.L.card.height(), i.items.size(), w.L.d); i.page = Math.max(0, Math.min(y.pages - 1, page)); v.setImageViewBitmap(R.id.card, Painter.card(w.L, i, y)); at(v, R.id.rowsBox, w, y.list, 0, 0); at(v, R.id.cardUp, w, y.up, 0, 0); at(v, R.id.cardDown, w, y.down, 0, 0); at(v, R.id.cardClose, w, y.close, 0, 0); for (int n = 0; n < ROW.length; n++) v.setViewVisibility(ROW[n], n < y.perPage ? View.VISIBLE : View.GONE);
    }

    // ---- touches ------------------------------------------------------------------------------
    /** Runs on the main thread, straight from the tap. */
    void tap(int id, String cmd, int arg) {
        Sounds s = Sounds.get(c); hub.start(); Track t = hub.track();
        switch (cmd) {
            case "prev": case "next": { boolean f = cmd.equals("next"); s.play(s.down); s.tick(); h.post(() -> press(id, f ? 3 : 0, !f)); hub.skip(f); new Handler(c.getMainLooper()).postDelayed(() -> s.play(s.up), 110); s.play(s.wind); break; }
            case "play": s.play(s.down); s.tick(); h.post(() -> latch(id, t.playing() ? 2 : 1)); hub.toggle(); break;
            case "pause": s.play(t.playing() ? s.down : s.up); s.tick(); h.post(() -> latch(id, t.playing() ? 2 : 1)); hub.toggle(); break;
            case "strip": s.play(s.drawer); s.light(); h.post(() -> drawer(id)); break;
            case "seek": s.light(); hub.seek((arg + .5f) / SEEK.length); break;
            case "tape": s.play(s.paper); s.light(); h.post(() -> cardOpen(id, true)); break; case "close": s.play(s.paper); s.light(); h.post(() -> cardOpen(id, false)); break;
            case "up": s.light(); h.post(() -> cardPage(id, -1)); break; case "down": s.light(); h.post(() -> cardPage(id, 1)); break;
            case "row": h.post(() -> { W w = ws.get(id); if (w == null || w.ci == null || w.cl == null) return; int n = w.ci.page * w.cl.perPage + arg; if (n < w.ci.items.size() && w.ci.items.get(n).id != -1) { long q = w.ci.items.get(n).id; new Handler(c.getMainLooper()).post(() -> { s.tick(); s.play(s.down); hub.playItem(q); }); } }); break;
            default:
        }
    }
    private W live(int id) { W w = ws.get(id); if (w == null) { w = new W(id); ws.put(id, w); size(w); full(w); schedule(); } return w.ready ? w : null; }
    private void press(int id, int k, boolean back) {
        W w = live(id); if (w == null || w.dn[k] == null) return; w.windTill = SystemClock.elapsedRealtime() + 720; w.windBack = back; RemoteViews v = views(); v.setImageViewBitmap(KEY[k], w.dn[k]); reels(w, v, hub.track()); send(w, v);
        h.postDelayed(() -> { RemoteViews n = views(); n.setImageViewBitmap(KEY[k], w.up[k]); send(w, n); }, 130); h.postDelayed(() -> { if (SystemClock.elapsedRealtime() >= w.windTill - 15) { RemoteViews n = views(); if (reels(w, n, hub.track())) send(w, n); } }, 735);
    }
    private void latch(int id, int to) { W w = live(id); if (w == null || w.dn[1] == null) return; w.latched = to; RemoteViews v = views(); v.setImageViewBitmap(KEY[1], to == 1 ? w.dn[1] : w.up[1]); v.setImageViewBitmap(KEY[2], to == 2 ? w.dn[2] : w.up[2]); v.setViewVisibility(R.id.lamp, to == 1 ? View.VISIBLE : View.GONE); send(w, v); h.postDelayed(() -> { RemoteViews n = views(); if (state(w, n, hub.track())) send(w, n); }, 1600); }
    private void drawer(int id) { W w = live(id); if (w == null) return; w.drawer = !w.drawer; w.drawerAt = SystemClock.elapsedRealtime(); RemoteViews v = views(); if (w.drawer) { roll(w, v, hub.track()); lcd(w, v, hub.track()); } v.setDisplayedChild(R.id.drawerFlip, w.drawer ? 1 : 0); v.setImageViewBitmap(R.id.strip, Painter.strip(w.L, w.k, w.drawer)); send(w, v); schedule(); }
    private void cardOpen(int id, boolean on) {
        W w = live(id); if (w == null || w.card == on) return; w.card = on; RemoteViews v = views(); if (on) { Track t = hub.track(); int at = Play.active(t); CardArt.Layout y = new CardArt.Layout(w.L.card.width(), w.L.card.height(), Math.max(1, t.queue.size()), w.L.d); card(w, v, t, at < 0 ? 0 : at / y.perPage); } v.setDisplayedChild(R.id.cardFlip, on ? 1 : 0); send(w, v);
        if (!on) h.postDelayed(() -> { if (!w.card && w.ready) { w.ci = null; RemoteViews n = views(); n.setImageViewBitmap(R.id.card, Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)); send(w, n); } }, 420);
    }
    private void cardPage(int id, int d) { W w = live(id); if (w == null || w.ci == null || w.cl == null) return; int p = Math.max(0, Math.min(w.cl.pages - 1, w.ci.page + d)); if (p == w.ci.page) return; w.ci.page = p; RemoteViews v = views(); v.setImageViewBitmap(R.id.card, Painter.card(w.L, w.ci, w.cl)); send(w, v); }
}

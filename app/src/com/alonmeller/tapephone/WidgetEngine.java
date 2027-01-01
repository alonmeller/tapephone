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
import com.alonmeller.tapephone.draw.Ink;
import com.alonmeller.tapephone.draw.LcdArt;
import com.alonmeller.tapephone.draw.Look;
import com.alonmeller.tapephone.draw.Painter;
import com.alonmeller.tapephone.draw.TapeArt;
import com.alonmeller.tapephone.draw.Tapes;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Draws the widget and keeps it in step with the music.
 *
 * The system merges every update into the previous one and hands the launcher the whole thing again, so the widget is always
 * described in full from the state kept here. Finished pictures sit in shared memory and are not copied again. Parts that should
 * slide in are nested views with a stable id: the launcher creates them once, which is what starts their motion, and after that
 * only refreshes them.
 */
public final class WidgetEngine implements MediaHub.Listener, Store.Change {
    private static final String TAG = "Tapephone"; static final String ACT = "com.alonmeller.tapephone.TAP"; private static final int DIP = TypedValue.COMPLEX_UNIT_DIP, SWAP = 650;
    private static WidgetEngine me; public static synchronized WidgetEngine get(Context c) { if (me == null) me = new WidgetEngine(c.getApplicationContext()); return me; }

    private static final int[] KEY = {R.id.k0, R.id.k1, R.id.k2, R.id.k3}, KBOX = {R.id.k0box, R.id.k1box, R.id.k2box, R.id.k3box};
    private static final int[][] REEL = {{R.id.r_small_l_0, R.id.r_small_l_1, R.id.r_small_l_2, R.id.r_small_l_3, R.id.r_small_l_4, R.id.r_small_r_0, R.id.r_small_r_1, R.id.r_small_r_2, R.id.r_small_r_3, R.id.r_small_r_4}, {R.id.r_big_l_0, R.id.r_big_l_1, R.id.r_big_l_2, R.id.r_big_l_3, R.id.r_big_l_4, R.id.r_big_r_0, R.id.r_big_r_1, R.id.r_big_r_2, R.id.r_big_r_3, R.id.r_big_r_4}};
    private static final int[] ROLL = {R.layout.w_roll_l0, R.layout.w_roll_l1, R.layout.w_roll_l2, R.layout.w_roll_r0, R.layout.w_roll_r1, R.layout.w_roll_r2};
    private static final int[] SEEK = {R.id.s0, R.id.s1, R.id.s2, R.id.s3, R.id.s4, R.id.s5, R.id.s6, R.id.s7, R.id.s8, R.id.s9, R.id.s10, R.id.s11, R.id.s12, R.id.s13, R.id.s14, R.id.s15, R.id.s16, R.id.s17, R.id.s18, R.id.s19, R.id.s20, R.id.s21, R.id.s22, R.id.s23, R.id.s24, R.id.s25, R.id.s26, R.id.s27, R.id.s28, R.id.s29};
    private static final int[] APP = {R.id.app0, R.id.app1, R.id.app2, R.id.app3}, ROW = {R.id.row0, R.id.row1, R.id.row2, R.id.row3, R.id.row4, R.id.row5, R.id.row6, R.id.row7, R.id.row8, R.id.row9};

    /** One widget on one home screen: what it shows now. Touched only on the drawing thread. */
    private static final class W {
        final int id; float dw, dh, px; boolean ready, allowed; DeckLayout L; Look k; Bitmap base, glass, lamp, strip0, strip1; final Bitmap[] up = new Bitmap[4], dn = new Bitmap[4]; int icons = -1, held = -1, latch = -1; final Map<String, PendingIntent> taps = new HashMap<>();
        Bitmap tape, tapeOld; int swap = 1; String song = "", tapeKey = ""; Bitmap art; List<Track.Q> queue; float pack = -1; long swapTill, windTill; boolean windBack;
        boolean drawer, card; LcdArt.Layout lcd; List<String> apps = new ArrayList<>(); Bitmap lcdB, lcdOut, roll; String rollFor; int rollKind, rollId = 1, drawerId = 1, cardId = 1, fit; long drawerAt; CardArt.Layout cl; CardArt.Info ci; Bitmap cardB, cardOut; W(int i) { id = i; }
    }

    private final Context c; private final AppWidgetManager awm; private final MediaHub hub; private final Store store; private final Handler h; private final Map<Integer, W> ws = new HashMap<>(); private volatile boolean screen = true; private final Bitmap none = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888).asShared();
    private WidgetEngine(Context c) {
        this.c = c; awm = AppWidgetManager.getInstance(c); hub = MediaHub.get(c); store = Store.get(c); HandlerThread t = new HandlerThread("deck", Process.THREAD_PRIORITY_DISPLAY); t.start(); h = new Handler(t.getLooper()); hub.listen(this); store.listen(this); IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_OFF); f.addAction(Intent.ACTION_SCREEN_ON);
        c.registerReceiver(new BroadcastReceiver() { @Override public void onReceive(Context x, Intent i) { screen = Intent.ACTION_SCREEN_ON.equals(i.getAction()); go(() -> { if (screen) for (W w : ws.values()) moving(w, true); schedule(); }); } }, f);
    }

    // ---- entry points (any thread) -------------------------------------------------
    public int[] ids() { int[] r = awm.getAppWidgetIds(new ComponentName(c, DeckWidget.class)); return r == null ? new int[0] : r; }
    public void refreshAll() { refresh(ids(), false, null); }
    public void refresh(int[] ids, boolean onlyIfResized, Runnable done) { go(() -> { try { for (int id : ids) { W w = of(id); float a = w.dw, b = w.dh; size(w); if (onlyIfResized && w.ready && Math.abs(a - w.dw) < 1 && Math.abs(b - w.dh) < 1) continue; full(w); } schedule(); } finally { if (done != null) done.run(); } }); }
    public void removed(int[] ids) { go(() -> { for (int id : ids) ws.remove(id); schedule(); }); }
    @Override public void onStoreChange() { h.removeCallbacks(all); h.postDelayed(all, 220); } private final Runnable all = () -> safe(() -> { for (int id : ids()) { W w = of(id); size(w); full(w); } schedule(); });
    @Override public void onTrack(Track was, Track now) { go(() -> { for (W w : ws.values()) if (w.ready) follow(w, now); schedule(); }); }
    private W of(int id) { W w = ws.get(id); if (w == null) ws.put(id, w = new W(id)); return w; }

    // ---- timing ---------------------------------------------------------------------
    private final Runnable tick = () -> safe(this::tick); private long packAt;
    static final String LOOK = "com.alonmeller.tapephone.LOOK"; private long armed;
    /** Without access nobody tells this app that the music stopped while it was asleep, so the widget checks when the phone is awake anyway. */
    private void arm(boolean on) { if (MediaHub.full(c)) return; long n = SystemClock.elapsedRealtime(); android.app.AlarmManager a = (android.app.AlarmManager) c.getSystemService(Context.ALARM_SERVICE); PendingIntent p = PendingIntent.getBroadcast(c, 0, new Intent(c, TapReceiver.class).setAction(LOOK), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT); if (!on) { if (armed > 0) a.cancel(p); armed = 0; return; } if (armed > n) return; armed = n + 60000; a.set(android.app.AlarmManager.ELAPSED_REALTIME, armed, p); }
    void look() { hub.start(); go(this::schedule); }
    private void schedule() { h.removeCallbacks(tick); Track t = hub.track(); arm(!ws.isEmpty() && t.playing()); if (!screen || ws.isEmpty() || !t.playing()) return; boolean fast = false; long n = SystemClock.elapsedRealtime(); for (W w : ws.values()) if (w.drawer && n - w.drawerAt < 300000) fast = true; h.postDelayed(tick, fast ? 1000 - t.position() % 1000 + 15 : 5000); }
    private void tick() { long n = SystemClock.elapsedRealtime(); boolean packs = n - packAt > 4500; if (packs) packAt = n; for (W w : ws.values()) moving(w, packs); schedule(); }
    private void after(W w, long ms, Runnable r) { h.postDelayed(() -> { if (w.ready && ws.get(w.id) == w) safe(r); }, ms); }

    // ---- size ---------------------------------------------------------------------------
    private void size(W w) {
        Bundle o = awm.getAppWidgetOptions(w.id); Configuration g = c.getResources().getConfiguration(); boolean side = g.smallestScreenWidthDp >= 590 && g.orientation == Configuration.ORIENTATION_LANDSCAPE; float dw = o == null ? 0 : o.getInt(side ? AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH : AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH), dh = o == null ? 0 : o.getInt(side ? AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT : AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT);
        if (dw < 40 || dh < 40) { dw = 330; dh = 280; } w.dw = Math.max(110, Math.min(900, dw)); w.dh = Math.max(84, Math.min(900, dh)); DisplayMetrics m = c.getResources().getDisplayMetrics(); double room = 1.5 * m.widthPixels * m.heightPixels * 4 * .56, need = w.dw * w.dh * 4 * 3.6; w.px = (float) Math.min(Math.min(m.density, 3.3), Math.sqrt(room / need));
    }

    // ---- pictures --------------------------------------------------------------------------
    private void full(W w) { for (int i = 0; i < 4; i++) { try { layers(w); render(w); return; } catch (OutOfMemoryError e) { Log.w(TAG, "no memory, drawing smaller", e); w.px *= .78f; } } }
    /** Everything that draws goes through here: a picture that fails is logged, and the next change draws it again. */
    private void go(Runnable r) { h.post(() -> safe(r)); } private static void safe(Runnable r) { try { r.run(); } catch (RuntimeException | OutOfMemoryError e) { Log.e(TAG, "widget", e); } }
    private void layers(W w) {
        Look k = w.k = store.lookCopy(); Track t = hub.track(); w.allowed = MediaHub.allowed(c); DeckLayout L = w.L = new DeckLayout(w.dw * w.px, w.dh * w.px, w.px, k.style().round); w.base = Painter.base(L, k).asShared(); w.glass = Painter.glass(L, k).asShared(); w.strip0 = Painter.strip(L, k, false).asShared(); w.strip1 = Painter.strip(L, k, true).asShared(); w.lamp = Painter.lamp(L, k).asShared(); w.icons = -1; w.held = -1; w.latch = -1; keys(w, t);
        w.apps = Apps.shortcuts(c); w.lcd = new LcdArt.Layout(L.drawer.width(), L.drawer.height(), w.apps.size(), L.d); w.taps.clear(); w.lcdOut = w.cardOut = w.tapeOld = null; w.rollFor = null; w.windTill = w.swapTill = 0; tape(w, t, false); if (w.drawer) lcd(w, t); if (w.card) card(w, t, w.ci == null ? 0 : w.ci.page); w.ready = true;
    }
    private void keys(W w, Track t) { int n = t.jump ? 1 : 0; if (n == w.icons) return; w.icons = n; int[] ic = {n == 1 ? DeckArt.I_BACK15 : DeckArt.I_PREV, DeckArt.I_PLAY, DeckArt.I_PAUSE, n == 1 ? DeckArt.I_FWD15 : DeckArt.I_NEXT}; for (int i = 0; i < 4; i++) { w.up[i] = Painter.key(w.L, w.k, i, ic[i], 0).asShared(); w.dn[i] = Painter.key(w.L, w.k, i, ic[i], 1).asShared(); } }
    private void tape(W w, Track t, boolean slide) {
        Bitmap b = Painter.tape(w.L, w.k, Play.tape(w.k, t), Play.label(c, w.k, t, w.allowed), w.pack = t.fraction(), true).asShared(); w.song = t.songKey(); w.tapeKey = Play.key(t); w.art = t.art; if (slide && w.tape != null) { w.tapeOld = w.tape; w.swap++; w.swapTill = SystemClock.elapsedRealtime() + SWAP; after(w, SWAP + 10, () -> { if (SystemClock.elapsedRealtime() >= w.swapTill) { w.tapeOld = null; render(w); } }); } w.tape = b;
    }
    private void lcd(W w, Track t) {
        if (w.rollFor == null || !w.rollFor.equals(t.title)) { w.rollFor = t.title; Bitmap b = Painter.marquee(w.L, w.k, t.title, w.lcd); w.roll = b == null ? null : b.asShared(); w.rollId++; if (b != null) { float sec = b.getWidth() / 2f / w.px / 30; w.rollKind = (Ink.rtl(t.title) ? 3 : 0) + (sec < 12 ? 0 : sec < 21 ? 1 : 2); } }
        LcdArt.Info i = Play.lcd(c, t, 96); i.titleOutside = w.roll != null; w.lcdB = Painter.drawer(w.L, w.k, i, w.lcd).asShared();
    }
    private void card(W w, Track t, int page) { CardArt.Info i = w.ci = Play.card(c, w.k, t); w.queue = t.queue; CardArt.Layout y = w.cl = new CardArt.Layout(w.L.card.width(), w.L.card.height(), i.items.size(), w.L.d); i.page = Math.max(0, Math.min(y.pages - 1, page)); w.cardB = Painter.card(w.L, i, y).asShared(); }
    private static int perPage(W w, int count) { return new CardArt.Layout(w.L.card.width(), w.L.card.height(), Math.max(1, count), w.L.d).perPage; }

    // ---- what changed -------------------------------------------------------------------------
    private void follow(W w, Track t) {
        boolean song = !t.songKey().equals(w.song), other = !Play.key(t).equals(w.tapeKey), art = t.art != w.art; if (other || song || (art && w.k.cover)) tape(w, t, other && screen); w.art = t.art; keys(w, t); if (w.latch == held(t)) w.latch = -1; if (w.drawer) lcd(w, t); if (w.card && (song || art || t.queue != w.queue)) { int a = Play.active(t); card(w, t, song && a >= 0 ? a / w.cl.perPage : w.ci.page); } render(w);
    }
    private void moving(W w, boolean packs) {
        if (!w.ready) return; Track t = hub.track(); boolean ch = false; if (w.drawer) { lcd(w, t); ch = true; }
        if (packs && SystemClock.elapsedRealtime() > w.swapTill) { float f = t.fraction(), d = Math.max(Math.abs(TapeArt.pack(true, f) - TapeArt.pack(true, w.pack)), Math.abs(TapeArt.pack(false, f) - TapeArt.pack(false, w.pack))) * w.L.mm(); if (d > .6f) { tape(w, t, false); ch = true; } } if (ch) render(w);
    }

    // ---- putting it together ---------------------------------------------------------------------
    private void at(RemoteViews v, int id, W w, RectF r, float ox, float oy) { float k = w.px; v.setViewLayoutMargin(id, RemoteViews.MARGIN_LEFT, (r.left - ox) / k, DIP); v.setViewLayoutMargin(id, RemoteViews.MARGIN_TOP, (r.top - oy) / k, DIP); v.setViewLayoutWidth(id, r.width() / k, DIP); v.setViewLayoutHeight(id, r.height() / k, DIP); }
    private RemoteViews views(int layout) { return new RemoteViews(c.getPackageName(), layout); } private void img(RemoteViews v, int id, Bitmap b) { v.setImageViewBitmap(id, b == null ? none : b); }
    private PendingIntent tap(W w, String cmd, int arg) { String k = cmd + arg; PendingIntent p = w.taps.get(k); if (p == null) { Intent i = new Intent(c, TapReceiver.class).setAction(ACT).setData(Uri.parse("tape://w/" + w.id + "/" + cmd + "/" + arg)).putExtra("id", w.id).putExtra("cmd", cmd).putExtra("arg", arg).addFlags(Intent.FLAG_RECEIVER_FOREGROUND); w.taps.put(k, p = PendingIntent.getBroadcast(c, 0, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT)); } return p; }
    private PendingIntent screen(W w, String k, Class<?> a) { PendingIntent p = w.taps.get(k); if (p == null) w.taps.put(k, p = PendingIntent.getActivity(c, 0, new Intent(c, a).setData(Uri.parse("tape://open/" + w.id + "/" + k)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT)); return p; }
    private PendingIntent app(W w, String pkg) { PendingIntent p = w.taps.get("app " + pkg); if (p == null) { Intent i = c.getPackageManager().getLaunchIntentForPackage(pkg); if (i != null) w.taps.put("app " + pkg, p = PendingIntent.getActivity(c, pkg.hashCode(), i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT)); } return p; }

    private void render(W w) {
        Track t = hub.track(); DeckLayout L = w.L; RemoteViews v = views(R.layout.w_deck); long now = SystemClock.elapsedRealtime(); v.setViewLayoutWidth(R.id.stage, w.dw, DIP); v.setViewLayoutHeight(R.id.stage, w.dh, DIP); img(v, R.id.base, w.base); at(v, R.id.bay, w, L.window, 0, 0); at(v, R.id.glass, w, L.window, 0, 0); img(v, R.id.glass, w.glass); at(v, R.id.tapTape, w, L.window, 0, 0);
        RemoteViews n = views(R.layout.w_tape); img(n, R.id.tapeOld, w.tapeOld); img(n, R.id.tapeNew, w.tape); v.removeAllViews(R.id.tapeHost); v.addStableView(R.id.tapeHost, n, w.swap); reels(w, v, t, now);
        float sp = Painter.stripPad(L), q = Painter.lampR(L), m = 5 * L.d; at(v, R.id.strip, w, new RectF(L.strip.left - sp, L.strip.top - sp, L.strip.right + sp, L.strip.bottom + sp), 0, 0); img(v, R.id.strip, w.drawer ? w.strip1 : w.strip0); at(v, R.id.lamp, w, new RectF(L.ledX - q, L.ledY - q, L.ledX + q, L.ledY + q), 0, 0); img(v, R.id.lamp, w.lamp);
        int latch = w.latch >= 0 ? w.latch : held(t); v.setViewVisibility(R.id.lamp, latch == 1 ? View.VISIBLE : View.GONE); for (int i = 0; i < 4; i++) { at(v, KBOX[i], w, L.keys[i], 0, 0); img(v, KEY[i], w.held == i || (latch == 1 && i == 1) || (latch == 2 && i == 2) ? w.dn[i] : w.up[i]); }
        at(v, R.id.tapBrand, w, L.brand, 0, 0); at(v, R.id.tapFull, w, new RectF(L.full.left - m, L.full.top - m, L.full.right + m, L.full.bottom + m), 0, 0);
        v.setOnClickPendingIntent(R.id.strip, tap(w, "strip", 0)); v.setOnClickPendingIntent(KEY[0], tap(w, "prev", 0)); v.setOnClickPendingIntent(KEY[1], hub.answers() ? tap(w, "play", 0) : screen(w, "wake", WakeActivity.class)); v.setOnClickPendingIntent(KEY[2], tap(w, "pause", 0)); v.setOnClickPendingIntent(KEY[3], tap(w, "next", 0)); v.setOnClickPendingIntent(R.id.tapFull, screen(w, "full", FullActivity.class)); v.setOnClickPendingIntent(R.id.tapBrand, screen(w, "bench", BenchActivity.class)); v.setOnClickPendingIntent(R.id.tapTape, w.allowed ? tap(w, "tape", 0) : screen(w, "shop", MainActivity.class)); v.setContentDescription(R.id.tapTape, t.empty() ? c.getString(R.string.app_name) : t.title + (t.artist.isEmpty() ? "" : ", " + t.artist));
        at(v, R.id.drawerBox, w, L.drawer, 0, 0); v.removeAllViews(R.id.drawerBox); if (w.drawer && w.lcdB != null) v.addStableView(R.id.drawerBox, drawerView(w), w.drawerId); else if (w.lcdOut != null) { n = views(R.layout.w_drawer_out); img(n, R.id.partOut, w.lcdOut); v.addStableView(R.id.drawerBox, n, w.drawerId); }
        at(v, R.id.cardBox, w, L.card, 0, 0); v.removeAllViews(R.id.cardBox); if (w.card && w.cardB != null) v.addStableView(R.id.cardBox, cardView(w), w.cardId); else if (w.cardOut != null) { n = views(R.layout.w_card_out); img(n, R.id.partOut, w.cardOut); v.addStableView(R.id.cardBox, n, w.cardId); }
        try { awm.updateAppWidget(w.id, v); w.fit = 0; } catch (IllegalArgumentException e) { if (++w.fit > 5) { w.fit = 0; throw e; } Log.w(TAG, "too large, drawing smaller", e); w.px *= .80f; layers(w); render(w); }
    }
    /** Which key stays down: play, pause, or none. */
    private static int held(Track t) { return t.state == Track.PLAYING ? 1 : t.state == Track.PAUSED && t.alive ? 2 : 0; }
    private void reels(W w, RemoteViews v, Track t, long now) {
        DeckLayout L = w.L; Tapes.Style s = Play.tape(w.k, t); int big = TapeArt.bigHub(s) ? 1 : 0, l = -1, r = -1; if (now < w.swapTill) { } else if (now < w.windTill) l = r = w.windBack ? 4 : 3; else if (t.playing()) { l = speed(TapeArt.pack(true, t.fraction())); r = speed(TapeArt.pack(false, t.fraction())); } float bw = L.body.width(), bh = L.body.height(), fy = (L.hubY() - L.body.top) / bh;
        for (int b = 0; b < 2; b++) for (int i = 0; i < 10; i++) { boolean on = b == big && l >= 0 && (i < 5 ? i == l : i - 5 == r); int id = REEL[b][i]; v.setViewVisibility(id, on ? View.VISIBLE : View.GONE); if (!on) continue; float z = (b == 1 ? TapeArt.BIG : TapeArt.HUB) * L.mm(), x = L.hubX(i < 5), y = L.hubY(); at(v, id, w, new RectF(x - z, y - z, x + z, y + z), L.window.left, L.window.top); v.setColorStateList(id, "setIndeterminateTintList", ColorStateList.valueOf(Look.times(s.hub, w.k.at((x - L.body.left) / bw, fy, bw, bh)))); }
    }
    /** A full reel turns slowly and an almost empty one fast. */
    private static int speed(float r) { return r > 19.2f ? 0 : r > 14.4f ? 1 : 2; }
    private RemoteViews drawerView(W w) {
        RemoteViews v = views(R.layout.w_drawer); LcdArt.Layout y = w.lcd; float d = w.L.d; img(v, R.id.lcd, w.lcdB); at(v, R.id.rollBox, w, y.title, 0, 0); v.removeAllViews(R.id.rollBox);
        if (w.roll != null) { RemoteViews n = views(ROLL[w.rollKind]); img(n, R.id.rollImg, w.roll); n.setViewLayoutWidth(R.id.rollImg, w.roll.getWidth() / w.px, DIP); float gap = y.title.height() * 1.6f; n.setViewLayoutMargin(R.id.rollImg, RemoteViews.MARGIN_LEFT, w.rollKind >= 3 ? (y.title.width() - (w.roll.getWidth() - gap)) / w.px : 0, DIP); v.addStableView(R.id.rollBox, n, w.rollId); }
        RectF bar = new RectF(y.bar); bar.top -= 9 * d; bar.bottom = Math.min(w.L.drawer.height(), bar.bottom + 7 * d); at(v, R.id.seekBox, w, bar, 0, 0); for (int i = 0; i < SEEK.length; i++) v.setOnClickPendingIntent(SEEK[i], tap(w, "seek", i));
        for (int i = 0; i < 4; i++) { boolean on = i < y.app.length && i < w.apps.size() && !y.app[i].isEmpty() && app(w, w.apps.get(i)) != null; v.setViewVisibility(APP[i], on ? View.VISIBLE : View.GONE); if (on) { at(v, APP[i], w, y.app[i], 0, 0); v.setOnClickPendingIntent(APP[i], app(w, w.apps.get(i))); v.setContentDescription(APP[i], Apps.label(c, w.apps.get(i))); } } return v;
    }
    private RemoteViews cardView(W w) {
        RemoteViews v = views(R.layout.w_card); CardArt.Layout y = w.cl; img(v, R.id.card, w.cardB); at(v, R.id.rowsBox, w, y.list, 0, 0); at(v, R.id.cardUp, w, y.up, 0, 0); at(v, R.id.cardDown, w, y.down, 0, 0); at(v, R.id.cardClose, w, y.close, 0, 0); v.setOnClickPendingIntent(R.id.cardUp, tap(w, "up", 0)); v.setOnClickPendingIntent(R.id.cardDown, tap(w, "down", 0)); v.setOnClickPendingIntent(R.id.cardClose, tap(w, "close", 0)); v.setContentDescription(R.id.cardUp, c.getString(R.string.card_up)); v.setContentDescription(R.id.cardDown, c.getString(R.string.card_down)); v.setContentDescription(R.id.cardClose, c.getString(R.string.card_close));
        for (int i = 0; i < ROW.length; i++) { v.setViewVisibility(ROW[i], i < y.perPage ? View.VISIBLE : View.GONE); int n = w.ci.page * y.perPage + i; if (i < y.perPage) { v.setOnClickPendingIntent(ROW[i], tap(w, "row", i)); v.setContentDescription(ROW[i], n < w.ci.items.size() ? w.ci.items.get(n).title : ""); } } return v;
    }

    // ---- touches ------------------------------------------------------------------------------
    /** Runs on the main thread, straight from the tap. */
    void tap(int id, String cmd, int arg) {
        Sounds s = Sounds.get(c); if (!hub.running()) hub.start(); Track t = hub.track(); Handler ui = new Handler(c.getMainLooper());
        switch (cmd) {
            case "prev": case "next": { boolean f = cmd.equals("next"); s.play(s.down); s.tick(); on(id, w -> press(w, f ? 3 : 0, !f)); hub.skip(f); ui.postDelayed(() -> s.play(s.up), 110); s.play(s.wind); break; }
            case "play": case "pause": s.play(cmd.equals("play") == t.playing() ? s.up : s.down); s.tick(); on(id, w -> { w.latch = t.playing() ? 2 : 1; render(w); after(w, 1700, () -> { if (w.latch >= 0) { w.latch = -1; render(w); } }); }); hub.toggle(); if (!MediaHub.full(c) && !t.playing()) ui.postDelayed(() -> { if (hub.track().playing()) return; hub.silent(); on(id, this::render); }, 3000); break;
            case "strip": s.play(s.drawer); s.tick(); on(id, this::drawer); break; case "seek": s.tick(); hub.seek((arg + .5f) / SEEK.length); break;
            case "tape": s.play(s.paper); s.tick(); on(id, w -> cardOpen(w, true)); break; case "close": s.play(s.paper); s.tick(); on(id, w -> cardOpen(w, false)); break; case "up": s.tick(); on(id, w -> cardPage(w, -1)); break; case "down": s.tick(); on(id, w -> cardPage(w, 1)); break;
            case "row": on(id, w -> { if (w.ci == null || w.cl == null) return; int n = w.ci.page * w.cl.perPage + arg; if (n < w.ci.items.size() && w.ci.items.get(n).id != -1) { long q = w.ci.items.get(n).id; ui.post(() -> { s.tick(); s.play(s.down); hub.playItem(q); }); } }); break; default:
        }
    }
    private interface Do { void with(W w); } private void on(int id, Do d) { go(() -> { W w = of(id); if (!w.ready) { size(w); full(w); } if (w.ready) d.with(w); schedule(); }); }
    private void press(W w, int k, boolean back) { w.held = k; w.windTill = SystemClock.elapsedRealtime() + 720; w.windBack = back; render(w); after(w, 130, () -> { if (w.held == k) { w.held = -1; render(w); } }); after(w, 735, () -> { if (SystemClock.elapsedRealtime() >= w.windTill) render(w); }); }
    private void drawer(W w) { if (w.drawer) { w.drawer = false; w.lcdOut = w.lcdB; w.drawerId++; render(w); after(w, 260, () -> { if (!w.drawer && w.lcdOut != null) { w.lcdOut = null; render(w); } }); } else { w.drawer = true; w.drawerAt = SystemClock.elapsedRealtime(); w.lcdOut = null; w.rollFor = null; w.drawerId++; lcd(w, hub.track()); render(w); } }
    private void cardOpen(W w, boolean on) { if (w.card == on) return; w.card = on; w.cardId++; if (on) { Track t = hub.track(); int a = Play.active(t); w.cardOut = null; card(w, t, a < 0 ? 0 : a / perPage(w, t.queue.size())); render(w); } else { w.cardOut = w.cardB; render(w); after(w, 290, () -> { if (!w.card && w.cardOut != null) { w.cardOut = w.cardB = null; w.ci = null; render(w); } }); } }
    private void cardPage(W w, int d) { if (!w.card || w.ci == null || w.cl == null) return; int p = Math.max(0, Math.min(w.cl.pages - 1, w.ci.page + d)); if (p == w.ci.page) return; w.ci.page = p; w.cardB = Painter.card(w.L, w.ci, w.cl).asShared(); render(w); }
}

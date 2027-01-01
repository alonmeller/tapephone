package com.alonmeller.tapephone;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.media.AudioManager;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.MotionEvent;
import com.alonmeller.tapephone.draw.CardArt;
import com.alonmeller.tapephone.draw.DeckArt;
import com.alonmeller.tapephone.draw.Ink;
import com.alonmeller.tapephone.draw.Look;
import com.alonmeller.tapephone.draw.TapeArt;
import com.alonmeller.tapephone.draw.Tapes;
import com.alonmeller.tapephone.draw.WalkArt;
import java.io.IOException;
import java.io.InputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** The phone as an old pocket player: metal case, a lid that opens, a cassette that goes in, keys that travel and a volume slider. */
final class Walkman implements MediaHub.Listener {
    interface Host { void redraw(); void ejected(); void openApp(String pkg); void access(); void openPlayer(); void again(); }
    private static final int PREV = WalkArt.PREV, PLAY = WalkArt.PLAY, PAUSE = WalkArt.PAUSE, NEXT = WalkArt.NEXT, EJECT = WalkArt.EJECT, VOLUME = 10, TAPE = 11, CARD = 12, BODY = -2; private static final float OPEN = WalkArt.ANGLE[WalkArt.ANGLE.length - 1];
    static final int[] METAL = {0, 0xFF3B3D42, 0xFFD8B46A, 0xFFB5342F, 0xFF2F5F9E, 0xFF2F7D5B, 0xFFE07B39, 0xFFC98AA0}; static final int[] LABEL = {0xFFB3261E, 0xFF17181A, 0xFF1F4C8F, 0xFF1D6B46};

    // ---- pictures, made once for this screen and shared ------------------------------
    private static final class Pics { WalkArt.Plan L; Bitmap body, keys, shut, knob, shade, under; final Bitmap[] swing = new Bitmap[WalkArt.ANGLE.length]; int metal; }
    private static final ExecutorService work = Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(r, "walkman"); t.setPriority(Thread.NORM_PRIORITY + 1); return t; }); private static final Handler ui = new Handler(Looper.getMainLooper()); private static Pics pics; private static String making = ""; private static final java.util.List<Runnable> then = new java.util.ArrayList<>(); private static int users;
    private static Bitmap load(Context c, String n) throws IOException { BitmapFactory.Options o = new BitmapFactory.Options(); o.inScaled = false; o.inPreferredConfig = Bitmap.Config.ARGB_8888; try (InputStream in = c.getAssets().open("walk/" + n + ".webp")) { return BitmapFactory.decodeStream(in, null, o); } }
    /** Gets the pictures ready ahead of time, so the player is there at once. Main thread. */
    static void warm(Context x, int w, int h, Runnable done) {
        final Context c = x.getApplicationContext(); final int metal = METAL[Math.floorMod(Store.get(c).p.getInt("metal", 0), METAL.length)]; final String k = w + "x" + h + "#" + metal; if (pics != null && making.equals(k)) { if (done != null) done.run(); return; } if (done != null) then.add(done); if (making.equals(k)) return; making = k; if (w < 50 || h < 50) return;
        work.execute(() -> { Pics p = new Pics(); try { p.L = new WalkArt.Plan(w, h); p.metal = metal; Bitmap b = load(c, "body"); p.body = WalkArt.body(p.L, b, 0xFF050505); b.recycle(); if (metal != 0) { b = load(c, "mask"); Bitmap m = WalkArt.body(p.L, b, 0xFF000000); b.recycle(); WalkArt.paint(p.body, m, metal); m.recycle(); } p.keys = load(c, "keys"); p.shut = load(c, "door"); p.knob = load(c, "knob"); for (int i = 1; i < p.swing.length; i++) p.swing[i] = load(c, "d" + i); p.shade = WalkArt.frameShade(p.L); p.under = WalkArt.shade(p.L.tape.width(), p.L.tape.height(), 2.4f * p.L.mm, 2.2f * p.L.mm, 0xC4000000, 5); } catch (IOException | RuntimeException | OutOfMemoryError e) { android.util.Log.e("Tapephone", "walkman", e); p = null; }
            final Pics r = p; ui.post(() -> { if (!making.equals(k)) return; if (r == null) { making = ""; return; } pics = r; java.util.List<Runnable> d = new java.util.ArrayList<>(then); then.clear(); for (Runnable q : d) q.run(); }); });
    }
    /** Gives the memory back when nobody has looked at the player for a while. */
    private static final Runnable cool = () -> { if (users == 0) { pics = null; making = ""; } };

    private final Context c; private final Host host; private final MediaHub hub; private final Store store; private final AudioManager audio; private final Paint bp = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG); private final Path clip = new Path(); private final float d; private float w, h; private boolean live;
    private Bitmap tape, reel, strip, stripOld; private Tapes.Style style; private String tapeKey = "", title = ""; private float packAt = -1, stripFade = 1; private int tapeGen; private boolean tapeBusy, tapeOn; private long swapAt; private Library.Album mine; private Bitmap mineArt, art;
    private float angL = 8, angR = 31, spin, wind, lamp, card; private boolean cardOn, windBack; private long windTill, last; private final float[] press = new float[5]; private int down = -1; private int cardRow = -1; private CardArt.Info ci; private CardArt.Layout cl; private Bitmap cardBmp;
    private float lid, lidFrom, lidTo, out, outFrom, outTo; private long lidAt, outAt; private int lidMs = 1, outMs = 1; private boolean busy; private int autoKey = -1; private float vol = .5f; private int volMax = 15; private final BroadcastReceiver volume = new BroadcastReceiver() { @Override public void onReceive(Context x, Intent i) { readVolume(); host.redraw(); } };

    Walkman(Context c, Host h) { this.c = c; host = h; hub = MediaHub.get(c); store = Store.get(c); audio = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE); d = c.getResources().getDisplayMetrics().density; volMax = Math.max(1, audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)); readVolume(); }
    private void readVolume() { vol = audio.getStreamVolume(AudioManager.STREAM_MUSIC) / (float) volMax; }
    void start() { if (live) return; live = true; autoKey = down = -1; users++; ui.removeCallbacks(cool); hub.listen(this); hub.start(); c.registerReceiver(volume, new IntentFilter("android.media.VOLUME_CHANGED_ACTION")); readVolume(); last = 0; if (w > 0) prepare(); }
    void stop() { if (!live) return; live = false; users--; hub.forget(this); try { c.unregisterReceiver(volume); } catch (IllegalArgumentException ignored) { } ui.removeCallbacksAndMessages(this); busy = false; down = -1; if (users == 0) ui.postDelayed(cool, 90000); }
    void size(float w, float h) { this.w = w; this.h = h; if (live) prepare(); } void metal() { making = ""; prepare(); }
    boolean ready() { return pics != null && pics.L.w == w && pics.L.h == h; }
    private void prepare() { warm(c, (int) w, (int) h, () -> { if (!live) return; if (!busy && !waiting) settle(); host.redraw(); }); }
    private boolean waiting;
    /** Lid shut, with the cassette of whatever is playing behind it. */
    private void settle() { lid = lidFrom = lidTo = 0; out = outFrom = outTo = 0; tapeOn = true; makeTape(); strip(true); }

    // ---- what is on the cassette -------------------------------------------------------
    private Library.Album current(Track t) { return mine != null && (t.empty() || !t.alive || Starter.same(t.album, mine.title) || (Starter.current() != null && Starter.current().state != Starter.PLAYING)) ? mine : null; }
    private String key(Track t) { Library.Album a = current(t); return a != null ? "own|" + Library.norm(a.title) : t.album.isEmpty() ? t.tapeKey() : "own|" + Library.norm(Catalog.clean(t.album)); }
    private TapeArt.Label label(Track t, Look k) {
        if (!MediaHub.allowed(c) && mine == null) return Play.label(c, k, t, false); Library.Album a = current(t); if (a == null && t.empty()) return Play.label(c, k, t, true); TapeArt.Label l = new TapeArt.Label(); l.mode = k.label; String kk = key(t); l.seed = Play.hash(kk); l.artSticker = k.cover || a != null; if (a != null) { l.title = a.title; l.artist = a.artist; l.art = mineArt != null ? mineArt : t.art; } else { l.title = t.album.isEmpty() ? t.title : Catalog.clean(t.album); l.artist = t.artist; l.art = t.art; } if (l.art == null) l.artSticker = false; return l;
    }
    /** The cassette of an album, standing, with the cover on its label. mm is how large a millimetre is drawn. */
    static Bitmap cassette(Look k, Library.Album a, Bitmap cover, float mm) { String key = "own|" + Library.norm(a.title); TapeArt.Label l = new TapeArt.Label(); l.mode = k.label; l.seed = Play.hash(key); l.title = a.title; l.artist = a.artist; l.art = cover; l.artSticker = cover != null; Tapes.Style s = k.tape >= 0 && k.tape < Tapes.ALL.length ? Tapes.ALL[k.tape] : Tapes.ALL[Tapes.forAlbum(key)]; int w = Math.round(TapeArt.H * mm), h = Math.round(TapeArt.W * mm); Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); Canvas g = new Canvas(b); g.translate(w, 0); g.rotate(90); TapeArt.draw(g, new RectF(0, 0, h, w), s, l, 0, true); return b; }
    /** A finished cassette, not yet in the player. */
    private static final class Made { Bitmap tape, reel, art; Tapes.Style style; float at; String key; }
    private void build(java.util.function.Consumer<Made> done) {
        final Pics p = pics; if (p == null) return; final int g = ++tapeGen; final Track t = hub.track(); final Look k = store.lookCopy(); final TapeArt.Label l = label(t, k); final Made r = new Made(); r.key = key(t); r.art = l.art; r.at = current(t) != null && !t.playing() && !Starter.same(t.album, mine.title) ? 0 : t.fraction(); r.style = k.tape >= 0 && k.tape < Tapes.ALL.length ? Tapes.ALL[k.tape] : t.empty() && mine == null ? Tapes.ALL[0] : Tapes.ALL[Tapes.forAlbum(r.key)]; tapeBusy = true;
        work.execute(() -> { r.tape = WalkArt.tape(p.L, r.style, l, r.at, false); float R = TapeArt.hubRadius(r.style); int z = Math.max(2, (int) Math.ceil(R * WalkArt.S * p.L.mm * 2)); r.reel = Bitmap.createBitmap(z, z, Bitmap.Config.ARGB_8888); Canvas q = new Canvas(r.reel); float u = z / (2 * R); q.scale(u, u); TapeArt.tinted(q, R, R, R, r.style.hub, 0); ui.post(() -> { if (g != tapeGen) return; tapeBusy = false; done.accept(r); host.redraw(); }); });
    }
    private void put(Made m) { tape = m.tape; reel = m.reel; style = m.style; packAt = m.at; tapeKey = m.key; art = m.art; } private void makeTape() { build(this::put); }
    private void strip(boolean now) { final Pics p = pics; if (p == null) return; Track t = hub.track(); Library.Album a = current(t); String s = a != null && !Starter.same(t.album, a.title) ? a.title : !MediaHub.allowed(c) ? c.getString(R.string.walk_connect) : t.empty() ? c.getString(R.string.empty_title) : t.title; if (s.equals(title) && strip != null) return; title = s; Bitmap b = WalkArt.dymo(p.L, s, LABEL[Math.floorMod(store.p.getInt("strip", 0), LABEL.length)]); stripOld = now ? null : strip; strip = b; stripFade = now ? 1 : 0; }
    @Override public void onTrack(Track was, Track t) {
        if (!live || pics == null) return; if (mine != null && t.playing() && !t.album.isEmpty() && !Starter.same(t.album, mine.title) && (Starter.current() == null || Starter.current().state == Starter.PLAYING)) { mine = null; mineArt = null; } strip(false); if (busy || waiting) return; String k = key(t);
        if (!k.equals(tapeKey)) { if (SystemClock.uptimeMillis() - swapAt > 15000 && tape != null && t.playing()) swap(); else makeTape(); } else if ((t.art != art && mineArt == null && store.look().cover)) makeTape(); if (cardOn && (!t.songKey().equals(was.songKey()) || t.queue != was.queue || t.art != was.art)) { int a = Play.active(t); openCard(a >= 0 && cl != null ? a / cl.perPage : ci == null ? -1 : ci.page); } host.redraw();
    }

    // ---- lid and cassette ------------------------------------------------------------------
    private void after(long ms, Runnable r) { ui.postAtTime(() -> { if (live) r.run(); host.redraw(); }, this, SystemClock.uptimeMillis() + ms); }
    private void lid(boolean open, int ms) { lidFrom = lid; lidTo = open ? OPEN : 0; lidAt = SystemClock.uptimeMillis(); lidMs = ms; host.redraw(); } private void move(float to, int ms) { outFrom = out; outTo = to; outAt = SystemClock.uptimeMillis(); outMs = ms; host.redraw(); }
    /** The player waits with its lid open for a cassette that is on its way. */
    void await() { waiting = true; lid = lidFrom = lidTo = OPEN; tapeOn = false; out = outFrom = outTo = 1; cardOn = false; card = 0; host.redraw(); }
    /** An album from the shelf goes in. done runs when the lid is shut and the play key goes down. */
    void insert(Library.Album a, Bitmap cover, Runnable done) {
        mine = a; mineArt = cover; if (!ready()) { waiting = true; warm(c, (int) w, (int) h, () -> { if (live) insert(a, cover, done); }); return; } ui.removeCallbacksAndMessages(this); tapeGen++; autoKey = -1; boolean had = tapeOn && lidTo == 0; long t = had ? 0 : 120; Sounds s = Sounds.get(c); busy = true; waiting = false; cardOn = false; if (had) { lid(true, 330); s.play(s.lidOpen); s.thud(); after(300, () -> move(1, 300)); t = 640; } else if (lidTo == 0) { lid(true, 330); s.play(s.lidOpen); s.thud(); t = 340; }
        drop(t, done);
    }
    private void drop(long t, Runnable done) {
        final Sounds s = Sounds.get(c); swapAt = SystemClock.uptimeMillis() + t; final Made[] made = {null}; final boolean[] time = {false}; final Runnable fall = () -> { put(made[0]); out = outFrom = 1; tapeOn = true; move(0, 520); after(500, () -> { s.play(s.tape); s.thud(); }); after(690, () -> lid(false, 300)); after(980, () -> { s.play(s.lidShut); s.thud(); }); after(1260, () -> { busy = false; if (done != null) { s.play(s.down); s.tick(); autoKey = PLAY; after(900, () -> autoKey = -1); done.run(); } else onTrack(hub.track(), hub.track()); }); };
        after(t, () -> { time[0] = true; if (made[0] != null) fall.run(); else tapeOn = false; }); build(m -> { made[0] = m; if (time[0] && live) fall.run(); }); strip(false);
    }
    /** The music app moved on to another album: change the cassette. */
    private void swap() { Sounds s = Sounds.get(c); busy = true; lid(true, 330); s.play(s.lidOpen); after(300, () -> move(1, 300)); drop(640, null); }
    private void eject() { if (busy) return; Sounds s = Sounds.get(c); busy = true; cardOn = false; if (hub.track().playing()) hub.pause(); after(90, () -> { lid(true, 340); s.play(s.lidOpen); s.thud(); }); after(430, () -> { move(1, 330); s.play(s.sleeve); }); after(760, () -> { tapeOn = false; busy = false; waiting = true; host.ejected(); }); }

    // ---- motion ---------------------------------------------------------------------------------
    private static float near(float v, float to, float dt, float tau) { float n = v + (to - v) * (1 - (float) Math.exp(-dt / tau)); return Math.abs(n - to) < .002f ? to : n; } private static float ease(float t) { return t * t * (3 - 2 * t); }
    private boolean step(Track t) {
        long n = SystemClock.uptimeMillis(); float dt = last == 0 ? .016f : Math.min(.05f, (n - last) / 1000f); last = n; boolean go = false, in = tapeOn && out == 0 && lid < 3, play = t.playing() && in;
        if (lid != lidTo) { float q = Math.min(1, (n - lidAt) / (float) lidMs); lid = lidFrom + (lidTo - lidFrom) * (lidTo > lidFrom ? 1 - (1 - q) * (1 - q) * (1 - q) : q * q); if (q >= 1) lid = lidTo; go = true; } if (out != outTo) { float q = Math.min(1, (n - outAt) / (float) outMs); out = outFrom + (outTo - outFrom) * (outTo > outFrom ? q * q : ease(q)); if (q >= 1) out = outTo; go = true; }
        spin = near(spin, play ? 1 : 0, dt, play ? .22f : .14f); wind = near(wind, n < windTill && in ? 1 : 0, dt, .07f); float f = t.fraction(); if (spin > 0 || wind > 0) { float a = 2730f / TapeArt.pack(true, f), b = 2730f / TapeArt.pack(false, f), q = windBack ? 1150 : -1150; angL += (-a * spin * (1 - wind) + q * wind * (TapeArt.pack(false, f) / 17f)) * dt; angR += (-b * spin * (1 - wind) + q * wind * (TapeArt.pack(true, f) / 17f)) * dt; go = true; }
        for (int i = 0; i < 5; i++) { float to = down == i || autoKey == i ? 1 : i == PLAY && play ? .92f : i == PAUSE && in && t.state == Track.PAUSED && t.alive ? .92f : 0; if (press[i] != to) { press[i] = near(press[i], to, dt, to > press[i] ? .020f : .045f); go = true; } } Starter s = Starter.current(); boolean look = s != null && s.state != Starter.PLAYING && s.state != Starter.FAILED; float la = play ? 1 : look ? (n / 330 % 2) : 0; if (look) go = true; if (lamp != la) { lamp = near(lamp, la, dt, .05f); go = true; }
        float ca = cardOn ? 1 : 0; if (card != ca) { card = near(card, ca, dt, .085f); go = true; if (card == 0) { cardBmp = null; ci = null; } } if (stripFade < 1) { stripFade = Math.min(1, stripFade + dt / .20f); if (stripFade >= 1) stripOld = null; go = true; } return go;
    }

    // ---- drawing -----------------------------------------------------------------------------------
    private static Rect src(Bitmap b, RectF whole, float l, float t, float r, float e) { float x = b.getWidth() / whole.width(), y = b.getHeight() / whole.height(); return new Rect(Math.round((l - whole.left) * x), Math.round((t - whole.top) * y), Math.round((r - whole.left) * x), Math.round((e - whole.top) * y)); }
    void draw(Canvas g) {
        final Pics p = pics; if (p == null || p.L.w != w) { g.drawColor(0xFF0B0A09); return; } final Track t = hub.track(); boolean go = step(t); WalkArt.Plan L = p.L; float m = L.mm; bp.setAlpha(255); g.drawBitmap(p.body, 0, 0, bp);
        for (int i = 0; i < 5; i++) { float a = press[i], x = 36 + (i - 2) * 13.1f; if (a > .004f) { bp.setAlpha((int) (255 * Math.min(1, a))); g.drawBitmap(p.keys, src(p.keys, WalkArt.KEYS, x - 6.55f, 160.6f, x + 6.55f, 182.4f), new RectF(L.x(x - 6.55f), L.y(160.6f), L.x(x + 6.55f), L.y(182.4f)), bp); bp.setAlpha(255); } WalkArt.icon(g, L.keys[i], icon(i, t), a, m); }
        float kx = (vol - .5f) * 18 * m; RectF k = WalkArt.KNOB; g.drawBitmap(p.knob, null, new RectF(L.x(k.left) + kx, L.y0 + k.top * m, L.x(k.right) + kx, L.y0 + k.bottom * m), bp); if (lamp > 0) WalkArt.lamp(g, L, lamp);
        if (stripOld != null && stripFade < 1) strip(g, L, stripOld, 1 - stripFade); if (strip != null) strip(g, L, strip, stripFade);
        if (tapeOn && tape != null) cassette(g, p); float shut = 1 - Math.min(1, lid / 45f); if (shut > 0 && tapeOn && out == 0) { bp.setAlpha((int) (255 * shut)); g.drawBitmap(p.shade, L.window.left, L.window.top, bp); bp.setAlpha(255); }
        if (lid < .5f) g.drawBitmap(p.shut, null, L.atDoor(WalkArt.SHUT), bp); else { int i = 1; while (i < WalkArt.ANGLE.length - 1 && lid > (WalkArt.ANGLE[i] + WalkArt.ANGLE[i + 1]) / 2) i++; g.drawBitmap(p.swing[i], null, L.atDoor(WalkArt.SWING), bp); }
        if (card > 0 && cardBmp != null) { g.save(); Paint sh = new Paint(); sh.setColor((int) (card * 90) << 24); g.drawRect(L.all, sh); float x = (1 - card) * L.card.width() * 1.12f; g.rotate((1 - card) * 3, L.card.centerX() + x, L.card.bottom); Ink.shadow(g, Ink.off(L.card, x, 0), 2 * m, .6f * m, 1.4f * m, 1.8f * m, 0x90000000); g.drawBitmap(cardBmp, L.card.left + x, L.card.top, bp); if (cardRow >= 0 && cl != null && cardRow < cl.rows.size()) { RectF r = cl.rows.get(cardRow); sh.setColor(0x26000000); g.drawRect(L.card.left + r.left, L.card.top + r.top, L.card.left + r.right, L.card.top + r.bottom, sh); } g.restore(); }
        if (!tapeBusy && !busy && tapeOn && t.playing() && packAt >= 0) { float f = t.fraction(), e = Math.abs(TapeArt.pack(true, f) - TapeArt.pack(true, packAt)) * WalkArt.S * m; if (e > 1.2f) makeTape(); } if (go) host.redraw(); else last = 0;
    }
    private static int icon(int i, Track t) { switch (i) { case PREV: return t.jump ? DeckArt.I_BACK15 : DeckArt.I_PREV; case PLAY: return DeckArt.I_PLAY; case PAUSE: return DeckArt.I_PAUSE; case NEXT: return t.jump ? DeckArt.I_FWD15 : DeckArt.I_NEXT; default: return DeckArt.I_EJECT; } }
    private void strip(Canvas g, WalkArt.Plan L, Bitmap b, float a) { bp.setAlpha((int) (255 * a)); float z = 1 + (1 - a) * .05f; g.save(); g.translate(L.label.centerX(), L.label.centerY()); g.scale(z, z); g.drawBitmap(b, -b.getWidth() / 2f, -b.getHeight() / 2f, bp); g.restore(); bp.setAlpha(255); }
    private void cassette(Canvas g, Pics p) {
        WalkArt.Plan L = p.L; float m = L.mm, cx = L.tape.centerX(), cy = L.tape.centerY(), tw = L.tape.width(), th = L.tape.height(), u = out, up = Math.min(1, u * 2.6f), z = 1 + .17f * up, y = -u * (cy + th * .72f); g.save(); g.translate(cx, cy + y); g.rotate(-4.5f * u);
        float e = 1 + .45f * up, sx = (.5f + 6 * up) * m, sy = (.9f + 9 * up) * m, sw = (tw + p.under.getWidth() * 5 - tw) / 2 * z * e, sh = (th + p.under.getHeight() * 5 - th) / 2 * z * e; bp.setAlpha((int) (255 * (1 - .45f * up))); g.drawBitmap(p.under, null, new RectF(sx - sw, sy - sh, sx + sw, sy + sh), bp); bp.setAlpha(255); g.scale(z, z); g.drawBitmap(tape, -tw / 2, -th / 2, bp);
        if (reel != null) for (int i = 0; i < 2; i++) { float hx = L.hubX - cx, hy = (i == 0 ? L.hubA : L.hubB) - cy; g.save(); g.rotate((i == 0 ? angL : angR) + 90, hx, hy); g.drawBitmap(reel, hx - reel.getWidth() / 2f, hy - reel.getHeight() / 2f, bp); g.restore(); } g.restore();
    }

    // ---- the songs on the card ------------------------------------------------------------------------
    private void openCard(int page) { final Pics q = pics; if (q == null) return; final Track t = hub.track(); final CardArt.Info i = Play.card(c, store.look(), t); final float cw = q.L.card.width(), ch = q.L.card.height(), dd = cw / 330f; final CardArt.Layout y = new CardArt.Layout(cw, ch, i.items.size(), dd); int a = Play.active(t); i.page = Math.max(0, Math.min(y.pages - 1, page >= 0 ? page : a >= 0 ? a / y.perPage : 0)); ci = i; cl = y; work.execute(() -> { final Bitmap b = Bitmap.createBitmap((int) Math.ceil(cw), (int) Math.ceil(ch), Bitmap.Config.ARGB_8888); CardArt.draw(new Canvas(b), cw, ch, i, y, 2 * q.L.mm); ui.post(() -> { if (ci == i) { cardBmp = b; host.redraw(); } }); }); }
    boolean closeCard() { if (!cardOn) return false; cardOn = false; Sounds s = Sounds.get(c); s.play(s.paper); s.tick(); host.redraw(); return true; }
    private void cardUp(float x, float y, Sounds s) { int r = cardRow; cardRow = -1; if (cl == null || ci == null) return; if (r >= 0) { int n = ci.page * cl.perPage + r; if (n < ci.items.size() && ci.items.get(n).id != -1) { s.tick(); s.play(s.down); hub.playItem(ci.items.get(n).id); } } else if (hit(cl.close, x, y, 9 * d)) closeCard(); else if (hit(cl.up, x, y, 4 * d) && ci.page > 0) { s.tick(); openCard(ci.page - 1); } else if (hit(cl.down, x, y, 4 * d) && ci.page < cl.pages - 1) { s.tick(); openCard(ci.page + 1); } }

    // ---- touch ---------------------------------------------------------------------------------------------
    private static boolean hit(RectF r, float x, float y, float m) { return x >= r.left - m && x <= r.right + m && y >= r.top - m && y <= r.bottom + m; }
    private int find(float x, float y) { WalkArt.Plan L = pics.L; if (cardOn) return hit(L.card, x, y, 0) ? CARD : -1; for (int i = 0; i < 5; i++) if (hit(L.keys[i], x, y, .32f * L.mm) || (y > L.keys[i].bottom && x >= L.keys[i].left && x <= L.keys[i].right)) return i; if (x > L.slot.left - 4 * L.mm && x < L.slot.right + 4 * L.mm && y > L.slot.top - 6 * L.mm && y < L.slot.bottom + 5 * L.mm) return VOLUME; if (hit(L.window, x, y, 0)) return TAPE; return BODY; }
    /** True while a sideways drag may still turn out to be a change of place. */
    boolean loose() { return !cardOn && (down == BODY || down == TAPE); }
    private void volume(float x, Sounds s) { RectF r = pics.L.slot; float v = Ink.clamp((x - r.left) / r.width(), 0, 1); int n = Math.round(v * volMax), was = audio.getStreamVolume(AudioManager.STREAM_MUSIC); if (n != was) { try { audio.setStreamVolume(AudioManager.STREAM_MUSIC, n, 0); } catch (SecurityException ignored) { } s.light(); } vol = v; host.redraw(); }
    boolean touch(MotionEvent e, float ox, float oy) {
        if (pics == null) return false; float x = e.getX() - ox, y = e.getY() - oy; Sounds s = Sounds.get(c);
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: { int f = find(x, y); if (f == -1) { down = -1; return false; } if (busy && f != VOLUME) { down = BODY; return true; } down = f; if (f >= 0 && f < 5) { s.play(s.down); s.tick(); } else if (f == VOLUME) volume(x, s); else if (f == CARD) { float a = x - pics.L.card.left, b = y - pics.L.card.top; cardRow = -1; if (cl != null && ci != null) for (int i = 0; i < cl.rows.size(); i++) if (hit(cl.rows.get(i), a, b, 0) && ci.page * cl.perPage + i < ci.items.size() && ci.items.get(ci.page * cl.perPage + i).id != -1) cardRow = i; } host.redraw(); return true; }
            case MotionEvent.ACTION_MOVE: if (down == VOLUME) volume(x, s); else if (down == CARD && cardRow >= 0 && cl != null && !hit(cl.rows.get(cardRow), x - pics.L.card.left, y - pics.L.card.top, 4 * d)) { cardRow = -1; host.redraw(); } return true;
            case MotionEvent.ACTION_CANCEL: down = -1; cardRow = -1; host.redraw(); return true;
            case MotionEvent.ACTION_UP: { int f = down; down = -1; if (f >= 0 && f < 5) s.light(); if (f == VOLUME) { readVolume(); } else if (f == CARD) cardUp(x - pics.L.card.left, y - pics.L.card.top, s); else if (f >= 0 && f == find(x, y)) act(f, s); else if (f >= 0 && f < 5) s.play(s.up); host.redraw(); return true; }
            default: return true;
        }
    }
    private void act(int f, Sounds s) {
        Track t = hub.track(); if (f != EJECT && f != TAPE && !MediaHub.allowed(c)) { host.access(); return; }
        switch (f) {
            case PREV: case NEXT: s.play(s.up); windTill = SystemClock.uptimeMillis() + 560; windBack = f == PREV; s.play(s.wind); hub.skip(f == NEXT); break;
            case PLAY: { Starter k = Starter.current(); if (k != null && (k.state == Starter.NEEDED || k.state == Starter.OPEN)) { host.openPlayer(); break; } if (k != null && (k.state == Starter.ASKING || k.state == Starter.BEHIND)) { s.play(s.up); break; } if (t.playing()) { s.play(s.up); hub.pause(); } else { hub.play(); if (!MediaHub.full(c)) after(2800, () -> { if (!hub.track().playing() && Starter.current() == null) host.again(); }); else if (!t.alive) after(2400, () -> { if (hub.track().playing() || Starter.current() != null) return; if (hub.inside() != null) host.again(); else if (!hub.track().alive) host.ejected(); }); } break; }
            case PAUSE: if (t.playing()) hub.pause(); else if (t.alive) { s.play(s.up); hub.play(); } break; case EJECT: eject(); break;
            case TAPE: if (!MediaHub.allowed(c)) { host.access(); break; } s.play(s.paper); s.tick(); cardOn = true; openCard(-1); break; default:
        }
    }
    String says() { Track t = hub.track(); return t.empty() ? c.getString(R.string.empty_title) : t.title + (t.artist.isEmpty() ? "" : ", " + t.artist); }
}

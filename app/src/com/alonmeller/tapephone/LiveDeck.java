package com.alonmeller.tapephone;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.MotionEvent;
import com.alonmeller.tapephone.draw.CardArt;
import com.alonmeller.tapephone.draw.DeckArt;
import com.alonmeller.tapephone.draw.DeckLayout;
import com.alonmeller.tapephone.draw.Ink;
import com.alonmeller.tapephone.draw.LcdArt;
import com.alonmeller.tapephone.draw.Look;
import com.alonmeller.tapephone.draw.Painter;
import com.alonmeller.tapephone.draw.Stickers;
import com.alonmeller.tapephone.draw.TapeArt;
import com.alonmeller.tapephone.draw.Tapes;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** The player on a real screen. Uses the widget's layers, but reels have weight, keys travel and the seek bar can be dragged. */
final class LiveDeck implements MediaHub.Listener {
    interface Host { void redraw(); void fullKey(); void openApp(String pkg); void stickersMoved(Look k); void stickerPicked(int i); /** The music app is gone; put the album on again. */ default void again() { } }
    private static final int PREV = 0, PLAY = 1, PAUSE = 2, NEXT = 3, STRIP = 10, FULL = 11, TAPE = 12, SEEK = 13, APP = 20, CARD = 30;
    /** Everything that changes only when the looks or the size change. */
    private static final class Parts { DeckLayout L; Look k; Bitmap base, glass, strip0, strip1, lamp; final Bitmap[][] key = new Bitmap[4][4]; int icons; LcdArt.Layout lcd; List<String> apps; }
    private static final ExecutorService work = Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(r, "live-deck"); t.setPriority(Thread.NORM_PRIORITY + 1); return t; });

    private final Context c; private final Host host; private final MediaHub hub; private final Handler ui = new Handler(Looper.getMainLooper()); private final Paint bp = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG); private final Path clip = new Path();
    private float w, h, d; private Look look; private Parts p, old; private float fade = 1; private int gen, tapeGen; private boolean live;
    private Bitmap tape, tapeOld, reel, reelOld; private Tapes.Style ts, tsOld; private float slide = 1, packAt = -1; private String tapeKey = "", song = ""; private Bitmap art; private boolean tapeBusy;
    private float angL = 8, angR = 31, spin, wind, lampA, drawer, card; private boolean drawerOn, cardOn, windBack; private long windTill, last; private final float[] press = new float[4]; private int down = -1; private float scrub = -1;
    private Bitmap lcd, roll; private String rollFor; private long lcdAt; private boolean lcdBusy; private CardArt.Info ci; private CardArt.Layout cl; private Bitmap cardBmp; private int cardRow = -1;
    boolean edit; int picked = -1; private final Map<Integer, Bitmap> stickerBmp = new HashMap<>(); private float gx, gy, gDist, gAng, gSize, gRot; private boolean pinch;

    LiveDeck(Context c, Host h) { this.c = c; host = h; hub = MediaHub.get(c); look = Store.get(c).lookCopy(); }
    void start() { live = true; hub.listen(this); hub.start(); last = 0; onTrack(hub.track(), hub.track()); } void stop() { live = false; hub.forget(this); }
    DeckLayout layout() { return p == null ? null : p.L; } boolean ready() { return p != null && tape != null; }
    void size(float w, float h, float d) { if (Math.abs(w - this.w) < 1 && Math.abs(h - this.h) < 1) return; this.w = w; this.h = h; this.d = d; rebuild(); }
    void look(Look k) { look = Store.copy(k); rebuild(); }
    Look look() { return look; }

    // ---- building layers off the main thread -----------------------------------------
    private void rebuild() {
        if (w < 10 || h < 10) return; final int g = ++gen; final Look k = Store.copy(look); final boolean e = edit; final float fw = w, fh = h, fd = d; final boolean jump = hub.track().jump;
        work.execute(() -> { if (g != gen) return; try { final Parts n = new Parts(); n.k = k; n.L = new DeckLayout(fw, fh, fd, k.style().round); Look b = e ? Store.copy(k) : k; if (e) b.stickers.clear(); n.base = Painter.base(n.L, b); n.glass = Painter.glass(n.L, b); if (g != gen) return; n.strip0 = Painter.strip(n.L, k, false); n.strip1 = Painter.strip(n.L, k, true); n.lamp = Painter.lamp(n.L, k); keys(n, jump); n.apps = Apps.shortcuts(c); n.lcd = new LcdArt.Layout(n.L.drawer.width(), n.L.drawer.height(), n.apps.size(), fd);
            ui.post(() -> { if (g != gen) return; old = p; fade = old == null || old.base.getWidth() != n.base.getWidth() ? 1 : 0; p = n; rollFor = null; lcd = null; cardBmp = null; if (cardOn) openCard(ci == null ? -1 : ci.page); makeTape(false); host.redraw(); }); } catch (OutOfMemoryError x) { System.gc(); } });
    }
    private void keys(Parts n, boolean jump) { n.icons = jump ? 1 : 0; int[] ic = {jump ? DeckArt.I_BACK15 : DeckArt.I_PREV, DeckArt.I_PLAY, DeckArt.I_PAUSE, jump ? DeckArt.I_FWD15 : DeckArt.I_NEXT}; for (int i = 0; i < 4; i++) for (int f = 0; f < 4; f++) n.key[i][f] = Painter.key(n.L, n.k, i, ic[i], f / 3f); }
    private void makeTape(boolean slideIn) {
        final Parts q = p; if (q == null) return; final int g = ++tapeGen; final Track t = hub.track(); final boolean ok = MediaHub.allowed(c); final Look k = Store.copy(look); k.light = q.k.light; k.lightAmt = q.k.lightAmt; final float f = t.fraction(); tapeBusy = true;
        work.execute(() -> { Tapes.Style s = Play.tape(k, t); Bitmap b = Painter.tape(q.L, k, s, Play.label(c, k, t, ok), f, false); float r = TapeArt.hubRadius(s) * q.L.mm(); int z = Math.max(2, (int) Math.ceil(r * 2)); Bitmap m = Bitmap.createBitmap(z, z, Bitmap.Config.ARGB_8888); Canvas mc = new Canvas(m); float u = z / (2 * TapeArt.hubRadius(s)); mc.scale(u, u); TapeArt.tinted(mc, TapeArt.hubRadius(s), TapeArt.hubRadius(s), TapeArt.hubRadius(s), s.hub, 0); mc.scale(1 / u, 1 / u); DeckArt.light(mc, k, q.L, q.L.hubX(true) - r, q.L.hubY() - r, z, z);
            ui.post(() -> { if (g != tapeGen) { return; } tapeBusy = false; if (slideIn && tape != null) { tapeOld = tape; reelOld = reel; tsOld = ts; slide = 0; } tape = b; reel = m; ts = s; packAt = f; tapeKey = Play.key(t); song = t.songKey(); art = t.art; host.redraw(); }); });
    }
    @Override public void onTrack(Track was, Track now) {
        if (!live || p == null) return; boolean tk = !Play.key(now).equals(tapeKey), sg = !now.songKey().equals(song); if (tk || sg || (now.art != art && look.cover)) { makeTape(tk && tape != null && slide >= 1); rollFor = null; } art = now.art;
        if ((now.jump ? 1 : 0) != p.icons) { final Parts q = p; final boolean j = now.jump; work.execute(() -> { final Parts n = new Parts(); n.L = q.L; n.k = q.k; keys(n, j); ui.post(() -> { if (p == q) { System.arraycopy(n.key, 0, q.key, 0, 4); q.icons = n.icons; host.redraw(); } }); }); }
        if (cardOn && (sg || now.queue != was.queue || now.art != was.art)) { int a = Play.active(now); openCard(sg && a >= 0 && cl != null ? a / cl.perPage : ci == null ? -1 : ci.page); } lcdAt = 0; host.redraw();
    }

    // ---- motion ----------------------------------------------------------------------------
    private static float near(float v, float to, float dt, float tau) { float n = v + (to - v) * (1 - (float) Math.exp(-dt / tau)); return Math.abs(n - to) < .002f ? to : n; }
    private static float out(float t) { t = 1 - t; return 1 - t * t * t; } private static float in(float t) { return t * t * t; }
    /** Moves everything on by one frame. Returns true while something is still moving. */
    private boolean step(Track t) {
        long n = SystemClock.uptimeMillis(); float dt = last == 0 ? .016f : Math.min(.05f, (n - last) / 1000f); last = n; boolean go = false; boolean play = t.playing(); spin = near(spin, play && slide >= 1 ? 1 : 0, dt, play ? .22f : .14f); wind = near(wind, n < windTill ? 1 : 0, dt, .07f); float f = scrub >= 0 ? scrub : t.fraction();
        if (spin > 0 || wind > 0) { float a = 2730f / TapeArt.pack(true, f), b = 2730f / TapeArt.pack(false, f), q = windBack ? 1150 : -1150; angL += (-a * spin * (1 - wind) + q * wind * (TapeArt.pack(false, f) / 17f)) * dt; angR += (-b * spin * (1 - wind) + q * wind * (TapeArt.pack(true, f) / 17f)) * dt; go = true; }
        for (int i = 0; i < 4; i++) { float to = down == i ? 1 : i == PLAY && t.state == Track.PLAYING ? .86f : i == PAUSE && t.state == Track.PAUSED && t.alive ? .86f : 0; if (press[i] != to) { press[i] = near(press[i], to, dt, to > press[i] ? .022f : .045f); go = true; } }
        float la = play ? 1 : 0; if (lampA != la) { lampA = near(lampA, la, dt, .06f); go = true; } float dr = drawerOn ? 1 : 0; if (drawer != dr) { drawer = near(drawer, dr, dt, .075f); go = true; } float ca = cardOn ? 1 : 0; if (card != ca) { card = near(card, ca, dt, .085f); go = true; if (card == 0) { cardBmp = null; ci = null; } } if (slide < 1) { slide = Math.min(1, slide + dt / .62f); go = true; if (slide >= 1) { tapeOld = null; reelOld = null; } } if (fade < 1) { fade = Math.min(1, fade + dt / .22f); go = true; if (fade >= 1) old = null; } return go;
    }

    void draw(Canvas g) {
        Track t = hub.track(); if (p == null) return; boolean go = step(t); DeckLayout L = p.L; if (old != null && fade < 1) { bp.setAlpha(255); g.drawBitmap(old.base, 0, 0, bp); bp.setAlpha((int) (fade * 255)); } g.drawBitmap(p.base, 0, 0, bp); bp.setAlpha(255);
        clip.reset(); clip.addRoundRect(L.window, L.windowR, L.windowR, Path.Direction.CW); g.save(); g.clipPath(clip); float ww = L.window.width(); if (tape != null) { if (slide < 1 && tapeOld != null) { float a = in(Math.min(1, slide / .42f)); tape(g, L, tapeOld, reelOld, tsOld, -1.12f * ww * a); } float b = slide >= 1 ? 1 : slide < .27f ? 0 : out((slide - .27f) / .73f); tape(g, L, tape, reel, ts, 1.12f * ww * (1 - b)); } g.drawBitmap(p.glass, L.window.left, L.window.top, bp);
        if (drawer > 0) { float dy = L.drawer.height() * (1 - drawer); display(t); g.save(); g.translate(L.drawer.left, L.drawer.top + dy); if (lcd != null) g.drawBitmap(lcd, 0, 0, bp); if (roll != null && rollFor != null && rollFor.equals(t.title)) { RectF r = p.lcd.title; g.clipRect(r); float one = roll.getWidth() / 2f, x = (SystemClock.uptimeMillis() % (long) (one / (30 * d) * 1000)) / (one / (30 * d) * 1000f) * one; boolean rt = Ink.rtl(t.title); g.drawBitmap(roll, rt ? r.right - roll.getWidth() + r.height() * 1.6f + x : r.left - x, r.top, bp); go = true; } g.restore(); }
        g.restore(); float sp = Painter.stripPad(L); g.drawBitmap(drawerOn ? p.strip1 : p.strip0, L.strip.left - sp, L.strip.top - sp, bp); if (lampA > 0) { bp.setAlpha((int) (lampA * 255)); float q = Painter.lampR(L); g.drawBitmap(p.lamp, L.ledX - q, L.ledY - q, bp); bp.setAlpha(255); }
        for (int i = 0; i < 4; i++) { Bitmap b = p.key[i][Math.round(press[i] * 3)]; if (b != null) g.drawBitmap(b, L.keys[i].left, L.keys[i].top, bp); } if (edit) stickers(g, L);
        if (card > 0 && cardBmp != null) { g.save(); clip.reset(); clip.addRoundRect(L.body, L.bodyR, L.bodyR, Path.Direction.CW); g.clipPath(clip); Paint sh = new Paint(); sh.setColor((int) (card * 110) << 24); g.drawRect(L.body, sh); float x = (1 - card) * L.card.width() * 1.06f; g.rotate((1 - card) * 3, L.card.centerX() + x, L.card.bottom); g.drawBitmap(cardBmp, L.card.left + x, L.card.top, bp); if (cardRow >= 0 && cl != null && cardRow < cl.rows.size()) { RectF r = cl.rows.get(cardRow); sh.setColor(0x26000000); g.drawRect(L.card.left + r.left, L.card.top + r.top, L.card.left + r.right, L.card.top + r.bottom, sh); } g.restore(); }
        if (!tapeBusy && slide >= 1 && t.playing() && packAt >= 0) { float f = t.fraction(), e = Math.abs(TapeArt.pack(true, f) - TapeArt.pack(true, packAt)) * L.mm(); if (e > 1.1f) makeTape(false); } if (go) host.redraw(); else last = 0;
    }
    private void tape(Canvas g, DeckLayout L, Bitmap b, Bitmap m, Tapes.Style s, float dx) { g.drawBitmap(b, L.window.left + dx, L.window.top, bp); if (m == null || s == null) return; for (int i = 0; i < 2; i++) { float x = L.hubX(i == 0) + dx, y = L.hubY(); g.save(); g.rotate(i == 0 ? angL : angR, x, y); g.drawBitmap(m, x - m.getWidth() / 2f, y - m.getHeight() / 2f, bp); g.restore(); } }
    private void stickers(Canvas g, DeckLayout L) {
        float u = DeckArt.stickerUnit(L); for (int i = 0; i < look.stickers.size(); i++) { Look.Sticker s = look.stickers.get(i); Bitmap b = stickerBmp.get(s.id); int z = (int) (110 * d); if (b == null) { b = Bitmap.createBitmap(z, z, Bitmap.Config.ARGB_8888); Stickers.draw(new Canvas(b), s.id, z / 2f, z / 2f, z * .80f, 0); stickerBmp.put(s.id, b); } float x = L.body.left + L.body.width() * s.x, y = L.body.top + L.body.height() * s.y, k = u * s.size / (z * .80f); g.save(); g.translate(x, y); g.rotate(s.rot); g.scale(k, k); g.drawBitmap(b, -z / 2f, -z / 2f, bp); if (i == picked) { Paint q = Ink.round(0xFFD8432B, 2.2f * d / k); g.drawCircle(0, 0, z * .47f, q); } g.restore(); }
    }

    // ---- display and card ------------------------------------------------------------------------
    private void display(Track t) {
        long n = SystemClock.elapsedRealtime(); final Parts q = p; if (rollFor == null || !rollFor.equals(t.title)) { rollFor = t.title; roll = null; roll = Painter.marquee(q.L, q.k, t.title, q.lcd); lcdAt = 0; } if (lcdBusy || (n - lcdAt < 250 && scrub < 0) || (lcdAt != 0 && n / 1000 == lcdAt / 1000 && scrub < 0)) return; lcdAt = n; lcdBusy = true; final LcdArt.Info i = Play.lcd(c, t, 144); i.titleOutside = roll != null; if (scrub >= 0) i.pos = (long) (scrub * i.dur);
        work.execute(() -> { final Bitmap b = Painter.drawer(q.L, q.k, i, q.lcd); ui.post(() -> { lcdBusy = false; if (p == q) { lcd = b; host.redraw(); } }); });
    }
    private void openCard(int page) {
        final Parts q = p; if (q == null) return; final Track t = hub.track(); final CardArt.Info i = Play.card(c, look, t); final CardArt.Layout y = new CardArt.Layout(q.L.card.width(), q.L.card.height(), i.items.size(), d); int a = Play.active(t); i.page = Math.max(0, Math.min(y.pages - 1, page >= 0 ? page : a >= 0 ? a / y.perPage : 0)); ci = i; cl = y; work.execute(() -> { final Bitmap b = Painter.card(q.L, i, y); ui.post(() -> { if (ci == i) { cardBmp = b; host.redraw(); } }); });
    }

    // ---- touch ---------------------------------------------------------------------------------------
    private static boolean hit(RectF r, float x, float y, float m) { return x >= r.left - m && x <= r.right + m && y >= r.top - m && y <= r.bottom + m; }
    private int find(float x, float y) {
        DeckLayout L = p.L; if (cardOn) return hit(L.card, x, y, 0) ? CARD : -1; for (int i = 0; i < 4; i++) if (hit(L.keys[i], x, y, 1.5f * d)) return i; if (hit(L.full, x, y, 9 * d)) return FULL; if (hit(L.strip, x, y, 4 * d)) return STRIP;
        if (drawerOn && hit(L.drawer, x, y, 0)) { float a = x - L.drawer.left, b = y - L.drawer.top; for (int i = 0; i < p.lcd.app.length; i++) if (hit(p.lcd.app[i], a, b, 2 * d)) return APP + i; if (hit(p.lcd.bar, a, b, 10 * d)) return SEEK; return -2; } if (hit(L.window, x, y, 0)) return TAPE; return hit(L.body, x, y, 0) ? -2 : -1;
    }
    /** Returns false when the touch is outside the player, so that whoever holds it can use the gesture. */
    boolean touch(MotionEvent e, float ox, float oy) {
        if (p == null) return false; float x = e.getX() - ox, y = e.getY() - oy; if (edit) return arrange(e, x, y); Sounds s = Sounds.get(c); Track t = hub.track();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: { int f = find(x, y); if (f == -1) return false; down = f; if (f >= 0 && f < 4) { s.play(s.down); s.tick(); } else if (f == SEEK) scrub(x); else if (f == CARD) { float a = x - p.L.card.left, b = y - p.L.card.top; cardRow = -1; if (cl != null && ci != null) for (int i = 0; i < cl.rows.size(); i++) if (hit(cl.rows.get(i), a, b, 0) && ci.page * cl.perPage + i < ci.items.size() && ci.items.get(ci.page * cl.perPage + i).id != -1) cardRow = i; } host.redraw(); return true; }
            case MotionEvent.ACTION_MOVE: if (down == SEEK) scrub(x); else if (down == CARD && cardRow >= 0 && cl != null && !hit(cl.rows.get(cardRow), x - p.L.card.left, y - p.L.card.top, 4 * d)) { cardRow = -1; host.redraw(); } return true;
            case MotionEvent.ACTION_CANCEL: down = -1; scrub = -1; cardRow = -1; host.redraw(); return true;
            case MotionEvent.ACTION_UP: {
                int f = down; down = -1; if (f >= 0 && f < 4) s.light(); if (f == SEEK) { if (scrub >= 0) hub.seek(scrub); scrub = -1; lcdAt = 0; s.tick(); } else if (f == CARD) cardUp(x - p.L.card.left, y - p.L.card.top, s); else if (f >= 0 && f == find(x, y)) act(f, t, s); else if (f >= 0 && f < 4) s.play(s.up); host.redraw(); return true; }
            default: return true;
        }
    }
    /** The finger is on a part that does nothing by itself when dragged, so a sideways drag may belong to whoever holds the player. */
    boolean loose() { return !cardOn && (down == -2 || down == TAPE); }
    private void act(int f, Track t, Sounds s) {
        switch (f) {
            case PREV: case NEXT: s.play(s.up); windTill = SystemClock.uptimeMillis() + 520; windBack = f == PREV; s.play(s.wind); hub.skip(f == NEXT); break; case PLAY: case PAUSE: if (t.playing()) s.play(s.up); hub.toggle(); if (!MediaHub.full(c)) ui.postDelayed(() -> { if (live && !t.playing() && !hub.track().playing() && Starter.current() == null) host.again(); }, 2800); else if (!t.alive) ui.postDelayed(() -> { Track n = hub.track(); if (!live || n.playing() || Starter.current() != null) return; if (hub.inside() != null) { host.again(); return; } if (n.alive) return; String k = n.pkg; if (!Apps.has(c, k)) { List<String> a = Apps.shortcuts(c); k = a.isEmpty() ? null : a.get(0); } if (k != null) host.openApp(k); }, 2400); break; case STRIP: s.play(s.drawer); s.tick(); drawerOn = !drawerOn; lcdAt = 0; break; case FULL: s.play(s.up); s.tick(); host.fullKey(); break; case TAPE: if (!MediaHub.allowed(c)) { host.fullKey(); break; } s.play(s.paper); s.tick(); cardOn = true; openCard(-1); break; default: if (f >= APP && f < APP + 4 && f - APP < p.apps.size()) { s.tick(); host.openApp(p.apps.get(f - APP)); }
        }
    }
    private void cardUp(float x, float y, Sounds s) {
        int r = cardRow; cardRow = -1; if (cl == null || ci == null) { cardOn = false; return; } if (hit(cl.close, x, y, 5 * d)) { closeCard(); return; } if (cl.pages > 1 && hit(cl.up, x, y, 4 * d) && ci.page > 0) { s.tick(); openCard(ci.page - 1); return; } if (cl.pages > 1 && hit(cl.down, x, y, 4 * d) && ci.page < cl.pages - 1) { s.tick(); openCard(ci.page + 1); return; }
        if (r >= 0 && hit(cl.rows.get(r), x, y, 4 * d)) { int n = ci.page * cl.perPage + r; if (n < ci.items.size() && ci.items.get(n).id != -1) { s.play(s.down); s.tick(); hub.playItem(ci.items.get(n).id); } }
    }
    boolean closeCard() { if (!cardOn) return false; Sounds s = Sounds.get(c); s.play(s.paper); s.tick(); cardOn = false; host.redraw(); return true; }
    private void scrub(float x) { RectF b = p.lcd.bar; int was = (int) (scrub * 25); scrub = Math.max(0, Math.min(1, (x - p.L.drawer.left - b.left) / b.width())); if ((int) (scrub * 25) != was) Sounds.get(c).light(); host.redraw(); }

    // ---- placing stickers ---------------------------------------------------------------------------------
    void edit(boolean on) { if (edit == on) return; edit = on; picked = -1; cardOn = false; rebuild(); }
    private boolean arrange(MotionEvent e, float x, float y) {
        DeckLayout L = p.L; float u = DeckArt.stickerUnit(L); switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: { int f = -1; for (int i = look.stickers.size() - 1; i >= 0; i--) { Look.Sticker s = look.stickers.get(i); float a = L.body.left + L.body.width() * s.x - x, b = L.body.top + L.body.height() * s.y - y; if (Math.hypot(a, b) < Math.max(22 * d, u * s.size * .55f)) { f = i; gx = a; gy = b; break; } } pinch = false; if (f != picked) { picked = f; host.stickerPicked(f); } host.redraw(); return hit(L.body, x, y, 8 * d) || f >= 0; }
            case MotionEvent.ACTION_POINTER_DOWN: if (picked >= 0 && e.getPointerCount() == 2) { pinch = true; float a = e.getX(1) - e.getX(0), b = e.getY(1) - e.getY(0); gDist = (float) Math.max(1, Math.hypot(a, b)); gAng = (float) Math.toDegrees(Math.atan2(b, a)); gSize = look.stickers.get(picked).size; gRot = look.stickers.get(picked).rot; } return true;
            case MotionEvent.ACTION_MOVE: if (picked >= 0 && picked < look.stickers.size()) { Look.Sticker s = look.stickers.get(picked); if (pinch && e.getPointerCount() >= 2) { float a = e.getX(1) - e.getX(0), b = e.getY(1) - e.getY(0); s.size = Ink.clamp(gSize * (float) Math.hypot(a, b) / gDist, .07f, .55f); s.rot = gRot + (float) Math.toDegrees(Math.atan2(b, a)) - gAng; } else if (!pinch) { s.x = Ink.clamp((x + gx - L.body.left) / L.body.width(), .0f, 1f); s.y = Ink.clamp((y + gy - L.body.top) / L.body.height(), .0f, 1f); } host.redraw(); } return true;
            case MotionEvent.ACTION_UP: case MotionEvent.ACTION_CANCEL: if (picked >= 0) host.stickersMoved(look); return true; default: return true;
        }
    }
}

package com.alonmeller.tapephone;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.RectF;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsetsController;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import com.alonmeller.tapephone.draw.CardArt;
import com.alonmeller.tapephone.draw.DeckArt;
import com.alonmeller.tapephone.draw.DeckLayout;
import com.alonmeller.tapephone.draw.Decks;
import com.alonmeller.tapephone.draw.Ink;
import com.alonmeller.tapephone.draw.Look;
import com.alonmeller.tapephone.draw.Pal;
import com.alonmeller.tapephone.draw.Stickers;
import com.alonmeller.tapephone.draw.TapeArt;
import com.alonmeller.tapephone.draw.Tapes;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** The workbench: the player lies on a cutting mat, and everything that can be changed is in the tray under it. */
public final class BenchActivity extends Activity {
    private static final int W = ViewGroup.LayoutParams.MATCH_PARENT, C = ViewGroup.LayoutParams.WRAP_CONTENT;
    private static final int DECK = 0, TAPE = 1, PAINT = 2, LIGHT = 3, STICK = 4, GLASS = 5, CARD = 6, MORE = 7;
    private static final int[] PAINTS = {0, 0xFF1F2328, 0xFFEFEDE6, 0xFF9AA3AB, 0xFF6B3F2A, 0xFFC4B28A, 0xFFB3202C, 0xFFE2512F, 0xFFF08C2E, 0xFFF4C93B, 0xFFA9C23F, 0xFF4E8B4A, 0xFF1F6B57, 0xFF2BA39B, 0xFF6EC1D6, 0xFF2F7FD0, 0xFF27408F, 0xFF5B3FA6, 0xFF9A5BC2, 0xFFE06AA6, 0xFFF5B3C6, 0xFF7B1E3E, 0xFF556072, 0xFF3A4A3C};
    private Ui.Tone tone; private Store store; private Look look; private Ui.Deck deck; private LinearLayout tray, tabs; private ScrollView scroll; private int tab; private final Handler h = new Handler(Looper.getMainLooper()); private ExecutorService thumbs; private int thumbGen; private float d; private View setup; private boolean wasAllowed, wasOver, wasSpot; private int wasWidgets;
    private final Runnable save = () -> store.saveLook(look);

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); d = getResources().getDisplayMetrics().density; tone = new Ui.Tone(this); store = Store.get(this); look = store.lookCopy(); thumbs = Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(r, "thumbs"); t.setPriority(Thread.MIN_PRIORITY + 1); return t; }); if (b != null) tab = b.getInt("tab", 0);
        getWindow().setStatusBarColor(tone.mat); getWindow().setNavigationBarColor(tone.tray);
        boolean side = getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE; LinearLayout root = new LinearLayout(this); root.setOrientation(side ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL); root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL); root.setBackgroundColor(tone.tray);
        FrameLayout mat = new FrameLayout(this); mat.addView(new Ui.Mat(this, tone), new FrameLayout.LayoutParams(W, W)); deck = new Ui.Deck(this); FrameLayout.LayoutParams dl = new FrameLayout.LayoutParams(W, W); dl.setMargins(px(8), px(10), px(8), px(side ? 10 : 30)); mat.addView(deck, dl); int hh = getResources().getConfiguration().screenHeightDp; root.addView(mat, side ? Ui.lp(0, W, 1) : Ui.lp(W, px(Math.min(360, hh * .43f)), 0));
        deck.full = () -> { if (!MediaHub.allowed(this)) askAccess(); else startActivity(new Intent(this, FullActivity.class)); }; deck.app = p -> { Intent i = getPackageManager().getLaunchIntentForPackage(p); if (i != null) startActivity(i); }; deck.moved = n -> { look.stickers.clear(); look.stickers.addAll(Store.copy(n).stickers); later(); }; deck.chosen = i -> { if (tab == STICK) stickTools(i); };
        LinearLayout low = new LinearLayout(this); low.setOrientation(LinearLayout.VERTICAL); low.setClipChildren(false); HorizontalScrollView hs = new HorizontalScrollView(this); hs.setHorizontalScrollBarEnabled(false); hs.setClipToPadding(false); hs.setPadding(px(8), 0, px(8), 0); tabs = new LinearLayout(this); hs.addView(tabs); String[] names = getResources().getStringArray(R.array.tabs); for (int i = 0; i < names.length; i++) { final int n = i; tabs.addView(new Ui.Tab(this, tone, names[i], i, () -> show(n)), Ui.lp(C, C, 0)); }
        low.addView(hs, Ui.lp(W, C, 0)); scroll = new ScrollView(this); scroll.setBackgroundColor(tone.tray); scroll.setFillViewport(true); scroll.setVerticalScrollBarEnabled(false); tray = new LinearLayout(this); tray.setOrientation(LinearLayout.VERTICAL); tray.setPadding(px(16), px(6), px(16), px(28)); scroll.addView(tray, new ScrollView.LayoutParams(W, C)); FrameLayout hold = new FrameLayout(this); hold.addView(scroll, new FrameLayout.LayoutParams(W, W)); low.addView(hold, Ui.lp(W, 0, 1)); /* keeps what is scrolled away from showing over the tabs */ LinearLayout.LayoutParams ll = side ? Ui.lp(0, W, 1) : Ui.lp(W, 0, 1); if (!side) ll.topMargin = -px(27); root.addView(low, ll); setContentView(root); WindowInsetsController k = getWindow().getInsetsController(); if (k != null) k.setSystemBarsAppearance(tone.dark ? 0 : WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS, WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS | WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS); show(tab);
    }
    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); b.putInt("tab", tab); }
    @Override protected void onStart() { super.onStart(); BootReceiver.rebind(this); deck.deck.start(); } @Override protected void onStop() { super.onStop(); deck.deck.stop(); if (h.hasCallbacks(save)) { h.removeCallbacks(save); save.run(); } }
    @Override protected void onResume() { super.onResume(); boolean a = MediaHub.allowed(this); int n = WidgetEngine.get(this).ids().length; if (a) { MediaHub.get(this).start(); } boolean o = FullActivity.over(this), sp = Spot.ready(this); if (a != wasAllowed || n != wasWidgets || o != wasOver || sp != wasSpot) { if (a && !wasAllowed) { deck.deck.look(look); WidgetEngine.get(this).refreshAll(); } show(tab); } wasAllowed = a; wasWidgets = n; wasOver = o; wasSpot = sp; }
    @Override protected void onDestroy() { super.onDestroy(); thumbs.shutdownNow(); }
    private int px(float v) { return Math.round(v * d); }
    private void later() { h.removeCallbacks(save); h.postDelayed(save, 500); } private void apply() { deck.deck.look(look); later(); }

    // ---- tray contents ---------------------------------------------------------------------
    private void show(int n) {
        boolean same = n == tab && tray.getChildCount() > 0; tab = n; thumbGen++; for (int i = 0; i < tabs.getChildCount(); i++) tabs.getChildAt(i).setSelected(i == n); final View s = tabs.getChildAt(n); tabs.post(() -> ((HorizontalScrollView) tabs.getParent()).smoothScrollTo(s.getLeft() - ((View) tabs.getParent()).getWidth() / 2 + s.getWidth() / 2, 0)); tray.removeAllViews(); tools = null; if (!same) scroll.scrollTo(0, 0); deck.deck.edit(n == STICK); setup();
        switch (n) { case DECK: decks(); break; case TAPE: tapes(); break; case PAINT: paint(); break; case LIGHT: light(); break; case STICK: stick(); break; case GLASS: glass(); break; case CARD: card(); break; default: more(); }
    }
    private TextView head(String s) { TextView t = Ui.text(this, s, 17, tone.ink, true); tray.addView(Ui.margin(t, 0, px(16), 0, px(6))); return t; } private TextView note(String s) { TextView t = Ui.text(this, s, 14.5f, tone.soft, false); tray.addView(Ui.margin(t, 0, px(2), 0, px(8))); return t; }
    private GridLayout grid(int cols) { GridLayout g = new GridLayout(this); g.setColumnCount(cols); tray.addView(g, Ui.lp(W, C, 0)); return g; } private void cell(GridLayout g, View v) { GridLayout.LayoutParams p = new GridLayout.LayoutParams(GridLayout.spec(GridLayout.UNDEFINED), GridLayout.spec(GridLayout.UNDEFINED, 1f)); p.width = 0; p.height = C; g.addView(v, p); } private void pad(GridLayout g, int cols) { while (g.getChildCount() % cols != 0) cell(g, new View(this)); }
    private int cols(float each) { int w = getResources().getConfiguration().screenWidthDp; if (getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE) w /= 2; return Math.max(2, Math.round((w - 32) / each)); }
    private interface Draw { Bitmap go(); } private void picture(Ui.Thumb t, Draw k) { final int g = thumbGen; thumbs.execute(() -> { if (g != thumbGen) return; try { final Bitmap b = k.go(); h.post(() -> { if (g == thumbGen) t.picture(b); }); } catch (Throwable ignored) { } }); } private static void choose(ViewGroup g, int i) { for (int n = 0; n < g.getChildCount(); n++) g.getChildAt(n).setSelected(n == i); }

    private Bitmap deckPic(int i, int w) { float q = w / 300f; Look k = new Look(); k.deck = i; k.dust = k.smudge = k.scratch = 0; DeckLayout L = new DeckLayout(w, w * .84f, q, k.style().round); Bitmap b = Bitmap.createBitmap(w, (int) (w * .84f), Bitmap.Config.ARGB_8888); Canvas c = new Canvas(b); DeckArt.base(c, L, k); c.save(); c.clipPath(Ink.rr(L.window, L.windowR)); TapeArt.draw(c, L.tape, Tapes.ALL[new int[]{0, 5, 19, 1, 7, 8, 13, 16, 3, 18, 2, 12, 11}[i]], null, .3f, true); c.restore(); DeckArt.glass(c, L, k); for (int n = 0; n < 4; n++) DeckArt.key(c, L.keys[n], k.style(), n, n, n == 1 ? 1 : 0, q); return b; }
    private void decks() { int n = cols(118); GridLayout g = grid(n); final int w = (int) (110 * d); for (int i = 0; i < Decks.ALL.length; i++) { final int x = i; Ui.Thumb t = new Ui.Thumb(this, tone, Decks.ALL[i].name, .84f, i, () -> { look.deck = x; look.paint = 0; choose(g, x); apply(); }); t.setSelected(i == look.deck); cell(g, t); picture(t, () -> deckPic(x, w)); } pad(g, n); }

    private void tapes() {
        int n = cols(118); Ui.Switch sw = new Ui.Switch(this, tone, getString(R.string.tape_auto), getString(R.string.tape_auto_sub), look.tape < 0, v -> { Track now = MediaHub.get(this).track(); look.tape = v ? -1 : now.empty() ? 0 : Tapes.forAlbum(Play.key(now)); apply(); show(TAPE); }); tray.addView(sw, Ui.lp(W, C, 0)); GridLayout g = grid(n); final int w = (int) (112 * d);
        for (int i = 0; i < Tapes.ALL.length; i++) { final int x = i; Ui.Thumb t = new Ui.Thumb(this, tone, Tapes.ALL[i].name, .655f, i, () -> { boolean was = look.tape < 0; look.tape = x; choose(g, x); apply(); if (was) { int y = scroll.getScrollY(); show(TAPE); scroll.post(() -> scroll.scrollTo(0, y)); } }); t.setSelected(i == look.tape); cell(g, t); picture(t, () -> { Bitmap b = Bitmap.createBitmap(w, (int) (w * .655f), Bitmap.Config.ARGB_8888); TapeArt.draw(new Canvas(b), new RectF(w * .015f, w * .01f, w * .985f, w * .01f + w * .97f * TapeArt.H / TapeArt.W), Tapes.ALL[x], null, .3f, true); return b; }); } pad(g, n);
        head(getString(R.string.label_head)); tray.addView(new Ui.Choice(this, tone, getResources().getStringArray(R.array.labels), look.label, i -> { look.label = i; apply(); }), Ui.lp(W, C, 0)); tray.addView(new Ui.Switch(this, tone, getString(R.string.cover), getString(R.string.cover_sub), look.cover, v -> { look.cover = v; apply(); }), Ui.lp(W, C, 0));
    }
    private void paint() {
        int n = cols(58); GridLayout g = grid(n); for (int i = 0; i < PAINTS.length; i++) { final int x = i; Ui.Dab b = new Ui.Dab(this, tone, PAINTS[i], getString(i == 0 ? R.string.paint_none : R.string.paint_one), () -> { look.paint = PAINTS[x]; choose(g, x); apply(); }); b.setSelected(PAINTS[i] == look.paint); cell(g, b); } pad(g, n);
        float[] hsv = new float[3]; Color.colorToHSV(look.paint == 0 ? look.style().body : look.paint, hsv); int[] hue = new int[13]; for (int i = 0; i < 13; i++) hue[i] = Color.HSVToColor(new float[]{i * 30 % 360, .75f, .85f}); head(getString(R.string.paint_mix)); Runnable mix = () -> { look.paint = Color.HSVToColor(hsv); choose(g, -1); };
        tray.addView(Ui.text(this, getString(R.string.hue), 14.5f, tone.soft, false)); tray.addView(new Ui.Fader(this, tone, getString(R.string.hue), hsv[0] / 360, hue, (v, done) -> { hsv[0] = v * 359.9f; if (hsv[1] < .08f) hsv[1] = .6f; mix.run(); if (done) apply(); }), Ui.lp(W, C, 0)); tray.addView(Ui.text(this, getString(R.string.sat), 14.5f, tone.soft, false)); tray.addView(new Ui.Fader(this, tone, getString(R.string.sat), hsv[1], null, (v, done) -> { hsv[1] = v; mix.run(); if (done) apply(); }), Ui.lp(W, C, 0)); tray.addView(Ui.text(this, getString(R.string.val), 14.5f, tone.soft, false)); tray.addView(new Ui.Fader(this, tone, getString(R.string.val), hsv[2], null, (v, done) -> { hsv[2] = .08f + v * .92f; mix.run(); if (done) apply(); }), Ui.lp(W, C, 0)); pocket();
    }
    private void pocket() {
        head(getString(R.string.metal_head)); int n = cols(58), at = Math.floorMod(store.p.getInt("metal", 0), Walkman.METAL.length); GridLayout g = grid(n); for (int i = 0; i < Walkman.METAL.length; i++) { final int x = i; Ui.Dab b = new Ui.Dab(this, tone, i == 0 ? 0xFFCBC5BA : Walkman.METAL[i], getString(i == 0 ? R.string.paint_none : R.string.paint_one), () -> { store.p.edit().putInt("metal", x).apply(); choose(g, x); }); b.setSelected(i == at); cell(g, b); } pad(g, n);
        head(getString(R.string.strip_head)); GridLayout q = grid(n); at = Math.floorMod(store.p.getInt("strip", 0), Walkman.LABEL.length); for (int i = 0; i < Walkman.LABEL.length; i++) { final int x = i; Ui.Dab b = new Ui.Dab(this, tone, Walkman.LABEL[i], getString(R.string.paint_one), () -> { store.p.edit().putInt("strip", x).apply(); choose(q, x); }); b.setSelected(i == at); cell(q, b); } pad(q, n);
    }
    private void light() {
        int n = cols(118); GridLayout g = grid(n); final int w = (int) (110 * d); for (int i = 0; i < Look.LIGHTS.length; i++) { final int x = i; Ui.Thumb t = new Ui.Thumb(this, tone, Look.LIGHTS[i], .62f, i, () -> { look.light = x; if (look.lightAmt < .2f) look.lightAmt = .7f; choose(g, x); apply(); }); t.setSelected(i == look.light); cell(g, t); picture(t, () -> { Look k = new Look(); k.light = x; k.lightAmt = 1; Bitmap b = Bitmap.createBitmap(w, (int) (w * .62f), Bitmap.Config.ARGB_8888); Canvas c = new Canvas(b); RectF r = new RectF(0, 0, w, b.getHeight()); float q = 8 * d; c.drawRoundRect(r, q, q, Ink.rad(w * .12f, 0, w * 1.05f, new int[]{Look.times(0xFFF4F1EA, k.lit()), Look.times(0xFFD9D5CC, Ink.mix(k.lit(), k.far(), .4f)), Look.times(0xFF8B8880, k.far())}, null)); return b; }); } pad(g, n);
        head(getString(R.string.light_amt)); tray.addView(new Ui.Fader(this, tone, getString(R.string.light_amt), look.lightAmt, null, (v, done) -> { look.lightAmt = v; if (done) apply(); }), Ui.lp(W, C, 0)); note(getString(R.string.light_note));
    }
    private LinearLayout tools;
    private void stick() {
        note(getString(R.string.stick_note)); tools = new LinearLayout(this); tools.setOrientation(LinearLayout.HORIZONTAL); tray.addView(tools, Ui.lp(W, C, 0)); stickTools(deck.deck.picked); int n = cols(74); GridLayout g = grid(n); final int w = (int) (64 * d);
        for (int i = 0; i < Stickers.NAMES.length; i++) { final int x = i; Ui.Thumb t = new Ui.Thumb(this, tone, "", 1f, i, () -> { if (look.stickers.size() >= 24) { Toast.makeText(this, R.string.stick_full, Toast.LENGTH_SHORT).show(); return; } java.util.Random r = new java.util.Random(); float[][] spot = {{.07f, .16f}, {.93f, .40f}, {.08f, .55f}, {.92f, .14f}, {.50f, .20f}}; float[] s = spot[look.stickers.size() % spot.length]; look.stickers.add(new Look.Sticker(x, s[0], s[1], .17f, r.nextInt(26) - 13)); deck.deck.look().stickers.add(new Look.Sticker(x, s[0], s[1], .17f, look.stickers.get(look.stickers.size() - 1).rot)); deck.deck.picked = look.stickers.size() - 1; Sounds k = Sounds.get(this); k.play(k.paper); stickTools(deck.deck.picked); deck.invalidate(); later(); }); t.setContentDescription(Stickers.NAMES[i]); cell(g, t); picture(t, () -> { Bitmap b = Bitmap.createBitmap(w, w, Bitmap.Config.ARGB_8888); Stickers.draw(new Canvas(b), x, w / 2f, w / 2f, w * .82f, 0); return b; }); } pad(g, n);
    }
    private void stickTools(int i) {
        if (tools == null) return; tools.removeAllViews(); if (look.stickers.isEmpty()) return; if (i >= 0 && i < look.stickers.size()) { tools.addView(Ui.margin(new Ui.Button(this, tone, getString(R.string.stick_remove), false, () -> { int n = deck.deck.picked; if (n >= 0 && n < look.stickers.size()) { look.stickers.remove(n); deck.deck.look().stickers.remove(n); deck.deck.picked = -1; stickTools(-1); deck.invalidate(); later(); } }), 0, 0, px(8), px(6))); }
        tools.addView(Ui.margin(new Ui.Button(this, tone, getString(R.string.stick_clear), false, () -> { look.stickers.clear(); deck.deck.look().stickers.clear(); deck.deck.picked = -1; stickTools(-1); deck.invalidate(); later(); }), 0, 0, 0, px(6))); for (int n = 0; n < tools.getChildCount(); n++) { LinearLayout.LayoutParams p = (LinearLayout.LayoutParams) tools.getChildAt(n).getLayoutParams(); p.width = C; tools.getChildAt(n).setLayoutParams(p); }
    }
    private void glass() { String[] s = getResources().getStringArray(R.array.dirt); float[] v = {look.dust, look.smudge, look.scratch}; for (int i = 0; i < 3; i++) { final int x = i; TextView t = Ui.text(this, s[i], 16.5f, tone.ink, false); tray.addView(Ui.margin(t, 0, px(i == 0 ? 8 : 12), 0, 0)); tray.addView(new Ui.Fader(this, tone, s[i], v[i], null, (q, done) -> { if (x == 0) look.dust = q; else if (x == 1) look.smudge = q; else look.scratch = q; if (done) apply(); }), Ui.lp(W, C, 0)); } note(getString(R.string.dirt_note)); }
    private void card() {
        String[] s = getResources().getStringArray(R.array.cards); int n = 2; GridLayout g = grid(n); final int w = (int) (168 * d); final Track t = MediaHub.get(this).track(); for (int i = 1; i <= 2; i++) { final int x = i; Ui.Thumb b = new Ui.Thumb(this, tone, s[i], .78f, i, () -> { look.card = x; choose(g, x - 1); apply(); show(CARD); }); b.setSelected(look.card == i); cell(g, b); picture(b, () -> { Look k = Store.copy(look); k.card = x; CardArt.Info f = Play.card(this, k, t); if (f.items.isEmpty()) { f.note = ""; for (String q : getResources().getStringArray(R.array.sample)) f.items.add(new CardArt.Item(q, "", f.items.size() == 1, -1)); } float q = w / 300f; CardArt.Layout y = new CardArt.Layout(w, w * .78f, f.items.size(), q); Bitmap m = Bitmap.createBitmap(w, (int) (w * .78f), Bitmap.Config.ARGB_8888); CardArt.draw(new Canvas(m), w, w * .78f, f, y, 9 * q); return m; }); }
        tray.addView(new Ui.Switch(this, tone, getString(R.string.card_auto), getString(R.string.card_auto_sub), look.card == 0, v -> { look.card = v ? 0 : 1; apply(); show(CARD); }), Ui.lp(W, C, 0)); note(getString(R.string.card_note));
    }
    private void flag(String k, boolean def, int s, int sub) { tray.addView(new Ui.Switch(this, tone, getString(s), sub == 0 ? null : getString(sub), store.p.getBoolean(k, def), v -> store.p.edit().putBoolean(k, v).apply()), Ui.lp(W, C, 0)); }
    private void more() {
        head(getString(R.string.set_sound)); flag("sounds", true, R.string.set_clicks, 0); tray.addView(new Ui.Fader(this, tone, getString(R.string.set_volume), store.volume(), null, (v, done) -> { store.p.edit().putFloat("volume", v).apply(); if (done) { Sounds s = Sounds.get(this); s.play(s.down); } }), Ui.lp(W, C, 0)); flag("motor", false, R.string.set_motor, R.string.set_motor_sub); flag("haptic", true, R.string.set_haptic, 0); TextView fl = Ui.text(this, getString(R.string.set_feel), 16.5f, tone.ink, false); tray.addView(Ui.margin(fl, 0, px(6), 0, px(2))); tray.addView(new Ui.Choice(this, tone, getResources().getStringArray(R.array.feels), store.p.getInt("feel", 1), i -> { store.p.edit().putInt("feel", i).apply(); h.postDelayed(() -> Sounds.get(this).tick(), 180); }), Ui.lp(W, C, 0));
        final boolean all_ = MediaHub.full(this); if (all_) { head(getString(R.string.set_jump)); note(getString(R.string.set_jump_note)); tray.addView(new Ui.Choice(this, tone, getResources().getStringArray(R.array.jumps), store.jump(), i -> { store.p.edit().putInt("jump", i).apply(); MediaHub.get(this).start(); }), Ui.lp(W, C, 0)); } else { head(getString(R.string.set_start)); flag("auto", true, R.string.set_auto, R.string.set_auto_sub); } if (Apps.has(this, Apps.SPOTIFY)) { head(getString(R.string.spot_page)); note(getString(Spot.ready(this) ? R.string.spot_on : R.string.spot_intro)); tray.addView(new Ui.Button(this, tone, getString(Spot.ready(this) ? R.string.spot_open : R.string.spot_title), false, () -> startActivity(new Intent(this, SpotActivity.class))), Ui.lp(W, C, 0)); } head(getString(R.string.full)); flag("awake", true, R.string.set_awake, 0);
        List<String> all = Apps.installed(this); if (!all.isEmpty()) { head(getString(R.string.set_apps)); note(getString(R.string.set_apps_note)); for (String k : all) { final String q = k; tray.addView(new Ui.Switch(this, tone, Apps.label(this, k), null, Apps.shortcuts(this).contains(k), v -> { List<String> s = new ArrayList<>(Apps.shortcuts(this)); if (v) { if (!s.contains(q)) s.add(q); while (s.size() > 4) s.remove(0); } else s.remove(q); store.p.edit().putString("shortcuts", String.join(",", s)).apply(); store.changed(); deck.deck.look(look); int y = scroll.getScrollY(); h.postDelayed(() -> { show(MORE); scroll.post(() -> scroll.scrollTo(0, y)); }, 180); }), Ui.lp(W, C, 0)); }
            if (all_) { head(getString(R.string.set_follow)); note(getString(R.string.set_follow_note)); } java.util.LinkedHashSet<String> heard = new java.util.LinkedHashSet<>(all); for (String k : store.seen()) if (Apps.has(this, k)) heard.add(k); if (all_) for (String k : heard) { final String q = k; tray.addView(new Ui.Switch(this, tone, Apps.label(this, k), null, !store.muted().contains(k), v -> { Set<String> m = store.muted(); if (v) m.remove(q); else m.add(q); store.p.edit().putStringSet("muted", m).apply(); MediaHub.get(this).start(); }), Ui.lp(W, C, 0)); } }
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE); if (all_ && pm != null && !pm.isIgnoringBatteryOptimizations(getPackageName())) { head(getString(R.string.sleep)); note(getString(R.string.sleep_note)); tray.addView(new Ui.Button(this, tone, getString(R.string.sleep_go), false, this::awakeAlways), Ui.lp(W, C, 0)); }
        if (!Diary.text(this).isEmpty()) { head(getString(R.string.diary_head)); note(getString(R.string.diary_text)); tray.addView(new Ui.Button(this, tone, getString(R.string.diary_copy), false, () -> { ((android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(android.content.ClipData.newPlainText("Tapephone", Diary.text(this))); Toast.makeText(this, R.string.diary_done, Toast.LENGTH_SHORT).show(); }), Ui.lp(W, C, 0)); }
        head(getString(R.string.about)); note(getString(all_ ? R.string.about_text : R.string.about_light)); Ui.Button w = new Ui.Button(this, tone, getString(R.string.add_widget), false, this::pin); tray.addView(Ui.margin(w, 0, px(6), 0, 0));
    }

    // ---- first steps --------------------------------------------------------------------------
    private void setup() {
        LinearLayout box = Setup.card(this, tone, null); if (box == null) return; box.setPadding(0, px(8), 0, px(12)); View line = new View(this); line.setBackgroundColor(tone.hair); tray.addView(box); tray.addView(line, Ui.lp(W, Math.max(1, px(1)), 0)); Ui.margin(line, 0, 0, 0, px(8)); line.getLayoutParams().height = Math.max(1, px(1));
    }
    private void askAccess() { Setup.ask(this); }
    @android.annotation.SuppressLint("BatteryLife") private void awakeAlways() { try { startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.fromParts("package", getPackageName(), null))); } catch (ActivityNotFoundException | SecurityException e) { appInfo(); } }
    private void appInfo() { Setup.info(this); } private void pin() { Setup.pin(this); }
}

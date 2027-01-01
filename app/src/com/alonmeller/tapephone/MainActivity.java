package com.alonmeller.tapephone;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.animation.DecelerateInterpolator;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.window.OnBackInvokedDispatcher;
import com.alonmeller.tapephone.draw.Fonts;
import com.alonmeller.tapephone.draw.Ink;
import com.alonmeller.tapephone.draw.Look;
import com.alonmeller.tapephone.draw.ShopArt;
import com.alonmeller.tapephone.draw.TapeArt;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** The opening screen is a record shop: a bin with a card for every artist, and behind each card a shelf with the albums. */
public final class MainActivity extends Activity implements Library.Change, MediaHub.Listener {
    private static final int W = ViewGroup.LayoutParams.MATCH_PARENT, C = ViewGroup.LayoutParams.WRAP_CONTENT;
    private Library lib; private float d; private Ui.Tone tone; private final Handler h = new Handler(Looper.getMainLooper()); private final ExecutorService art = Executors.newSingleThreadExecutor(); private int top, bottom;
    private FrameLayout root; private LinearLayout binPage, shelfPage; private Head binHead, shelfHead; private LinearLayout middle, plates; private Shop.Plate he, en; private Shop.Index index; private ListView bin, shelves; private final Bin cards = new Bin(); private final Shelf stock = new Shelf(); private Foot foot; private Fly fly; private FrameLayout note; private EditText field; private LinearLayout finder, where; private FrameLayout sheet;
    private boolean hebrew = true, finding, seen; private Library.Artist artist; private int asked;

    // ---- life ------------------------------------------------------------------------
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); d = getResources().getDisplayMetrics().density; tone = new Ui.Tone(this); lib = Library.get(this); hebrew = Store.get(this).p.getBoolean("hebrew", true); setVolumeControlStream(android.media.AudioManager.STREAM_MUSIC);
        getWindow().setDecorFitsSystemWindows(false); getWindow().setStatusBarColor(0); getWindow().setNavigationBarColor(0); getWindow().setNavigationBarContrastEnforced(false); getWindow().setBackgroundDrawable(new ColorDrawable(0xFF3B2618));
        root = new FrameLayout(this); root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL); setContentView(root); WindowInsetsController k = getWindow().getInsetsController(); if (k != null) k.setSystemBarsAppearance(0, WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS | WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS);
        buildBin(); buildShelf(); fly = new Fly(this); root.addView(fly, new FrameLayout.LayoutParams(W, W)); sheet = new FrameLayout(this); sheet.setVisibility(View.GONE); sheet.setBackgroundColor(0x99000000); root.addView(sheet, new FrameLayout.LayoutParams(W, W));
        root.setOnApplyWindowInsetsListener((v, i) -> { android.graphics.Insets s = i.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout()), q = i.getInsets(WindowInsets.Type.ime()); if (top != s.top || bottom != Math.max(s.bottom, q.bottom)) { top = s.top; bottom = Math.max(s.bottom, q.bottom); binHead.inset(top); shelfHead.inset(top); foot.inset(s.bottom); foot.setVisibility(q.bottom > s.bottom ? View.GONE : View.VISIBLE); binPage.setPadding(0, 0, 0, q.bottom > s.bottom ? q.bottom : 0); shelves.setPadding(0, 0, 0, s.bottom); } return WindowInsets.CONSUMED; });
        if (android.os.Build.VERSION.SDK_INT >= 33) getOnBackInvokedDispatcher().registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::back);
        root.addOnLayoutChangeListener((v, l, t, r, e, ol, ot, or, oe) -> { int w = r - l; if (w > 0 && (w != or - ol || Shop.pics() == null)) Shop.load(this, w, this::drawn); if (w > 0 && e - t > w) Walkman.warm(this, w, e - t, null); });
        if (b != null) { String a = b.getString("artist"); if (a != null && lib.byKey(a) != null) open(lib.byKey(a), false); } fill(); take(getIntent());
    }
    private void drawn() { cards.measure(); cards.notifyDataSetChanged(); stock.notifyDataSetChanged(); binHead.invalidate(); shelfHead.invalidate(); foot.invalidate(); index.invalidate(); }
    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); if (artist != null) b.putString("artist", artist.key); }
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); take(i); }
    private void take(Intent i) { if (i != null && i.getBooleanExtra("setup", false)) { i.removeExtra("setup"); if (!Setup.access(this)) h.postDelayed(this::access, 200); } }
    @Override protected void onStart() { super.onStart(); seen = true; BootReceiver.rebind(this); MediaHub.get(this).listen(this); MediaHub.get(this).start(); lib.listen(this); if (root.getWidth() > 0) Shop.load(this, root.getWidth(), this::drawn); foot.track(MediaHub.get(this).track()); }
    /** Back in the shop for good: nobody waits for that album any more. */
    private final Runnable returned = () -> { Starter s = Starter.current(); if (s != null && s.state != Starter.PLAYING) s.stop(); FullActivity.tidy(); };
    @Override protected void onPause() { super.onPause(); h.removeCallbacks(returned); }
    @Override protected void onResume() { super.onResume(); h.postDelayed(returned, 1500); steps(); players(); fly.clear(); stock.taken = null; stock.notifyDataSetChanged(); if (sheet.getVisibility() == View.VISIBLE && Setup.access(this) && "access".equals(sheet.getTag())) closeSheet(); }
    @Override protected void onStop() { super.onStop(); seen = false; MediaHub.get(this).forget(this); lib.forget(this); fly.clear(); Covers.get(this).tidy(); h.postDelayed(() -> { if (!seen) Shop.drop(); }, 60000); }
    @Override protected void onDestroy() { super.onDestroy(); art.shutdown(); h.removeCallbacksAndMessages(null); }
    private int px(float v) { return Math.round(v * d); }
    private void back() { if (fly.busy()) return; if (sheet.getVisibility() == View.VISIBLE) closeSheet(); else if (artist != null) closeShelf(); else if (finding) find(false); else finish(); } @SuppressWarnings("deprecation") @Override public void onBackPressed() { back(); }

    // ---- boards with things on them ------------------------------------------------------
    /** Board at the top of a page with a name painted on it. */
    private final class Head extends FrameLayout {
        private String s = ""; private int in; private final float from; Head(Context c, float from) { super(c); this.from = from; setWillNotDraw(false); } void name(String n) { s = n; setContentDescription(null); invalidate(); } void inset(int t) { in = t; setPadding(0, t, 0, px(8)); invalidate(); }
        @Override protected void onDraw(Canvas g) {
            Shop.Pics p = Shop.pics(); RectF r = new RectF(0, 0, getWidth(), getHeight()); if (p != null) ShopArt.board(g, r, p.wood, from, 0x18000000); else g.drawColor(0xFF6A4629); g.drawRect(0, getHeight() - 2.2f * d, getWidth(), getHeight(), Ink.vert(getHeight() - 2.2f * d, getHeight(), 0x00000000, 0x77000000)); g.drawRect(0, getHeight() - 5 * d, getWidth(), getHeight() - 4 * d, Ink.fill(0x26FFFFFF));
            float free = getWidth() - px(16) - (this == binHead ? px(112) : px(64)) - px(16), size = 46 * d; Paint q = Ink.text(Fonts.print(1), size, 0); float w = Ink.width(s, q); if (w > free) size = Math.max(25 * d, size * free / w); q = Ink.text(Fonts.print(1), size, 0); String t = Ink.fit(s, q, free, 25 * d); size = Ink.size(q); float x = this == binHead ? getWidth() - px(18) : getWidth() - px(64); ShopArt.painted(g, t, x, in + 32 * d + size * .30f, size, Paint.Align.RIGHT, ShopArt.CREAM, d);
        }
    }
    private void buildBin() {
        binPage = new LinearLayout(this); binPage.setOrientation(LinearLayout.VERTICAL); binHead = new Head(this, .05f); binHead.name(getString(R.string.shop)); LinearLayout tools = new LinearLayout(this); tools.addView(new Shop.Glyph(this, Shop.Glyph.FIND, getString(R.string.shop_find), () -> find(true))); tools.addView(new Shop.Glyph(this, Shop.Glyph.BRUSH, getString(R.string.open_bench), () -> startActivity(new Intent(this, BenchActivity.class)))); FrameLayout.LayoutParams tl = new FrameLayout.LayoutParams(C, C, Gravity.LEFT | Gravity.TOP); tl.leftMargin = px(8); tl.topMargin = px(8); binHead.addView(tools, tl);
        plates = new LinearLayout(this); he = new Shop.Plate(this, getString(R.string.shop_he), getString(R.string.shop_he_say), () -> side(true)); en = new Shop.Plate(this, "A-Z", getString(R.string.shop_en_say), () -> side(false)); plates.addView(he); plates.addView(en); FrameLayout.LayoutParams pl = new FrameLayout.LayoutParams(C, C, Gravity.RIGHT | Gravity.TOP); pl.rightMargin = px(14); pl.topMargin = px(64); binHead.addView(plates, pl);
        finder = new LinearLayout(this); finder.setGravity(Gravity.CENTER_VERTICAL); finder.setVisibility(View.GONE); field = new EditText(this); field.setHint(R.string.shop_hint); field.setSingleLine(); field.setTextSize(18); field.setTypeface(Fonts.ui()); field.setTextColor(ShopArt.INK); field.setHintTextColor(0x99211913); field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS); field.setImeOptions(EditorInfo.IME_ACTION_SEARCH | EditorInfo.IME_FLAG_NO_EXTRACT_UI); field.setPadding(px(14), 0, px(14), 0); field.setTextDirection(View.TEXT_DIRECTION_ANY_RTL); field.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START); android.graphics.drawable.GradientDrawable fb = new android.graphics.drawable.GradientDrawable(); fb.setColor(0xFFF8F0DD); fb.setCornerRadius(4 * d); field.setBackground(fb); finder.addView(field, Ui.lp(0, px(44), 1)); finder.addView(new Shop.Glyph(this, Shop.Glyph.CLOSE, getString(R.string.shop_stop), () -> find(false)));
        field.addTextChangedListener(new TextWatcher() { @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { } @Override public void onTextChanged(CharSequence s, int a, int b, int c) { } @Override public void afterTextChanged(Editable e) { search(e.toString()); } }); field.setOnEditorActionListener((v, a, e) -> { keys(false); return true; }); FrameLayout.LayoutParams fl = new FrameLayout.LayoutParams(W, C, Gravity.TOP); fl.rightMargin = px(16); fl.leftMargin = px(8); fl.topMargin = px(64); binHead.addView(finder, fl); binPage.addView(binHead, Ui.lp(W, C, 0)); View gap = new View(this); binHead.addView(gap, new FrameLayout.LayoutParams(W, px(112)));
        middle = new LinearLayout(this); bin = new ListView(this); plain(bin); note = new FrameLayout(this); bin.addHeaderView(note, null, false); bin.setAdapter(cards); bin.setOnItemClickListener((l, v, i, id) -> { Object o = cards.at(i - bin.getHeaderViewsCount()); if (o instanceof Library.Artist) { Sounds.get(this).tick(); open((Library.Artist) o, true); } else if (o instanceof Catalog.Hit) { Sounds.get(this).tick(); Catalog.Hit q = (Catalog.Hit) o; Library.Artist a = lib.add(q.name, q.id); if (a != null) open(a, true); } }); bin.setOnItemLongClickListener((l, v, i, id) -> { Object o = cards.at(i - bin.getHeaderViewsCount()); if (!(o instanceof Library.Artist)) return false; Sounds.get(this).thud(); remove((Library.Artist) o); return true; });
        index = new Shop.Index(this, (s, done) -> { fly.letter(done ? null : s); if (s != null) { int i = cards.letter(s); if (i >= 0) bin.setSelectionFromTop(i + bin.getHeaderViewsCount(), 0); } }); binPage.addView(middle, Ui.lp(W, 0, 1)); foot = new Foot(this); binPage.addView(foot, Ui.lp(W, C, 0)); root.addView(binPage, new FrameLayout.LayoutParams(W, W)); arrange();
    }
    private void plain(ListView l) { l.setDivider(null); l.setDividerHeight(0); l.setSelector(new ColorDrawable(0)); l.setVerticalScrollBarEnabled(false); l.setCacheColorHint(0); l.setOverScrollMode(View.OVER_SCROLL_NEVER); l.setLayoutDirection(View.LAYOUT_DIRECTION_LTR); l.setHeaderDividersEnabled(false); l.setFooterDividersEnabled(false); l.setBackgroundColor(0xFF2A1B11); l.setSoundEffectsEnabled(false); }
    /** The post with the letters stands where the lines end. */
    private void arrange() { middle.removeAllViews(); middle.setLayoutDirection(View.LAYOUT_DIRECTION_LTR); LinearLayout.LayoutParams a = Ui.lp(px(30), W, 0), b = Ui.lp(0, W, 1); if (hebrew) { middle.addView(index, a); middle.addView(bin, b); } else { middle.addView(bin, b); middle.addView(index, a); } he.setSelected(hebrew); en.setSelected(!hebrew); }

    // ---- the bin ----------------------------------------------------------------------------
    private void side(boolean h) { if (h == hebrew) { bin.smoothScrollToPositionFromTop(0, 0, 250); return; } hebrew = h; Store.get(this).p.edit().putBoolean("hebrew", h).apply(); arrange(); fill(); bin.setSelection(0); }
    private void fill() { if (finding) { search(field.getText().toString()); return; } List<Object> l = new ArrayList<>(); List<String> letters = new ArrayList<>(); String at = ""; for (Library.Artist a : lib.side(hebrew)) { String s = a.letter(); if (!s.equals(at)) { at = s; letters.add(s); l.add(s); } l.add(a); } index.letters(letters); cards.set(l); }
    @Override public void onLibrary() { int p = bin.getFirstVisiblePosition(); fill(); if (!finding) bin.setSelection(p); }
    private void find(boolean on) { finding = on; finder.setVisibility(on ? View.VISIBLE : View.GONE); plates.setVisibility(on ? View.GONE : View.VISIBLE); index.setVisibility(on ? View.GONE : View.VISIBLE); if (on) { field.setText(""); field.requestFocus(); keys(true); search(""); } else { keys(false); fill(); } bin.setSelection(0); }
    private void keys(boolean on) { InputMethodManager m = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE); if (on) field.post(() -> m.showSoftInput(field, 0)); else m.hideSoftInputFromWindow(field.getWindowToken(), 0); }
    private void search(String q) {
        final int n = ++asked; final List<Object> l = new ArrayList<>(lib.find(q)); cards.set(l); h.removeCallbacksAndMessages("find"); if (q.trim().length() < 2) return; h.postAtTime(() -> Catalog.search(q.trim(), (hits, off) -> { if (n != asked || !finding) return; List<Object> r = new ArrayList<>(lib.find(q)), more = new ArrayList<>(); for (Catalog.Hit x : hits) if (lib.named(x.name) == null) more.add(x); if (!more.isEmpty()) { r.add(getString(R.string.shop_more)); r.addAll(more); } else if (r.isEmpty()) r.add(getString(off ? R.string.shop_offline : R.string.shop_none)); cards.set(r); }), "find", SystemClock.uptimeMillis() + 420);
    }
    private void remove(Library.Artist a) { LinearLayout b = new LinearLayout(this); b.setOrientation(LinearLayout.VERTICAL); b.addView(Ui.text(this, getString(R.string.shop_remove, a.name), 19, tone.ink, true)); b.addView(Ui.margin(Ui.text(this, getString(R.string.shop_remove_sub), 15.5f, tone.soft, false), 0, px(4), 0, px(14))); b.addView(new Ui.Button(this, tone, getString(R.string.shop_remove_go), true, () -> { lib.hide(a); closeSheet(); }), Ui.lp(W, C, 0)); b.addView(Ui.margin(new Ui.Button(this, tone, getString(R.string.cancel), false, this::closeSheet), 0, px(6), 0, 0)); sheet(b, "remove"); }

    private final class Bin extends BaseAdapter {
        private List<Object> l = new ArrayList<>(); private int row, blanks; private final Map<String, Integer> where = new HashMap<>();
        void measure() { int w = bin.getWidth(); if (w > 0) { row = Math.max(px(44), Math.round(w * ShopArt.ROW)); blanks = Math.max(0, (int) Math.ceil(bin.getHeight() / (float) row) - l.size()); } } void set(List<Object> n) { l = n; where.clear(); for (int i = 0; i < n.size(); i++) if (n.get(i) instanceof String) where.put((String) n.get(i), i); measure(); notifyDataSetChanged(); } int letter(String s) { Integer i = where.get(s); return i == null ? -1 : i; } Object at(int i) { return i >= 0 && i < l.size() ? l.get(i) : null; }
        @Override public int getCount() { return l.size() + blanks; } @Override public Object getItem(int i) { return at(i); } @Override public long getItemId(int i) { return i; } @Override public boolean areAllItemsEnabled() { return false; } @Override public boolean isEnabled(int i) { Object o = at(i); return o instanceof Library.Artist || o instanceof Catalog.Hit; }
        @Override public View getView(int i, View v, ViewGroup g) { Row r = v instanceof Row ? (Row) v : new Row(MainActivity.this); r.set(at(i), i, row == 0 ? px(65) : row); return r; }
    }
    /** One card of the bin, with the sleeves that stand in front of it. */
    private final class Row extends View {
        private Object o; private int i, hh; Row(Context c) { super(c); } void set(Object o, int i, int h) { this.o = o; this.i = i; if (hh != h) { hh = h; requestLayout(); } setContentDescription(o instanceof Library.Artist ? ((Library.Artist) o).name : o instanceof Catalog.Hit ? ((Catalog.Hit) o).name : o == null ? null : o.toString()); setImportantForAccessibility(o == null ? IMPORTANT_FOR_ACCESSIBILITY_NO : IMPORTANT_FOR_ACCESSIBILITY_YES); setAccessibilityHeading(o instanceof String); invalidate(); }
        @Override protected void onMeasure(int w, int h) { setMeasuredDimension(MeasureSpec.getSize(w), hh); } @Override public void drawableStateChanged() { super.drawableStateChanged(); invalidate(); }
        @Override protected void onDraw(Canvas g) {
            Shop.Pics p = Shop.pics(); float w = getWidth(), h = getHeight(); boolean tab = o instanceof String; if (p != null) ShopArt.row(g, w, h, tab ? p.letters : p.bin, i); else g.drawColor(0xFFD9CDB6); if (o instanceof Library.Artist) { Library.Artist a = (Library.Artist) o; Track t = MediaHub.get(getContext()).track(); ShopArt.name(g, w, h, a.name, null, d, t.playing() && !t.artist.isEmpty() && lib.named(t.artist) == a); } else if (o instanceof Catalog.Hit) ShopArt.name(g, w, h, ((Catalog.Hit) o).name, ((Catalog.Hit) o).genre, d, false); else if (tab) { String s = (String) o; if (s.length() == 1) ShopArt.letter(g, w, h, s, d, hebrew); else ShopArt.painted(g, s, w - w * .075f, h * .30f + 8 * d, 26 * d, Paint.Align.RIGHT, ShopArt.CREAM, d); }
            if (isPressed()) g.drawRect(w * .045f, 0, w * .955f, h * .62f, Ink.fill(0x1F5A2E10));
        }
    }

    // ---- the shelf -----------------------------------------------------------------------------
    private void buildShelf() {
        shelfPage = new LinearLayout(this); shelfPage.setOrientation(LinearLayout.VERTICAL); shelfPage.setVisibility(View.GONE); shelfPage.setClickable(true); shelfHead = new Head(this, .5f); FrameLayout.LayoutParams bl = new FrameLayout.LayoutParams(C, C, Gravity.RIGHT | Gravity.TOP); bl.rightMargin = px(8); bl.topMargin = px(8); shelfHead.addView(new Shop.Glyph(this, Shop.Glyph.BACK, getString(R.string.shop_back), this::closeShelf), bl); where = new LinearLayout(this); where.setGravity(Gravity.CENTER_VERTICAL); FrameLayout.LayoutParams wl = new FrameLayout.LayoutParams(C, px(48), Gravity.RIGHT | Gravity.TOP); wl.rightMargin = px(18); wl.topMargin = px(62); shelfHead.addView(where, wl); shelfHead.addView(new View(this), new FrameLayout.LayoutParams(W, px(112))); shelfPage.addView(shelfHead, Ui.lp(W, C, 0));
        shelves = new ListView(this); plain(shelves); shelves.setBackgroundColor(0xFF4A3122); shelves.setClipToPadding(false); shelves.setAdapter(stock); shelfPage.addView(shelves, Ui.lp(W, 0, 1)); root.addView(shelfPage, new FrameLayout.LayoutParams(W, W));
    }
    /** Which music app the albums are played in. */
    private void players() {
        where.removeAllViews(); final List<String> l = Apps.players(this); final String now = Apps.player(this); if (l.isEmpty()) { where.addView(Ui.text(this, getString(R.string.shop_no_player), 14.5f, ShopArt.CREAM, false)); return; } where.addView(Ui.text(this, getString(R.string.shop_play_in), 15, ShopArt.CREAM, false)); for (String k : l.subList(0, Math.min(5, l.size()))) where.addView(new App(this, k, k.equals(now)), Ui.lp(px(48), px(48), 0));
    }
    private final class App extends Shop.Piece { private final String k; private final boolean on; App(Context c, String k, boolean on) { super(c, Apps.label(c, k), () -> { Store.get(MainActivity.this).p.edit().putString("player", k).apply(); players(); }); this.k = k; this.on = on; setSelected(on); } @Override protected void onDraw(Canvas g) { float m = 9 * d, w = getWidth(); Bitmap b = Apps.icon(getContext(), k, px(40)); Paint p = Ink.fill(0xFF000000); p.setAlpha(on ? 255 : 120); if (b != null) g.drawBitmap(b, null, new RectF(m, m, w - m, w - m), p); if (on) g.drawLine(m + 3 * d, w - 3.5f * d, w - m - 3 * d, w - 3.5f * d, Ink.round(ShopArt.CREAM, 2.6f * d)); } }
    private void open(Library.Artist a, boolean slide) {
        artist = a; keys(false); shelfHead.name(a.name); players(); stock.set(lib.albums(a)); stock.say = stock.l.isEmpty() ? getString(R.string.shelf_wait) : null; shelves.setSelection(0); shelfPage.setVisibility(View.VISIBLE); shelfPage.announceForAccessibility(a.name); if (slide) { shelfPage.setTranslationX(-root.getWidth()); shelfPage.animate().translationX(0).setDuration(280).setInterpolator(new DecelerateInterpolator(1.8f)).withEndAction(() -> binPage.setVisibility(View.INVISIBLE)).start(); Sounds s = Sounds.get(this); s.play(s.sleeve); } else binPage.setVisibility(View.INVISIBLE); if (!lib.fresh(a) || stock.l.isEmpty()) bring(a);
    }
    private void bring(Library.Artist a) { Catalog.albums(this, a, (l, off) -> { if (artist != a) return; if (!l.isEmpty()) { stock.say = null; stock.set(l); } else if (stock.l.isEmpty()) { stock.say = getString(off ? R.string.shelf_offline : R.string.shelf_empty); stock.notifyDataSetChanged(); } }); }
    private void closeShelf() { artist = null; binPage.setVisibility(View.VISIBLE); shelfPage.animate().translationX(-root.getWidth()).setDuration(220).withEndAction(() -> { shelfPage.setVisibility(View.GONE); stock.set(new ArrayList<>()); }).start(); }
    private void choose(Library.Album a, Sleeve v) {
        if (fly.busy()) return; if (!Setup.access(this)) { access(); return; } Sounds s = Sounds.get(this); s.tick(); s.play(s.sleeve); int[] p = new int[2], q = new int[2]; v.getLocationInWindow(p); fly.getLocationInWindow(q); RectF f = new RectF(v.face()); f.offset(p[0] - q[0], p[1] - q[1]); final Bitmap c = v.art != null ? v.art : ShopArt.plain(a.title, a.artist, a.title.hashCode(), 480); stock.taken = a; v.invalidate(); final String k = Apps.player(this); fly.take(f, v.tilt(), c, a, () -> FullActivity.insert(this, a, k));
    }
    private final class Shelf extends BaseAdapter {
        List<Library.Album> l = new ArrayList<>(); String say; Library.Album taken; void set(List<Library.Album> n) { l = n; notifyDataSetChanged(); }
        private int rows() { return (l.size() + 1) / 2; } private int high() { int w = shelves.getWidth() > 0 ? shelves.getWidth() : root.getWidth(); return Math.max(1, Math.round(w * ShopArt.SHELF)); }
        @Override public int getCount() { int full = (int) Math.ceil(Math.max(shelves.getHeight(), root.getHeight()) / (float) high()); return Math.max(rows(), Math.max(1, full)); } @Override public Object getItem(int i) { return null; } @Override public long getItemId(int i) { return i; } @Override public boolean isEnabled(int i) { return false; } @Override public boolean areAllItemsEnabled() { return false; }
        @Override public View getView(int i, View v, ViewGroup g) { Plank r = v instanceof Plank ? (Plank) v : new Plank(MainActivity.this); r.set(i, 2 * i < l.size() ? l.get(2 * i) : null, 2 * i + 1 < l.size() ? l.get(2 * i + 1) : null, high(), i == 0 ? say : null); return r; }
    }
    /** One shelf with two places; the first album stands on the right. */
    private final class Plank extends ViewGroup {
        private final Sleeve right, left; private int hh; private String say; Plank(Context c) { super(c); setWillNotDraw(false); setLayoutDirection(LAYOUT_DIRECTION_LTR); right = new Sleeve(c, true); left = new Sleeve(c, false); addView(right); addView(left); }
        void set(int i, Library.Album a, Library.Album b, int h, String say) { this.say = say; if (hh != h) { hh = h; requestLayout(); } int v = Math.floorMod(i * 2 + 1, 3); right.set(a, v); left.set(b, v); setContentDescription(say); invalidate(); }
        @Override protected void onMeasure(int w, int h) { int ww = MeasureSpec.getSize(w); setMeasuredDimension(ww, hh); for (int i = 0; i < 2; i++) getChildAt(i).measure(MeasureSpec.makeMeasureSpec(ww / 2, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(hh, MeasureSpec.EXACTLY)); } @Override protected void onLayout(boolean ch, int l, int t, int r, int b) { int w = r - l; right.layout(w - w / 2, 0, w, b - t); left.layout(0, 0, w / 2, b - t); }
        @Override protected void onDraw(Canvas g) {
            Shop.Pics p = Shop.pics(); if (p != null) g.drawBitmap(p.shelf, null, new RectF(0, 0, getWidth(), getHeight()), Ink.fill(0xFF000000)); if (say == null) return; float w = getWidth() * .64f, x = (getWidth() - w) / 2, lh = 23 * d; Paint q = Ink.text(Fonts.ui(), 16.5f * d, ShopArt.INK); List<String> ls = new ArrayList<>(); String cur = ""; for (String k : say.split(" ")) { String n = cur.isEmpty() ? k : cur + " " + k; if (Ink.width(n, q) > w - 36 * d && !cur.isEmpty()) { ls.add(cur); cur = k; } else cur = n; } ls.add(cur); float hp = ls.size() * lh + 34 * d, y = getHeight() * .80f - hp; RectF r = new RectF(x, y, x + w, y + hp); g.save(); g.rotate(-1.4f, r.centerX(), r.bottom); Ink.shadow(g, r, 2 * d, 2 * d, 4 * d, 6 * d, 0x88000000); g.drawRect(r, Ink.fill(0xFFFBF3DF)); g.drawRect(r, Ink.tex(Ink.paper(), .5f * d, .6f)); for (int i = 0; i < ls.size(); i++) Ink.draw(g, ls.get(i), r.centerX(), r.top + 17 * d + lh * (i + .72f), q, Paint.Align.CENTER); g.restore();
        }
    }
    /** One album on the shelf: sleeve, cover and the paper strip under it. */
    private final class Sleeve extends Shop.Piece {
        private final boolean right; Library.Album a; private int v; Bitmap art; private float in; private boolean plain; Sleeve(Context c, boolean right) { super(c, null, () -> { }); this.right = right; setOnClickListener(x -> { if (a == null) { if (stock.l.isEmpty() && artist != null && stock.say != null && !stock.say.equals(getString(R.string.shelf_wait))) { Sounds.get(getContext()).tick(); stock.say = getString(R.string.shelf_wait); stock.notifyDataSetChanged(); bring(artist); } return; } choose(a, this); }); }
        void set(Library.Album n, int v) { this.v = v; if (n != a) { a = n; art = null; in = 0; plain = false; setContentDescription(n == null ? null : n.title + (n.year > 0 ? ", " + n.year : "")); setImportantForAccessibility(n == null ? IMPORTANT_FOR_ACCESSIBILITY_NO : IMPORTANT_FOR_ACCESSIBILITY_YES); if (n != null) { Bitmap b = Covers.get(getContext()).now(n); if (b != null) { art = b; in = 1; } else Covers.get(getContext()).want(n, q -> { if (a != n) return; if (q != null) art = q; else { art = ShopArt.plain(n.title, n.artist, n.title.hashCode(), 420); plain = true; } invalidate(); }); } } invalidate(); }
        private float ww() { return getWidth() * 2f; } float tilt() { return ShopArt.tilt(v, right); } RectF face() { RectF f = ShopArt.face(ww(), getHeight(), v, right); if (right) f.offset(-getWidth(), 0); return f; }
        @Override protected void onDraw(Canvas g) {
            Shop.Pics p = Shop.pics(); if (p == null || a == null) return; float h = getHeight(), up = isPressed() ? -2.5f * d : 0; g.save(); if (right) g.translate(-getWidth(), 0); boolean gone = stock.taken == a; g.save(); if (gone) g.clipRect(0, h * .90f, ww(), h); ShopArt.half(g, ww(), h, p.sleeves[v], right); g.restore();
            if (!gone && art != null) { if (in < 1) { in = Math.min(1, in + .09f); postInvalidateOnAnimation(); } ShopArt.print(g, ShopArt.face(ww(), h, v, right), tilt(), art, in); } if (up != 0) g.drawRect(ShopArt.face(ww(), h, v, right), Ink.fill(0x22FFFFFF)); ShopArt.label(g, ShopArt.tag(ww(), h, v, right), a.title, a.year, d); g.restore();
        }
    }

    // ---- what is in the player now ------------------------------------------------------------------
    private final class Foot extends FrameLayout {
        private Bitmap tape; private String key = ""; private Track t; private final Key play; private int in; Foot(Context c) {
            super(c); setWillNotDraw(false); setLayoutDirection(LAYOUT_DIRECTION_LTR); setClickable(true); setFocusable(true); setOnClickListener(v -> { Sounds.get(c).tick(); startActivity(new Intent(c, FullActivity.class).putExtra("shop", true)); }); play = new Key(c); FrameLayout.LayoutParams l = new FrameLayout.LayoutParams(px(64), px(64), Gravity.LEFT | Gravity.TOP); l.leftMargin = px(10); l.topMargin = px(7); addView(play, l); }
        void inset(int b) { in = b; requestLayout(); } @Override protected void onMeasure(int w, int h) { super.onMeasure(w, MeasureSpec.makeMeasureSpec(px(78) + in, MeasureSpec.EXACTLY)); }
        void track(Track n) { t = n; setContentDescription(getString(R.string.shop_now) + ": " + (n.empty() ? getString(R.string.empty_title) : n.title + ", " + n.artist)); play.invalidate(); invalidate(); final String k = Play.key(n) + "|" + Store.get(getContext()).look().tape; if (k.equals(key) && tape != null) return; key = k; final Look q = Store.get(getContext()).lookCopy(); final TapeArt.Label l = Play.label(getContext(), q, n, MediaHub.allowed(getContext())); if (!n.album.isEmpty()) l.title = Catalog.clean(n.album); final int tw = px(84); art.execute(() -> { Bitmap b = Bitmap.createBitmap(tw, (int) Math.ceil(tw * TapeArt.H / TapeArt.W), Bitmap.Config.ARGB_8888); TapeArt.draw(new Canvas(b), new RectF(0, 0, tw, tw * TapeArt.H / TapeArt.W), Play.tape(q, n), l, n.fraction(), true); h.post(() -> { if (key.equals(k)) { tape = b; invalidate(); } }); }); }
        @Override public void drawableStateChanged() { super.drawableStateChanged(); invalidate(); }
        @Override protected void onDraw(Canvas g) {
            Shop.Pics p = Shop.pics(); float w = getWidth(), hh = getHeight(), y = px(78) / 2f; if (p != null) ShopArt.board(g, new RectF(0, 0, w, hh), p.wood, .30f, isPressed() ? 0x30000000 : 0x10000000); else g.drawColor(0xFF6A4629); g.drawRect(0, 0, w, 1.6f * d, Ink.fill(0x55FFE6C4)); if (t == null) return; float x = w - 14 * d; if (tape != null) { RectF r = new RectF(x - tape.getWidth(), y - tape.getHeight() / 2f, x, y + tape.getHeight() / 2f); Ink.shadow(g, r, 3 * d, 1 * d, 2.5f * d, 4 * d, 0x99000000); g.drawBitmap(tape, r.left, r.top, Ink.fill(0xFF000000)); x = r.left - 14 * d; }
            float l = 84 * d; String a = t.empty() ? getString(R.string.empty_title) : t.title, b = t.empty() ? getString(R.string.shop_pick) : t.artist; Paint q = Ink.text(Fonts.uiBold(), 17 * d, ShopArt.CREAM), s = Ink.text(Fonts.ui(), 14 * d, 0xCCF3E8CF); Ink.draw(g, Ink.fit(a, q, x - l, 14 * d), x, y - 3 * d, q, Paint.Align.RIGHT); Ink.draw(g, Ink.fit(b, s, x - l, 12 * d), x, y + 17 * d, s, Paint.Align.RIGHT);
        }
    }
    /** Play and pause, as a key of the old player. */
    private final class Key extends Shop.Piece { Key(Context c) { super(c, null, () -> { }); setOnClickListener(v -> { Sounds s = Sounds.get(c); s.tick(); s.play(s.down); if (!MediaHub.allowed(c)) { access(); return; } MediaHub m = MediaHub.get(c); if (m.answers()) m.toggle(); else startActivity(new Intent(c, WakeActivity.class)); }); } @Override protected void onDraw(Canvas g) { boolean on = MediaHub.get(getContext()).track().playing(); setContentDescription(getString(on ? R.string.key2 : R.string.key1)); ShopArt.key(g, new RectF(6 * d, 6 * d, getWidth() - 6 * d, getHeight() - 6 * d), on, isPressed() ? 1 : 0, d); } }
    @Override public void onTrack(Track was, Track now) { foot.track(now); if (!now.songKey().equals(was.songKey()) || now.playing() != was.playing()) cards.notifyDataSetChanged(); }

    // ---- first steps and questions ----------------------------------------------------------------------
    private void steps() { note.removeAllViews(); if (Setup.access(this) && Store.get(this).p.getBoolean("later", false)) return; LinearLayout b = Setup.card(this, tone, () -> { Store.get(this).p.edit().putBoolean("later", true).apply(); steps(); }); if (b == null) return; b.setBackgroundColor(tone.tray); b.setPadding(px(18), px(16), px(18), px(18)); b.setLayoutDirection(View.LAYOUT_DIRECTION_RTL); b.setElevation(6 * d); FrameLayout.LayoutParams l = new FrameLayout.LayoutParams(W, C); l.setMargins(px(12), px(14), px(12), px(14)); note.addView(b, l); }
    private void access() { LinearLayout b = Setup.card(this, tone, null); if (b != null) sheet(b, "access"); }
    private void sheet(View v, String tag) { sheet.removeAllViews(); android.widget.ScrollView s = new android.widget.ScrollView(this); s.setBackgroundColor(tone.tray); s.setPadding(px(20), px(20), px(20), px(20) + bottom); s.addView(v, new FrameLayout.LayoutParams(W, C)); s.setClickable(true); FrameLayout.LayoutParams l = new FrameLayout.LayoutParams(W, C, Gravity.BOTTOM); sheet.addView(s, l); sheet.setTag(tag); sheet.setOnClickListener(x -> closeSheet()); sheet.setVisibility(View.VISIBLE); s.setTranslationY(px(240)); s.animate().translationY(0).setDuration(240).setInterpolator(new DecelerateInterpolator(1.8f)).start(); }
    private void closeSheet() { sheet.setVisibility(View.GONE); sheet.removeAllViews(); }

    // ---- from the shelf to the player ------------------------------------------------------------------------
    /** Above everything: the sleeve in the hand, the cassette that comes out of it, and the big letter while flipping. */
    private final class Fly extends View {
        private RectF from; private float tilt; private Bitmap cover, tape; private long t0; private boolean on, sent; private Runnable done; private String letter; Fly(Context c) { super(c); setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); } boolean busy() { return on; } void clear() { on = false; cover = tape = null; invalidate(); } void letter(String s) { letter = s; invalidate(); }
        void take(RectF f, float t, Bitmap c, Library.Album a, Runnable r) { from = f; tilt = t; cover = c; tape = null; done = r; sent = false; on = true; t0 = SystemClock.uptimeMillis(); final float mm = getWidth() * .0082f; final Look k = Store.get(getContext()).lookCopy(); art.execute(() -> { Bitmap b = Walkman.cassette(k, a, c, mm); h.post(() -> { if (on) tape = b; }); }); invalidate(); }
        @Override public boolean onTouchEvent(android.view.MotionEvent e) { return on; } private float q(float a) { a = Ink.clamp(a, 0, 1); return a * a * (3 - 2 * a); }
        @Override protected void onDraw(Canvas g) {
            float w = getWidth(), hh = getHeight(); if (letter != null && letter.length() == 1) { float z = 46 * d, x = hebrew ? 100 * d : w - 100 * d; g.drawCircle(x, hh / 2, z, Ink.blur(0x66000000, 8 * d)); g.drawCircle(x, hh / 2, z, Ink.fill(0xFFF6ECD6)); Paint p = Ink.text(Fonts.print(1), 66 * d, ShopArt.INK); Ink.draw(g, letter, x, hh / 2 + 20 * d, p, Paint.Align.CENTER); } if (!on || cover == null) return;
            float t = SystemClock.uptimeMillis() - t0, a = q(t / 380), b = q((t - 430) / 520), z = Math.min(w * .74f, hh * .46f), cx = w / 2, cy = hh * .54f + b * b * hh * .16f; g.drawColor(((int) (a * 190) << 24) | 0x0B0704); RectF to = new RectF(cx - z / 2, cy - z / 2, cx + z / 2, cy + z / 2), r = new RectF(from.left + (to.left - from.left) * a, from.top + (to.top - from.top) * a, from.right + (to.right - from.right) * a, from.bottom + (to.bottom - from.bottom) * a);
            if (tape != null && b > 0) { float y = cy - b * (cy + tape.getHeight() * .6f); g.save(); g.translate(cx, y); g.rotate(-3 * b); g.drawBitmap(tape, -tape.getWidth() / 2f, -tape.getHeight() / 2f, Ink.fill(0xFF000000)); g.restore(); } float f = 1 - Ink.clamp((b - .35f) / .6f, 0, 1); if (f > 0) { int s = f < 1 ? g.saveLayerAlpha(new RectF(0, 0, w, hh), (int) (255 * f)) : 0; ShopArt.held(g, r, tilt * (1 - a), a, cover, d); if (f < 1) g.restoreToCount(s); }
            if (t > 900 && !sent) { sent = true; done.run(); } if (t < 1100) postInvalidateOnAnimation();
        }
    }
}

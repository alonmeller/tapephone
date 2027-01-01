package com.alonmeller.tapephone;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsetsController;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import com.alonmeller.tapephone.draw.Fonts;

/** Connecting Spotify, once: what to copy into Spotify's form, where to paste the number that comes back, and the sign-in. The browser also returns here. */
public final class SpotActivity extends Activity {
    private static final int W = ViewGroup.LayoutParams.MATCH_PARENT, C = ViewGroup.LayoutParams.WRAP_CONTENT; private Ui.Tone tone; private float d; private LinearLayout box; private EditText field; private TextView state;
    private int px(float v) { return Math.round(v * d); } private void text(String s, float size, boolean bold, boolean soft, int above) { box.addView(Ui.margin(Ui.text(this, s, size, soft ? tone.soft : tone.ink, bold), 0, px(above), 0, 0)); }
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); tone = new Ui.Tone(this); d = getResources().getDisplayMetrics().density; getWindow().setStatusBarColor(tone.tray); getWindow().setNavigationBarColor(tone.tray); ScrollView s = new ScrollView(this); s.setBackgroundColor(tone.tray); s.setFillViewport(true); s.setFitsSystemWindows(true); box = new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL); box.setPadding(px(20), px(18), px(20), px(36)); s.addView(box, new ScrollView.LayoutParams(W, C)); setContentView(s);
        WindowInsetsController k = getWindow().getInsetsController(); if (k != null) k.setSystemBarsAppearance(tone.dark ? 0 : WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS | WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS, WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS | WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS); fill(); take(getIntent());
    }
    private void copy(int name, String v) {
        LinearLayout r = new LinearLayout(this), t = new LinearLayout(this); r.setGravity(android.view.Gravity.CENTER_VERTICAL); t.setOrientation(LinearLayout.VERTICAL); t.addView(Ui.text(this, getString(name), 13.5f, tone.soft, false)); TextView x = Ui.text(this, v, 14.5f, tone.ink, false); x.setTextDirection(View.TEXT_DIRECTION_LTR); x.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_END); x.setTextIsSelectable(true); t.addView(x); r.addView(t, Ui.lp(0, C, 1)); Ui.Button q = new Ui.Button(this, tone, getString(R.string.copy), false, () -> { ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText(getString(name), v)); Toast.makeText(this, R.string.diary_done, Toast.LENGTH_SHORT).show(); }); LinearLayout.LayoutParams l = Ui.lp(C, C, 0); l.setMarginStart(px(12)); r.addView(q, l); box.addView(Ui.margin(r, 0, px(12), 0, 0));
    }
    private void fill() {
        box.removeAllViews(); boolean on = Spot.ready(this); text(getString(R.string.spot_page), 24, true, false, 0); state = Ui.text(this, getString(on ? R.string.spot_on : R.string.spot_intro), 16, on ? tone.ink : tone.soft, false); box.addView(Ui.margin(state, 0, px(6), 0, 0));
        if (on) { box.addView(Ui.margin(new Ui.Button(this, tone, getString(R.string.spot_done), true, this::finish), 0, px(20), 0, 0)); box.addView(Ui.margin(new Ui.Button(this, tone, getString(R.string.spot_forget), false, () -> { Spot.forget(this); fill(); }), 0, px(8), 0, 0)); return; }
        text(getString(R.string.spot_a), 18, true, false, 24); text(getString(R.string.spot_a_text), 15.5f, false, true, 4); copy(R.string.spot_name, "Tapephone"); copy(R.string.spot_back, Spot.BACK); copy(R.string.spot_pack, getPackageName()); copy(R.string.spot_mark, Spot.mark(this)); box.addView(Ui.margin(new Ui.Button(this, tone, getString(R.string.spot_site), false, () -> go(Uri.parse("https://developer.spotify.com/dashboard"))), 0, px(16), 0, 0));
        text(getString(R.string.spot_b), 18, true, false, 28); text(getString(R.string.spot_b_text), 15.5f, false, true, 4); field = new EditText(this); field.setHint("Client ID"); field.setSingleLine(); field.setTextSize(16); field.setTypeface(Fonts.ui()); field.setTextColor(tone.ink); field.setHintTextColor(tone.soft); field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD); field.setTextDirection(View.TEXT_DIRECTION_LTR); field.setPadding(px(14), px(12), px(14), px(12)); GradientDrawable g = new GradientDrawable(); g.setColor(tone.field); g.setCornerRadius(5 * d); g.setStroke(px(1), tone.hair); field.setBackground(g); field.setText(Spot.id(this)); field.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_GO | android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI); field.setOnEditorActionListener((v, a, e) -> { connect(); return true; }); box.addView(Ui.margin(field, 0, px(12), 0, 0));
        final Ui.Button go = new Ui.Button(this, tone, getString(R.string.spot_go), true, this::connect); box.addView(Ui.margin(go, 0, px(12), 0, 0)); /* the keyboard must not cover the button */ ((ScrollView) box.getParent()).addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> { if (field != null && field.hasFocus()) box.postDelayed(() -> { ScrollView s = (ScrollView) box.getParent(); if (go.getBottom() + px(10) > s.getScrollY() + s.getHeight()) s.smoothScrollTo(0, go.getBottom() + px(14) - s.getHeight()); }, 120); }); text(getString(R.string.spot_note), 14.5f, false, true, 18);
    }
    private void go(Uri u) { try { startActivity(new Intent(Intent.ACTION_VIEW, u)); } catch (ActivityNotFoundException e) { Toast.makeText(this, R.string.spot_browser, Toast.LENGTH_LONG).show(); } }
    private void connect() { ((android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(field.getWindowToken(), 0); String id = field.getText().toString().trim(); if (!id.matches("[0-9a-fA-F]{32}")) { wrong(getString(R.string.spot_bad)); return; } go(Spot.page(this, id)); }
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); setIntent(i); take(i); }
    private void take(Intent i) { Uri u = i == null ? null : i.getData(); if (u == null || !"tapephone".equals(u.getScheme())) return; i.setData(null); state.setText(R.string.spot_wait); Spot.back(this, u, e -> { if (isDestroyed()) return; if (e != null) { fill(); wrong(getString(R.string.spot_fail, e)); return; } Spot.check(this, n -> { if (isDestroyed()) return; fill(); if (n != 0) wrong(getString(n)); }); }); }
    private void wrong(String s) { state.setText(s); state.setTextColor(tone.red); ((ScrollView) box.getParent()).smoothScrollTo(0, 0); }
}

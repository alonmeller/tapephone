package com.alonmeller.tapephone;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.net.Uri;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.Toast;

/** The first steps: letting the app see what is playing, letting it stay on top while a music app starts, and putting the deck on the home screen. */
final class Setup {
    private Setup() {} private static final int W = ViewGroup.LayoutParams.MATCH_PARENT, C = ViewGroup.LayoutParams.WRAP_CONTENT;
    static boolean access(Activity a) { return MediaHub.allowed(a); } static boolean widget(Activity a) { return WidgetEngine.get(a).ids().length > 0; }
    private static boolean put(Activity a, String k) { return Store.get(a).p.getBoolean(k, false); }
    /** 1: see what plays. 2: stay on top while a music app starts. 3: the deck on the home screen. 0: nothing is missing, or the rest was put off. */
    static int step(Activity a, boolean all) { if (!access(a)) return 1; if (!FullActivity.over(a) && (all || !put(a, "laterOver"))) return 2; return !widget(a) && (all || !put(a, "later")) ? 3 : 0; }
    /** What is still missing, as a text and buttons; null when nothing is. after: the step was put off. Without it everything that is missing is shown. */
    static LinearLayout card(Activity a, Ui.Tone tone, Runnable after) {
        int n = step(a, after == null); if (n == 0) return null; float d = a.getResources().getDisplayMetrics().density; LinearLayout box = new LinearLayout(a); box.setOrientation(LinearLayout.VERTICAL);
        if (n == 1) { say(box, tone, d, R.string.step1, R.string.step1_text); box.addView(new Ui.Button(a, tone, a.getString(R.string.step1_go), true, () -> ask(a)), Ui.lp(W, C, 0)); box.addView(Ui.margin(Ui.text(a, a.getString(R.string.step1_blocked), 15.5f, tone.ink, true), 0, px(d, 20), 0, 0)); box.addView(Ui.margin(Ui.text(a, a.getString(R.string.step1_help), 15.5f, tone.soft, false), 0, px(d, 4), 0, px(d, 12))); box.addView(new Ui.Button(a, tone, a.getString(R.string.step1_info), false, () -> info(a)), Ui.lp(W, C, 0)); return box; }
        if (n == 2) { say(box, tone, d, R.string.over_step, R.string.over_step_text); box.addView(new Ui.Button(a, tone, a.getString(R.string.over_go), true, () -> over(a)), Ui.lp(W, C, 0)); } else { say(box, tone, d, R.string.step2, R.string.step2_text); box.addView(new Ui.Button(a, tone, a.getString(R.string.add_widget), true, () -> pin(a)), Ui.lp(W, C, 0)); }
        if (after != null) box.addView(Ui.margin(new Ui.Button(a, tone, a.getString(R.string.step2_later), false, () -> { Store.get(a).p.edit().putBoolean(n == 2 ? "laterOver" : "later", true).apply(); after.run(); }), 0, px(d, 6), 0, 0)); return box;
    }
    private static void say(LinearLayout b, Ui.Tone t, float d, int title, int text) { android.content.Context c = b.getContext(); b.addView(Ui.text(c, c.getString(title), 20, t.ink, true)); b.addView(Ui.margin(Ui.text(c, c.getString(text), 15.5f, t.soft, false), 0, px(d, 4), 0, px(d, 12))); }
    /** Android shows a list of apps there; the owner finds ours in it. Some phones go straight to our line. */
    static void over(Activity a) { try { a.startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.fromParts("package", a.getPackageName(), null))); } catch (ActivityNotFoundException | SecurityException e) { info(a); } }
    private static int px(float d, float v) { return Math.round(v * d); }
    static void ask(Activity a) { ComponentName n = new ComponentName(a, TapeListener.class); try { a.startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, n.flattenToString())); } catch (ActivityNotFoundException | SecurityException e) { try { a.startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)); } catch (ActivityNotFoundException x) { info(a); } } }
    static void info(Activity a) { a.startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", a.getPackageName(), null))); }
    static void pin(Activity a) { AppWidgetManager m = AppWidgetManager.getInstance(a); boolean ok = false; try { ok = m.isRequestPinAppWidgetSupported() && m.requestPinAppWidget(new ComponentName(a, DeckWidget.class), null, null); } catch (RuntimeException ignored) { } if (!ok) Toast.makeText(a, R.string.pin_manual, Toast.LENGTH_LONG).show(); }
}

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

/** The two first steps: letting the app see what is playing, and putting the deck on the home screen. */
final class Setup {
    private Setup() {} private static final int W = ViewGroup.LayoutParams.MATCH_PARENT, C = ViewGroup.LayoutParams.WRAP_CONTENT;
    static boolean access(Activity a) { return MediaHub.allowed(a); } static boolean widget(Activity a) { return WidgetEngine.get(a).ids().length > 0; }
    /** What is still missing, as a list of texts and buttons; null when nothing is. later adds a way to put off the second step. */
    static LinearLayout card(Activity a, Ui.Tone tone, Runnable later) {
        boolean ok = access(a), w = widget(a); if (ok && w) return null; float d = a.getResources().getDisplayMetrics().density; LinearLayout box = new LinearLayout(a); box.setOrientation(LinearLayout.VERTICAL);
        if (!ok) { box.addView(Ui.text(a, a.getString(R.string.step1), 20, tone.ink, true)); box.addView(Ui.margin(Ui.text(a, a.getString(R.string.step1_text), 15.5f, tone.soft, false), 0, px(d, 4), 0, px(d, 12))); box.addView(new Ui.Button(a, tone, a.getString(R.string.step1_go), true, () -> ask(a)), Ui.lp(W, C, 0)); box.addView(Ui.margin(Ui.text(a, a.getString(R.string.step1_blocked), 15.5f, tone.ink, true), 0, px(d, 20), 0, 0)); box.addView(Ui.margin(Ui.text(a, a.getString(R.string.step1_help), 15.5f, tone.soft, false), 0, px(d, 4), 0, px(d, 12))); box.addView(new Ui.Button(a, tone, a.getString(R.string.step1_info), false, () -> info(a)), Ui.lp(W, C, 0)); }
        else { box.addView(Ui.text(a, a.getString(R.string.step2), 20, tone.ink, true)); box.addView(Ui.margin(Ui.text(a, a.getString(R.string.step2_text), 15.5f, tone.soft, false), 0, px(d, 4), 0, px(d, 12))); box.addView(new Ui.Button(a, tone, a.getString(R.string.add_widget), true, () -> pin(a)), Ui.lp(W, C, 0)); if (later != null) box.addView(Ui.margin(new Ui.Button(a, tone, a.getString(R.string.step2_later), false, later), 0, px(d, 6), 0, 0)); } return box;
    }
    private static int px(float d, float v) { return Math.round(v * d); }
    static void ask(Activity a) { ComponentName n = new ComponentName(a, TapeListener.class); try { a.startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, n.flattenToString())); } catch (ActivityNotFoundException | SecurityException e) { try { a.startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)); } catch (ActivityNotFoundException x) { info(a); } } }
    static void info(Activity a) { a.startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", a.getPackageName(), null))); }
    static void pin(Activity a) { AppWidgetManager m = AppWidgetManager.getInstance(a); boolean ok = false; try { ok = m.isRequestPinAppWidgetSupported() && m.requestPinAppWidget(new ComponentName(a, DeckWidget.class), null, null); } catch (RuntimeException ignored) { } if (!ok) Toast.makeText(a, R.string.pin_manual, Toast.LENGTH_LONG).show(); }
}

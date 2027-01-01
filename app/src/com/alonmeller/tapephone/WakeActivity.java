package com.alonmeller.tapephone;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import java.util.List;

/** Play was pressed while no music app was running. Asks the last one to continue; if it stays silent, opens it. */
public final class WakeActivity extends Activity implements MediaHub.Listener {
    private final Handler h = new Handler(Looper.getMainLooper()); private MediaHub hub;
    @Override protected void onCreate(Bundle b) { super.onCreate(b); overridePendingTransition(0, 0); hub = MediaHub.get(this); if (!MediaHub.allowed(this)) { startActivity(new Intent(this, MainActivity.class)); finish(); return; } Sounds s = Sounds.get(this); s.play(s.down); s.tick(); hub.listen(this); hub.start(); if (hub.track().playing()) { finish(); return; } hub.play(); h.postDelayed(this::launch, hub.track().pkg.isEmpty() ? 250 : 1900); }
    @Override public void onTrack(Track was, Track now) { if (now.playing() && now.sure) finish(); }
    private void launch() { if (isFinishing()) return; if (!MediaHub.full(this) && hub.inside() != null) { String k = hub.track().pkg; if (!Apps.has(this, k)) k = Apps.player(this); if (k != null) { Starter.play(this, hub.inside(), k, null).open(this); finish(); return; } } String p = hub.track().pkg; if (!Apps.has(this, p)) { List<String> a = Apps.shortcuts(this); p = a.isEmpty() ? null : a.get(0); } if (p != null) { Intent i = getPackageManager().getLaunchIntentForPackage(p); if (i != null) startActivity(i); } finish(); }
    @Override protected void onDestroy() { super.onDestroy(); h.removeCallbacksAndMessages(null); hub.forget(this); } @Override public void finish() { super.finish(); overridePendingTransition(0, 0); }
}

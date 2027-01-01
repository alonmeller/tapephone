package com.example.fakemusic;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.util.Log;
import android.view.Gravity;
import android.widget.TextView;
import androidx.media3.common.MediaItem;
import androidx.media3.session.MediaController;
import androidx.media3.session.SessionToken;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.common.util.concurrent.MoreExecutors;

/** A loud screen, so that a picture shows at once whether it could be seen. */
public class OpenActivity extends Activity {
    private MediaController c; private final Handler h = new Handler(Looper.getMainLooper());
    @Override protected void onCreate(Bundle b) { super.onCreate(b); Log.i("FakeMusic", "screen opened"); getWindow().setStatusBarColor(Color.MAGENTA); getWindow().setNavigationBarColor(Color.MAGENTA); TextView t = new TextView(this); t.setBackgroundColor(Color.MAGENTA); t.setTextColor(Color.WHITE); t.setTextSize(34); t.setGravity(Gravity.CENTER); t.setText("FAKE MUSIC IS OPEN"); t.setOnClickListener(v -> { Log.i("FakeMusic", "touched"); play(shown); }); setContentView(t); go(getIntent()); }
    private String shown; @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); Log.i("FakeMusic", "screen opened"); go(i); } @Override protected void onDestroy() { super.onDestroy(); if (c != null) c.release(); }
    private void with(Runnable r) { if (c != null) { r.run(); return; } ListenableFuture<MediaController> f = new MediaController.Builder(this, new SessionToken(this, new ComponentName(this, MusicService.class))).buildAsync(); f.addListener(() -> { try { c = f.get(); r.run(); } catch (Exception e) { Log.w("FakeMusic", e); } }, MoreExecutors.directExecutor()); }
    private void play(String id) { if (id == null) return; with(() -> { c.setMediaItem(new MediaItem.Builder().setMediaId(id).build()); c.prepare(); c.play(); }); }
    private void go(Intent i) {
        if (MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH.equals(i.getAction())) { String a = i.getStringExtra(MediaStore.EXTRA_MEDIA_ALBUM); Log.i("FakeMusic", "opened by name: " + a); if (Flags.of(this).getBoolean("nosearch", false)) return; h.postDelayed(() -> { try { play(Shelf.named(this, a)); } catch (Exception e) { Log.w("FakeMusic", e); } }, Flags.of(this).getInt("slow", 1500)); }
        else if (i.getData() != null) { shown = i.getData().getLastPathSegment(); Log.i("FakeMusic", "shows album " + shown); } else with(() -> { });
    }
}

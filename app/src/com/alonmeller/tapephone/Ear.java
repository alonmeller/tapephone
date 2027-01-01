package com.alonmeller.tapephone;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.AudioPlaybackConfiguration;
import android.os.Handler;
import android.os.SystemClock;
import android.view.KeyEvent;
import java.util.List;

/**
 * What can be known about the music without asking for any access: whether something sounds now, and the names that some players
 * (Spotify, when its "Device broadcast status" is on) announce to the whole phone by themselves. Main thread only.
 */
final class Ear {
    private final Context c; private final Handler h; private final Runnable changed; private final AudioManager am; private boolean on;
    /** Music sounds now. */ boolean sound; /** When it last began, in elapsed time. */ long since; private boolean doubt;
    /** What a player said about itself, and when. */ String pkg = "", title = "", artist = "", album = ""; long dur, pos, posAt, saidAt; boolean says;
    Ear(Context c, Handler h, Runnable changed) { this.c = c; this.h = h; this.changed = changed; am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE); }

    private final AudioManager.AudioPlaybackCallback back = new AudioManager.AudioPlaybackCallback() { @Override public void onPlaybackConfigChanged(List<AudioPlaybackConfiguration> l) { check(); } };
    private static final String SP = "com.spotify.music.", AN = "com.android.music.";
    private final BroadcastReceiver said = new BroadcastReceiver() { @Override public void onReceive(Context x, Intent i) { hear(i, isInitialStickyBroadcast()); } };
    void start() {
        if (!on) { on = true; am.registerAudioPlaybackCallback(back, h); IntentFilter f = new IntentFilter(); for (String k : new String[]{SP + "metadatachanged", SP + "playbackstatechanged", AN + "metachanged", AN + "playstatechanged"}) f.addAction(k); try { if (android.os.Build.VERSION.SDK_INT >= 33) c.registerReceiver(said, f, Context.RECEIVER_EXPORTED); else c.registerReceiver(said, f); } catch (RuntimeException ignored) { } } check();
    }
    private boolean players() { try { for (AudioPlaybackConfiguration a : am.getActivePlaybackConfigurations()) if (a.getAudioAttributes().getUsage() == AudioAttributes.USAGE_MEDIA) return true; } catch (RuntimeException ignored) { } return false; }
    private boolean loud() { return players() || am.isMusicActive(); } private final Runnable look = this::check;
    private final Runnable sure = this::over; private void over() { doubt = false; if (sound && !loud()) { sound = false; changed.run(); } }
    /** A short silence between two songs is not the end of the music. */
    void check() { boolean p = players(), m = !p && am.isMusicActive(), s = p || (m && SystemClock.elapsedRealtime() >= still); h.removeCallbacks(look); if (m) h.postDelayed(look, 900); /* sound without a known player: nobody will tell when it ends */ if (s) { h.removeCallbacks(sure); doubt = false; if (!sound) { sound = true; since = SystemClock.elapsedRealtime(); changed.run(); } } else if (sound && !doubt) { doubt = true; h.postDelayed(sure, 800); } }
    /** Our own pause key was pressed: no need to wait for the silence, and what still rings out for a moment does not count. */
    void hush() { h.removeCallbacks(sure); doubt = false; sound = false; still = SystemClock.elapsedRealtime() + 2500; h.removeCallbacks(look); h.postDelayed(look, 900); } private long still;
    void key(int k) { long n = SystemClock.uptimeMillis(); am.dispatchMediaKeyEvent(new KeyEvent(n, n, KeyEvent.ACTION_DOWN, k, 0)); am.dispatchMediaKeyEvent(new KeyEvent(n, n, KeyEvent.ACTION_UP, k, 0)); }

    /** A player that is tied to us told what it plays. */
    void told(String p, String t, String a, String b, long l, long at, boolean on) { pkg = p; title = t; artist = a; album = b; dur = l; pos = at; posAt = saidAt = SystemClock.elapsedRealtime(); says = on; changed.run(); }
    private static String s(Intent i, String k) { String v = i.getStringExtra(k); return v == null ? "" : v.trim(); } private static long n(Intent i, String k) { Object v = i.getExtras() == null ? null : i.getExtras().get(k); return v instanceof Number ? ((Number) v).longValue() : 0; }
    private void hear(Intent i, boolean old) {
        String a = i.getAction(); if (a == null) return; boolean spot = a.startsWith(SP), was = says; if (i.hasExtra("playing")) says = i.getBooleanExtra("playing", false); if (old && !says) return; if (spot) pkg = Apps.SPOTIFY; else if (!was || pkg.equals(Apps.SPOTIFY)) pkg = "";
        if (i.hasExtra("track")) { title = s(i, "track"); artist = s(i, "artist"); album = s(i, "album"); long l = n(i, spot ? "length" : "duration"); if (l > 0) dur = l; if (a.endsWith("metadatachanged") || a.endsWith("metachanged")) pos = 0; } if (i.hasExtra("playbackPosition")) pos = n(i, "playbackPosition"); else if (i.hasExtra("position")) pos = Math.max(0, n(i, "position")); posAt = SystemClock.elapsedRealtime(); saidAt = posAt; changed.run();
    }
}

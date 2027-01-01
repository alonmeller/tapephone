package com.alonmeller.tapephone;

import android.content.Context;
import android.media.session.MediaController;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import java.util.ArrayList;
import java.util.List;

/**
 * Keeps the songs of an album in order when the music app can only be asked for one song at a time: it asks for the next one just before a song ends,
 * and after the last one it stops, like a cassette does. Main thread only.
 */
final class Reel implements MediaHub.Listener {
    private static Reel me; private static final long ROW = -1000;
    static Reel of(String pkg) { return me != null && me.pkg.equals(pkg) ? me : null; }
    static Reel wind(Context c, String pkg, Library.Album a, List<Catalog.Song> l) { cut(); me = new Reel(c.getApplicationContext(), pkg, a, l); me.hub.listen(me); return me; }
    static void cut() { if (me == null) return; me.h.removeCallbacksAndMessages(null); me.hub.forget(me); me = null; }

    private final Context c; private final MediaHub hub; final String pkg; final Library.Album album; private final List<Catalog.Song> songs; final List<Track.Q> card = new ArrayList<>(); private final Handler h = new Handler(Looper.getMainLooper()); private final Runnable look = this::look;
    private int at = -1; private long askedAt; private boolean seen, near, ended;
    private Reel(Context c, String pkg, Library.Album a, List<Catalog.Song> l) { this.c = c; hub = MediaHub.get(c); this.pkg = pkg; album = a; songs = l; for (int i = 0; i < l.size(); i++) card.add(new Track.Q(l.get(i).title, l.get(i).time(), ROW - i)); }
    long row() { return ROW - at; } static boolean row(long id) { return id <= ROW; } boolean ended() { return ended; }

    boolean play(int i) {
        if (i < 0 || i >= songs.size()) return false; MediaController m = hub.of(pkg); if (m == null) return false; at = i; seen = near = ended = false; askedAt = SystemClock.elapsedRealtime(); Diary.add("song " + (i + 1) + " by id " + songs.get(i).id);
        try { m.getTransportControls().playFromMediaId(String.valueOf(songs.get(i).id), null); } catch (RuntimeException e) { return false; } h.removeCallbacks(look); h.postDelayed(look, 400); return true;
    }
    boolean item(long id) { return play((int) (ROW - id)); } void again() { play(ended ? 0 : Math.max(0, at)); }
    void skip(boolean fwd) { if (fwd) { if (at + 1 < songs.size()) play(at + 1); else stop(); } else play(hub.track().position() > 3000 || at <= 0 ? Math.max(0, at) : at - 1); }
    private void stop() { ended = true; Diary.add("end of the tape"); h.removeCallbacks(look); hub.pause(); }

    boolean is(Track t) { if (at < 0 || at >= songs.size()) return false; Catalog.Song s = songs.get(at); return t.mid.equals(String.valueOf(s.id)) || Starter.same(t.title, s.title); }
    @Override public void onTrack(Track was, Track t) { look(); }
    private void look() {
        h.removeCallbacks(look); Track t = hub.track(); long n = SystemClock.elapsedRealtime(); if (ended || at < 0) return; if (!t.pkg.equals(pkg)) { if (t.playing()) cut(); return; }
        if (is(t)) seen = true; else if (!seen) { if (n - askedAt > 12000) cut(); else h.postDelayed(look, 400); return; }
        else if (t.playing()) { if (near) skip(true); else { Diary.add("another song was chosen in the app"); cut(); } return; } // the song ended and the app went its own way, or the owner chose something else there
        long left = t.dur > 0 ? t.dur - t.position() : Long.MAX_VALUE; near = left < 2500;
        if (t.playing()) { if (left <= 350) skip(true); else h.postDelayed(look, Math.max(60, Math.min(left - 300, 5000))); } else if (left <= 1200 && n - hub.pausedAt > 2500) skip(true);
    }
}

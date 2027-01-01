package com.alonmeller.tapephone;

import android.graphics.Bitmap;
import android.media.session.PlaybackState;
import android.os.SystemClock;
import java.util.Collections;
import java.util.List;

/** A snapshot of what is playing. Never changes after it is made. */
public final class Track {
    public static final int STOPPED = 0, PAUSED = 1, PLAYING = 2;
    public static final class Q { public final String title, sub; public final long id; Q(String t, String s, long i) { title = t; sub = s; id = i; } }
    public String pkg = "", title = "", artist = "", album = ""; public Bitmap art; public long dur, pos, posAt; public float speed = 1; public int state = STOPPED; public long actions; public List<Q> queue = Collections.emptyList(); public long queueId = -1; public boolean alive, jump; /** Sound is coming out now; a player that is only loading is not sure. */ public boolean sure; /** The number of the song in the catalogue of its app, where the app tells it. */ public String mid = "";

    private int qk = -1; int qkey() { if (qk == -1) { int h = queue.size(); for (Q q : queue) h = h * 31 + (int) q.id * 7 + q.title.hashCode(); qk = h & 0x7FFFFFFF; } return qk; }
    public boolean empty() { return title.isEmpty() && artist.isEmpty(); }
    public boolean playing() { return state == PLAYING; }
    public long position() { long p = pos; if (state == PLAYING) p += (long) ((SystemClock.elapsedRealtime() - posAt) * (speed == 0 ? 1 : speed)); if (dur > 0 && p > dur) p = dur; return Math.max(0, p); }
    public float fraction() { return dur > 0 ? Math.min(1f, position() / (float) dur) : .25f; }
    /** One tape per album; when the app gives no album, one tape per song. */
    public String tapeKey() { return album.isEmpty() ? artist + "|" + title : album + "|" + (artist.isEmpty() ? "" : pkg); }
    public String songKey() { return pkg + "|" + title + "|" + artist + "|" + album; }
    public boolean can(long a) { return (actions & a) != 0; }
    static boolean isPlaying(PlaybackState s) { if (s == null) return false; int k = s.getState(); return k == PlaybackState.STATE_PLAYING || k == PlaybackState.STATE_BUFFERING || k == PlaybackState.STATE_FAST_FORWARDING || k == PlaybackState.STATE_REWINDING || k == PlaybackState.STATE_SKIPPING_TO_NEXT || k == PlaybackState.STATE_SKIPPING_TO_PREVIOUS || k == PlaybackState.STATE_SKIPPING_TO_QUEUE_ITEM || k == PlaybackState.STATE_CONNECTING; }
}

package com.alonmeller.tapephone;

import android.app.NotificationManager;
import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.AudioManager;
import android.media.MediaDescription;
import android.media.MediaMetadata;
import android.media.browse.MediaBrowser;
import android.media.session.MediaController;
import android.media.session.MediaSession;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.service.media.MediaBrowserService;
import android.view.KeyEvent;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Follows the media sessions of every player on the phone (Spotify, Apple Music, YouTube and the rest) and passes the keys on to
 * whichever one is playing. All of it runs on the main thread.
 */
public final class MediaHub {
    public interface Listener { void onTrack(Track was, Track now); }
    private static MediaHub me; private final Context c; private final MediaSessionManager msm; private final ComponentName cn; private final Handler h = new Handler(Looper.getMainLooper()); private final Store store; private final List<Listener> ls = new CopyOnWriteArrayList<>(); private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Map<MediaSession.Token, Watch> watches = new HashMap<>(); private MediaController cur; private Track track; private boolean on; private Object rawArt; private Bitmap smallArt; private String artFor = "";
    public static synchronized MediaHub get(Context c) { if (me == null) me = new MediaHub(c.getApplicationContext()); return me; }
    private MediaHub(Context c) { this.c = c; store = Store.get(c); msm = (MediaSessionManager) c.getSystemService(Context.MEDIA_SESSION_SERVICE); cn = new ComponentName(c, TapeListener.class); track = store.loadTrack(); }

    private static int full = -1;
    /** Google stops an app that is installed from a file and can ask for notification access. That edition leaves the service out: it knows the
     *  album that was put in, hears whether music sounds and presses media keys like a headset. The full edition sees everything that plays. */
    static boolean full(Context c) { if (full < 0) try { c.getPackageManager().getServiceInfo(new ComponentName(c, TapeListener.class), 0); full = 1; } catch (android.content.pm.PackageManager.NameNotFoundException e) { full = 0; } return full == 1; }
    public static boolean allowed(Context c) { if (!full(c)) return true; NotificationManager n = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE); return n != null && n.isNotificationListenerAccessGranted(new ComponentName(c, TapeListener.class)); }
    public Track track() { return track; } public void listen(Listener l) { if (!ls.contains(l)) ls.add(l); } public void forget(Listener l) { ls.remove(l); } public boolean running() { return on; }

    private final MediaSessionManager.OnActiveSessionsChangedListener changes = this::sessions;
    /** Safe to call again at any time; does nothing until the owner has given access. */
    public void start() { if (!full(c)) { if (ear == null) { ear = new Ear(c, h, this::light); load(); } ear.start(); light(); return; } if (!allowed(c)) { stop(); return; } try { if (!on) { msm.addOnActiveSessionsChangedListener(changes, cn, h); on = true; } sessions(msm.getActiveSessions(cn)); } catch (SecurityException e) { on = false; } }
    /** The open session of one app, playing or not. */
    MediaController of(String pkg) { MediaController r = null; if (on) try { for (MediaController m : msm.getActiveSessions(cn)) if (m.getPackageName().equals(pkg) && (r == null || m.getMetadata() != null)) { r = m; if (m.getMetadata() != null) break; } if (r == null && android.os.Build.VERSION.SDK_INT >= 33 && pkg.equals(msm.getMediaKeyEventSessionPackageName())) { MediaSession.Token t = msm.getMediaKeyEventSession(); if (t != null) r = new MediaController(c, t); } } catch (RuntimeException ignored) { } return r; }
    public void stop() { if (on) { try { msm.removeOnActiveSessionsChangedListener(changes); } catch (RuntimeException ignored) { } } on = false; for (Watch w : watches.values()) w.off(); watches.clear(); cur = null; }

    private final class Watch extends MediaController.Callback {
        final MediaController mc; long since; boolean was;
        Watch(MediaController m) { mc = m; was = Track.isPlaying(m.getPlaybackState()); since = was ? SystemClock.elapsedRealtime() : 0; m.registerCallback(this, h); } void off() { mc.unregisterCallback(this); }
        @Override public void onPlaybackStateChanged(PlaybackState s) { boolean now = Track.isPlaying(s); if (now && !was) since = SystemClock.elapsedRealtime(); was = now; pick(); if (is(mc)) soon(); }
        @Override public void onMetadataChanged(MediaMetadata m) { pick(); if (is(mc)) soon(); } @Override public void onQueueChanged(List<MediaSession.QueueItem> q) { if (is(mc)) soon(); }
        @Override public void onSessionDestroyed() { off(); watches.remove(mc.getSessionToken()); if (is(mc)) { cur = null; pick(); soon(); } }
    }
    private boolean is(MediaController m) { return cur != null && cur.getSessionToken().equals(m.getSessionToken()); }

    private void sessions(List<MediaController> list) {
        if (list == null) list = Collections.emptyList(); Map<MediaSession.Token, Watch> old = new HashMap<>(watches); watches.clear(); Set<String> muted = store.muted();
        store.seen(list);
        for (MediaController m : list) { if (muted.contains(m.getPackageName()) || m.getPackageName().equals(c.getPackageName())) continue; Watch w = old.remove(m.getSessionToken()); watches.put(m.getSessionToken(), w != null ? w : new Watch(m)); } for (Watch w : old.values()) w.off();
        if (cur != null && !watches.containsKey(cur.getSessionToken())) cur = null; pick(); soon();
    }
    /** Assistants, calls and half-started players also open sessions; only one that names what it plays gets the deck. */
    private static boolean named(MediaController m) { MediaMetadata d = m.getMetadata(); return d != null && !(s(d.getText(MediaMetadata.METADATA_KEY_TITLE)) + s(d.getText(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)) + s(d.getDescription().getTitle())).isEmpty(); }
    /** The app that started playing last wins; a paused app keeps the deck until another one plays. */
    private void pick() {
        Watch best = null; for (Watch w : watches.values()) if (w.was && named(w.mc) && (best == null || w.since > best.since)) best = w; if (best == null && cur == null) for (Watch w : watches.values()) if (named(w.mc) && (best == null || w.mc.getPackageName().equals(track.pkg))) best = w;
        if (best != null && !is(best.mc)) { cur = best.mc; Tie.meet(c, cur.getPackageName()); soon(); }
    }
    private boolean queued; private final Runnable read = () -> { queued = false; refresh(); };
    private void soon() { if (!queued) { queued = true; h.postDelayed(read, 70); } }

    private static String s(CharSequence v) { return v == null ? "" : v.toString().trim(); } private static String first(String... v) { for (String x : v) if (!x.isEmpty()) return x; return ""; }
    private void refresh() {
        Track was = track, t = new Track(); if (cur == null) { t.pkg = was.pkg; t.title = was.title; t.artist = was.artist; t.album = was.album; t.art = was.art; t.dur = was.dur; t.pos = was.position(); t.posAt = SystemClock.elapsedRealtime(); publish(was, t); return; }
        MediaMetadata m = cur.getMetadata(); PlaybackState ps = cur.getPlaybackState(); t.pkg = cur.getPackageName(); t.alive = true; Object art = null;
        if (m != null) { MediaDescription d = m.getDescription(); t.title = first(s(m.getText(MediaMetadata.METADATA_KEY_TITLE)), s(m.getText(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)), s(d.getTitle())); t.artist = first(s(m.getText(MediaMetadata.METADATA_KEY_ARTIST)), s(m.getText(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)), s(m.getText(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)), s(d.getSubtitle())); t.album = s(m.getText(MediaMetadata.METADATA_KEY_ALBUM)); t.dur = Math.max(0, m.getLong(MediaMetadata.METADATA_KEY_DURATION)); t.mid = first(s(m.getText(MediaMetadata.METADATA_KEY_MEDIA_ID)), s(d.getMediaId()));
            Bitmap b = m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART); if (b == null) b = m.getBitmap(MediaMetadata.METADATA_KEY_ART); if (b == null) b = m.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON); if (b == null) b = d.getIconBitmap(); art = b; if (art == null) art = first(s(m.getString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI)), s(m.getString(MediaMetadata.METADATA_KEY_ART_URI)), d.getIconUri() == null ? "" : d.getIconUri().toString()); }
        if (ps != null) { t.actions = ps.getActions(); t.speed = ps.getPlaybackSpeed(); t.pos = Math.max(0, ps.getPosition()); t.posAt = ps.getLastPositionUpdateTime() > 0 ? ps.getLastPositionUpdateTime() : SystemClock.elapsedRealtime(); t.queueId = ps.getActiveQueueItemId(); int k = ps.getState(); t.sure = k == PlaybackState.STATE_PLAYING; t.state = Track.isPlaying(ps) ? Track.PLAYING : k == PlaybackState.STATE_PAUSED ? Track.PAUSED : t.title.isEmpty() ? Track.STOPPED : Track.PAUSED; }
        if (t.title.isEmpty() && t.artist.isEmpty() && !was.empty() && was.pkg.equals(t.pkg)) { t.title = was.title; t.artist = was.artist; t.album = was.album; t.dur = was.dur; t.mid = was.mid; art = was.art; }
        Reel reel = Reel.of(t.pkg); if (reel != null) { t.queue = reel.card; t.queueId = reel.row(); } else {
        List<MediaSession.QueueItem> q = null; try { q = cur.getQueue(); } catch (RuntimeException ignored) { } if (q != null && !q.isEmpty()) { List<Track.Q> r = new ArrayList<>(); for (MediaSession.QueueItem i : q) { MediaDescription d = i.getDescription(); String a = s(d.getTitle()); if (a.isEmpty()) continue; r.add(new Track.Q(a, s(d.getSubtitle()), i.getQueueId())); if (r.size() >= 200) break; } t.queue = r; } }
        int j = store.jump(); t.jump = j == 1 || (j == 0 && (Apps.talk(t.pkg) || (t.actions != 0 && !t.can(PlaybackState.ACTION_SKIP_TO_NEXT) && !t.can(PlaybackState.ACTION_SKIP_TO_PREVIOUS) && t.can(PlaybackState.ACTION_SEEK_TO))));
        String key = t.songKey(); if (art instanceof Bitmap) { if (art != rawArt || !key.equals(artFor)) { smallArt = small((Bitmap) art); rawArt = art; } t.art = smallArt; } else { boolean same = key.equals(was.songKey()); t.art = same ? was.art : null; if (!same && art instanceof String && !((String) art).isEmpty()) fetch((String) art, key); rawArt = null; } artFor = key; publish(was, t);
    }
    /** Players report their position again and again; only something that can be seen is passed on. */
    private static boolean same(Track a, Track b) { return a.state == b.state && a.sure == b.sure && a.alive == b.alive && a.jump == b.jump && a.art == b.art && a.dur == b.dur && a.queueId == b.queueId && a.qkey() == b.qkey() && a.songKey().equals(b.songKey()) && a.mid.equals(b.mid) && Math.abs(a.position() - b.position()) < 1500; }
    private void publish(Track was, Track t) { if (same(was, t)) { t.queue = was.queue; track = t; return; } if (was.qkey() == t.qkey()) t.queue = was.queue; track = t; boolean song = !t.songKey().equals(was.songKey()), art = t.art != was.art; if (!t.empty() && (song || t.state != was.state)) store.saveTrack(t); if (song && t.alive && !t.title.equals(t.album) && (ear == null || in != null || !ear.title.isEmpty())) { store.remember(t); if (t.playing()) Library.get(c).heard(t); } if (art || song) { final Bitmap b = t.art; io.execute(() -> store.saveArt(b)); } for (Listener l : ls) l.onTrack(was, t); }
    private static Bitmap small(Bitmap b) { try { Bitmap s = b.getConfig() == Bitmap.Config.HARDWARE || b.getConfig() == null ? b.copy(Bitmap.Config.ARGB_8888, false) : b; int n = Math.max(s.getWidth(), s.getHeight()); if (n > 560) { float k = 560f / n; return Bitmap.createScaledBitmap(s, Math.max(1, Math.round(s.getWidth() * k)), Math.max(1, Math.round(s.getHeight() * k)), true); } return s.copy(Bitmap.Config.ARGB_8888, false); } catch (Throwable e) { return null; } }
    private void fetch(String uri, String key) { Uri u = Uri.parse(uri); String k = u.getScheme(); if (!ContentResolver.SCHEME_CONTENT.equals(k) && !ContentResolver.SCHEME_ANDROID_RESOURCE.equals(k) && !ContentResolver.SCHEME_FILE.equals(k)) return; io.execute(() -> { Bitmap b = null; try (InputStream in = c.getContentResolver().openInputStream(u)) { b = BitmapFactory.decodeStream(in); } catch (Throwable ignored) { } final Bitmap s = b == null ? null : small(b); if (s != null) h.post(() -> { if (track.songKey().equals(key) && track.art == null) { Track was = track, t = clone(was); t.art = s; publish(was, t); } }); }); }
    private static Track clone(Track o) { Track t = new Track(); t.pkg = o.pkg; t.title = o.title; t.artist = o.artist; t.album = o.album; t.art = o.art; t.dur = o.dur; t.pos = o.pos; t.posAt = o.posAt; t.speed = o.speed; t.state = o.state; t.actions = o.actions; t.queue = o.queue; t.queueId = o.queueId; t.alive = o.alive; t.sure = o.sure; t.jump = o.jump; t.mid = o.mid; return t; }

    // ---- the edition without access -------------------------------------------------
    private Ear ear; private Library.Album in; private String inPkg = ""; private Bitmap inArt; private List<Track.Q> inSongs = Collections.emptyList(); private long inDur, inPos, inFrom, inAt, hope;
    private static final int KEY_PLAY = KeyEvent.KEYCODE_MEDIA_PLAY, KEY_PAUSE = KeyEvent.KEYCODE_MEDIA_PAUSE, KEY_NEXT = KeyEvent.KEYCODE_MEDIA_NEXT, KEY_BACK = KeyEvent.KEYCODE_MEDIA_PREVIOUS;
    /** When the music that sounds now began. */
    private long heardAt; private boolean deaf;
    /** True when somebody is likely to answer the play key. */
    boolean answers() { return ear == null ? track.alive : ear.sound || (!deaf && heardAt > 0 && SystemClock.elapsedRealtime() - heardAt < 1200000); }
    /** The play key was pressed and nothing happened. */
    void silent() { if (ear != null && !ear.sound) deaf = true; }
    long soundSince() { return ear != null && ear.sound ? ear.since : 0; }
    private Library.Album last; private String lastPkg = "";
    /** The album that was put into the player last, and the app it was asked from. */
    Library.Album inside() { if (!full(c)) return in; if (last == null) try { String s = store.p.getString("last", ""); if (!s.isEmpty()) { org.json.JSONObject o = new org.json.JSONObject(s); last = Library.Album.of(o.getJSONObject("album")); lastPkg = o.optString("pkg"); } } catch (org.json.JSONException ignored) { } return last; }
    String insidePkg() { return full(c) ? (inside() == null ? "" : lastPkg) : inPkg; }
    private void load() { try { String s = store.p.getString("in", ""); if (s.isEmpty()) return; org.json.JSONObject o = new org.json.JSONObject(s); in = Library.Album.of(o.getJSONObject("album")); inPkg = o.optString("pkg"); inDur = o.optLong("dur"); inPos = o.optLong("pos"); songs(o.optJSONArray("songs")); final Library.Album a = in; if (track.art != null && Starter.same(track.album, a.title)) inArt = track.art; else Covers.get(c).want(a, b -> { if (in == a && b != null) { inArt = small(b); light(); } }); } catch (org.json.JSONException e) { in = null; } }
    private void songs(org.json.JSONArray a) { List<Track.Q> r = new ArrayList<>(); if (a != null) for (int i = 0; i < a.length(); i++) { String[] q = a.optString(i).split("\n", 2); r.add(new Track.Q(q[0], q.length > 1 ? q[1] : "", -1)); } inSongs = r; }
    private void keep() { if (in == null) { store.p.edit().remove("in").apply(); return; } try { org.json.JSONArray a = new org.json.JSONArray(); for (Track.Q q : inSongs) a.put(q.title + "\n" + q.sub); store.p.edit().putString("in", new org.json.JSONObject().put("album", in.json()).put("pkg", inPkg).put("dur", inDur).put("pos", played()).put("songs", a).toString()).apply(); } catch (org.json.JSONException ignored) { } }
    /** How long this cassette has been playing since it was put in. */
    private long played() { return inPos + (inFrom > 0 ? SystemClock.elapsedRealtime() - inFrom : 0); }
    /** A cassette goes into the player. */
    void insert(Library.Album a, String pkg, Bitmap art) {
        if (full(c)) { last = a; lastPkg = pkg == null ? "" : pkg; try { store.p.edit().putString("last", new org.json.JSONObject().put("album", a.json()).put("pkg", lastPkg).toString()).apply(); } catch (org.json.JSONException ignored) { } return; } if (ear == null) start(); if (ear.sound) pause(); in = a; inPkg = pkg == null ? "" : pkg; inArt = art == null ? null : small(art); inSongs = Collections.emptyList(); inDur = a.tracks > 0 ? a.tracks * 225000L : 2400000; inPos = 0; inFrom = 0; hope = 0; inAt = SystemClock.elapsedRealtime(); keep(); light();
        Catalog.songs(c, a, l -> { if (in != a || l.isEmpty()) return; List<Track.Q> r = new ArrayList<>(); long d = 0; for (Catalog.Song s : l) { r.add(new Track.Q(s.title, s.time(), -1)); d += s.ms; } inSongs = r; if (d > 60000) inDur = d; keep(); light(); });
    }
    /** Spotify tells its remote what it plays. Who has access sees it anyway. */
    void told(String pkg, String title, String artist, String album, long dur, long pos, boolean on) { if (ear != null) ear.told(pkg, title, artist, album, dur, pos, on); }
    private final Runnable lost = this::light;
    private void light() {
        if (ear == null) return; long n = SystemClock.elapsedRealtime(); Track was = track, t = new Track(); boolean told = !ear.title.isEmpty() && ear.saidAt > inAt && (ear.says || (in == null && !ear.sound)), on = ear.sound || n < hope; h.removeCallbacks(lost); if (!ear.sound && n < hope) h.postDelayed(lost, hope - n + 20); if (ear.sound) { heardAt = n; deaf = false; } t.sure = ear.sound; t.queueId = -2;
        if (on && inFrom == 0 && in != null) inFrom = n; else if (!on && inFrom > 0) { inPos += n - inFrom; inFrom = 0; keep(); }
        if (told) { t.pkg = ear.pkg.isEmpty() ? inPkg : ear.pkg; t.title = ear.title; t.artist = ear.artist; t.album = ear.album; t.dur = ear.dur; t.pos = ear.pos; t.posAt = ear.posAt; t.art = in != null && Starter.same(ear.album, in.title) ? inArt : null; t.alive = true; if (in != null && Starter.same(ear.album, in.title)) { t.queue = inSongs; t.queueId = -1; } }
        else if (in != null) { t.pkg = inPkg; t.title = t.album = in.title; t.artist = in.artist; t.art = inArt; t.dur = inDur; t.pos = Math.min(inDur, played()); t.posAt = n; t.queue = inSongs; t.alive = true; }
        else if (on) { t.title = c.getString(R.string.playing_now); t.pkg = was.pkg; t.alive = true; t.posAt = n; }
        t.state = on ? Track.PLAYING : t.alive ? Track.PAUSED : Track.STOPPED; publish(was, t);
    }

    // ---- keys ------------------------------------------------------------------
    private MediaController.TransportControls tc() { return cur == null ? null : cur.getTransportControls(); } private Reel reel() { return cur == null ? null : Reel.of(cur.getPackageName()); } /** When our own pause key was pressed. */ long pausedAt;
    /** Apple Music takes the keys of a headset from everybody, and other orders only from whom it trusts. */
    private boolean press(int k) { if (cur == null || !cur.getPackageName().equals(Apps.APPLE)) return false; long n = SystemClock.uptimeMillis(); try { boolean a = cur.dispatchMediaButtonEvent(new KeyEvent(n, n, KeyEvent.ACTION_DOWN, k, 0)); return cur.dispatchMediaButtonEvent(new KeyEvent(n, n, KeyEvent.ACTION_UP, k, 0)) && a; } catch (RuntimeException e) { return false; } }
    public void play() { if (ear != null) { hope = SystemClock.elapsedRealtime() + 2600; ear.key(KEY_PLAY); light(); return; } MediaController.TransportControls t = tc(); Reel r = reel(); if (r != null && r.ended()) r.again(); else if (press(KEY_PLAY)) return; else if (t != null) t.play(); else resume(); } public void pause() { pausedAt = SystemClock.elapsedRealtime(); if (ear != null) { hope = 0; ear.key(KEY_PAUSE); ear.hush(); light(); return; } MediaController.TransportControls t = tc(); if (press(KEY_PAUSE)) return; if (t != null) t.pause(); } public void toggle() { if (track.playing()) pause(); else play(); }
    public void skip(boolean fwd) { if (ear != null) { ear.key(fwd ? KEY_NEXT : KEY_BACK); return; } MediaController.TransportControls t = tc(); if (t == null) return; Reel r = reel(); if (track.jump) jump(fwd ? 15000 : -15000); else if (r != null) r.skip(fwd); else if (press(fwd ? KEY_NEXT : KEY_BACK)) return; else if (fwd) t.skipToNext(); else t.skipToPrevious(); }
    public void jump(long ms) { MediaController.TransportControls t = tc(); if (t == null) return; if (track.can(PlaybackState.ACTION_SEEK_TO) || track.actions == 0) { long p = Math.max(0, track.position() + ms); if (track.dur > 0) p = Math.min(p, Math.max(0, track.dur - 500)); t.seekTo(p); } else if (ms > 0) t.fastForward(); else t.rewind(); }
    public void seek(float f) { MediaController.TransportControls t = tc(); if (t != null && track.dur > 0) { long p = (long) (track.dur * Math.max(0, Math.min(1, f))); t.seekTo(p); Track was = track, n = clone(was); n.pos = p; n.posAt = SystemClock.elapsedRealtime(); publish(was, n); } }
    public void playItem(long id) { if (Reel.row(id)) { Reel r = reel(); if (r != null) r.item(id); return; } MediaController.TransportControls t = tc(); if (t != null) t.skipToQueueItem(id); }

    /** Nobody is playing: ask the last app to go on from where it stopped. */
    public void resume() {
        String pkg = track.pkg; if (Tie.hold(c, pkg)) Tie.loose(pkg, 15000); if (!pkg.isEmpty()) { List<ResolveInfo> r = c.getPackageManager().queryIntentServices(new Intent(MediaBrowserService.SERVICE_INTERFACE).setPackage(pkg), 0); if (!r.isEmpty()) { Bundle b = new Bundle(); b.putBoolean(MediaBrowserService.BrowserRoot.EXTRA_RECENT, true); final MediaBrowser[] mb = new MediaBrowser[1]; try { mb[0] = new MediaBrowser(c, new ComponentName(pkg, r.get(0).serviceInfo.name), new MediaBrowser.ConnectionCallback() {
            @Override public void onConnected() { try { new MediaController(c, mb[0].getSessionToken()).getTransportControls().play(); } catch (RuntimeException e) { key(); } h.postDelayed(() -> { try { mb[0].disconnect(); } catch (RuntimeException ignored) { } }, 6000); } @Override public void onConnectionFailed() { key(); } @Override public void onConnectionSuspended() { } }, b); mb[0].connect(); return; } catch (RuntimeException ignored) { } } }
        key();
    }
    private void key() { AudioManager a = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE); long n = SystemClock.uptimeMillis(); a.dispatchMediaKeyEvent(new KeyEvent(n, n, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PLAY, 0)); a.dispatchMediaKeyEvent(new KeyEvent(n, n, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PLAY, 0)); }
}

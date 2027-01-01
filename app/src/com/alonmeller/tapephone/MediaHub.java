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

    public static boolean allowed(Context c) { NotificationManager n = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE); return n != null && n.isNotificationListenerAccessGranted(new ComponentName(c, TapeListener.class)); }
    public Track track() { return track; } public void listen(Listener l) { if (!ls.contains(l)) ls.add(l); } public void forget(Listener l) { ls.remove(l); } public boolean running() { return on; }

    private final MediaSessionManager.OnActiveSessionsChangedListener changes = this::sessions;
    /** Safe to call again at any time; does nothing until the owner has given access. */
    public void start() { if (!allowed(c)) { stop(); return; } try { if (!on) { msm.addOnActiveSessionsChangedListener(changes, cn, h); on = true; } sessions(msm.getActiveSessions(cn)); } catch (SecurityException e) { on = false; } }
    /** The open session of one app, playing or not. */
    MediaController of(String pkg) { MediaController r = null; if (on) try { for (MediaController m : msm.getActiveSessions(cn)) if (m.getPackageName().equals(pkg) && (r == null || m.getMetadata() != null)) { r = m; if (m.getMetadata() != null) break; } } catch (SecurityException ignored) { } return r; }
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
        if (best != null && !is(best.mc)) { cur = best.mc; soon(); }
    }
    private boolean queued; private final Runnable read = () -> { queued = false; refresh(); };
    private void soon() { if (!queued) { queued = true; h.postDelayed(read, 70); } }

    private static String s(CharSequence v) { return v == null ? "" : v.toString().trim(); } private static String first(String... v) { for (String x : v) if (!x.isEmpty()) return x; return ""; }
    private void refresh() {
        Track was = track, t = new Track(); if (cur == null) { t.pkg = was.pkg; t.title = was.title; t.artist = was.artist; t.album = was.album; t.art = was.art; t.dur = was.dur; t.pos = was.position(); t.posAt = SystemClock.elapsedRealtime(); publish(was, t); return; }
        MediaMetadata m = cur.getMetadata(); PlaybackState ps = cur.getPlaybackState(); t.pkg = cur.getPackageName(); t.alive = true; Object art = null;
        if (m != null) { MediaDescription d = m.getDescription(); t.title = first(s(m.getText(MediaMetadata.METADATA_KEY_TITLE)), s(m.getText(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)), s(d.getTitle())); t.artist = first(s(m.getText(MediaMetadata.METADATA_KEY_ARTIST)), s(m.getText(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)), s(m.getText(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)), s(d.getSubtitle())); t.album = s(m.getText(MediaMetadata.METADATA_KEY_ALBUM)); t.dur = Math.max(0, m.getLong(MediaMetadata.METADATA_KEY_DURATION));
            Bitmap b = m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART); if (b == null) b = m.getBitmap(MediaMetadata.METADATA_KEY_ART); if (b == null) b = m.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON); if (b == null) b = d.getIconBitmap(); art = b; if (art == null) art = first(s(m.getString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI)), s(m.getString(MediaMetadata.METADATA_KEY_ART_URI)), d.getIconUri() == null ? "" : d.getIconUri().toString()); }
        if (ps != null) { t.actions = ps.getActions(); t.speed = ps.getPlaybackSpeed(); t.pos = Math.max(0, ps.getPosition()); t.posAt = ps.getLastPositionUpdateTime() > 0 ? ps.getLastPositionUpdateTime() : SystemClock.elapsedRealtime(); t.queueId = ps.getActiveQueueItemId(); int k = ps.getState(); t.state = Track.isPlaying(ps) ? Track.PLAYING : k == PlaybackState.STATE_PAUSED ? Track.PAUSED : t.title.isEmpty() ? Track.STOPPED : Track.PAUSED; }
        if (t.title.isEmpty() && t.artist.isEmpty() && !was.empty() && was.pkg.equals(t.pkg)) { t.title = was.title; t.artist = was.artist; t.album = was.album; t.dur = was.dur; art = was.art; }
        List<MediaSession.QueueItem> q = null; try { q = cur.getQueue(); } catch (RuntimeException ignored) { } if (q != null && !q.isEmpty()) { List<Track.Q> r = new ArrayList<>(); for (MediaSession.QueueItem i : q) { MediaDescription d = i.getDescription(); String a = s(d.getTitle()); if (a.isEmpty()) continue; r.add(new Track.Q(a, s(d.getSubtitle()), i.getQueueId())); if (r.size() >= 200) break; } t.queue = r; }
        int j = store.jump(); t.jump = j == 1 || (j == 0 && (Apps.talk(t.pkg) || (t.actions != 0 && !t.can(PlaybackState.ACTION_SKIP_TO_NEXT) && !t.can(PlaybackState.ACTION_SKIP_TO_PREVIOUS) && t.can(PlaybackState.ACTION_SEEK_TO))));
        String key = t.songKey(); if (art instanceof Bitmap) { if (art != rawArt || !key.equals(artFor)) { smallArt = small((Bitmap) art); rawArt = art; } t.art = smallArt; } else { boolean same = key.equals(was.songKey()); t.art = same ? was.art : null; if (!same && art instanceof String && !((String) art).isEmpty()) fetch((String) art, key); rawArt = null; } artFor = key; publish(was, t);
    }
    /** Players report their position again and again; only something that can be seen is passed on. */
    private static boolean same(Track a, Track b) { return a.state == b.state && a.alive == b.alive && a.jump == b.jump && a.art == b.art && a.dur == b.dur && a.queueId == b.queueId && a.qkey() == b.qkey() && a.songKey().equals(b.songKey()) && Math.abs(a.position() - b.position()) < 1500; }
    private void publish(Track was, Track t) { if (same(was, t)) { t.queue = was.queue; track = t; return; } if (was.qkey() == t.qkey()) t.queue = was.queue; track = t; boolean song = !t.songKey().equals(was.songKey()), art = t.art != was.art; if (!t.empty() && (song || t.state != was.state)) store.saveTrack(t); if (song && t.alive) { store.remember(t); if (t.playing()) Library.get(c).heard(t); } if (art || song) { final Bitmap b = t.art; io.execute(() -> store.saveArt(b)); } for (Listener l : ls) l.onTrack(was, t); }
    private static Bitmap small(Bitmap b) { try { Bitmap s = b.getConfig() == Bitmap.Config.HARDWARE || b.getConfig() == null ? b.copy(Bitmap.Config.ARGB_8888, false) : b; int n = Math.max(s.getWidth(), s.getHeight()); if (n > 560) { float k = 560f / n; return Bitmap.createScaledBitmap(s, Math.max(1, Math.round(s.getWidth() * k)), Math.max(1, Math.round(s.getHeight() * k)), true); } return s.copy(Bitmap.Config.ARGB_8888, false); } catch (Throwable e) { return null; } }
    private void fetch(String uri, String key) { Uri u = Uri.parse(uri); String k = u.getScheme(); if (!ContentResolver.SCHEME_CONTENT.equals(k) && !ContentResolver.SCHEME_ANDROID_RESOURCE.equals(k) && !ContentResolver.SCHEME_FILE.equals(k)) return; io.execute(() -> { Bitmap b = null; try (InputStream in = c.getContentResolver().openInputStream(u)) { b = BitmapFactory.decodeStream(in); } catch (Throwable ignored) { } final Bitmap s = b == null ? null : small(b); if (s != null) h.post(() -> { if (track.songKey().equals(key) && track.art == null) { Track was = track, t = clone(was); t.art = s; publish(was, t); } }); }); }
    private static Track clone(Track o) { Track t = new Track(); t.pkg = o.pkg; t.title = o.title; t.artist = o.artist; t.album = o.album; t.art = o.art; t.dur = o.dur; t.pos = o.pos; t.posAt = o.posAt; t.speed = o.speed; t.state = o.state; t.actions = o.actions; t.queue = o.queue; t.queueId = o.queueId; t.alive = o.alive; t.jump = o.jump; return t; }

    // ---- keys ------------------------------------------------------------------
    private MediaController.TransportControls tc() { return cur == null ? null : cur.getTransportControls(); }
    public void play() { MediaController.TransportControls t = tc(); if (t != null) t.play(); else resume(); } public void pause() { MediaController.TransportControls t = tc(); if (t != null) t.pause(); } public void toggle() { if (track.playing()) pause(); else play(); }
    public void skip(boolean fwd) { MediaController.TransportControls t = tc(); if (t == null) return; if (track.jump) jump(fwd ? 15000 : -15000); else if (fwd) t.skipToNext(); else t.skipToPrevious(); }
    public void jump(long ms) { MediaController.TransportControls t = tc(); if (t == null) return; if (track.can(PlaybackState.ACTION_SEEK_TO) || track.actions == 0) { long p = Math.max(0, track.position() + ms); if (track.dur > 0) p = Math.min(p, Math.max(0, track.dur - 500)); t.seekTo(p); } else if (ms > 0) t.fastForward(); else t.rewind(); }
    public void seek(float f) { MediaController.TransportControls t = tc(); if (t != null && track.dur > 0) { long p = (long) (track.dur * Math.max(0, Math.min(1, f))); t.seekTo(p); Track was = track, n = clone(was); n.pos = p; n.posAt = SystemClock.elapsedRealtime(); publish(was, n); } }
    public void playItem(long id) { MediaController.TransportControls t = tc(); if (t != null) t.skipToQueueItem(id); }

    /** Nobody is playing: ask the last app to go on from where it stopped. */
    public void resume() {
        String pkg = track.pkg; if (!pkg.isEmpty()) { List<ResolveInfo> r = c.getPackageManager().queryIntentServices(new Intent(MediaBrowserService.SERVICE_INTERFACE).setPackage(pkg), 0); if (!r.isEmpty()) { Bundle b = new Bundle(); b.putBoolean(MediaBrowserService.BrowserRoot.EXTRA_RECENT, true); final MediaBrowser[] mb = new MediaBrowser[1]; try { mb[0] = new MediaBrowser(c, new ComponentName(pkg, r.get(0).serviceInfo.name), new MediaBrowser.ConnectionCallback() {
            @Override public void onConnected() { try { new MediaController(c, mb[0].getSessionToken()).getTransportControls().play(); } catch (RuntimeException e) { key(); } h.postDelayed(() -> { try { mb[0].disconnect(); } catch (RuntimeException ignored) { } }, 6000); } @Override public void onConnectionFailed() { key(); } @Override public void onConnectionSuspended() { } }, b); mb[0].connect(); return; } catch (RuntimeException ignored) { } } }
        key();
    }
    private void key() { AudioManager a = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE); long n = SystemClock.uptimeMillis(); a.dispatchMediaKeyEvent(new KeyEvent(n, n, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PLAY, 0)); a.dispatchMediaKeyEvent(new KeyEvent(n, n, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PLAY, 0)); }
}

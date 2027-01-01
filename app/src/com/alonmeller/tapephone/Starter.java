package com.alonmeller.tapephone;

import android.app.SearchManager;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.media.browse.MediaBrowser;
import android.media.session.MediaController;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.MediaStore;
import android.service.media.MediaBrowserService;
import android.util.Log;
import java.util.List;

/**
 * Starts an album in the music app the owner uses, and tells when it is really playing. First it asks quietly, through the app's
 * media session. An app that does not answer is opened on the album; when its music starts, the player comes back to the front.
 */
final class Starter implements MediaHub.Listener {
    /** ASKING: nothing to see yet. NEEDED: the music app has to be opened. OPEN: it is open and waits for a touch. PLAYING: the album plays. */
    static final int ASKING = 0, NEEDED = 1, OPEN = 2, PLAYING = 3, FAILED = 4;
    interface Note { void starter(int state, String pkg); }
    private static Starter now; static Starter current() { return now; }
    static Starter play(Context c, Library.Album a, String pkg, Note n) { if (now != null) now.stop(); now = new Starter(c.getApplicationContext(), a, pkg, n); now.begin(); return now; }

    private final Context c; final Library.Album album; final String pkg; private Note note; private final MediaHub hub; private final Handler h = new Handler(Looper.getMainLooper()); private final String before; private final boolean wasPlaying; int state = ASKING; private MediaBrowser wire; private long askedAt, openedAt; private int asks; private boolean over;
    private Starter(Context c, Library.Album a, String pkg, Note n) { this.c = c; album = a; this.pkg = pkg; note = n; hub = MediaHub.get(c); Track t = hub.track(); before = t.songKey(); wasPlaying = t.playing(); }
    void note(Note n) { note = n; } void stop() { over = true; h.removeCallbacksAndMessages(null); hub.forget(this); drop(); if (now == this) now = null; }
    private void drop() { if (wire != null) { try { wire.disconnect(); } catch (RuntimeException ignored) { } wire = null; } }
    private void to(int s) { state = s; if (note != null) note.starter(s, pkg); }
    String words() { return album.title + (album.artist.isEmpty() ? "" : " " + album.artist); }
    Bundle details() { Bundle b = new Bundle(); b.putString(MediaStore.EXTRA_MEDIA_FOCUS, MediaStore.Audio.Albums.ENTRY_CONTENT_TYPE); b.putString(MediaStore.EXTRA_MEDIA_ALBUM, album.title); b.putString(MediaStore.EXTRA_MEDIA_ARTIST, album.artist); b.putString(SearchManager.QUERY, words()); return b; }

    // ---- quietly --------------------------------------------------------------------
    private void begin() {
        hub.listen(this); if (!hub.running()) hub.start(); if (!hub.running() || pkg.equals(Apps.SPOTIFY) || pkg.equals(Apps.YOUTUBE)) { h.postDelayed(this::loud, 60); return; } // these two ignore requests from other apps
        MediaController m = hub.of(pkg); if (m != null) { ask(m); h.postDelayed(this::again, 1700); h.postDelayed(this::loud, 3900); } else { wake(); h.postDelayed(this::loud, 5200); }
    }
    private void ask(MediaController m) {
        askedAt = SystemClock.elapsedRealtime(); asks++; try { MediaController.TransportControls t = m.getTransportControls(); if (pkg.equals(Apps.APPLE) && album.id != 0 && asks % 2 == 1) t.playFromMediaId(String.valueOf(album.id), null); else t.playFromSearch(words(), details()); } catch (RuntimeException e) { Log.w("Tapephone", "ask", e); }
    }
    private void again() { if (over || state != ASKING || done(hub.track())) return; MediaController m = hub.of(pkg); if (m != null) ask(m); }
    /** The app is asleep: connecting to its music service opens its session, even when it turns the connection down. */
    private void wake() {
        List<ResolveInfo> r = c.getPackageManager().queryIntentServices(new Intent(MediaBrowserService.SERVICE_INTERFACE).setPackage(pkg), 0); if (r.isEmpty()) { h.postDelayed(this::loud, 60); return; }
        try { wire = new MediaBrowser(c, new ComponentName(pkg, r.get(0).serviceInfo.name), new MediaBrowser.ConnectionCallback() { @Override public void onConnected() { if (over || state != ASKING || wire == null) return; try { ask(new MediaController(c, wire.getSessionToken())); h.postDelayed(Starter.this::again, 1700); } catch (RuntimeException e) { look(0); } } @Override public void onConnectionFailed() { look(0); } @Override public void onConnectionSuspended() { } }, null); wire.connect(); } catch (RuntimeException e) { wire = null; look(0); }
    }
    private void look(int k) { if (over || state != ASKING) return; MediaController m = hub.of(pkg); if (m != null) { ask(m); h.postDelayed(this::again, 1700); } else if (k < 8) h.postDelayed(() -> look(k + 1), 250); else loud(); }

    // ---- with the app open -------------------------------------------------------------
    private void loud() { if (over || state != ASKING) return; if (done(hub.track())) { hit(); return; } h.removeCallbacksAndMessages(null); to(NEEDED); }
    /** Opens the music app on the album. Call it from a screen that is in front. */
    void open(Context from) {
        if (over) return; openedAt = SystemClock.elapsedRealtime(); boolean ok = false; for (Intent i : ways()) { try { from.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); ok = true; break; } catch (ActivityNotFoundException | SecurityException ignored) { } } if (!ok) { to(FAILED); stop(); return; } to(OPEN);
        if (pkg.equals(Apps.APPLE)) { h.postDelayed(this::nudge, 1800); h.postDelayed(this::nudge, 4200); } h.postDelayed(() -> { if (!over) stop(); }, 180000);
    }
    private void nudge() { if (over || state != OPEN || done(hub.track())) return; if (!hub.running()) return; MediaController m = hub.of(pkg); if (m != null) { asks = 0; ask(m); } }
    private Intent[] ways() {
        Intent name = Apps.byName().setPackage(pkg).addCategory(Intent.CATEGORY_DEFAULT).putExtras(details()), app = c.getPackageManager().getLaunchIntentForPackage(pkg); if (app == null) app = name; String q = Uri.encode(words());
        switch (pkg) {
            case Apps.APPLE: return album.id != 0 ? new Intent[]{new Intent(Intent.ACTION_VIEW, Uri.parse("https://music.apple.com/il/album/" + album.id)).setPackage(pkg), name, app} : new Intent[]{name, app};
            case Apps.SPOTIFY: return new Intent[]{new Intent(Intent.ACTION_VIEW, Uri.parse("spotify:search:" + q)).setPackage(pkg), name, app};
            case Apps.YTM: return new Intent[]{name, new Intent(Intent.ACTION_VIEW, Uri.parse("https://music.youtube.com/search?q=" + q)).setPackage(pkg), app};
            case Apps.YOUTUBE: return new Intent[]{new Intent(Intent.ACTION_SEARCH).setPackage(pkg).putExtra(SearchManager.QUERY, words()), new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=" + q)).setPackage(pkg), app};
            default: return new Intent[]{name, app};
        }
    }

    // ---- is it playing? --------------------------------------------------------------------
    static boolean same(String a, String b) { String x = Library.norm(Catalog.clean(a)), y = Library.norm(Catalog.clean(b)); return !x.isEmpty() && !y.isEmpty() && (x.equals(y) || (Math.min(x.length(), y.length()) > 3 && (x.startsWith(y) || y.startsWith(x)))); }
    boolean matches(Track t) { return t.pkg.equals(pkg) && same(t.album, album.title); }
    /** The right album plays, or something new has started since we asked. */
    private boolean done(Track t) { if (!t.playing() || !t.pkg.equals(pkg)) return false; if (askedAt == 0 && openedAt == 0) return false; return matches(t) ? !(wasPlaying && before.equals(t.songKey()) && SystemClock.elapsedRealtime() - Math.max(askedAt, openedAt) < 900) : !t.songKey().equals(before); }
    @Override public void onTrack(Track was, Track t) { if (!over && state != PLAYING && done(t)) hit(); }
    private void hit() { boolean away = state == OPEN; to(PLAYING); if (away && SystemClock.elapsedRealtime() - openedAt < 150000) FullActivity.front(c); h.removeCallbacksAndMessages(null); hub.forget(this); h.postDelayed(this::stop, 4000); }
}

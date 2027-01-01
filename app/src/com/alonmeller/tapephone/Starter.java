package com.alonmeller.tapephone;

import android.app.SearchManager;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.media.session.MediaController;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.MediaStore;
import android.util.Log;
import android.view.KeyEvent;
import java.util.ArrayList;
import java.util.List;

/**
 * Starts an album in the music app the owner uses, and tells when it is really playing. First quietly: a line to the app's service wakes it, and its media
 * session is asked for the album by number, for the first song by number, and by name. An app that does not answer has to be opened: behind the Walkman
 * where the owner allowed that, else in view.
 */
final class Starter implements MediaHub.Listener {
    /** ASKING: asked quietly, nothing to see. NEEDED: the music app has to be opened. BEHIND: it is open, with the Walkman still over it. OPEN: it is in view and may wait for a touch. PLAYING: the album plays. FAILED: nothing helped. */
    static final int ASKING = 0, NEEDED = 1, OPEN = 2, PLAYING = 3, FAILED = 4, BEHIND = 5; private static final int NO = 0, RIGHT = 1, OTHER = 2;
    interface Note { void starter(int state); }
    private static Starter now; private static String failed = ""; static Starter current() { return now; }
    /** seen: this time the owner wants to have the music app itself on the screen. */
    static Starter play(Context c, Library.Album a, String pkg, boolean seen, Note n) { if (now != null) now.stop(); now = new Starter(c.getApplicationContext(), a, pkg, seen, n); now.begin(); return now; }

    private final Context c; final Library.Album album; final String pkg; final boolean seen; private final Note note; private final MediaHub hub; private final Handler h = new Handler(Looper.getMainLooper()); int state = ASKING; private boolean over, named, turning, wasPlaying; private String before = "", way = ""; private long askedAt, openedAt, insteadAt; private List<Catalog.Song> songs; private final List<String> left = new ArrayList<>(); private int waits;
    private Starter(Context c, Library.Album a, String pkg, boolean seen, Note n) { this.c = c; album = a; this.pkg = pkg; this.seen = seen; note = n; hub = MediaHub.get(c); mark(); fresh(); }
    /** The cassette was taken out while the music app was still starting: what begins to play in the next seconds is stopped. */
    static void cancel(Context c) { Starter s = now; if (s == null || s.state == PLAYING) return; s.stop(); final MediaHub m = MediaHub.get(c); final Handler q = new Handler(Looper.getMainLooper()); for (int ms : new int[]{700, 1600, 3000, 5000, 7500}) q.postDelayed(() -> { if (now == null && m.track().playing()) m.pause(); }, ms); }
    void stop() { if (over) return; over = true; if (pkg.equals(Apps.SPOTIFY)) Spot.stop(); h.removeCallbacksAndMessages(null); hub.forget(this); Tie.loose(pkg, 30000); if (now == this) now = null; }
    private void to(int s) { state = s; if (note != null) note.starter(s); } private void mark() { Track t = hub.track(); before = t.songKey(); wasPlaying = t.playing(); } private static long time() { return SystemClock.elapsedRealtime(); }
    String words() { return album.title + (album.artist.isEmpty() ? "" : " " + album.artist); }
    private Bundle details() { Bundle b = new Bundle(); b.putString(MediaStore.EXTRA_MEDIA_FOCUS, MediaStore.Audio.Albums.ENTRY_CONTENT_TYPE); b.putString(MediaStore.EXTRA_MEDIA_ALBUM, album.title); b.putString(MediaStore.EXTRA_MEDIA_ARTIST, album.artist); b.putString(SearchManager.QUERY, words()); return b; }

    // ---- what this phone has taught us --------------------------------------------------
    /** Music apps ignore some requests, each version and account its own. A way that failed here three times rests for a day, or until the app is updated. */
    private boolean tired(String w) { SharedPreferences p = Store.get(c).p; return p.getInt("miss." + w + "." + pkg, 0) >= 3 && System.currentTimeMillis() - p.getLong("missAt." + w + "." + pkg, 0) < 86400000L; }
    private void learn(String w, boolean ok) { String a = "miss." + w + "." + pkg, b = "missAt." + w + "." + pkg; SharedPreferences p = Store.get(c).p; if (ok) p.edit().remove(a).remove(b).apply(); else p.edit().putInt(a, p.getInt(a, 0) + 1).putLong(b, System.currentTimeMillis()).apply(); }
    /** The owner asked to try again: every way gets another chance. */
    static void forgive(Context c, String pkg) { SharedPreferences p = Store.get(c).p; SharedPreferences.Editor e = p.edit(); for (String k : p.getAll().keySet()) if (k.startsWith("miss") && k.endsWith("." + pkg)) e.remove(k); e.apply(); }
    private String version = "?"; private void fresh() { try { PackageInfo i = c.getPackageManager().getPackageInfo(pkg, 0); version = i.versionName; SharedPreferences p = Store.get(c).p; if (p.getLong("ver." + pkg, 0) == i.getLongVersionCode()) return; p.edit().putLong("ver." + pkg, i.getLongVersionCode()).apply(); forgive(c, pkg); } catch (PackageManager.NameNotFoundException ignored) { } }

    // ---- quietly --------------------------------------------------------------------
    private void begin() {
        boolean full = MediaHub.full(c); Diary.open(c, album.artist + " / " + album.title + " (" + album.id + ")\n" + pkg + " " + version + ", Android " + Build.VERSION.SDK_INT + " " + Build.MANUFACTURER + " " + Build.MODEL + ", " + (full ? "full" : "light") + (FullActivity.over(c) ? ", over" : "") + (seen ? ", in view" : ""));
        Reel.cut(); hub.listen(this); if (!hub.running()) hub.start(); Catalog.songs(c, album, l -> songs = l);
        if (pkg.equals(Apps.SPOTIFY) && !seen && Spot.ready(c)) { Library.Artist who = Library.get(c).named(album.artist); final String alt = who == null ? "" : who.name.equals(album.artist) ? who.alt : who.name; remote(alt, 0); return; }
        if (seen || !full || !hub.running() || pkg.equals(Apps.SPOTIFY) || pkg.equals(Apps.YOUTUBE)) { h.postDelayed(this::loud, 60); return; } // Spotify and YouTube ignore such requests
        if (!Tie.hold(c, pkg)) Diary.add("no line"); session(0);
    }
    /** Spotify has its own remote. Its first song helps to find an album that is written in another language there. */
    private void remote(String alt, int k) { if (over) return; if (songs == null && k < 8) { h.postDelayed(() -> remote(alt, k + 1), 200); return; } askedAt = time(); h.postDelayed(this::fail, 20000); Spot.play(c, album, alt, songs == null || songs.isEmpty() ? "" : songs.get(0).title, (ok, why) -> { if (over) return; if (!why.isEmpty()) Diary.add("spotify: " + why); h.removeCallbacksAndMessages(null); if (ok) hit(); else if (Spot.ready(c)) fail(); else loud(); }); }
    private boolean quiet() { return !over && (state == ASKING || state == BEHIND); }
    /** Waits for the app's session. The line has woken the app; if that is not enough, it gets the play key of a headset. */
    private void session(int k) {
        if (!quiet()) return; if (judge(hub.track()) == RIGHT) { hit(); return; } if (hub.of(pkg) != null) { Diary.add("session" + (k > 0 ? " after " + k * 150 : "")); ways(); return; }
        if (k == 12 && state == ASKING) poke(); if (k < (state == ASKING ? 28 : 60)) h.postDelayed(() -> session(k + 1), 150); else if (state == ASKING) { Diary.add("no session"); loud(); }
    }
    private void poke() {
        try { for (ResolveInfo i : c.getPackageManager().queryBroadcastReceivers(new Intent(Intent.ACTION_MEDIA_BUTTON).setPackage(pkg), 0)) { ActivityInfo a = i.activityInfo; if (a == null || !a.exported || a.permission != null) continue; long n = SystemClock.uptimeMillis(); for (int d : new int[]{KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP}) c.sendBroadcast(new Intent(Intent.ACTION_MEDIA_BUTTON).setComponent(new ComponentName(pkg, a.name)).addFlags(Intent.FLAG_RECEIVER_FOREGROUND).putExtra(Intent.EXTRA_KEY_EVENT, new KeyEvent(n, n, d, KeyEvent.KEYCODE_MEDIA_PLAY, 0))); Diary.add("play key to the sleeping app"); return; } } catch (RuntimeException e) { Log.w("Tapephone", "poke", e); }
    }
    /** Who ignores both numbers ignores us; asking by name is then left to the app itself, which can be opened unseen. */
    private void ways() { left.clear(); boolean apple = pkg.equals(Apps.APPLE) && album.id != 0, unseen = state == ASKING && apple && FullActivity.over(c) && byName() && !tired("named"); if (apple) { if (!tired("album")) left.add("album"); if (state == ASKING && !tired("song")) left.add("song"); } if (!unseen && !tired("search")) left.add("search"); next(); }
    private final Runnable miss = this::missed; private int patience;
    private void missed() { Track t = hub.track(); if (t.pkg.equals(pkg) && t.playing() && !t.sure && patience++ < 3) { h.postDelayed(miss, 2500); return; } /* it is loading */ Diary.add(way + ": nothing"); learn(way, false); next(); }
    private void next() {
        h.removeCallbacks(miss); if (!quiet()) return; if (way.equals("song")) Reel.cut(); /* that way led nowhere: nobody keeps the order any more */ if (left.isEmpty()) { spent(); return; } MediaController m = hub.of(pkg); if (m == null) { Diary.add("session gone"); spent(); return; }
        if (left.get(0).equals("song") && songs == null && waits++ < 14) { h.postDelayed(this::next, 200); return; } way = left.remove(0); if (way.equals("song") && (songs == null || songs.isEmpty())) { Diary.add("song: no list"); next(); return; }
        mark(); askedAt = time(); Diary.add("ask: " + way); ask(m, way); h.postDelayed(miss, way.equals("search") ? 3600 : 2800);
    }
    private void ask(MediaController m, String w) {
        try { MediaController.TransportControls t = m.getTransportControls(); Bundle b = new Bundle(); b.putInt("android.support.v4.media.session.action.ARGUMENT_SHUFFLE_MODE", 0); t.sendCustomAction("android.support.v4.media.session.action.SET_SHUFFLE_MODE", b); /* a cassette plays in its own order */
            switch (w) { case "album": t.playFromMediaId(String.valueOf(album.id), null); break; case "song": Reel.wind(c, pkg, album, songs).play(0); break; default: t.playFromSearch(words(), details()); } } catch (RuntimeException e) { Log.w("Tapephone", "ask", e); }
    }
    /** Every quiet way was tried. What plays by now is better than nothing. */
    private void spent() { if (state == ASKING) loud(); else if (hub.track().playing() && hub.track().sure && hub.track().pkg.equals(pkg)) hit(); }

    // ---- with the app open -------------------------------------------------------------
    private void loud() { if (over || state != ASKING) return; if (judge(hub.track()) == RIGHT) { hit(); return; } h.removeCallbacksAndMessages(null); to(NEEDED); }
    private boolean byName() { try { return !c.getPackageManager().queryIntentActivities(Apps.byName().setPackage(pkg).addCategory(Intent.CATEGORY_DEFAULT), 0).isEmpty(); } catch (RuntimeException e) { return false; } }
    /** True when the album can begin without a touch inside the music app. */
    boolean blind() { return !pkg.equals(Apps.YOUTUBE) && !pkg.equals(Apps.SPOTIFY) && (MediaHub.full(c) || (auto(c) && byName() && !tired("named"))); }
    /** Opens the music app. Call it while a screen of ours is in front. It starts from the app and not from that screen, or it would end up in the small window. */
    void open(boolean behind) {
        if (over) return; openedAt = time(); way = ""; mark(); boolean full = MediaHub.full(c), lone = pkg.equals(Apps.SPOTIFY) || pkg.equals(Apps.YOUTUBE); Intent w;
        if (behind) { named = byName() && !tired("named"); w = named ? go(name(), app()) : go(app()); if (w == null) { fail(); return; } Diary.add("opened behind" + (named ? ", by name" : "")); to(BEHIND); if (full) h.postDelayed(() -> session(0), named ? 1900 : 700); h.postDelayed(this::late, full ? 11000 : 12000); return; }
        named = !lone && (full || auto(c)) && byName() && !tired("named") && !failed.equals(words()); w = named ? go(name(), page(), app()) : go(page(), failed.equals(words()) ? null : name(), app()); if (w == null) { fail(); return; } Diary.add("opened in view" + (named ? ", by name" : "")); to(OPEN);
        if (named) h.postDelayed(this::instead, 7500); else if (!full || lone || failed.equals(words())) tell(); if (full && !lone) { h.postDelayed(this::nudge, 2600); h.postDelayed(this::nudge, 5000); } h.postDelayed(() -> { if (!over) { stop(); FullActivity.tidy(); } }, 120000);
    }
    /** Behind the Walkman nobody can touch the music app; a long silence means that it needs its owner. */
    private void late() { if (over || state != BEHIND) return; if (judge(hub.track()) != NO) { hit(); return; } if (named) learn("named", false); fail(); }
    private void fail() { Diary.add("gave up"); failed = words(); to(FAILED); stop(); }
    /** Without access nobody can ask for an exact album; the owner decides whether the app should start by name, or wait for a touch on the exact one. */
    static boolean auto(Context c) { return Store.get(c).p.getBoolean("auto", true); }
    private Intent go(Intent... ways) { for (Intent i : ways) { if (i != null) try { c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION).setIdentifier("tape" + System.nanoTime())); return i; } catch (ActivityNotFoundException | SecurityException ignored) { } } return null; }
    /** Asked to start the album by name, the app stayed silent: show the album itself instead. */
    private void instead() { if (over || state != OPEN || judge(hub.track()) == RIGHT) return; learn("named", false); named = false; insteadAt = time(); go(page(), app()); tell(); }
    private void tell() { android.widget.Toast.makeText(c, c.getString(R.string.touch_album, Apps.label(c, pkg)), android.widget.Toast.LENGTH_LONG).show(); }
    private void nudge() { if (over || state != OPEN || (named && hub.track().playing()) || !hub.running() || judge(hub.track()) == RIGHT) return; MediaController m = hub.of(pkg); if (m != null) { askedAt = time(); ask(m, pkg.equals(Apps.APPLE) && album.id != 0 ? "album" : "search"); } }
    /** Plays by name. Spotify only opens its search for it. */
    private Intent name() { return Apps.byName().setPackage(pkg).addCategory(Intent.CATEGORY_DEFAULT).putExtras(details()); } private Intent app() { return c.getPackageManager().getLaunchIntentForPackage(pkg); }
    /** The album on the screen of its app: the exact one where the catalogue is shared, else a search for it. Null where there is no such page. */
    private Intent page() {
        String q = Uri.encode(words()), u; switch (pkg) { case Apps.APPLE: u = album.id == 0 ? null : "https://music.apple.com/il/album/" + album.id; break; case Apps.SPOTIFY: u = "spotify:search:" + q; break; case Apps.YTM: u = "https://music.youtube.com/search?q=" + q; break; case Apps.YOUTUBE: u = "https://www.youtube.com/results?search_query=" + q; break; default: u = null; } return u == null ? null : new Intent(Intent.ACTION_VIEW, Uri.parse(u)).setPackage(pkg);
    }

    // ---- is it playing? --------------------------------------------------------------------
    static boolean same(String a, String b) { String x = Library.norm(Catalog.clean(a)), y = Library.norm(Catalog.clean(b)); return !x.isEmpty() && !y.isEmpty() && (x.equals(y) || (Math.min(x.length(), y.length()) > 3 && (x.startsWith(y) || y.startsWith(x)))); }
    /** By the name of the album, or by the number of a song: the app and the catalogue do not always write the name alike. */
    boolean matches(Track t) { if (!t.pkg.equals(pkg)) return false; if (same(t.album, album.title)) return true; if (songs != null && !t.mid.isEmpty()) for (Catalog.Song s : songs) if (t.mid.equals(String.valueOf(s.id))) return true; return false; }
    /** NO: nothing new yet. OTHER: something has started, but not this album. */
    private int judge(Track t) {
        if (!MediaHub.full(c)) return openedAt > 0 && hub.soundSince() > openedAt ? RIGHT : NO; if (!t.playing() || !t.sure || !t.pkg.equals(pkg) || (askedAt == 0 && openedAt == 0)) return NO;
        boolean old = t.songKey().equals(before); return matches(t) ? (old && wasPlaying && time() - Math.max(askedAt, openedAt) < 900 ? NO : RIGHT) : old ? NO : OTHER;
    }
    @Override public void onTrack(Track was, Track t) {
        if (over || state == PLAYING || state == FAILED || (state == ASKING && pkg.equals(Apps.SPOTIFY))) return; int j = judge(t); if (j == RIGHT) { hit(); return; } if (j != OTHER || turning || state == NEEDED) return; turning = true; // another song for a moment, on the way to the right one?
        h.postDelayed(() -> { turning = false; if (over || state == PLAYING) return; int k = judge(hub.track()); if (k == RIGHT || (k == OTHER && state == OPEN)) hit(); else if (k == OTHER && !way.isEmpty()) { Diary.add(way + ": plays " + hub.track().title + " / " + hub.track().album); if (left.isEmpty()) hit(); else next(); } }, 1000);
    }
    private void hit() {
        boolean away = state == OPEN || state == BEHIND; h.removeCallbacksAndMessages(null); if (!way.isEmpty()) learn(way, true); if (away && way.isEmpty() && (named || (insteadAt > 0 && time() - insteadAt < 3500))) learn("named", true); if (failed.equals(words())) failed = ""; Track t = hub.track(); Diary.add("plays" + (MediaHub.full(c) ? ": " + t.title + " / " + t.album : "")); boolean late = time() - openedAt > 150000;
        to(PLAYING); if (away && !late) FullActivity.front(c); hub.forget(this); if (way.equals("album")) h.postDelayed(this::order, 900); h.postDelayed(this::stop, 4000);
    }
    /** A cassette begins with its first song, also when the music app was set to mix them. */
    private void order() { if (songs == null || songs.isEmpty()) return; Track t = hub.track(); Catalog.Song f = songs.get(0); if (!matches(t) || t.mid.equals(String.valueOf(f.id)) || same(t.title, f.title)) return; for (Track.Q q : t.queue) if (same(q.title, f.title)) { Diary.add("to the first song"); hub.playItem(q.id); return; } }
}

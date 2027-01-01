package com.alonmeller.tapephone;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The music, video and podcast apps on this phone. */
public final class Apps {
    private Apps() {}
    /** In the order they get a shortcut in the compartment. */
    private static final List<String> KNOWN = Arrays.asList("com.spotify.music", "com.apple.android.music", "com.google.android.youtube", "com.google.android.apps.youtube.music", "com.sec.android.app.music", "deezer.android.app", "com.aspiro.tidal", "com.soundcloud.android", "com.bandcamp.android", "com.amazon.mp3", "com.qobuz.music", "org.videolan.vlc", "com.maxmpz.audioplayer", "in.krosbits.musicolet", "tv.plex.labs.plexamp", "au.com.shiftyjelly.pocketcasts", "com.audible.application", "com.bambuna.podcastaddict", "de.danoeh.antennapod", "fm.castbox.audiobook.radio.podcast", "com.app.tgtg.iCast", "grit.storytel.app", "tunein.player", "com.shazam.android");
    private static final Set<String> TALK = new HashSet<>(Arrays.asList("au.com.shiftyjelly.pocketcasts", "com.audible.application", "com.bambuna.podcastaddict", "de.danoeh.antennapod", "fm.castbox.audiobook.radio.podcast", "grit.storytel.app", "com.google.android.apps.podcasts", "com.icast.android", "de.ph1b.audiobook", "com.google.android.apps.books", "com.audiobookshelf.app", "ak.alizandro.smartaudiobookplayer", "com.podbean.app.podcast"));
    private static final Map<String, Bitmap> icons = new HashMap<>();

    static final String APPLE = "com.apple.android.music", SPOTIFY = "com.spotify.music", YTM = "com.google.android.apps.youtube.music", YOUTUBE = "com.google.android.youtube";
    private static final Set<String> BROWSERS = new HashSet<>(Arrays.asList("com.android.chrome", "org.mozilla.firefox", "com.sec.android.app.sbrowser", "com.microsoft.emmx", "com.brave.browser", "com.opera.browser", "com.opera.mini.native", "com.duckduckgo.mobile.android", "com.vivaldi.browser", "com.google.android.googlequicksearchbox"));
    public static boolean browser(String pkg) { return BROWSERS.contains(pkg); }
    static Intent byName() { return new Intent(android.provider.MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH); }
    /** Apps that can be asked for an album by name, the big ones first. */
    static List<String> players(Context c) {
        LinkedHashSet<String> r = new LinkedHashSet<>(); for (String k : Arrays.asList(APPLE, SPOTIFY, YTM, YOUTUBE)) if (has(c, k)) r.add(k); try { for (ResolveInfo i : c.getPackageManager().queryIntentActivities(byName(), 0)) { String k = i.activityInfo.packageName; if (!k.equals(c.getPackageName()) && has(c, k) && !browser(k)) r.add(k); } } catch (RuntimeException ignored) { } return new ArrayList<>(r);
    }
    /** Where albums are played: what was chosen, else the app that played last, else the first one. */
    static String player(Context c) { List<String> l = players(c); String k = Store.get(c).p.getString("player", ""); if (l.contains(k)) return k; k = MediaHub.get(c).track().pkg; return l.contains(k) ? k : l.isEmpty() ? null : l.get(0); }
    public static boolean talk(String pkg) { return TALK.contains(pkg); }
    public static String label(Context c, String pkg) { try { PackageManager m = c.getPackageManager(); return String.valueOf(m.getApplicationLabel(m.getApplicationInfo(pkg, 0))); } catch (PackageManager.NameNotFoundException e) { return pkg; } }
    public static boolean has(Context c, String pkg) { return pkg != null && !pkg.isEmpty() && c.getPackageManager().getLaunchIntentForPackage(pkg) != null; }
    public static List<String> installed(Context c) {
        LinkedHashSet<String> r = new LinkedHashSet<>(); for (String k : KNOWN) if (has(c, k)) r.add(k); PackageManager m = c.getPackageManager();
        try { for (ResolveInfo i : m.queryIntentServices(new Intent("android.media.browse.MediaBrowserService"), 0)) { String k = i.serviceInfo.packageName; if (k.equals(c.getPackageName()) || r.contains(k) || !has(c, k)) continue; ApplicationInfo a = i.serviceInfo.applicationInfo; if (a.category == ApplicationInfo.CATEGORY_AUDIO || (a.flags & ApplicationInfo.FLAG_SYSTEM) == 0) r.add(k); } } catch (RuntimeException ignored) { }
        return new ArrayList<>(r);
    }
    public static List<String> shortcuts(Context c) { List<String> s = Store.get(c).shortcuts(); List<String> r = new ArrayList<>(); if (s != null) { for (String k : s) if (has(c, k)) r.add(k); } else r = installed(c); return r.size() > 4 ? new ArrayList<>(r.subList(0, 4)) : r; }
    public static synchronized Bitmap icon(Context c, String pkg, int size) {
        String k = pkg + size; Bitmap b = icons.get(k); if (b != null) return b; try { Drawable d = c.getPackageManager().getApplicationIcon(pkg); b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888); d.setBounds(0, 0, size, size); d.draw(new Canvas(b)); } catch (Exception e) { return null; } icons.put(k, b); return b;
    }
}

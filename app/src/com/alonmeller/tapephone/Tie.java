package com.alonmeller.tapephone;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.ResolveInfo;
import android.content.pm.ServiceInfo;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.service.media.MediaBrowserService;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * A line held to the media service of a music app. It wakes the app without any window and lets it begin to play while this app is in front. It also
 * introduces us: a player built with Media3 1.11 takes orders only from an app it can see, and Android shows us to it from the moment we bind.
 */
final class Tie implements ServiceConnection {
    private static final String[] KINDS = {MediaBrowserService.SERVICE_INTERFACE, "androidx.media3.session.MediaLibraryService", "androidx.media3.session.MediaSessionService"};
    private static final Map<String, Tie> all = new HashMap<>(); private static final Set<String> met = new HashSet<>(); private static final Handler h = new Handler(Looper.getMainLooper());
    private final Context c; private final String pkg; private final Runnable off = this::cut; private Tie(Context c, String pkg) { this.c = c; this.pkg = pkg; }

    private static Intent service(Context c, String pkg) { for (String k : KINDS) for (ResolveInfo i : c.getPackageManager().queryIntentServices(new Intent(k).setPackage(pkg), 0)) { ServiceInfo s = i.serviceInfo; if (s != null && s.exported && s.enabled && (s.permission == null || c.checkSelfPermission(s.permission) == android.content.pm.PackageManager.PERMISSION_GRANTED)) return new Intent(k).setComponent(new ComponentName(pkg, s.name)); } return null; }
    /** Takes the line, or keeps the one that is there. False when the app has no such service. */
    static boolean hold(Context c, String pkg) {
        if (pkg == null || pkg.isEmpty() || pkg.equals(c.getPackageName()) || !Store.get(c).p.getBoolean("tie", true)) return false; Tie t = all.get(pkg); if (t != null) { h.removeCallbacks(t.off); return true; } Context a = c.getApplicationContext(); Intent i; try { i = service(a, pkg); } catch (RuntimeException e) { return false; } if (i == null) return false; t = new Tie(a, pkg);
        try { if (!a.bindService(i, t, Context.BIND_AUTO_CREATE | Context.BIND_IMPORTANT)) { try { a.unbindService(t); } catch (RuntimeException ignored) { } return false; } } catch (RuntimeException e) { return false; } all.put(pkg, t); met.add(pkg); return true;
    }
    /** Lets go after a while. The music goes on: by then the player stands on its own feet. */
    static void loose(String pkg, long ms) { Tie t = all.get(pkg); if (t != null) { h.removeCallbacks(t.off); h.postDelayed(t.off, ms); } }
    static void looseAll(long ms) { for (String k : new HashSet<>(all.keySet())) loose(k, ms); }
    /** Once for every player in the life of this process: only long enough to be seen by it. */
    static void meet(Context c, String pkg) { if (!met.contains(pkg) && hold(c, pkg)) loose(pkg, 5000); }
    private void cut() { if (all.get(pkg) == this) all.remove(pkg); h.removeCallbacks(off); try { c.unbindService(this); } catch (RuntimeException ignored) { } }

    @Override public void onServiceConnected(ComponentName n, IBinder b) { Diary.add("line to " + pkg); } @Override public void onServiceDisconnected(ComponentName n) { }
    /** The app was updated or died for good: the next one who needs it ties again. */
    @Override public void onBindingDied(ComponentName n) { cut(); met.remove(pkg); } @Override public void onNullBinding(ComponentName n) { Diary.add("line to " + pkg + " (silent)"); }
}

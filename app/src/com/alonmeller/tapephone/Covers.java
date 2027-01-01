package com.alonmeller.tapephone;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/** Album covers: brought once, kept in the phone's cache. */
final class Covers {
    private static Covers me; static Covers get(Context c) { if (me == null) me = new Covers(c.getApplicationContext()); return me; }
    private static final int PX = 600; private final File dir; private final Handler ui = new Handler(Looper.getMainLooper()); private final ExecutorService io = Executors.newFixedThreadPool(4); private final Map<String, List<Consumer<Bitmap>>> waiting = new HashMap<>();
    private final LruCache<String, Bitmap> mem = new LruCache<String, Bitmap>((int) Math.min(40L << 20, Runtime.getRuntime().maxMemory() / 6)) { @Override protected int sizeOf(String k, Bitmap b) { return b.getAllocationByteCount(); } };
    private Covers(Context c) { dir = new File(c.getCacheDir(), "covers"); dir.mkdirs(); }
    Bitmap now(Library.Album a) { return mem.get(key(a)); } private static String key(Library.Album a) { return a.id + "_" + Integer.toHexString(a.art.hashCode()); }
    /** Calls back on the main thread, with null when there is no cover. */
    void want(Library.Album a, Consumer<Bitmap> d) {
        final String k = key(a); Bitmap b = mem.get(k); if (b != null || a.art.isEmpty()) { d.accept(b); return; } List<Consumer<Bitmap>> l = waiting.get(k); if (l != null) { l.add(d); return; } l = new ArrayList<>(); l.add(d); waiting.put(k, l); final String url = a.cover(PX);
        io.execute(() -> { Bitmap r = null; File f = new File(dir, k); try { if (!f.exists()) { byte[] x = Catalog.bytes(url, 3 << 20); File t = new File(dir, k + ".tmp"); try (FileOutputStream o = new FileOutputStream(t)) { o.write(x); } t.renameTo(f); } BitmapFactory.Options o = new BitmapFactory.Options(); o.inPreferredConfig = Bitmap.Config.ARGB_8888; r = BitmapFactory.decodeFile(f.getPath(), o); if (r == null) f.delete(); else f.setLastModified(System.currentTimeMillis()); } catch (java.io.IOException | OutOfMemoryError e) { r = null; } final Bitmap q = r; ui.post(() -> { if (q != null) mem.put(k, q); List<Consumer<Bitmap>> w = waiting.remove(k); if (w != null) for (Consumer<Bitmap> x : w) x.accept(q); }); });
    }
    /** Keeps the cache below 60 MB; the covers that were not seen for longest go first. */
    void tidy() { io.execute(() -> { File[] f = dir.listFiles(); if (f == null) return; long sum = 0; for (File x : f) sum += x.length(); if (sum < 60L << 20) return; java.util.Arrays.sort(f, (a, b) -> Long.compare(a.lastModified(), b.lastModified())); for (File x : f) { if (sum < 45L << 20) break; sum -= x.length(); x.delete(); } }); }
}

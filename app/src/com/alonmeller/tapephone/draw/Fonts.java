package com.alonmeller.tapephone.draw;

import android.graphics.Typeface;
import java.util.HashMap;
import java.util.Map;

/** Font files that ship with the app. The loader is set once at start-up. */
public final class Fonts {
    public interface Loader { Typeface load(String name); }
    public static Loader loader;
    private static final Map<String, Typeface> cache = new HashMap<>();
    private Fonts() {}
    public static synchronized Typeface get(String n) { Typeface t = cache.get(n); if (t == null && loader != null) { t = loader.load(n); cache.put(n, t); } return t; }
    public static Typeface marker() { return get("marker"); }
    public static Typeface hand() { return get("hand"); }
    public static Typeface print(int i) { return get(new String[]{"print_a", "print_b", "print_c", "print_d", "print_e"}[Math.floorMod(i, 5)]); }
    public static Typeface ui() { return get("ui"); }
    public static Typeface uiBold() { return get("uib"); }
    public static Typeface lcd() { return get("lcd"); }
}

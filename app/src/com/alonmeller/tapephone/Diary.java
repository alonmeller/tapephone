package com.alonmeller.tapephone;

import android.content.Context;
import android.os.SystemClock;
import android.util.Log;

/** What happened the last time an album was asked for, in a few plain lines. If something does not start on a real phone, the owner can copy them. They never leave the phone by themselves. */
final class Diary {
    private Diary() {} private static StringBuilder s; private static long from; private static Context c;
    static void open(Context x, String about) { c = x.getApplicationContext(); s = new StringBuilder(about); from = SystemClock.elapsedRealtime(); Log.i("Tapephone", "diary: " + about.replace('\n', ' ')); }
    static void add(String line) { if (s == null || s.length() > 6000 || SystemClock.elapsedRealtime() - from > 300000) return; String k = String.format(java.util.Locale.ROOT, "%.1f ", (SystemClock.elapsedRealtime() - from) / 1000f) + line; s.append('\n').append(k); Log.i("Tapephone", "diary: " + k); Store.get(c).p.edit().putString("diary", s.toString()).apply(); }
    static String text(Context x) { return Store.get(x).p.getString("diary", ""); }
}

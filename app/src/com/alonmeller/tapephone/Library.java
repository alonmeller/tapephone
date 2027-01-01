package com.alonmeller.tapephone;

import android.content.Context;
import com.alonmeller.tapephone.draw.Ink;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Artists and bands in the shop. It opens with a built-in list and grows from what is played and what is added by hand. Main thread only. */
final class Library {
    static final class Artist {
        final String key, name, alt; long id; boolean own; Artist(String name, String alt) { this.name = name; this.alt = alt == null ? "" : alt; key = norm(name); } boolean hebrew() { return Ink.rtl(name); }
        /** The Beatles stand under B, like in any record shop. */
        String sort() { String s = bare(name).toLowerCase(java.util.Locale.ROOT); if (s.startsWith("the ")) s = s.substring(4); int i = 0; while (i < s.length() && !Character.isLetterOrDigit(s.charAt(i))) i++; return s.substring(i); }
        String letter() { String s = sort(); if (s.isEmpty()) return "#"; char c = s.charAt(0); int f = "ךםןףץ".indexOf(c); if (f >= 0) c = "כמנפצ".charAt(f); if (c >= 'א' && c <= 'ת') return String.valueOf(c); c = Character.toUpperCase(c); return c >= 'A' && c <= 'Z' ? String.valueOf(c) : "#"; }
    }
    static final class Album {
        long id; String title = "", artist = "", art = ""; int year, tracks; boolean extra;
        JSONObject json() throws JSONException { return new JSONObject().put("i", id).put("t", title).put("a", artist).put("c", art).put("y", year).put("n", tracks).put("x", extra); }
        static Album of(JSONObject o) { Album a = new Album(); a.id = o.optLong("i"); a.title = o.optString("t"); a.artist = o.optString("a"); a.art = o.optString("c"); a.year = o.optInt("y"); a.tracks = o.optInt("n"); a.extra = o.optBoolean("x"); return a; }
        String cover(int px) { return art.replaceFirst("/\\d+x\\d+(bb|cc|sr)?[^/]*\\.(jpg|png|webp)$", "/" + px + "x" + px + "bb.jpg"); }
    }
    interface Change { void onLibrary(); }

    private static Library me; static Library get(Context c) { if (me == null) me = new Library(c.getApplicationContext()); return me; }
    private final Context c; private final Map<String, Artist> all = new LinkedHashMap<>(), names = new HashMap<>(); private final Set<String> hidden = new HashSet<>(); private final Map<String, Long> ids = new HashMap<>(); private final List<Change> ls = new CopyOnWriteArrayList<>(); private final File file, dir;
    private Library(Context c) {
        this.c = c; file = new File(c.getFilesDir(), "library.json"); dir = new File(c.getFilesDir(), "albums"); dir.mkdirs();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getAssets().open("artists.txt"), StandardCharsets.UTF_8))) { for (String s; (s = r.readLine()) != null; ) { int i = s.indexOf('|'); if (i < 0) continue; String he = s.substring(0, i).trim(), en = s.substring(i + 1).trim(); put(he.isEmpty() ? new Artist(en, "") : new Artist(he, en)); } } catch (java.io.IOException ignored) { }
        try { JSONObject o = new JSONObject(read(file)); JSONArray a = o.optJSONArray("own"); if (a != null) for (int i = 0; i < a.length(); i++) { JSONObject q = a.getJSONObject(i); if (names.containsKey(norm(q.getString("n")))) continue; Artist t = new Artist(q.getString("n"), q.optString("a")); t.own = true; put(t); } a = o.optJSONArray("hidden"); if (a != null) for (int i = 0; i < a.length(); i++) hidden.add(a.getString(i)); JSONObject m = o.optJSONObject("ids"); if (m != null) for (java.util.Iterator<String> k = m.keys(); k.hasNext(); ) { String q = k.next(); ids.put(q, m.getLong(q)); } } catch (JSONException ignored) { }
        for (Artist t : all.values()) { Long i = ids.get(t.key); if (i != null) t.id = i; }
    }
    private void put(Artist t) { if (t.key.isEmpty() || all.containsKey(t.key)) return; all.put(t.key, t); names.put(t.key, t); if (!t.alt.isEmpty() && !names.containsKey(norm(t.alt))) names.put(norm(t.alt), t); }
    void listen(Change l) { if (!ls.contains(l)) ls.add(l); } void forget(Change l) { ls.remove(l); } private void changed() { for (Change l : ls) l.onLibrary(); }
    private void save() { try { JSONArray own = new JSONArray(), hid = new JSONArray(hidden); JSONObject m = new JSONObject(); for (Artist t : all.values()) { if (t.own) own.put(new JSONObject().put("n", t.name).put("a", t.alt)); if (t.id != 0) m.put(t.key, t.id); } write(file, new JSONObject().put("own", own).put("hidden", hid).put("ids", m).toString()); } catch (JSONException ignored) { } }

    // ---- what is on show ------------------------------------------------------------
    /** One side of the shop, in alphabetical order. */
    List<Artist> side(boolean hebrew) { List<Artist> r = new ArrayList<>(); for (Artist t : all.values()) if (t.hebrew() == hebrew && !hidden.contains(t.key)) r.add(t); r.sort((a, b) -> { int k = rank(a) - rank(b); return k != 0 ? k : a.sort().compareTo(b.sort()); }); return r; }
    private static int rank(Artist a) { return a.letter().equals("#") ? 1 : 0; }
    List<Artist> find(String q) { String k = norm(q); List<Artist> first = new ArrayList<>(), rest = new ArrayList<>(); if (k.isEmpty()) return first; for (Artist t : all.values()) { if (hidden.contains(t.key)) continue; String a = t.key, b = norm(t.alt); if (a.startsWith(k) || b.startsWith(k)) first.add(t); else if (a.contains(k) || b.contains(k)) rest.add(t); } first.addAll(rest); return first; }
    Artist named(String s) { return names.get(norm(s)); } Artist byKey(String k) { return all.get(k); }

    // ---- changes ----------------------------------------------------------------------
    Artist add(String name, long id) { Artist t = named(name); if (t == null) { t = new Artist(name.trim(), ""); if (t.key.isEmpty()) return null; t.own = true; put(t); } if (id != 0 && t.id != id) { t.id = id; albumFile(t).delete(); } hidden.remove(t.key); save(); changed(); return t; }
    void hide(Artist t) { hidden.add(t.key); save(); changed(); } void show(Artist t) { hidden.remove(t.key); save(); changed(); } void known(Artist t, long id) { if (t.id == id) return; t.id = id; save(); }
    /** Something is playing: whoever plays it gets a place in the shop. */
    void heard(Track t) {
        if (t.artist.isEmpty() || t.album.isEmpty() || t.pkg.equals("com.google.android.youtube") || Apps.talk(t.pkg) || Apps.browser(t.pkg)) return; String s = main(t.artist); if (s == null || named(s) != null) return; String k = norm(s); if (k.isEmpty() || k.length() > 60 || k.equals("variousartists") || k.equals("אמניםשונים") || k.equals("אומניםשונים")) return; add(s, 0);
    }
    /** The first name of a list of names, unless the whole list is the name of a band. */
    private String main(String s) { if (named(s) != null) return s; for (String cut : new String[]{" feat. ", " feat ", " ft. ", " ft ", " with ", ";", "•", " / ", ", "}) { int i = s.toLowerCase(java.util.Locale.ROOT).indexOf(cut); if (i > 0) { s = s.substring(0, i).trim(); if (named(s) != null) return s; } } int i = s.indexOf(" & "); if (i > 0 && named(s.substring(0, i)) != null) return s.substring(0, i); return s; }

    // ---- albums kept from last time ------------------------------------------------------
    private File albumFile(Artist t) { return new File(dir, Integer.toHexString(t.key.hashCode()) + ".json"); }
    List<Album> albums(Artist t) { List<Album> r = new ArrayList<>(); try { JSONObject o = new JSONObject(read(albumFile(t))); if (!t.key.equals(o.optString("k"))) return r; JSONArray a = o.getJSONArray("l"); for (int i = 0; i < a.length(); i++) r.add(Album.of(a.getJSONObject(i))); } catch (JSONException ignored) { } return r; }
    /** True when the list was brought within the last month. */
    boolean fresh(Artist t) { File f = albumFile(t); return f.exists() && System.currentTimeMillis() - f.lastModified() < 30L * 86400000; }
    void keep(Artist t, List<Album> l) { try { JSONArray a = new JSONArray(); for (Album x : l) a.put(x.json()); write(albumFile(t), new JSONObject().put("k", t.key).put("l", a).toString()); } catch (JSONException ignored) { } }

    // ---- small tools ---------------------------------------------------------------------------
    static String read(File f) { try (InputStream in = new FileInputStream(f)) { java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream(); byte[] b = new byte[8192]; for (int n; (n = in.read(b)) > 0; ) o.write(b, 0, n); return new String(o.toByteArray(), StandardCharsets.UTF_8); } catch (java.io.IOException e) { return ""; } }
    static void write(File f, String s) { File t = new File(f.getPath() + ".tmp"); try (FileOutputStream o = new FileOutputStream(t)) { o.write(s.getBytes(StandardCharsets.UTF_8)); } catch (java.io.IOException e) { return; } t.renameTo(f); }
    /** Without accents and niqqud. */
    static String bare(String s) { String n = Normalizer.normalize(s == null ? "" : s, Normalizer.Form.NFKD); StringBuilder b = new StringBuilder(); for (int i = 0; i < n.length(); i++) { int t = Character.getType(n.charAt(i)); if (t != Character.NON_SPACING_MARK) b.append(n.charAt(i)); } return b.toString(); }
    /** Only what matters when two names are compared. */
    static String norm(String s) { String n = bare(s).toLowerCase(java.util.Locale.ROOT).replace("&", "and").replace("$", "s").trim(); if (n.startsWith("the ")) n = n.substring(4); StringBuilder b = new StringBuilder(); for (int i = 0; i < n.length(); i++) { char k = n.charAt(i); if (Character.isLetterOrDigit(k)) b.append(k); } return b.length() == 0 ? n.replace(" ", "") : b.toString(); }
}

package com.alonmeller.tapephone;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Finds artists and their albums in the open iTunes catalogue. Needs no account and no key. Answers arrive on the main thread. */
final class Catalog {
    private Catalog() {}
    interface Done<T> { void got(T t, boolean offline); }
    static final class Hit { long id; String name = "", genre = ""; }
    private static final String SITE = "https://itunes.apple.com/"; private static final ExecutorService io = Executors.newFixedThreadPool(2); private static final Handler ui = new Handler(Looper.getMainLooper());

    /** Every album of one artist, oldest first; the artist is looked up by name when it is still unknown. */
    static void albums(Context c, Library.Artist t, Done<List<Library.Album>> d) {
        final long id = t.id; final String a = t.name, b = t.alt; io.execute(() -> { boolean off = false; List<Library.Album> r = new ArrayList<>(); long[] found = {id}; try { if (id != 0) r = sift(get("lookup?id=" + id + "&entity=album&limit=200&country=IL"), id); if (r.isEmpty()) r = byName(a, b, found); } catch (IOException | JSONException e) { off = e instanceof IOException; } final List<Library.Album> l = r; final boolean o = off; final long n = found[0]; ui.post(() -> { if (!l.isEmpty()) { Library k = Library.get(c); k.known(t, n); k.keep(t, l); } d.got(l, o); }); });
    }
    static void search(String q, Done<List<Hit>> d) { io.execute(() -> { boolean off = false; List<Hit> r = new ArrayList<>(); try { r = hits(get(ask(q, "IL", 15))); } catch (IOException | JSONException e) { off = e instanceof IOException; } final List<Hit> l = r; final boolean o = off; ui.post(() -> d.got(l, o)); }); }

    static final class Song { String title = ""; long ms, id; int at; String time() { return ms > 0 ? ms / 60000 + ":" + String.format(java.util.Locale.ROOT, "%02d", ms / 1000 % 60) : ""; } }
    private static java.io.File songFile(Context c, long id) { java.io.File d = new java.io.File(c.getFilesDir(), "songs"); d.mkdirs(); return new java.io.File(d, id + ".json"); }
    private static List<Song> kept(java.io.File f) { List<Song> r = new ArrayList<>(); if (!f.exists() || System.currentTimeMillis() - f.lastModified() > 90L * 86400000) return r; try { JSONArray a = new JSONArray(Library.read(f)); for (int i = 0; i < a.length(); i++) { JSONObject o = a.getJSONObject(i); Song s = new Song(); s.id = o.getLong("i"); s.title = o.getString("t"); s.ms = o.optLong("m"); s.at = i; r.add(s); } } catch (JSONException e) { r.clear(); } return r; }
    private static void keep(java.io.File f, List<Song> l) { try { JSONArray a = new JSONArray(); for (Song s : l) a.put(new JSONObject().put("i", s.id).put("t", s.title).put("m", s.ms)); Library.write(f, a.toString()); } catch (JSONException ignored) { } }
    /** The songs of one album, in their order. An album that was played once does not need the catalogue again. */
    static void songs(Context c, Library.Album a, java.util.function.Consumer<List<Song>> d) { if (a.id == 0) { d.accept(new ArrayList<>()); return; } final java.io.File f = songFile(c, a.id); io.execute(() -> { final List<Song> had = kept(f); if (!had.isEmpty()) { ui.post(() -> d.accept(had)); return; } List<Song> r = new ArrayList<>(); try { for (String land : new String[]{"IL", "US"}) { JSONArray l = get("lookup?id=" + a.id + "&entity=song&limit=200&country=" + land); for (int i = 0; i < l.length(); i++) { JSONObject o = l.getJSONObject(i); if (!"track".equals(o.optString("wrapperType")) || o.optString("trackName").isEmpty() || "music-video".equals(o.optString("kind"))) continue; Song s = new Song(); s.title = o.optString("trackName").trim(); s.ms = o.optLong("trackTimeMillis"); s.id = o.optLong("trackId"); s.at = o.optInt("discNumber", 1) * 1000 + o.optInt("trackNumber"); r.add(s); } if (!r.isEmpty()) break; } } catch (IOException | JSONException ignored) { } r.sort((x, y) -> x.at - y.at); if (!r.isEmpty()) keep(f, r); ui.post(() -> d.accept(r)); }); }
    private static String ask(String q, String land, int n) { try { return "search?media=music&entity=musicArtist&attribute=artistTerm&term=" + URLEncoder.encode(q, "UTF-8") + "&country=" + land + "&limit=" + n; } catch (java.io.UnsupportedEncodingException e) { throw new IllegalStateException(e); } }
    private static List<Library.Album> byName(String a, String b, long[] found) throws IOException, JSONException {
        for (String land : new String[]{"IL", "US"}) for (String q : b.isEmpty() ? new String[]{a} : new String[]{a, b}) {
            List<Hit> h = hits(get(ask(q, land, 12))), same = new ArrayList<>(); String x = Library.norm(a), y = Library.norm(b); for (Hit k : h) { String n = Library.norm(k.name); if (n.equals(x) || (!y.isEmpty() && n.equals(y))) same.add(k); }
            if (same.isEmpty()) { String z = Library.norm(q); boolean he = com.alonmeller.tapephone.draw.Ink.rtl(q); for (Hit k : h) { String n = Library.norm(k.name); if (he ? same.isEmpty() : n.contains(z) || z.contains(n)) same.add(k); if (same.size() >= 3) break; } } if (same.isEmpty()) continue;
            StringBuilder s = new StringBuilder(); for (Hit k : same.subList(0, Math.min(5, same.size()))) s.append(s.length() == 0 ? "" : ",").append(k.id); JSONArray all = get("lookup?id=" + s + "&entity=album&limit=200&country=" + land); List<Library.Album> best = new ArrayList<>(); for (Hit k : same) { List<Library.Album> l = sift(all, k.id); if (l.size() > best.size()) { best = l; found[0] = k.id; } } if (!best.isEmpty()) return best;
        } return new ArrayList<>();
    }
    private static List<Hit> hits(JSONArray a) throws JSONException { List<Hit> r = new ArrayList<>(); for (int i = 0; i < a.length(); i++) { JSONObject o = a.getJSONObject(i); Hit h = new Hit(); h.id = o.optLong("artistId"); h.name = o.optString("artistName").trim(); h.genre = o.optString("primaryGenreName"); if (h.id != 0 && !h.name.isEmpty()) r.add(h); } return r; }

    // ---- from a catalogue full of reissues to one sleeve per album ------------------------------
    private static final Pattern TAIL = Pattern.compile("\\s*[\\(\\[]([^\\)\\]]*)[\\)\\]]\\s*$"), DASH = Pattern.compile("\\s+[-–]\\s+(single|ep|e\\.p\\.|remaster(ed)?( \\d{4})?|\\d{4} remaster(ed)?|deluxe.*|live)$", Pattern.CASE_INSENSITIVE), ISSUE = Pattern.compile("remaster|deluxe|edition|version|expanded|bonus|anniversary|mono|stereo|explicit|reissue|special|super|digital|original|\\bep\\b|\\d{4}|disc|גרסה|גרסת|מהדור|מחודש|מיוחד|בונוס|שנה", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern EXTRA = Pattern.compile("greatest hits|best of|the very best|essential|anthology|collection|collected|\\blive\\b|unplugged|in concert|karaoke|instrumental|demos|b-sides|soundtrack|box set|complete|hits\\b|singles|remixes|tribute|sessions|bbc|הלהיטים|להיטי|המיטב|מיטב|האוסף|אוסף|הופעה חיה|בהופעה|הופעה|לייב|קריוקי|גרסאות כיסוי|הסינגלים", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    static String clean(String s) { String t = s.trim(); for (int i = 0; i < 4; i++) { Matcher m = TAIL.matcher(t); if (m.find() && m.start() > 0 && ISSUE.matcher(m.group(1)).find()) { t = t.substring(0, m.start()).trim(); continue; } m = DASH.matcher(t); if (m.find() && m.start() > 0) { t = t.substring(0, m.start()).trim(); continue; } break; } return t; }
    static List<Library.Album> sift(JSONArray a, long artist) throws JSONException {
        Map<String, Library.Album> by = new LinkedHashMap<>(); Map<String, Integer> plain = new HashMap<>();
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.getJSONObject(i); if (!"collection".equals(o.optString("wrapperType")) || (artist != 0 && o.optLong("artistId") != artist)) continue; String full = o.optString("collectionName").trim(); int n = o.optInt("trackCount"); if (full.isEmpty() || full.matches("(?i).*\\s[-–]\\s+single$") || n == 0 || n < 3) continue;
            Library.Album x = new Library.Album(); x.id = o.optLong("collectionId"); x.title = clean(full); x.artist = o.optString("artistName"); x.art = o.optString("artworkUrl100"); x.tracks = n; String d = o.optString("releaseDate"); try { x.year = d.length() >= 4 ? Integer.parseInt(d.substring(0, 4)) : 0; } catch (NumberFormatException e) { x.year = 0; } x.extra = EXTRA.matcher(x.title).find() || full.matches("(?i).*\\s[-–]\\s+ep$");
            String k = Library.norm(x.title); int p = x.title.equals(full) ? 0 : full.toLowerCase(java.util.Locale.ROOT).contains("remaster") ? 1 : 2; Library.Album was = by.get(k); if (was == null) { by.put(k, x); plain.put(k, p); } else { int y = was.year == 0 ? x.year : x.year == 0 ? was.year : Math.min(was.year, x.year); if (p < plain.get(k)) { by.put(k, x); plain.put(k, p); was = x; } was.year = y; }
        }
        List<Library.Album> r = new ArrayList<>(by.values()); r.sort((x, y) -> x.extra != y.extra ? (x.extra ? 1 : -1) : x.year != y.year ? (x.year == 0 ? 1 : y.year == 0 ? -1 : x.year - y.year) : x.title.compareTo(y.title)); return r.size() > 120 ? new ArrayList<>(r.subList(0, 120)) : r;
    }

    // ---- the wire ------------------------------------------------------------------------------------
    private static JSONArray get(String q) throws IOException, JSONException {
        IOException last = null; for (int k = 0; k < 3; k++) { try { return new JSONObject(new String(bytes(SITE + q, 4 << 20), StandardCharsets.UTF_8)).getJSONArray("results"); } catch (Busy e) { last = e; try { Thread.sleep(1500L * (k + 1)); } catch (InterruptedException x) { throw e; } } } throw last;
    }
    static final class Busy extends IOException { Busy(int n) { super("http " + n); } }
    static byte[] bytes(String url, int max) throws IOException {
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection(); h.setConnectTimeout(9000); h.setReadTimeout(12000); try { int n = h.getResponseCode(); if (n == 403 || n == 429 || n >= 500) throw new Busy(n); if (n != 200) throw new IOException("http " + n); try (InputStream in = h.getInputStream()) { ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[16384]; for (int k; (k = in.read(b)) > 0; ) { o.write(b, 0, k); if (o.size() > max) throw new IOException("too long"); } return o.toByteArray(); } } finally { h.disconnect(); }
    }
}

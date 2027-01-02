package com.alonmeller.tapephone;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;
import com.spotify.android.appremote.api.ConnectionParams;
import com.spotify.android.appremote.api.Connector;
import com.spotify.android.appremote.api.SpotifyAppRemote;
import com.spotify.android.appremote.api.error.AuthenticationFailedException;
import com.spotify.android.appremote.api.error.CouldNotFindSpotifyApp;
import com.spotify.android.appremote.api.error.NotLoggedInException;
import com.spotify.android.appremote.api.error.OfflineModeException;
import com.spotify.android.appremote.api.error.UserNotAuthorizedException;
import com.spotify.protocol.mappers.gson.GsonMapper;
import com.spotify.protocol.types.PlayerState;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Spotify, playing in the background through its own remote library. It works for an owner with Premium who registered this app once at Spotify's site for
 * developers and typed the number that he got there (Client ID). Nothing secret is needed: the sign-in happens at Spotify, in the browser.
 */
final class Spot {
    private Spot() {} static final String BACK = "tapephone://spotify"; private static final String AUTH = "https://accounts.spotify.com/authorize", TOKEN = "https://accounts.spotify.com/api/token", API = "https://api.spotify.com/v1/", SCOPE = "app-remote-control streaming";
    private static final ExecutorService io = Executors.newSingleThreadExecutor(); private static final Handler ui = new Handler(Looper.getMainLooper());
    interface Done { void got(boolean ok, String why); } /** Kept apart, so that no backup takes the sign-in along. */ private static SharedPreferences p(Context c) { return c.getApplicationContext().getSharedPreferences("spot", 0); }
    static String id(Context c) { return p(c).getString("spot.id", ""); } static boolean ready(Context c) { return !id(c).isEmpty() && !p(c).getString("spot.keep", "").isEmpty(); }
    static void forget(Context c) { cut(); SharedPreferences.Editor e = p(c).edit(); for (String k : p(c).getAll().keySet()) if (k.startsWith("spot.")) e.remove(k); e.apply(); }
    /** The mark of the key that signed this app, as Spotify's form wants it. */
    static String mark(Context c) { try { PackageInfo i = c.getPackageManager().getPackageInfo(c.getPackageName(), PackageManager.GET_SIGNING_CERTIFICATES); byte[] d = MessageDigest.getInstance("SHA-1").digest(i.signingInfo.getApkContentsSigners()[0].toByteArray()); StringBuilder s = new StringBuilder(); for (byte b : d) s.append(s.length() == 0 ? "" : ":").append(String.format("%02X", b)); return s.toString(); } catch (PackageManager.NameNotFoundException | GeneralSecurityException | RuntimeException e) { return ""; } }

    // ---- signing in, once --------------------------------------------------------------
    private static String random(int n) { byte[] b = new byte[n]; new SecureRandom().nextBytes(b); return url(b); } private static String url(byte[] b) { return Base64.encodeToString(b, Base64.URL_SAFE | Base64.NO_PADDING | Base64.NO_WRAP); }
    /** The page where the owner agrees. Only what this asked for can come back: the two random words are checked there and here. */
    static Uri page(Context c, String id) {
        String v = random(48), s = random(16), h; try { h = url(MessageDigest.getInstance("SHA-256").digest(v.getBytes(StandardCharsets.US_ASCII))); } catch (GeneralSecurityException e) { throw new IllegalStateException(e); } p(c).edit().putString("spot.try", id).putString("spot.word", v).putString("spot.state", s).apply();
        return Uri.parse(AUTH).buildUpon().appendQueryParameter("client_id", id).appendQueryParameter("response_type", "code").appendQueryParameter("redirect_uri", BACK).appendQueryParameter("code_challenge_method", "S256").appendQueryParameter("code_challenge", h).appendQueryParameter("state", s).appendQueryParameter("scope", SCOPE).build();
    }
    /** The browser came back. Ends with null when all is well, else with what went wrong. */
    static void back(Context c, Uri u, Consumer<String> done) {
        final SharedPreferences q = p(c); final String id = q.getString("spot.try", ""), v = q.getString("spot.word", ""), s = q.getString("spot.state", ""), code = u.getQueryParameter("code"), no = u.getQueryParameter("error"); if (s.isEmpty() || !s.equals(u.getQueryParameter("state"))) return; q.edit().remove("spot.word").remove("spot.state").remove("spot.try").apply(); if (code == null) { done.accept(no == null ? "?" : no); return; }
        io.execute(() -> { String e = null; try { keep(c, post("grant_type", "authorization_code", "code", code, "redirect_uri", BACK, "client_id", id, "code_verifier", v)); q.edit().putString("spot.id", id).apply(); } catch (IOException | JSONException x) { e = String.valueOf(x.getMessage()); } final String r = e; ui.post(() -> done.accept(r)); });
    }
    private static void keep(Context c, JSONObject o) throws JSONException { SharedPreferences.Editor e = p(c).edit().putString("spot.token", o.getString("access_token")).putLong("spot.until", System.currentTimeMillis() + o.optLong("expires_in", 3600) * 1000 - 60000); if (!o.optString("refresh_token").isEmpty()) e.putString("spot.keep", o.getString("refresh_token")); e.commit(); }
    private static JSONObject post(String... kv) throws IOException, JSONException { StringBuilder b = new StringBuilder(); for (int i = 0; i < kv.length; i += 2) b.append(i == 0 ? "" : "&").append(kv[i]).append('=').append(URLEncoder.encode(kv[i + 1], "UTF-8")); return talk(TOKEN, null, b.toString()); }
    private static final class Refused extends IOException { final int n; Refused(int n, String s) { super(n + " " + s); this.n = n; } }
    private static JSONObject talk(String url, String token, String body) throws IOException, JSONException {
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection(); h.setConnectTimeout(9000); h.setReadTimeout(12000);
        try { if (token != null) h.setRequestProperty("Authorization", "Bearer " + token); if (body != null) { h.setRequestMethod("POST"); h.setDoOutput(true); h.setRequestProperty("Content-Type", "application/x-www-form-urlencoded"); h.getOutputStream().write(body.getBytes(StandardCharsets.UTF_8)); } int n = h.getResponseCode(); InputStream in = n >= 400 ? h.getErrorStream() : h.getInputStream(); ByteArrayOutputStream o = new ByteArrayOutputStream(); if (in != null) { byte[] b = new byte[8192]; for (int k; (k = in.read(b)) > 0; ) { o.write(b, 0, k); if (o.size() > 2 << 20) throw new IOException("too long"); } } String s = new String(o.toByteArray(), StandardCharsets.UTF_8); if (n >= 400) throw new Refused(n, s.length() > 200 ? s.substring(0, 200) : s); return new JSONObject(s); } finally { h.disconnect(); }
    }
    private static String token(Context c, boolean force) throws IOException, JSONException {
        if (!force && System.currentTimeMillis() < p(c).getLong("spot.until", 0)) return p(c).getString("spot.token", ""); try { keep(c, post("grant_type", "refresh_token", "refresh_token", p(c).getString("spot.keep", ""), "client_id", id(c))); } catch (Refused e) { if (e.n == 400 || e.n == 401) p(c).edit().remove("spot.keep").commit(); throw e; } return p(c).getString("spot.token", "");
    }

    // ---- finding the album there ----------------------------------------------------------
    private static JSONArray search(Context c, String q, String type) throws IOException, JSONException { String u = API + "search?type=" + type + "&limit=10&q=" + URLEncoder.encode(q, "UTF-8"); JSONObject o; try { o = talk(u, token(c, false), null); } catch (Refused e) { if (e.n != 401) throw e; o = talk(u, token(c, true), null); } o = o.optJSONObject(type + "s"); return o == null || o.optJSONArray("items") == null ? new JSONArray() : o.getJSONArray("items"); }
    private static boolean by(JSONObject a, String[] names) { JSONArray l = a.optJSONArray("artists"); if (l != null) for (int i = 0; i < l.length(); i++) for (String n : names) if (!n.isEmpty() && Starter.same(l.optJSONObject(i).optString("name"), n)) return true; return false; }
    /** How well an album of theirs fits ours. The names are often written in another language there, so the number of songs counts too. */
    private static int fit(JSONObject x, Library.Album a, String[] names) { int s = 0; boolean by = by(x, names); if (Library.norm(Catalog.clean(x.optString("name"))).equals(Library.norm(Catalog.clean(a.title)))) s += 6; else if (Starter.same(x.optString("name"), a.title)) s += 4; if (by) s += 3; if (a.tracks > 0 && x.optInt("total_tracks") == a.tracks) s += 2; if (a.year > 0 && x.optString("release_date").startsWith(String.valueOf(a.year))) s += 1; if ("album".equals(x.optString("album_type"))) s += 1; return s; }
    private static String find(Context c, Library.Album a, String alt, String song) throws IOException, JSONException {
        String had = p(c).getString("spot.uri." + a.id, ""); if (a.id != 0 && !had.isEmpty()) return had; String[] names = {a.artist, alt}; String best = null; int top = 0; LinkedHashSet<String> ask = new LinkedHashSet<>(); ask.add("album:" + a.title + " artist:" + a.artist); ask.add(a.title + " " + a.artist); if (!alt.isEmpty()) ask.add(a.title + " " + alt);
        for (String q : ask) { JSONArray l = search(c, q, "album"); for (int i = 0; i < l.length(); i++) { JSONObject x = l.optJSONObject(i); if (x == null) continue; int f = fit(x, a, names); if (f > top) { top = f; best = x.optString("uri"); } } if (top >= 9) break; }
        if (top < 7 && !song.isEmpty()) for (String n : names) { if (n.isEmpty()) continue; JSONArray l = search(c, "track:" + song + " artist:" + n, "track"); for (int i = 0; i < l.length(); i++) { JSONObject x = l.optJSONObject(i) == null ? null : l.optJSONObject(i).optJSONObject("album"); if (x == null) continue; int f = fit(x, a, names) + 3; if (f > top) { top = f; best = x.optString("uri"); } } if (top >= 9) break; }
        if (top < 6 || best == null || best.isEmpty()) return null; if (a.id != 0) p(c).edit().putString("spot.uri." + a.id, best).apply(); return best;
    }

    // ---- the remote ---------------------------------------------------------------------------
    private static SpotifyAppRemote remote; private static boolean tying; private static String want = ""; private static Done wait; private static final Runnable off = Spot::cut;
    static void cut() { ui.removeCallbacks(off); SpotifyAppRemote r = remote; remote = null; if (r != null) try { SpotifyAppRemote.disconnect(r); } catch (RuntimeException ignored) { } } static void loose(long ms) { ui.removeCallbacks(off); ui.postDelayed(off, ms); }
    private static void end(boolean ok, String why) { Done d = wait; wait = null; if (d != null) d.got(ok, why); }
    static void stop() { wait = null; }
    /** Finds the album and plays it, while Spotify stays out of sight. */
    static void play(Context x, Library.Album a, String alt, String song, Done d) {
        final Context c = x.getApplicationContext(); wait = d; want = ""; tie(c, null); // wakes Spotify while the album is looked up
        io.execute(() -> { String u = null, e = null; try { u = find(c, a, alt, song); if (u == null) e = "not found there"; } catch (IOException | JSONException z) { e = String.valueOf(z.getMessage()); } final String uri = u, why = e; ui.post(() -> { if (wait != d) return; if (uri == null) { end(false, why); return; } Diary.add("found " + uri); want = uri; tie(c, () -> go(c, uri)); }); });
    }
    private static Runnable next; private static int trouble;
    /** Does the remote really work? Tells what to do about it when not, as a text; 0 when all is well. */
    static void check(Context x, Consumer<Integer> done) { final Context c = x.getApplicationContext(); cut(); final Done d = (ok, why) -> done.accept(ok ? 0 : trouble == 0 ? R.string.spot_other : trouble); wait = d; want = ""; tie(c, () -> { if (wait == d) end(true, ""); }); ui.postDelayed(() -> { if (wait == d) { trouble = R.string.spot_other; end(false, "no answer"); } }, 25000); }
    private static int meaning(Throwable t) { return t instanceof CouldNotFindSpotifyApp ? R.string.spot_absent : t instanceof NotLoggedInException ? R.string.spot_out : t instanceof OfflineModeException ? R.string.spot_offline : t instanceof AuthenticationFailedException || t instanceof UserNotAuthorizedException ? R.string.spot_unknown : R.string.spot_other; }
    private static void tie(Context c, Runnable then) {
        ui.removeCallbacks(off); if (then != null) next = then; if (remote != null && remote.isConnected()) { Runnable r = next; next = null; if (r != null) r.run(); return; } if (tying) return; tying = true;
        try { SpotifyAppRemote.connect(c, new ConnectionParams.Builder(id(c)).setRedirectUri(BACK).showAuthView(false).setJsonMapper(GsonMapper.create()).build(), new Connector.ConnectionListener() {
            @Override public void onConnected(SpotifyAppRemote r) { tying = false; remote = r; trouble = 0; Diary.add("tied to Spotify"); r.getPlayerApi().subscribeToPlayerState().setEventCallback(s -> heard(c, s)); Runnable q = next; next = null; if (q != null) q.run(); }
            @Override public void onFailure(Throwable t) { boolean was = tying; tying = false; remote = null; trouble = meaning(t); Diary.add("Spotify: " + t.getClass().getSimpleName() + " " + t.getMessage()); if (t instanceof UserNotAuthorizedException || t instanceof AuthenticationFailedException) p(c).edit().remove("spot.keep").apply(); /* connect again */ if (was || next != null) { next = null; end(false, t.getClass().getSimpleName()); } }
        }); } catch (RuntimeException e) { tying = false; next = null; end(false, String.valueOf(e.getMessage())); }
    }
    private static void go(Context c, String uri) { SpotifyAppRemote r = remote; if (r == null) { end(false, "gone"); return; } r.getPlayerApi().setShuffle(false); r.getPlayerApi().setRepeat(0); final Done d = wait; r.getPlayerApi().play(uri).setResultCallback(e -> ui.postDelayed(() -> { if (d != null && wait == d) end(true, "it plays, without a word"); }, 4000)).setErrorCallback(t -> { Diary.add("Spotify refused: " + t.getMessage()); end(false, String.valueOf(t.getMessage())); }); }
    private static void heard(Context c, PlayerState s) {
        if (s == null || s.track == null) return; String album = s.track.album == null ? "" : String.valueOf(s.track.album.name), by = s.track.artist == null ? "" : String.valueOf(s.track.artist.name); MediaHub.get(c).told(Apps.SPOTIFY, String.valueOf(s.track.name), by, album, s.track.duration, s.playbackPosition, !s.isPaused);
        if (!s.isPaused && wait != null && !want.isEmpty() && s.track.album != null && want.equals(s.track.album.uri)) end(true, ""); else if (!s.isPaused && wait != null && !want.isEmpty()) { final Done d = wait; ui.postDelayed(() -> { if (wait == d) end(true, "plays something"); }, 2600); } if (s.isPaused) loose(600000); else ui.removeCallbacks(off);
    }
}

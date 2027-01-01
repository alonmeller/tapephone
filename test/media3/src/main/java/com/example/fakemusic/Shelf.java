package com.example.fakemusic;

import android.content.Context;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/** The same small catalogue the tests serve to the app: album numbers, and song numbers made from them. */
final class Shelf {
    static final String[] N = {"הראשון", "השני", "השלישי", "הרביעי", "החמישי", "השישי", "השביעי", "השמיני", "התשיעי", "העשירי", "האחד עשר", "השנים עשר", "השלושה עשר"};
    private static JSONArray all(Context c) throws Exception { try (InputStream in = c.getAssets().open("sample.json")) { ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[8192]; for (int n; (n = in.read(b)) > 0; ) o.write(b, 0, n); return new JSONArray(o.toString("UTF-8")); } }
    private static MediaItem song(Context c, JSONObject a, JSONObject x, int n) throws Exception { int secs = Flags.of(c).getInt("secs", 150); return new MediaItem.Builder().setMediaId(String.valueOf(x.getLong("id") * 100 + n)).setUri("asset:///silence.wav").setClippingConfiguration(new MediaItem.ClippingConfiguration.Builder().setEndPositionMs(secs * 1000L).build()).setMediaMetadata(new MediaMetadata.Builder().setTitle(n < N.length ? "השיר " + N[n] : "שיר " + (n + 1)).setArtist(a.getString("name")).setAlbumTitle(x.getString("title")).setIsPlayable(true).setIsBrowsable(false).build()).build(); }
    /** An album number gives its songs in order; a song number gives that song, and after it songs of other albums, like a real app that plays on by itself. */
    static List<MediaItem> byId(Context c, String id) throws Exception {
        List<MediaItem> r = new ArrayList<>(); JSONArray l = all(c); long k; try { k = Long.parseLong(id); } catch (NumberFormatException e) { return r; } boolean no = Flags.of(c).getBoolean("noalbums", false);
        for (int i = 0; i < l.length(); i++) { JSONObject a = l.getJSONObject(i); JSONArray q = a.getJSONArray("albums"); for (int j = 0; j < q.length(); j++) { JSONObject x = q.getJSONObject(j); long n = x.getLong("id"); if (n == k && !no) for (int s = 0; s < x.getInt("tracks"); s++) r.add(song(c, a, x, s)); else if (k / 100 == n && k % 100 < x.getInt("tracks")) { r.add(song(c, a, x, (int) (k % 100))); for (int z = 0; z < 3; z++) { JSONObject other = q.getJSONObject((j + 1) % q.length()); r.add(song(c, a, other, z + 3)); } } } } return r;
    }
    static String named(Context c, String album) throws Exception { if (album == null) return null; JSONArray l = all(c); for (int i = 0; i < l.length(); i++) { JSONArray q = l.getJSONObject(i).getJSONArray("albums"); for (int j = 0; j < q.length(); j++) if (album.startsWith(q.getJSONObject(j).getString("title"))) return q.getJSONObject(j).getString("id"); } return null; }
}

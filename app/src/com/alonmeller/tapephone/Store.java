package com.alonmeller.tapephone;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import com.alonmeller.tapephone.draw.Look;
import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Everything that is remembered between runs. Nothing here ever leaves the phone. */
public final class Store {
    public interface Change { void onStoreChange(); }
    private static Store me; public final SharedPreferences p; private final File dir; private Look look; private final List<Change> ls = new CopyOnWriteArrayList<>();
    public static synchronized Store get(Context c) { if (me == null) me = new Store(c.getApplicationContext()); return me; }
    private Store(Context c) { p = c.getSharedPreferences("tapephone", 0); dir = c.getFilesDir(); }
    public void listen(Change c) { if (!ls.contains(c)) ls.add(c); } public void forget(Change c) { ls.remove(c); }
    public void changed() { for (Change c : ls) c.onStoreChange(); }

    public synchronized Look look() {
        if (look != null) return look; Look k = new Look(); k.deck = p.getInt("deck", 3); k.paint = p.getInt("paint", 0); k.light = clamp(p.getInt("light", 0), Look.LIGHTS.length); k.lightAmt = p.getFloat("lightAmt", .7f); k.tape = p.getInt("tape", -1); k.label = p.getInt("label", 0); k.card = p.getInt("card", 0); k.cover = p.getBoolean("cover", false); k.dust = p.getFloat("dust", .25f); k.smudge = p.getFloat("smudge", .2f); k.scratch = p.getFloat("scratch", .15f);
        try { JSONArray a = new JSONArray(p.getString("stickers", "[]")); for (int i = 0; i < a.length(); i++) { JSONObject o = a.getJSONObject(i); k.stickers.add(new Look.Sticker(o.getInt("i"), (float) o.getDouble("x"), (float) o.getDouble("y"), (float) o.getDouble("s"), (float) o.getDouble("r"))); } } catch (JSONException e) { k.stickers.clear(); }
        return look = k;
    }
    private static int clamp(int v, int n) { return v < 0 || v >= n ? 0 : v; }
    /** A copy that can be handed to another thread. */
    public static Look copy(Look k) { Look n = new Look(); n.deck = k.deck; n.paint = k.paint; n.light = k.light; n.lightAmt = k.lightAmt; n.tape = k.tape; n.label = k.label; n.card = k.card; n.cover = k.cover; n.dust = k.dust; n.smudge = k.smudge; n.scratch = k.scratch; for (Look.Sticker s : k.stickers) n.stickers.add(new Look.Sticker(s.id, s.x, s.y, s.size, s.rot)); return n; }
    public synchronized Look lookCopy() { return copy(look()); }
    public void saveLook(Look k) {
        synchronized (this) { look = copy(k); } JSONArray a = new JSONArray(); try { for (Look.Sticker s : k.stickers) a.put(new JSONObject().put("i", s.id).put("x", s.x).put("y", s.y).put("s", s.size).put("r", s.rot)); } catch (JSONException ignored) { }
        p.edit().putInt("deck", k.deck).putInt("paint", k.paint).putInt("light", k.light).putFloat("lightAmt", k.lightAmt).putInt("tape", k.tape).putInt("label", k.label).putInt("card", k.card).putBoolean("cover", k.cover).putFloat("dust", k.dust).putFloat("smudge", k.smudge).putFloat("scratch", k.scratch).putString("stickers", a.toString()).apply(); changed();
    }

    public boolean sounds() { return p.getBoolean("sounds", true); } public float volume() { return p.getFloat("volume", .6f); } public boolean motor() { return p.getBoolean("motor", false); } public boolean haptic() { return p.getBoolean("haptic", true); }
    /** 0: jump 15 seconds only in podcast and book apps, 1: always, 2: never. */
    public int jump() { return p.getInt("jump", 0); } public int scene() { return p.getInt("scene", 0); } public boolean awake() { return p.getBoolean("awake", true); }
    /** Every app that ever played something here, so that it can be switched off later. */
    public Set<String> seen() { return new HashSet<>(p.getStringSet("seen", new HashSet<>())); }
    void seen(List<android.media.session.MediaController> l) { Set<String> s = seen(); boolean n = false; for (android.media.session.MediaController m : l) n |= s.add(m.getPackageName()); if (n) p.edit().putStringSet("seen", s).apply(); }
    public Set<String> muted() { return new HashSet<>(p.getStringSet("muted", new HashSet<>())); }
    public List<String> shortcuts() { String s = p.getString("shortcuts", null); return s == null || s.isEmpty() ? null : new ArrayList<>(Arrays.asList(s.split(","))); }

    // ---- last tape and what played before it ------------------------------------
    public void saveTrack(Track t) { p.edit().putString("t.pkg", t.pkg).putString("t.title", t.title).putString("t.artist", t.artist).putString("t.album", t.album).putLong("t.dur", t.dur).putLong("t.pos", t.position()).apply(); }
    public void saveArt(Bitmap b) { File f = new File(dir, "art.webp"); if (b == null) { f.delete(); return; } File n = new File(dir, "art.tmp"); try (FileOutputStream o = new FileOutputStream(n)) { b.compress(Bitmap.CompressFormat.WEBP_LOSSY, 88, o); } catch (Exception e) { return; } n.renameTo(f); }
    public Track loadTrack() { Track t = new Track(); t.pkg = p.getString("t.pkg", ""); t.title = p.getString("t.title", ""); t.artist = p.getString("t.artist", ""); t.album = p.getString("t.album", ""); t.dur = p.getLong("t.dur", 0); t.pos = p.getLong("t.pos", 0); try { File f = new File(dir, "art.webp"); if (f.exists()) t.art = BitmapFactory.decodeFile(f.getPath()); } catch (Throwable ignored) { } return t; }
    private LinkedHashSet<String> past;
    public synchronized void remember(Track t) { if (t.title.isEmpty()) return; past(); String k = t.title.replace('\n', ' ') + "\n" + t.artist.replace('\n', ' '); past.remove(k); past.add(k); while (past.size() > 30) past.remove(past.iterator().next()); p.edit().putString("past", new JSONArray(past).toString()).apply(); }
    /** Newest first; each entry is {title, artist}. */
    public synchronized List<String[]> past() { if (past == null) { past = new LinkedHashSet<>(); try { JSONArray a = new JSONArray(p.getString("past", "[]")); for (int i = 0; i < a.length(); i++) past.add(a.getString(i)); } catch (JSONException ignored) { } } List<String[]> r = new ArrayList<>(); for (String s : past) { int i = s.indexOf('\n'); r.add(0, new String[]{i < 0 ? s : s.substring(0, i), i < 0 ? "" : s.substring(i + 1)}); } return r; }
}

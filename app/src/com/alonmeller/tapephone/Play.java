package com.alonmeller.tapephone;

import android.content.Context;
import android.os.BatteryManager;
import com.alonmeller.tapephone.draw.CardArt;
import com.alonmeller.tapephone.draw.LcdArt;
import com.alonmeller.tapephone.draw.Look;
import com.alonmeller.tapephone.draw.Pal;
import com.alonmeller.tapephone.draw.TapeArt;
import com.alonmeller.tapephone.draw.Tapes;
import java.util.ArrayList;
import java.util.List;

/** Turns what is playing into what is written on the tape, the display and the card. */
final class Play {
    private Play() {}
    static int hash(String s) { int h = 7; for (int i = 0; i < s.length(); i++) h = h * 31 + s.charAt(i); return (h ^ (h >>> 13)) & 0x7FFFFFF; }
    /** One album is one cassette, wherever it is seen and whichever app plays it. */
    static String key(Track t) { return t.album.isEmpty() ? t.tapeKey() : "own|" + Library.norm(Catalog.clean(t.album)); }
    static Tapes.Style tape(Look k, Track t) { return Tapes.ALL[k.tape >= 0 && k.tape < Tapes.ALL.length ? k.tape : t.empty() ? 0 : Tapes.forAlbum(key(t))]; }
    static TapeArt.Label label(Context c, Look k, Track t, boolean allowed) {
        TapeArt.Label l = new TapeArt.Label(); l.mode = k.label; l.seed = hash(key(t)); l.art = t.art; l.artSticker = k.cover;
        if (!allowed) { l.title = c.getString(R.string.connect_title); l.artist = c.getString(R.string.connect_sub); l.seed = 2; l.art = null; } else if (t.empty()) { l.title = c.getString(R.string.empty_title); l.artist = c.getString(R.string.empty_sub); l.seed = 2; l.art = null; } else { l.title = t.title; l.artist = t.artist; } return l;
    }
    static LcdArt.Info lcd(Context c, Track t, int icon) {
        LcdArt.Info i = new LcdArt.Info(); i.title = t.title; i.artist = t.artist; i.pos = t.position(); i.dur = t.dur; i.playing = t.playing(); BatteryManager b = (BatteryManager) c.getSystemService(Context.BATTERY_SERVICE); int q = b == null ? 100 : b.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY); i.battery = q < 0 || q > 100 ? 100 : q; i.charging = b != null && b.isCharging(); i.apps = new ArrayList<>(); for (String p : Apps.shortcuts(c)) i.apps.add(Apps.icon(c, p, icon)); return i;
    }
    static boolean hand(Look k, Track t) { return k.card == 2 || (k.card == 0 && hash(key(t)) % 2 == 0); }
    static CardArt.Info card(Context c, Look k, Track t) {
        CardArt.Info i = new CardArt.Info(); i.title = t.empty() ? c.getString(R.string.empty_title) : t.title; i.artist = t.artist; i.album = t.album.equals(t.title) ? "" : t.album; i.art = t.art; i.seed = hash(key(t)); i.pal = Pal.of(t.art, i.seed); i.hand = hand(k, t); int at = active(t);
        if (!t.queue.isEmpty()) { for (int n = 0; n < t.queue.size(); n++) { Track.Q q = t.queue.get(n); i.items.add(new CardArt.Item(q.title, q.sub, n == at, q.id)); } }
        else { List<String[]> past = Store.get(c).past(); if (!t.empty()) i.items.add(new CardArt.Item(t.title, t.artist, true, -1)); for (String[] p : past) if (!(p[0].equals(t.title) && p[1].equals(t.artist))) i.items.add(new CardArt.Item(p[0], p[1], false, -1)); i.note = c.getString(i.items.isEmpty() ? R.string.card_empty : R.string.card_past); }
        return i;
    }
    static int active(Track t) { if (t.queue.isEmpty() || t.queueId == -2) return -1; if (t.queueId != -1) for (int n = 0; n < t.queue.size(); n++) if (t.queue.get(n).id == t.queueId) return n; for (int n = 0; n < t.queue.size(); n++) if (t.queue.get(n).title.equals(t.title)) return n; return -1; }
}

package com.example.fakemusic;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.util.Log;

/** The tests choose here how this player behaves: am broadcast -n com.example.fakemusic/.Flags --ez noalbums true --ei secs 7 */
public class Flags extends BroadcastReceiver {
    static SharedPreferences of(Context c) { return c.getSharedPreferences("flags", 0); }
    @Override public void onReceive(Context c, Intent i) { SharedPreferences.Editor e = of(c).edit(); if (i.getBooleanExtra("reset", false)) e.clear(); if (i.getExtras() != null) for (String k : i.getExtras().keySet()) { Object v = i.getExtras().get(k); if (v instanceof Boolean) e.putBoolean(k, (Boolean) v); else if (v instanceof Integer) e.putInt(k, (Integer) v); } e.commit(); Log.i("FakeMusic", "flags " + of(c).getAll()); }
}

package com.alonmeller.tapephone;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Touches on the widget arrive here. */
public final class TapReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) { if (WidgetEngine.LOOK.equals(i.getAction())) WidgetEngine.get(c).look(); else if (WidgetEngine.ACT.equals(i.getAction()) && i.getStringExtra("cmd") != null) WidgetEngine.get(c).tap(i.getIntExtra("id", 0), i.getStringExtra("cmd"), i.getIntExtra("arg", 0)); }
}

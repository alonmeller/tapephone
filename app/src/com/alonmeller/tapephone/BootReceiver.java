package com.alonmeller.tapephone;

import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.service.notification.NotificationListenerService;

/** After a restart or an update: reconnect to the music and redraw. */
public final class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) { rebind(c); MediaHub.get(c).start(); WidgetEngine.get(c).refreshAll(); }
    static void rebind(Context c) { if (MediaHub.full(c) && MediaHub.allowed(c)) try { NotificationListenerService.requestRebind(new ComponentName(c, TapeListener.class)); } catch (RuntimeException ignored) { } }
}

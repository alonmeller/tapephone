package com.alonmeller.tapephone;

import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

/** Android lets an app see what is playing only through this service. It never looks at a notification; the manifest asks not to be sent any. */
public final class TapeListener extends NotificationListenerService {
    @Override public void onListenerConnected() { MediaHub.get(this).start(); WidgetEngine.get(this).refreshAll(); }
    @Override public void onListenerDisconnected() { if (!MediaHub.allowed(this)) { MediaHub.get(this).stop(); WidgetEngine.get(this).refreshAll(); } }
    @Override public void onNotificationPosted(StatusBarNotification n) { } @Override public void onNotificationRemoved(StatusBarNotification n) { }
}

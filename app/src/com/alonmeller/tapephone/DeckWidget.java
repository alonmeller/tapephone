package com.alonmeller.tapephone;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.os.Bundle;

public final class DeckWidget extends AppWidgetProvider {
    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { MediaHub.get(c).start(); BroadcastReceiver.PendingResult r = goAsync(); WidgetEngine.get(c).refresh(ids, false, r == null ? null : r::finish); }
    @Override public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle o) { BroadcastReceiver.PendingResult r = goAsync(); WidgetEngine.get(c).refresh(new int[]{id}, true, r == null ? null : r::finish); }
    @Override public void onDeleted(Context c, int[] ids) { WidgetEngine.get(c).removed(ids); }
}

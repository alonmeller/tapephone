package com.alonmeller.tapephone;

import android.app.Application;
import android.graphics.Typeface;
import com.alonmeller.tapephone.draw.Fonts;

public final class App extends Application {
    @Override public void onCreate() {
        super.onCreate(); Fonts.loader = n -> { try { return Typeface.createFromAsset(getAssets(), "fonts/" + n + ".ttf"); } catch (RuntimeException e) { return Typeface.DEFAULT; } };
        Sounds.get(this); MediaHub.get(this).start(); WidgetEngine e = WidgetEngine.get(this); if (e.ids().length > 0) e.refreshAll();
    }
}

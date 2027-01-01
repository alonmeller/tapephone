package com.alonmeller.tapephone;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.SoundPool;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;

/** Clicks, knocks and the small vibration that goes with them. */
public final class Sounds {
    private static Sounds me; private final SoundPool pool; private final Context c; private final Vibrator vib; public final int down, up, tape, drawer, paper, wind; private final boolean[] ready = new boolean[32];
    public static synchronized Sounds get(Context c) { if (me == null) me = new Sounds(c.getApplicationContext()); return me; }
    private Sounds(Context c) { this.c = c; pool = new SoundPool.Builder().setMaxStreams(4).setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build(); pool.setOnLoadCompleteListener((p, id, st) -> { if (st == 0 && id < ready.length) ready[id] = true; }); down = pool.load(c, R.raw.key_down, 1); up = pool.load(c, R.raw.key_up, 1); tape = pool.load(c, R.raw.tape_in, 1); drawer = pool.load(c, R.raw.drawer, 1); paper = pool.load(c, R.raw.paper, 1); wind = pool.load(c, R.raw.wind, 1); VibratorManager m = (VibratorManager) c.getSystemService(Context.VIBRATOR_MANAGER_SERVICE); vib = m == null ? null : m.getDefaultVibrator(); }
    public void play(int id) { Store s = Store.get(c); if (!s.sounds() || (id == wind && !s.motor())) return; float v = s.volume(); if (id < ready.length && ready[id]) pool.play(id, v, v, 1, 0, 1); else new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> { if (id < ready.length && ready[id]) pool.play(id, v, v, 1, 0, 1); }, 120); }
    public void tick() { tap(VibrationEffect.EFFECT_CLICK); } public void light() { tap(VibrationEffect.EFFECT_TICK); }
    private void tap(int e) { if (vib == null || !Store.get(c).haptic()) return; try { vib.vibrate(VibrationEffect.createPredefined(e)); } catch (RuntimeException ignored) { } }
}

package com.alonmeller.tapephone;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.SoundPool;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;

/** Clicks, knocks and the small vibration that goes with them. */
public final class Sounds {
    private static Sounds me; private final SoundPool pool; private final Context c; private final Vibrator vib; public final int down, up, tape, drawer, paper, wind, lidOpen, lidShut, sleeve; private final boolean rich; private final boolean[] ready = new boolean[32];
    public static synchronized Sounds get(Context c) { if (me == null) me = new Sounds(c.getApplicationContext()); return me; }
    private Sounds(Context c) { this.c = c; pool = new SoundPool.Builder().setMaxStreams(4).setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build(); pool.setOnLoadCompleteListener((p, id, st) -> { if (st == 0 && id < ready.length) ready[id] = true; }); down = pool.load(c, R.raw.key_down, 1); up = pool.load(c, R.raw.key_up, 1); tape = pool.load(c, R.raw.tape_in, 1); drawer = pool.load(c, R.raw.drawer, 1); paper = pool.load(c, R.raw.paper, 1); wind = pool.load(c, R.raw.wind, 1); lidOpen = pool.load(c, R.raw.lid_open, 1); lidShut = pool.load(c, R.raw.lid_shut, 1); sleeve = pool.load(c, R.raw.sleeve, 1); VibratorManager m = (VibratorManager) c.getSystemService(Context.VIBRATOR_MANAGER_SERVICE); vib = m == null ? null : m.getDefaultVibrator(); rich = vib != null && vib.hasVibrator() && vib.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_CLICK, VibrationEffect.Composition.PRIMITIVE_TICK); }
    public void play(int id) { Store s = Store.get(c); if (!s.sounds() || (id == wind && !s.motor())) return; float v = s.volume(); if (id < ready.length && ready[id]) pool.play(id, v, v, 1, 0, 1); else new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> { if (id < ready.length && ready[id]) pool.play(id, v, v, 1, 0, 1); }, 120); }
    /** 0 soft, 1 regular, 2 strong. */
    private int force() { return Store.get(c).p.getInt("feel", 1); } private static VibrationEffect one(int effect, float scale) { return VibrationEffect.startComposition().addPrimitive(effect, scale).compose(); }
    private static final int CLICK = VibrationEffect.Composition.PRIMITIVE_CLICK, TICK = VibrationEffect.Composition.PRIMITIVE_TICK;
    /** A key goes down. */
    public void tick() { int f = force(); if (f == 2) feel(VibrationEffect.createOneShot(26, 255)); else if (rich) feel(one(CLICK, f == 0 ? .45f : 1f)); else feel(VibrationEffect.createPredefined(f == 0 ? VibrationEffect.EFFECT_TICK : VibrationEffect.EFFECT_CLICK)); }
    /** A key comes up, a switch, a letter, one step of a slider. */
    public void light() { int f = force(); if (f == 2) feel(VibrationEffect.createOneShot(12, 200)); else if (rich) feel(one(TICK, f == 0 ? .5f : 1f)); else feel(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK)); }
    /** Something heavy: the lid, the cassette falling into place. */
    public void thud() { int f = force(); if (f == 2) feel(VibrationEffect.createWaveform(new long[]{0, 36, 34, 24}, new int[]{0, 255, 0, 190}, -1)); else if (f == 0) { if (rich) feel(one(CLICK, .8f)); else feel(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK)); } else if (rich) feel(VibrationEffect.startComposition().addPrimitive(CLICK, 1f).addPrimitive(CLICK, .7f, 45).compose()); else feel(VibrationEffect.createPredefined(VibrationEffect.EFFECT_HEAVY_CLICK)); }
    /** These stand for real keys, so they are also allowed when the touch comes from the home screen. */
    private void feel(VibrationEffect e) { if (vib == null || !Store.get(c).haptic()) return; try { if (android.os.Build.VERSION.SDK_INT >= 33) vib.vibrate(e, android.os.VibrationAttributes.createForUsage(android.os.VibrationAttributes.USAGE_PHYSICAL_EMULATION)); else vib.vibrate(e); } catch (RuntimeException ignored) { } }
}

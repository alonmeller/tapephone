package com.spotify.android.appremote.internal;
/** Spotify's library looks for this class first. Only builds for the tests have it; it points to the pretend player. */
public class DebugSpotifyLocator implements PackageProvider { public DebugSpotifyLocator() { } @Override public String getPackageName(android.content.Context c) { return com.alonmeller.tapephone.BuildFlags.SPOT; } }

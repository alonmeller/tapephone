package com.example.fakemusic;

import android.app.PendingIntent;
import android.content.Intent;
import android.util.Log;
import androidx.annotation.OptIn;
import androidx.media3.common.AudioAttributes;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.Player;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.session.LibraryResult;
import androidx.media3.session.MediaLibraryService;
import androidx.media3.session.MediaSession;
import androidx.media3.session.SessionError;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import java.util.ArrayList;
import java.util.List;

/** Obeys only the apps that Media3 trusts, and refuses browsers, like the real app does. */
@OptIn(markerClass = UnstableApi.class)
public class MusicService extends MediaLibraryService {
    private static final String T = "FakeMusic"; private MediaLibrarySession session; private ExoPlayer player;
    @Override public void onCreate() {
        super.onCreate(); Log.i(T, "service awake"); player = new ExoPlayer.Builder(this).setAudioAttributes(new AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), true).build();
        player.addListener(new Player.Listener() { @Override public void onMediaItemTransition(MediaItem i, int why) { Log.i(T, "now " + (i == null ? "-" : i.mediaId)); } @Override public void onIsPlayingChanged(boolean on) { Log.i(T, on ? "sounds" : "silent"); } });
        session = new MediaLibrarySession.Builder(this, player, new Back()).setSessionActivity(PendingIntent.getActivity(this, 0, new Intent(this, OpenActivity.class), PendingIntent.FLAG_IMMUTABLE)).build();
    }
    @Override public MediaLibrarySession onGetSession(MediaSession.ControllerInfo c) { return session; }
    @Override public void onDestroy() { Log.i(T, "service gone"); session.release(); player.release(); super.onDestroy(); }
    private final class Back implements MediaLibrarySession.Callback {
        @Override public MediaSession.ConnectionResult onConnect(MediaSession s, MediaSession.ControllerInfo c) { boolean own = c.getPackageName().equals(getPackageName()); Log.i(T, "connect " + c.getPackageName() + " trusted=" + c.isTrusted()); if (!own && Flags.of(MusicService.this).getBoolean("deaf", false)) return MediaSession.ConnectionResult.reject(); return new MediaSession.ConnectionResult.AcceptedResultBuilder(s, c).build(); }
        @Override public ListenableFuture<LibraryResult<MediaItem>> onGetLibraryRoot(MediaLibrarySession s, MediaSession.ControllerInfo c, LibraryParams p) { return Futures.immediateFuture(LibraryResult.ofError(SessionError.ERROR_PERMISSION_DENIED)); }
        @Override public ListenableFuture<List<MediaItem>> onAddMediaItems(MediaSession s, MediaSession.ControllerInfo c, List<MediaItem> in) {
            List<MediaItem> r = new ArrayList<>(); try { for (MediaItem i : in) { String id = i.mediaId, q = i.requestMetadata.searchQuery; if (q != null) { Log.i(T, "asked by name: " + q); if (Flags.of(MusicService.this).getBoolean("nosearch", false)) continue; id = Shelf.named(MusicService.this, q); } else Log.i(T, "asked by id: " + id); if (id != null) r.addAll(Shelf.byId(MusicService.this, id)); } } catch (Exception e) { Log.w(T, e); } Log.i(T, "gives " + r.size() + " songs"); return r.isEmpty() ? Futures.immediateFailedFuture(new UnsupportedOperationException()) : Futures.immediateFuture(r);
        }
    }
}

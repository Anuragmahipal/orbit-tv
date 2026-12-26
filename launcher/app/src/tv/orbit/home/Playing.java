package tv.orbit.home;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.Handler;
import android.os.Looper;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Knows whose sound is coming out of the TV. It stays on the TV: nothing here is sent anywhere. */
final class Playing {
    static final class Now { String key, app, title, by, who; Bitmap art, icon; int color; }
    private final Context c; private final Consumer<Now> tell; private final MediaSessionManager m; private final ComponentName ears; private final Handler h = new Handler(Looper.getMainLooper());
    private final List<MediaController> all = new ArrayList<>(); private Now now; private boolean on;
    private final MediaSessionManager.OnActiveSessionsChangedListener moved = this::follow; private final Runnable look = this::look, quiet = () -> { now = null; tell(null); };
    private final MediaController.Callback cb = new MediaController.Callback() {
        @Override public void onPlaybackStateChanged(PlaybackState s) { soon(); }
        @Override public void onMetadataChanged(MediaMetadata d) { soon(); }
        @Override public void onSessionDestroyed() { soon(); }
    };

    Playing(Context c, Consumer<Now> tell) { this.c = c; this.tell = tell; m = c.getSystemService(MediaSessionManager.class); ears = new ComponentName(c, Ears.class); }

    void start() {
        if (on) return;
        try { m.addOnActiveSessionsChangedListener(moved, ears, h); on = true; follow(m.getActiveSessions(ears)); } catch (SecurityException e) { on = false; } // not allowed to know: no island
    }
    void stop() { if (!on) return; on = false; h.removeCallbacksAndMessages(null); m.removeOnActiveSessionsChangedListener(moved); follow(null); h.removeCallbacksAndMessages(null); }

    private void follow(List<MediaController> l) { for (MediaController k : all) k.unregisterCallback(cb); all.clear(); if (l != null) for (MediaController k : l) { k.registerCallback(cb, h); all.add(k); } soon(); }
    private void soon() { h.removeCallbacks(look); h.postDelayed(look, 150); }
    private void tell(Now n) { tell.accept(n); }

    private void look() {
        MediaController k = null; for (MediaController x : all) { PlaybackState s = x.getPlaybackState(); if (s != null && (s.getState() == PlaybackState.STATE_PLAYING || s.getState() == PlaybackState.STATE_BUFFERING && now != null)) { k = x; break; } }
        if (k == null) { if (now != null) { h.removeCallbacks(quiet); h.postDelayed(quiet, 1800); } return; } // a breath between two songs is not silence
        h.removeCallbacks(quiet); MediaMetadata d = k.getMetadata(); String pkg = k.getPackageName(); Bitmap art = d == null ? null : first(d);
        String title = d == null ? null : text(d, MediaMetadata.METADATA_KEY_DISPLAY_TITLE, MediaMetadata.METADATA_KEY_TITLE), by = d == null ? null : text(d, MediaMetadata.METADATA_KEY_ARTIST, MediaMetadata.METADATA_KEY_ALBUM_ARTIST, MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE);
        String key = pkg + "|" + title + "|" + by + "|" + (art != null); if (now != null && now.key.equals(key)) return;
        now = make(c, pkg, title, by, art); now.key = key; tell(now);
    }

    static Now make(Context c, String pkg, String title, String by, Bitmap art) {
        Now n = new Now(); n.key = pkg + title; PackageManager pm = c.getPackageManager(); n.app = pkg;
        try { n.app = String.valueOf(pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0))).split(" - |: ")[0].trim(); Drawable d = pm.getApplicationIcon(pkg); int q = U.px(56); n.icon = Bitmap.createBitmap(q, q, Bitmap.Config.ARGB_8888); d.setBounds(0, 0, q, q); d.draw(new Canvas(n.icon)); } catch (PackageManager.NameNotFoundException ignored) {}
        n.title = title == null ? n.app : title; n.who = title == null ? null : by; n.by = title == null ? "Playing" : by == null ? n.app : by + " on " + n.app;
        if (art != null) { int q = Math.min(art.getWidth(), art.getHeight()); Bitmap s = art.getConfig() == Bitmap.Config.HARDWARE ? art.copy(Bitmap.Config.ARGB_8888, false) : art; n.art = Bitmap.createScaledBitmap(Bitmap.createBitmap(s, (s.getWidth() - q) / 2, (s.getHeight() - q) / 2, q, q), U.px(56), U.px(56), true); }
        n.color = n.art != null ? App.glow(n.art) : n.icon != null ? App.glow(n.icon) : 0xFFFFFFFF; return n;
    }

    private static String text(MediaMetadata d, String... keys) { for (String k : keys) { CharSequence t = d.getText(k); if (t != null && t.toString().trim().length() > 0) return t.toString().trim(); } return null; }
    private static Bitmap first(MediaMetadata d) { for (String k : new String[]{MediaMetadata.METADATA_KEY_ALBUM_ART, MediaMetadata.METADATA_KEY_ART, MediaMetadata.METADATA_KEY_DISPLAY_ICON}) { Bitmap b = d.getBitmap(k); if (b != null) return b; } return null; }
}

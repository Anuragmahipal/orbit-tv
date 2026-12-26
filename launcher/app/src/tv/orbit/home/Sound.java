package tv.orbit.home;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.SoundPool;
import android.os.Handler;
import android.os.Looper;

/** Short sounds that answer the remote. The sound files are made by mksounds.py. */
final class Sound {
    static final int TICK = 0, BUMP = 1, OPEN = 2, BACK = 3, PICK = 4, UP = 5, DOWN = 6, NOTE = 7, TURN = 8, START = 9, SILENCE = 10;
    private static final String[] FILES = {"tick", "bump", "open", "back", "pick", "up", "down", "note", "turn", "start", "silence"};
    private final int[] ids = new int[FILES.length]; private final boolean[] ready = new boolean[FILES.length];
    private final SoundPool pool; private final SharedPreferences prefs; private final Handler h; private final android.os.HandlerThread worker = new android.os.HandlerThread("sound", android.os.Process.THREAD_PRIORITY_URGENT_AUDIO);
    private volatile boolean on; private boolean awake, playing; private int hum, start;

    Sound(Context c, SharedPreferences p) {
        worker.start(); h = new Handler(worker.getLooper()); prefs = p; on = p.getBoolean("sound", true);
        pool = new SoundPool.Builder().setMaxStreams(7).setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build();
        pool.setOnLoadCompleteListener((s, id, status) -> h.post(() -> { for (int i = 0; i < ids.length; i++) if (ids[i] == id) { ready[i] = status == 0; if (i == SILENCE) hum(); } }));
        for (int i = 0; i < FILES.length; i++) try (AssetFileDescriptor f = c.getAssets().openFd("sound/" + FILES[i] + ".wav")) { ids[i] = pool.load(f, 1); } catch (Exception e) { ids[i] = 0; }
    }

    boolean on() { return on; }
    void set(boolean o) { on = o; prefs.edit().putBoolean("sound", o).apply(); h.post(this::hum); }

    void play(int s) { play(s, 1, 0, 1); }

    /** @param x where on the screen it happens, -1 to 1 */
    void play(int s, float vol, float x, float rate) {
        if (!on) return; float k = x * .4f;
        h.post(() -> { if (!ready[s]) return; int id = pool.play(ids[s], vol * Math.min(1, 1 - k), vol * Math.min(1, 1 + k), s == START ? 2 : 1, 0, rate); if (s == START) start = id; });
    }

    /** Lets the start-up chord go when the intro is skipped. */
    void hush() { h.post(this::fade); }
    private void fade() { int id = start; start = 0; if (id != 0) for (int i = 1; i <= 12; i++) { float v = 1 - i / 12f; h.postDelayed(() -> { if (v > 0) pool.setVolume(id, v, v); else pool.stop(id); }, i * 30L); } }

    /** While someone is using the TV a silent sound keeps the speakers ready, or the first tick would come late. */
    void awake(boolean o) { h.post(() -> { awake = o; hum(); }); }
    private void hum() {
        boolean want = awake && on && ready[SILENCE]; if (want == playing) return; playing = want;
        if (want) hum = pool.play(ids[SILENCE], .01f, .01f, 3, -1, 1); else { pool.stop(hum); hum = 0; }
    }

    void release() { h.removeCallbacksAndMessages(null); h.post(pool::release); worker.quitSafely(); }
}

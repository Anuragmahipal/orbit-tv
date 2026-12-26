package tv.orbit.home;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import java.io.InputStream;
import java.util.function.Consumer;

/** The scene: photo at the back, glass clock in the middle, mountains in front. It drifts slowly and it can rain. */
final class Sky extends FrameLayout {
    private static final long REST_AFTER = 90_000;
    private static final int LEFT = 65; // where the time starts, in line with the date
    private static final int CX = 0, CW = 800, CH = 472; // the cut-out's place, in 1280x720 units

    private final class Stage extends FrameLayout {
        final ImageView photo = new ImageView(getContext()), clock = new ImageView(getContext()), front = new ImageView(getContext()); final FrameLayout mid = new FrameLayout(getContext());
        Scene scene; Bitmap blur;
        Stage() {
            super(Sky.this.getContext()); setAlpha(0);
            photo.setScaleType(ImageView.ScaleType.FIT_XY); addView(photo, new LayoutParams(-1, -1));
            mid.setClipChildren(false); addView(mid, new LayoutParams(-1, -1));
            mid.addView(clock, new LayoutParams(-2, -2));
            LayoutParams p = new LayoutParams(U.px(CW), U.px(CH)); p.leftMargin = U.px(CX); front.setScaleType(ImageView.ScaleType.FIT_XY); addView(front, p);
            front.setPivotX(U.px(640 - CX)); front.setPivotY(U.px(360));
        }
        void pose(float k, float x, float y) { for (View v : new View[]{photo, front}) { v.setScaleX(k); v.setScaleY(k); v.setTranslationX(x); v.setTranslationY(y); } }
        void time(String t) {
            Bitmap b = Glass.clock(getContext(), t, blur, LEFT, scene.top, scene.size); clock.setImageBitmap(b);
            LayoutParams p = new LayoutParams(b.getWidth(), b.getHeight()); p.leftMargin = U.px(LEFT) - Glass.PAD; p.topMargin = U.px(scene.top) - Glass.PAD; clock.setLayoutParams(p);
        }
        /** The time comes up from behind the ridge. */
        void rise(long delay, long ms) {
            clock.setTranslationY(U.px(scene.cut ? 230 : 40)); clock.setAlpha(0f);
            clock.animate().translationY(0).alpha(1).setStartDelay(delay).setDuration(ms).setInterpolator(U.OUT).start();
        }
        void clear() { setAlpha(0); photo.setImageDrawable(null); front.setImageDrawable(null); clock.setImageDrawable(null); }
    }

    private final Stage[] st = {null, null}; private int cur; private boolean any, drifting; private float at; private String time = "", shown = "";
    private final Handler h = new Handler(Looper.getMainLooper()); private final Star star; private final Rain rain; private int asked;
    private long still; private float pace = 1; Consumer<Bitmap> onBlur; Runnable onRest; java.util.function.DoubleConsumer onBeat; boolean always; // the screen saver never rests

    /** One clock for everything that moves, in step with the screen: every third refresh for the drift alone (each step is under a pixel), every second one when it rains, and every fourth while buttons are pressed. */
    private final android.view.Choreographer.FrameCallback beat = new android.view.Choreographer.FrameCallback() {
        private int n; private long last;
        @Override public void doFrame(long now) {
            if (!drifting) { last = 0; return; } android.view.Choreographer.getInstance().postFrameCallback(this);
            boolean busy = android.os.SystemClock.uptimeMillis() <= still; if (++n < (busy ? 4 : rain.on ? 2 : 3)) return; n = 0; float dt = last == 0 ? .033f : Math.min(.1f, (now - last) / 1e9f); last = now;
            if (!busy) { pace = Math.min(1, pace + dt * .8f); at += dt * pace; pose(); }
            if (rain.on) rain.move(dt / .033f); if (onBeat != null) onBeat.accept(dt);
        }
    };
    private final Runnable rest = this::settle, fall = new Runnable() {
        @Override public void run() { if (drifting && st[cur].scene != null && (space() || st[cur].scene.id.equals("night")) && android.os.SystemClock.uptimeMillis() > still) star.fall(space() && Math.random() < .3 ? 2 : 1); h.postDelayed(this, space() ? 3_500 + (long) (Math.random() * 5_000) : 16_000 + (long) (Math.random() * 16_000)); }
    };

    Sky(Context c) {
        super(c);
        for (int i = 0; i < 2; i++) { st[i] = new Stage(); addView(st[i], new LayoutParams(-1, -1)); }
        star = new Star(c); addView(star, new LayoutParams(-1, -1)); rain = new Rain(c); addView(rain, new LayoutParams(-1, -1)); pose();
    }

    private void pose() {
        float t = .5f - .5f * (float) Math.cos(at * Math.PI / 60), k = 1.04f + .06f * t;
        for (Stage s : st) s.pose(k, -U.s * 14 * t, U.s * 7 * t);
    }

    private Bitmap load(String n, Bitmap.Config f) {
        try (InputStream in = getContext().getAssets().open("scenes/" + n)) { BitmapFactory.Options o = new BitmapFactory.Options(); o.inPreferredConfig = f; return BitmapFactory.decodeStream(in, null, o); }
        catch (Exception e) { return null; }
    }

    void show(Scene s, long ms) {
        int ticket = ++asked;
        new Thread(() -> {
            Bitmap photo = load(s.id + ".jpg", Bitmap.Config.HARDWARE), cut = s.cut ? load(s.id + "-cut.webp", Bitmap.Config.HARDWARE) : null, blur = load(s.id + "-blur.jpg", Bitmap.Config.ARGB_8888);
            h.post(() -> {
                if (ticket != asked || photo == null || blur == null) return;
                Stage out = st[cur], in = st[1 - cur]; cur = 1 - cur;
                in.animate().cancel(); out.animate().cancel(); in.clear();
                in.scene = s; in.blur = blur; in.photo.setImageBitmap(photo); in.front.setImageBitmap(cut); in.time(time); shown = time;
                in.mid.setClipBounds(s.cut ? new Rect(0, 0, U.px(1280), U.px(456)) : null);
                in.bringToFront(); star.bringToFront(); rain.bringToFront();
                in.rise(any ? 250 : 500, any ? 1500 : 2100); any = true;
                in.animate().alpha(1).setDuration(ms).setInterpolator(U.OUT).withEndAction(out::clear).start();
                rain.dry = s.space(); rain.run(drifting); // no weather up there
                if (onBlur != null) onBlur.accept(blur); h.removeCallbacks(fall); h.postDelayed(fall, s.space() ? 2200 : 7000);
            });
        }).start();
    }

    /** The minute turns: the old time lifts away and the new one settles in its place. */
    void time(String t) {
        boolean first = time.isEmpty(); time = t; Stage s = st[cur];
        if (s.scene == null || first || t.equals(shown)) return; shown = t;
        s.clock.animate().translationY(U.px(26)).alpha(0).setStartDelay(0).setDuration(300).setInterpolator(U.IN).withEndAction(() -> { s.time(time); s.clock.animate().translationY(0).alpha(1).setDuration(900).setInterpolator(U.OUT).withEndAction(null).start(); }).start();
    }

    private boolean space() { return st[cur].scene != null && st[cur].scene.space(); }

    /** Holds the scene still while buttons are pressed, so the TV can put all its power into answering them. */
    void hold() { still = android.os.SystemClock.uptimeMillis() + 900; pace = 0; }

    /** Nobody has touched the remote for a while. The scene lives on: rain that stops in mid-air looks broken. */
    private void settle() { if (onRest != null) onRest.run(); }

    void rain(int kind) { rain.run(false); rain.kind = kind; rain.run(drifting); }

    /** Someone is using the remote. */
    void wake() {
        if (!drifting) { drifting = true; android.view.Choreographer.getInstance().removeFrameCallback(beat); android.view.Choreographer.getInstance().postFrameCallback(beat); rain.run(true); }
        h.removeCallbacks(rest); if (!always) h.postDelayed(rest, REST_AFTER);
    }

    void run(boolean on) {
        h.removeCallbacks(fall); h.removeCallbacks(rest);
        if (on) { wake(); h.postDelayed(fall, 7000); } else { drifting = false; rain.run(false); }
    }

    /** Rain or snow in front of the scene, all in one draw call. */
    private static final class Rain extends View {
        int kind; boolean dry; private boolean on; private final int n = 44; private final float[] x = new float[n], y = new float[n], z = new float[n], l = new float[n * 4]; private final Paint p = new Paint(); // plain edges: smooth ones took half a processor core, and at this speed nobody can tell
        Rain(Context c) { super(c); for (int i = 0; i < n; i++) { x[i] = (float) Math.random() * 1400; y[i] = (float) Math.random() * 720; z[i] = .4f + .6f * (float) Math.random(); } }
        void run(boolean go) {
            go &= kind > 0 && !dry; setVisibility(kind > 0 && !dry ? VISIBLE : GONE);
            on = go;
        }
        void move(float dt) {
            boolean snow = kind == 2; float vy = snow ? 2.6f : 34, vx = snow ? .7f : -5;
            for (int i = 0; i < n; i++) {
                y[i] += vy * z[i] * dt; x[i] += vx * z[i] * dt;
                if (y[i] > 740) { y[i] = -40; x[i] = (float) Math.random() * 1400; }
                float a = x[i] * U.s, b = y[i] * U.s, k = snow ? .1f : 1.15f * z[i];
                l[i * 4] = a; l[i * 4 + 1] = b; l[i * 4 + 2] = a - vx * k * U.s; l[i * 4 + 3] = b - vy * k * U.s;
            }
            invalidate();
        }
        @Override protected void onDraw(Canvas c) { if (kind == 0) return; p.setStrokeWidth(U.s * (kind == 2 ? 5 : 1.8f)); p.setColor(kind == 2 ? 0xC0FFFFFF : 0xA6E6F0FF); c.drawLines(l, p); }
    }

    /** Shooting stars: a bright head and a tail that burns out behind it. */
    private static final class Star extends View {
        private final Paint tail = new Paint(Paint.ANTI_ALIAS_FLAG), head = new Paint(Paint.ANTI_ALIAS_FLAG); private final float[] t = {1, 1}, x = new float[2], y = new float[2], far = new float[2], tilt = new float[2]; private final float len = U.s * 230;
        Star(Context c) {
            super(c); tail.setShader(new LinearGradient(0, 0, len, 0, new int[]{0x00BFD8FF, 0x66CFE2FF, 0xFFFFFFFF}, new float[]{0, .7f, 1}, Shader.TileMode.CLAMP)); tail.setStrokeWidth(U.s * 2.4f); tail.setStrokeCap(Paint.Cap.ROUND);
            head.setShader(new RadialGradient(0, 0, U.s * 11, new int[]{0xFFFFFFFF, 0x59CFE2FF, 0x00CFE2FF}, new float[]{0, .3f, 1}, Shader.TileMode.CLAMP));
        }
        void fall(int n) {
            for (int i = 0; i < n; i++) {
                int k = i; x[k] = getWidth() * (.04f + .66f * (float) Math.random()); y[k] = getHeight() * (.03f + .20f * (float) Math.random()); far[k] = U.s * (340 + 220 * (float) Math.random()); tilt[k] = 19 + 9 * (float) Math.random();
                ValueAnimator a = ValueAnimator.ofFloat(0, 1); a.setStartDelay(i * 420L); a.setDuration(1050); a.setInterpolator(U.OUT); a.addUpdateListener(q -> { t[k] = (float) q.getAnimatedValue(); invalidate(); }); a.start();
            }
        }
        @Override protected void onDraw(Canvas c) {
            for (int i = 0; i < 2; i++) {
                if (t[i] <= 0 || t[i] >= 1) continue;
                int a = Math.round(255 * (float) Math.pow(Math.sin(Math.PI * Math.min(1, t[i] * .55f + .45f * t[i] * t[i])), .8)); tail.setAlpha(a); head.setAlpha(a);
                c.save(); c.translate(x[i], y[i]); c.rotate(tilt[i]); c.translate(t[i] * far[i], 0); c.drawLine(len * (1 - Math.min(1, t[i] * 3)), 0, len, 0, tail); c.translate(len, 0); c.drawCircle(0, 0, U.s * 11, head); c.restore();
            }
        }
    }
}

package tv.orbit.home;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.LinearInterpolator;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import java.io.InputStream;

/** After a full restart: a card with one photo turns over to a second one with a name under it, then home. Without the photos (launcher/mkintro.py) it is left out. Any button skips it. */
final class Intro extends FrameLayout {
    private static final int UP = -38;
    private final ImageView glowA, glowB, family, me; private final FrameLayout card; private final TextView name;
    private final Handler h = new Handler(Looper.getMainLooper()); private final Runnable done; private final Sound sound; private boolean over; private ValueAnimator drift, turn;

    Intro(Context c, Sound sound, Runnable done) {
        super(c); this.sound = sound; this.done = done; setBackgroundColor(Color.BLACK); setClipChildren(false);
        glowA = image(this, new LayoutParams(-1, -1)); glowB = image(this, new LayoutParams(-1, -1)); glowA.setAlpha(0f); glowB.setAlpha(.01f);
        card = new FrameLayout(c); card.setClipChildren(false); card.setAlpha(0); addView(card, new LayoutParams(U.px(397), U.px(495), Gravity.CENTER));
        me = image(card, new LayoutParams(-1, -1)); family = image(card, new LayoutParams(-1, -1)); me.setAlpha(.01f); // drawn faintly from the start, so the TV has it ready before the turn
        float far = getResources().getDisplayMetrics().density * 9000; me.setCameraDistance(far); family.setCameraDistance(far);
        name = new TextView(c); name.setText(Config.of(c).optString("introName")); name.setTypeface(U.face(c, 600)); name.setTextSize(0, U.px(36)); name.setTextColor(Color.WHITE); name.setLetterSpacing(-.015f); name.setIncludeFontPadding(false); name.setAlpha(0);
        LayoutParams p = new LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL); p.bottomMargin = U.px(64); addView(name, p);
    }

    static boolean ready(Context c) { try { java.util.List<String> l = java.util.Arrays.asList(c.getAssets().list("intro")); return l.contains("family.webp") && l.contains("me.webp"); } catch (java.io.IOException e) { return false; } }

    private ImageView image(ViewGroup in, LayoutParams p) { ImageView v = new ImageView(getContext()); v.setScaleType(ImageView.ScaleType.FIT_XY); in.addView(v, p); return v; }

    private Bitmap load(String n) {
        try (InputStream in = getContext().getAssets().open("intro/" + n)) { BitmapFactory.Options o = new BitmapFactory.Options(); o.inPreferredConfig = Bitmap.Config.HARDWARE; return BitmapFactory.decodeStream(in, null, o); } catch (Exception e) { return null; }
    }

    /** Waits for the TV's own start-up animation to finish, or it would cover ours. */
    void play() {
        new Thread(() -> {
            Bitmap a = load("family.webp"), b = load("me.webp"), ga = load("family-glow.jpg"), gb = load("me-glow.jpg"); boolean waited = false;
            for (int i = 0; i < 100 && !started(); i++) { waited = true; try { Thread.sleep(200); } catch (InterruptedException e) { break; } }
            h.postDelayed(() -> { if (over) return; if (a == null || b == null) { end(); return; } family.setImageBitmap(a); me.setImageBitmap(b); glowA.setImageBitmap(ga); glowB.setImageBitmap(gb); run(); }, waited ? 900 : 200);
        }).start();
    }

    private static boolean started() {
        try { return "1".equals(Class.forName("android.os.SystemProperties").getMethod("get", String.class).invoke(null, "sys.boot_completed")); } catch (Exception e) { return true; }
    }

    private void run() {
        // The card comes forward out of the dark.
        sound.play(Sound.START);
        card.setTranslationY(U.px(46)); card.animate().alpha(1).translationY(0).setDuration(1200).setInterpolator(U.OUT).start();
        glowA.animate().alpha(1).setDuration(1700).start();
        drift = ValueAnimator.ofFloat(0, 1); drift.setDuration(8200); drift.setInterpolator(new LinearInterpolator());
        drift.addUpdateListener(a -> { float t = (float) a.getAnimatedValue(), in = U.OUT.getInterpolation(Math.min(1, t * 8200 / 1400)), s = .84f + .16f * in + .035f * t; card.setScaleX(s); card.setScaleY(s); }); drift.start();
        h.postDelayed(this::turn, 3300);
        h.postDelayed(() -> { name.setTranslationY(U.px(22)); name.animate().alpha(1).translationY(0).setDuration(900).setInterpolator(U.OUT).start(); }, 4500);
        h.postDelayed(this::end, 7700);
    }

    /** Turns the card over and lifts it to make room for the name. */
    private void turn() {
        sound.play(Sound.TURN);
        turn = ValueAnimator.ofFloat(0, 180); turn.setDuration(1250); turn.setInterpolator(new PathInterpolator(.6f, 0f, .2f, 1f));
        turn.addUpdateListener(a -> { float d = (float) a.getAnimatedValue(); boolean back = d >= 90; family.setVisibility(back ? INVISIBLE : VISIBLE); me.setAlpha(back ? 1f : 0f); family.setRotationY(d); me.setRotationY(d - 180); });
        turn.start(); glowB.animate().alpha(1).setDuration(1250).start(); glowA.animate().alpha(0).setStartDelay(500).setDuration(900).start();
        card.animate().translationY(U.px(UP)).setDuration(1250).setInterpolator(new PathInterpolator(.6f, 0f, .2f, 1f)).start();
    }

    void skip() { if (over) return; sound.hush(); sound.play(Sound.BACK, .8f, 0, 1); end(); }

    /** The card leaves first, so the photo never overlaps the clock; then the dark opens onto home. */
    private void end() {
        if (over) return; over = true; h.removeCallbacksAndMessages(null); if (drift != null) drift.cancel(); if (turn != null) turn.cancel();
        card.animate().cancel(); card.animate().alpha(0).scaleX(1.12f).scaleY(1.12f).setDuration(420).setInterpolator(U.IN).start(); name.animate().cancel(); name.animate().alpha(0).setDuration(300).start();
        h.postDelayed(() -> { done.run(); animate().alpha(0).setStartDelay(120).setDuration(800).withEndAction(() -> { ViewGroup p = (ViewGroup) getParent(); if (p != null) p.removeView(this); for (ImageView v : new ImageView[]{family, me, glowA, glowB}) v.setImageDrawable(null); }).start(); }, 430);
    }
}

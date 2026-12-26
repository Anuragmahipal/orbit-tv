package tv.orbit.home;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Outline;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** One large family photo at a time, each melting into the next. Shows every picture in assets/family. */
final class Frame extends FrameLayout {
    static final int W = 352, H = 440; private static final long STAY = 20_000;
    private final ImageView[] v = new ImageView[2]; private final Handler h = new Handler(Looper.getMainLooper()); private final List<String> files = new ArrayList<>(); private int cur, next; private boolean on;
    private final Runnable turn = this::turn;

    Frame(Context c) {
        super(c); float round = U.s * 28;
        setOutlineProvider(new ViewOutlineProvider() { @Override public void getOutline(View x, Outline o) { o.setRoundRect(0, 0, x.getWidth(), x.getHeight(), round); } }); setClipToOutline(true); setElevation(U.s * 14);
        for (int i = 0; i < 2; i++) { v[i] = new ImageView(c); v[i].setScaleType(ImageView.ScaleType.CENTER_CROP); v[i].setAlpha(0f); addView(v[i], new LayoutParams(-1, -1)); }
        GradientDrawable rim = new GradientDrawable(); rim.setCornerRadius(round); rim.setStroke(Math.max(1, U.px(1.5f)), 0x59FFFFFF); setForeground(rim); setAlpha(0);
        try { String[] l = c.getAssets().list("family"); if (l != null) files.addAll(Arrays.asList(l)); } catch (IOException ignored) {}
        Collections.shuffle(files);
    }

    boolean empty() { return files.isEmpty(); }
    void run(boolean go) { on = go && !empty(); h.removeCallbacks(turn); if (on) turn(); }

    private void turn() {
        String f = files.get(next); next = (next + 1) % files.size(); h.postDelayed(turn, STAY); if (files.size() == 1 && getAlpha() > 0) return;
        new Thread(() -> {
            Bitmap b; try (InputStream in = getContext().getAssets().open("family/" + f)) { BitmapFactory.Options o = new BitmapFactory.Options(); o.inPreferredConfig = Bitmap.Config.HARDWARE; b = BitmapFactory.decodeStream(in, null, o); } catch (IOException e) { b = null; }
            Bitmap p = b; h.post(() -> {
                if (!on || p == null) return; ImageView out = v[cur], in = v[1 - cur]; cur = 1 - cur;
                in.animate().cancel(); out.animate().cancel(); in.setImageBitmap(p); in.setAlpha(0f); in.bringToFront();
                in.animate().alpha(1).setDuration(1800).withEndAction(() -> { out.setAlpha(0f); out.setImageDrawable(null); }).start(); if (getAlpha() == 0) animate().alpha(1).setStartDelay(700).setDuration(1400).start();
            });
        }).start();
    }
}

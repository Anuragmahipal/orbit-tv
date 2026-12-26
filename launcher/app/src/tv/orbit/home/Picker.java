package tv.orbit.home;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import java.io.InputStream;

/** Small pictures of every wallpaper in a row where the apps usually are. The first one follows the time of day. */
final class Picker extends FrameLayout {
    private static final int W = 184, H = 104, GAP = 204, Y = 588; static final int COUNT = Scene.ALL.length + 1;
    private final FrameLayout strip; private final ImageView[] pics = new ImageView[COUNT]; private final TextView name, hint; private int at = -1; private boolean loaded;

    Picker(Context c) {
        super(c); setClipChildren(false); setAlpha(0); setVisibility(GONE);
        strip = new FrameLayout(c); strip.setClipChildren(false); LayoutParams s = new LayoutParams(U.px(COUNT * GAP), U.px(H)); s.topMargin = U.px(Y); addView(strip, s);
        for (int i = 0; i < COUNT; i++) {
            ImageView v = new ImageView(c); v.setScaleType(ImageView.ScaleType.FIT_XY); v.setAlpha(.72f); GradientDrawable g = new GradientDrawable(); g.setCornerRadius(U.px(16)); g.setColor(0x33FFFFFF); v.setBackground(g);
            LayoutParams p = new LayoutParams(U.px(W), U.px(H)); p.leftMargin = U.px(i * GAP); strip.addView(v, p); pics[i] = v;
        }
        name = text(c, 27, 600, 0xFFFFFFFF); LayoutParams n = new LayoutParams(-2, -2, Gravity.CENTER_HORIZONTAL); n.topMargin = U.px(500); addView(name, n);
        hint = text(c, 19, 500, 0xCCFFFFFF); hint.setText("OK to keep it, Back to cancel"); LayoutParams q = new LayoutParams(-2, -2, Gravity.CENTER_HORIZONTAL); q.topMargin = U.px(536); addView(hint, q);
    }

    private static TextView text(Context c, int size, int weight, int color) { TextView t = new TextView(c); t.setTypeface(U.face(c, weight)); t.setTextSize(0, U.px(size)); t.setTextColor(color); t.setIncludeFontPadding(false); t.setShadowLayer(U.px(8), 0, U.px(1), 0x99000000); return t; }

    static String id(int i) { return i == 0 ? "" : Scene.ALL[i - 1].id; }
    static int find(String id) { for (int i = 1; i < COUNT; i++) if (id(i).equals(id)) return i; return 0; }

    void open(int i, String today) {
        if (!loaded) { loaded = true; load(today); }
        at = -1; focus(i, false); setVisibility(VISIBLE); strip.setTranslationY(U.px(60)); strip.animate().translationY(0).setDuration(360).setInterpolator(U.OUT).start(); animate().alpha(1).setDuration(220).withEndAction(null).start();
    }

    void close() { animate().alpha(0).setDuration(200).withEndAction(() -> setVisibility(GONE)).start(); }

    void focus(int i, boolean slide) {
        if (at >= 0) { pics[at].setForeground(null); pics[at].animate().scaleX(1).scaleY(1).alpha(.72f).setDuration(200).setInterpolator(U.OUT).start(); }
        at = i; ImageView v = pics[i]; GradientDrawable ring = new GradientDrawable(); ring.setCornerRadius(U.px(16)); ring.setStroke(U.px(4), Color.WHITE); v.setForeground(ring);
        v.animate().scaleX(1.13f).scaleY(1.13f).alpha(1).setDuration(300).setInterpolator(U.SPRING).start();
        name.setText(i == 0 ? "Automatic: changes with the time of day" : Scene.ALL[i - 1].name); setContentDescription(name.getText());
        float x = U.px(640 - W / 2 - i * GAP); strip.animate().cancel(); strip.setTranslationY(0); if (slide) strip.animate().translationX(x).setDuration(300).setInterpolator(U.OUT).start(); else strip.setTranslationX(x);
    }

    private void load(String today) {
        new Thread(() -> {
            for (int i = 0; i < COUNT; i++) {
                int k = i;
                try (InputStream in = getContext().getAssets().open("scenes/" + (i == 0 ? today : id(i)) + ".jpg")) {
                    BitmapFactory.Options o = new BitmapFactory.Options(); o.inSampleSize = 4; Bitmap b = BitmapFactory.decodeStream(in, null, o), r = Bitmap.createBitmap(U.px(W), U.px(H), Bitmap.Config.ARGB_8888);
                    Matrix m = new Matrix(); m.setScale(r.getWidth() / (float) b.getWidth(), r.getHeight() / (float) b.getHeight()); BitmapShader s = new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP); s.setLocalMatrix(m);
                    Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG); p.setShader(s); new Canvas(r).drawRoundRect(0, 0, r.getWidth(), r.getHeight(), U.px(16), U.px(16), p); b.recycle();
                    post(() -> pics[k].setImageBitmap(r));
                } catch (Exception ignored) {}
            }
        }).start();
    }
}

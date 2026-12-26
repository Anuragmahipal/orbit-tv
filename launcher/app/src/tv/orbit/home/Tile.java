package tv.orbit.home;

import android.animation.ObjectAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Shader;
import android.util.FloatProperty;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.TextView;

/** An app tile. On focus it lifts on a spring, tips toward the direction you came from, and light sweeps across it. */
final class Tile extends FrameLayout {
    static final FloatProperty<Art> SHEEN = new FloatProperty<Art>("sheen") {
        @Override public void setValue(Art a, float v) { a.sheen = v; a.invalidate(); }
        @Override public Float get(Art a) { return a.sheen; }
    };

    static final class Art extends View {
        final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG), edge = new Paint(Paint.ANTI_ALIAS_FLAG), light = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Bitmap bmp; final float rad = U.s * 15; float sheen = 1;
        LinearGradient band; final Matrix m = new Matrix();

        Art(Context c, Bitmap b) {
            super(c); bmp = b;
            edge.setStyle(Paint.Style.STROKE); edge.setStrokeWidth(Math.max(1, U.s * 1.2f));
            setOutlineProvider(new ViewOutlineProvider() {
                @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), rad); }
            });
            setElevation(U.px(6));
        }

        @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
            BitmapShader sh = new BitmapShader(bmp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            float k = Math.max(w / (float) bmp.getWidth(), h / (float) bmp.getHeight());
            Matrix q = new Matrix(); q.setScale(k, k); q.postTranslate((w - bmp.getWidth() * k) / 2, (h - bmp.getHeight() * k) / 2);
            sh.setLocalMatrix(q); fill.setShader(sh);
            edge.setShader(new LinearGradient(0, 0, 0, h, 0x59FFFFFF, 0x1FFFFFFF, Shader.TileMode.CLAMP));
            band = new LinearGradient(0, 0, w * .5f, h * .25f, new int[]{0x00FFFFFF, 0x7AFFFFFF, 0x00FFFFFF}, null, Shader.TileMode.CLAMP);
            light.setShader(band);
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), e = edge.getStrokeWidth() / 2;
            c.drawRoundRect(0, 0, w, h, rad, rad, fill);
            if (sheen > 0 && sheen < 1) {
                m.setTranslate(-w * .7f + sheen * w * 1.9f, 0); band.setLocalMatrix(m);
                c.drawRoundRect(0, 0, w, h, rad, rad, light);
            }
            c.drawRoundRect(e, e, w - e, h - e, rad - e, rad - e, edge);
        }
    }

    final App app; final Art art; final TextView name;

    Tile(Context c, App a) {
        super(c); app = a;
        setClipChildren(false); setClipToPadding(false);
        art = new Art(c, a.art);
        art.setCameraDistance(U.s * 5200);
        addView(art, new LayoutParams(U.px(212), U.px(119)));
        name = new TextView(c);
        name.setText(a.label); name.setTypeface(U.face(c, 600)); name.setTextSize(0, U.px(22)); name.setTextColor(Color.WHITE);
        name.setGravity(Gravity.CENTER); name.setSingleLine(); name.setEllipsize(android.text.TextUtils.TruncateAt.END); name.setIncludeFontPadding(false);
        name.setShadowLayer(U.s * 8, 0, U.s, 0xA0000000);
        name.setAlpha(0);
        LayoutParams p = new LayoutParams(U.px(260), U.px(30)); p.topMargin = U.px(143); p.leftMargin = U.px(-24);
        addView(name, p);
        setContentDescription(a.label); setFocusable(true); setDefaultFocusHighlightEnabled(false);
    }

    void focus(boolean on, int dx, int dy) {
        if (on) {
            setTranslationZ(U.px(20));
            art.setRotationY(dx * 14); art.setRotationX(-dy * 14);
            art.animate().scaleX(1.17f).scaleY(1.17f).rotationX(0).rotationY(0).translationZ(U.px(26)).setDuration(620).setInterpolator(U.SPRING).start();
            name.setTranslationY(-U.px(10));
            name.animate().alpha(1).translationY(0).setStartDelay(60).setDuration(380).setInterpolator(U.OUT).start();
            ObjectAnimator o = ObjectAnimator.ofFloat(art, SHEEN, 0, 1); o.setDuration(850); o.setStartDelay(90); o.setInterpolator(U.OUT); o.start();
        } else {
            setTranslationZ(0);
            art.animate().scaleX(1).scaleY(1).rotationX(0).rotationY(0).translationZ(0).setDuration(380).setInterpolator(U.OUT).start();
            name.animate().alpha(0).setStartDelay(0).setDuration(140).start();
        }
    }

    /** Nothing further that way: lean into the edge and spring back. */
    void bump(int dx, int dy) {
        art.animate().cancel();
        art.setScaleX(1.17f); art.setScaleY(1.17f);
        art.setTranslationX(dx * U.px(16)); art.setTranslationY(dy * U.px(12));
        art.animate().translationX(0).translationY(0).setDuration(560).setInterpolator(U.SPRING).start();
    }
}

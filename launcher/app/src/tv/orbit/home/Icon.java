package tv.orbit.home;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/** One app in the dock. app == null is the "All apps" button. */
final class Icon extends View {
    static final int SIZE = 74; final App app; private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG), rim = new Paint(Paint.ANTI_ALIAS_FLAG); private final float rad = U.s * 19;
    Icon(Context c, App a) {
        super(c); app = a; setFocusable(true); setDefaultFocusHighlightEnabled(false); setContentDescription(a == null ? "All apps" : a.label);
        rim.setStyle(Paint.Style.STROKE); rim.setStrokeWidth(Math.max(1, U.s * 1.2f)); rim.setShader(new LinearGradient(0, 0, 0, U.px(SIZE), 0x66FFFFFF, 0x14FFFFFF, Shader.TileMode.CLAMP));
        if (a != null) { BitmapShader s = new BitmapShader(a.icon, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP); Matrix m = new Matrix(); float k = U.px(SIZE) / (float) a.icon.getWidth(); m.setScale(k, k); s.setLocalMatrix(m); p.setShader(s); } else p.setColor(0x2EFFFFFF);
    }
    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), e = rim.getStrokeWidth() / 2; c.drawRoundRect(0, 0, w, w, rad, rad, p);
        if (app == null) { Paint d = new Paint(Paint.ANTI_ALIAS_FLAG); d.setColor(Color.WHITE); for (int i = 0; i < 9; i++) c.drawCircle(w / 2 + (i % 3 - 1) * w * .19f, w / 2 + (i / 3 - 1) * w * .19f, w * .052f, d); }
        c.drawRoundRect(e, e, w - e, w - e, rad, rad, rim);
    }
    /** near: 1 focused, .3 next to it, 0 otherwise. shift: how far neighbours make room. */
    private float wasNear, wasShift;
    void pose(float near, float shift) {
        if (near == wasNear && shift == wasShift) return; wasNear = near; wasShift = shift;
        float k = 1 + .34f * near;
        animate().scaleX(k).scaleY(k).translationY(-U.s * 15 * near).translationX(U.s * shift).setDuration(near == 1 ? 340 : 240).setInterpolator(near == 1 ? U.SPRING : U.OUT).start();
    }
    /** Gives a little the moment OK goes down. */
    void dip() { animate().scaleX(1.24f).scaleY(1.24f).setDuration(90).setInterpolator(U.OUT).start(); wasNear = -1; }
    void bump(int dx) { wasShift = -99; setTranslationX(U.px(12) * dx); animate().translationX(0).setDuration(520).setInterpolator(U.SPRING).start(); }
}

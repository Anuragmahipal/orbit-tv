package tv.orbit.home;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;

/** Frosted glass: shows a blurred copy of the scene, lined up with what is really behind it. */
final class Glass extends Drawable {
    static final int PAD = 12;
    private static Typeface tall;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG), tint = new Paint(Paint.ANTI_ALIAS_FLAG), rim = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float x; private final float y, rad; private final RectF r = new RectF();

    /** x and y: where on the 1280x720 screen the glass sits. */
    Glass(float x, float y, float rad, int color) { this.x = x; this.y = y; this.rad = U.s * rad; tint.setColor(color); fill.setColor(0xFF20242A); rim.setStyle(Paint.Style.STROKE); rim.setStrokeWidth(Math.max(1, U.s * 1.3f)); }

    private Bitmap last;
    void moveTo(float x) { if (this.x == x) return; this.x = x; if (last != null) set(last); }
    void set(Bitmap blur) { last = blur; fill.setShader(shader(blur, x * U.s, y * U.s)); fill.setColorFilter(bright(1.12f, 10)); invalidateSelf(); }

    static BitmapShader shader(Bitmap b, float x, float y) {
        BitmapShader s = new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP); Matrix m = new Matrix(); float k = 1280 * U.s / b.getWidth(); m.setScale(k, k); m.postTranslate(-x, -y); s.setLocalMatrix(m); return s;
    }
    static ColorMatrixColorFilter bright(float k, float add) { return new ColorMatrixColorFilter(new float[]{k, 0, 0, 0, add, 0, k, 0, 0, add, 0, 0, k, 0, add, 0, 0, 0, 1, 0}); }

    @Override protected void onBoundsChange(Rect b) { float e = rim.getStrokeWidth() / 2; r.set(b.left + e, b.top + e, b.right - e, b.bottom - e); rim.setShader(new LinearGradient(0, b.top, 0, b.bottom, new int[]{0x73FFFFFF, 0x1AFFFFFF, 0x38FFFFFF}, null, Shader.TileMode.CLAMP)); }
    @Override public void draw(Canvas c) { c.drawRoundRect(r, rad, rad, fill); c.drawRoundRect(r, rad, rad, tint); c.drawRoundRect(r, rad, rad, rim); }
    @Override public void setAlpha(int a) {}
    @Override public void setColorFilter(ColorFilter f) {}
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }

    /** The time in tall glass figures, drawn once a minute so that moving it is free. */
    static Bitmap clock(Context c, String t, Bitmap blur, float left, float top, float size) {
        if (tall == null) tall = Typeface.createFromAsset(c.getAssets(), "clock.ttf");
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG); p.setTypeface(tall); p.setTextSize(300); p.setFakeBoldText(true);
        Rect b = new Rect(); p.getTextBounds("0", 0, 1, b); p.setTextSize(300 * U.s * size / b.height()); p.getTextBounds("0", 0, 1, b);
        Rect ink = new Rect(); p.getTextBounds(t, 0, t.length(), ink); float in = PAD - ink.left; int w = ink.width() + PAD * 2, h = b.height() + PAD * 2; float base = PAD - b.top;
        Bitmap o = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); Canvas k = new Canvas(o);
        p.setShader(shader(blur, U.s * left - PAD, U.s * top - PAD)); 
        int m = blur.getPixel(Math.round((left + w / U.s / 2) / 1280 * blur.getWidth()), Math.min(blur.getHeight() - 1, Math.round((top + size * .4f) / 720 * blur.getHeight()))); float light = Color.red(m) * .3f + Color.green(m) * .59f + Color.blue(m) * .11f; boolean pale = light > 205, dark = light < 45; // white sky: use smoked glass
        p.setColorFilter(pale ? bright(.5f, -8) : bright(1.22f, 26)); p.setAlpha(205); k.drawText(t, in, base, p);
        p.setColorFilter(null); p.setAlpha(255); p.setShader(new LinearGradient(0, 0, 0, h, pale ? new int[]{0x26FFFFFF, 0x10FFFFFF, 0} : dark ? new int[]{0xD9FFFFFF, 0x99FFFFFF, 0x59FFFFFF} : new int[]{0x8CFFFFFF, 0x38FFFFFF, 0x0AFFFFFF}, null, Shader.TileMode.CLAMP)); k.drawText(t, in, base, p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(U.s * 1.6f); p.setShader(new LinearGradient(0, 0, 0, h, 0xCCFFFFFF, 0x26FFFFFF, Shader.TileMode.CLAMP)); k.drawText(t, in, base, p);
        return o;
    }
}

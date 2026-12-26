package tv.orbit.home;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.View;

/** A small smoked-glass island, a shade darker than the buttons beside it, that says what is playing and in which app. It grows out of its edge, and its bars move with the scene's own beat, so it costs no extra frames. */
final class Island extends View {
    static final int WIDE = 440; private final boolean right; private final float high;
    private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG), rim = new Paint(Paint.ANTI_ALIAS_FLAG), pic = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG), bars = new Paint(Paint.ANTI_ALIAS_FLAG); private final TextPaint big = new TextPaint(Paint.ANTI_ALIAS_FLAG), small = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private Playing.Now now; private float w, mix = 1, beat, room; private String a = "", b = ""; private boolean out; private ValueAnimator grow;

    /** right: it holds on to its right edge and grows to the left. */
    Island(Context c, boolean right, int high) {
        super(c); this.right = right; this.high = U.s * high; w = this.high; room = U.s * 300; ink.setColor(0x70000000); rim.setStyle(Paint.Style.STROKE); rim.setStrokeWidth(Math.max(1, U.px(1))); rim.setColor(0x30FFFFFF); setAlpha(0); setVisibility(INVISIBLE);
        big.setTypeface(U.face(c, 600)); big.setTextSize(U.s * (high > 64 ? 23 : 20)); big.setColor(Color.WHITE); small.setTypeface(U.face(c, 500)); small.setTextSize(U.s * (high > 64 ? 18 : 16)); small.setColor(0xE6FFFFFF); for (Paint t : new Paint[]{big, small}) t.setShadowLayer(U.s * 6, 0, U.s, 0x80000000);
    }

    boolean showing() { return out; }
    /** How wide it may get. Too little room for a few letters, and it stays away. */
    void room(float units) { float r = U.s * Math.min(WIDE, units); if (Math.abs(r - room) < 1) return; room = r; fit(); }

    void set(Playing.Now n) { boolean other = n != null && now != null && !(n.title + n.by).equals(now.title + now.by); if (n != null) now = n; else { hide(); now = null; return; }
        Bitmap p = n.art != null ? n.art : n.icon; if (p != null) { float q = art(), k = q / p.getWidth(); BitmapShader s = new BitmapShader(p, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP); Matrix m = new Matrix(); m.setScale(k, k); s.setLocalMatrix(m); pic.setShader(s); }
        bars.setColor(soft(n.color)); if (other) mix = 0; fit(); }

    /** The cover's colour, lifted so it reads on glass. */
    private static int soft(int c) { return Color.rgb((Color.red(c) * 6 + 255 * 4) / 10, (Color.green(c) * 6 + 255 * 4) / 10, (Color.blue(c) * 6 + 255 * 4) / 10); }
    private float art() { return high * .7f; }
    private float edge() { return high * .15f; }

    private void fit() {
        if (now == null) return; if (room < U.s * 170) { hide(); return; }
        float rest = edge() + art() + U.s * 12 + U.s * 14 + U.s * 26 + U.s * 20, text = Math.max(big.measureText(now.title), small.measureText(now.by)) + 1; float to = Math.min(room, rest + text);
        a = TextUtils.ellipsize(now.title, big, to - rest, TextUtils.TruncateAt.END).toString(); b = under(to - rest);
        if (!out) { out = true; w = high; mix = 0; setVisibility(VISIBLE); animate().alpha(1).setDuration(260).withEndAction(null).start(); }
        if (grow != null) grow.cancel(); float from = w, m = mix; grow = ValueAnimator.ofFloat(0, 1); grow.setDuration(720); grow.setInterpolator(null);
        grow.addUpdateListener(v -> { float t = (float) v.getAnimatedValue(); w = from + (to - from) * U.SPRING.getInterpolation(t); mix = Math.max(m, Math.max(0, Math.min(1, (t - .25f) * 2.2f))); invalidate(); }); grow.start();
    }

    /** When space is short the artist is cut, never the app: that is what people look for. */
    private String under(float space) {
        if (now.who == null || small.measureText(now.by) <= space) return TextUtils.ellipsize(now.by, small, space, TextUtils.TruncateAt.END).toString();
        String on = " on " + now.app; float left = space - small.measureText(on); return left < U.s * 44 ? TextUtils.ellipsize(now.app, small, space, TextUtils.TruncateAt.END).toString() : TextUtils.ellipsize(now.who, small, left, TextUtils.TruncateAt.END) + on;
    }

    private void hide() {
        if (!out) return; out = false; if (grow != null) grow.cancel(); float from = w; grow = ValueAnimator.ofFloat(0, 1); grow.setDuration(360); grow.setInterpolator(U.OUT); grow.addUpdateListener(v -> { float t = (float) v.getAnimatedValue(); w = from + (high - from) * t; mix = Math.max(0, 1 - t * 3); invalidate(); }); grow.start();
        animate().alpha(0).setStartDelay(0).setDuration(360).withEndAction(() -> setVisibility(INVISIBLE)).start();
    }

    void step(double dt) { if (!out || getAlpha() == 0) return; beat += dt; invalidate(); }

    @Override protected void onDraw(Canvas c) {
        float x = right ? getWidth() - w : 0, q = art(), e = edge(), y = (getHeight() - high) / 2; c.translate(x, y); c.drawRoundRect(0, 0, w, high, high / 2, high / 2, ink); float o = rim.getStrokeWidth() / 2; c.drawRoundRect(o, o, w - o, high - o, high / 2, high / 2, rim);
        c.save(); c.translate(e, e); c.drawRoundRect(0, 0, q, q, q * .5f, q * .5f, pic); c.restore(); int t = Math.round(255 * mix); if (t == 0) return;
        float left = e + q + U.s * 12, mid = high / 2; big.setAlpha(t); small.setAlpha(t * 230 / 255); c.drawText(a, left, mid - U.s * (high > U.s * 64 ? 4 : 3), big); c.drawText(b, left, mid + U.s * (high > U.s * 64 ? 21 : 18), small);
        bars.setAlpha(t); float bw = U.s * 4, gap = U.s * 7, at = w - U.s * 20 - gap * 3 - bw, tall = high * .4f;
        for (int i = 0; i < 4; i++) { float v = .28f + .72f * (float) Math.abs(Math.sin(beat * (2.1 + i * .67) + i * 1.9) * Math.cos(beat * (1.3 + i * .31) + i)), hh = tall * v; c.drawRoundRect(at + i * gap, mid - hh / 2, at + i * gap + bw, mid + hh / 2, bw / 2, bw / 2, bars); }
    }
}

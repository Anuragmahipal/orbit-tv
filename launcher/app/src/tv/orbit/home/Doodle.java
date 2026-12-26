package tv.orbit.home;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.view.View;
import android.view.animation.LinearInterpolator;
import java.util.List;

/** Draws a doodle, and can redraw it stroke by stroke. */
final class Doodle extends View {
    private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG), under = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Path[] paths = {};
    private PathMeasure[] measures = {};
    private float[] ends = {};
    private List<Note.Stroke> strokes;
    private float total, shown = Float.MAX_VALUE;
    private ValueAnimator anim;
    private final Path part = new Path();

    Doodle(Context c) {
        super(c);
        for (Paint p : new Paint[]{pen, under}) {
            p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND);
        }
        under.setColor(0x38000000);
    }

    void set(Note n, boolean play) {
        if (anim != null) anim.cancel();
        strokes = n.strokes;
        int k = strokes.size();
        paths = new Path[k]; measures = new PathMeasure[k]; ends = new float[k];
        total = 0;
        for (int i = 0; i < k; i++) {
            paths[i] = path(strokes.get(i).p);
            measures[i] = new PathMeasure(paths[i], false);
            total += Math.max(12, measures[i].getLength());
            ends[i] = total;
        }
        shown = Float.MAX_VALUE;
        if (play && k > 0) {
            shown = 0;
            anim = ValueAnimator.ofFloat(0, total);
            anim.setDuration((long) Math.max(700, Math.min(2600, total * .9f)));
            anim.setStartDelay(260);
            anim.setInterpolator(new LinearInterpolator());
            anim.addUpdateListener(a -> { shown = (float) a.getAnimatedValue(); invalidate(); });
            anim.addListener(new android.animation.AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(android.animation.Animator a) { shown = Float.MAX_VALUE; invalidate(); }
            });
            anim.start();
        }
        invalidate();
    }

    static Path path(float[] p) {
        Path d = new Path();
        d.moveTo(p[0], p[1]);
        int n = p.length;
        if (n <= 4) { d.lineTo(p[n - 2] + .1f, p[n - 1]); return d; }
        boolean sharp = n < 30;
        for (int i = 2; i < n - 2; i += 2) {
            if (sharp) d.lineTo(p[i], p[i + 1]);
            else d.quadTo(p[i], p[i + 1], (p[i] + p[i + 2]) / 2, (p[i + 1] + p[i + 3]) / 2);
        }
        d.lineTo(p[n - 2], p[n - 1]);
        return d;
    }

    @Override protected void onDraw(Canvas c) {
        float k = Math.min(getWidth() / 400f, getHeight() / 300f);
        c.translate((getWidth() - 400 * k) / 2, (getHeight() - 300 * k) / 2);
        c.scale(k, k);
        for (int i = 0; i < paths.length; i++) {
            float from = i == 0 ? 0 : ends[i - 1];
            if (shown <= from) break;
            Path d = paths[i];
            if (shown < ends[i]) {
                part.reset(); part.moveTo(0, 0);
                part.rewind();
                measures[i].getSegment(0, shown - from, part, true);
                d = part;
            }
            Note.Stroke s = strokes.get(i);
            under.setStrokeWidth(s.width + 5); c.drawPath(d, under);
            pen.setColor(s.color); pen.setStrokeWidth(s.width); c.drawPath(d, pen);
        }
    }
}

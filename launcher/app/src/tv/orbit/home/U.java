package tv.orbit.home;

import android.content.Context;
import android.graphics.Typeface;
import android.view.animation.PathInterpolator;
import android.animation.TimeInterpolator;

/** Shared units, type and motion curves. The layout is drawn on a 1280-wide canvas and scaled. */
final class U {
    static float s = 1;
    static final TimeInterpolator OUT = new PathInterpolator(.22f, 1f, .36f, 1f);
    static final TimeInterpolator IN = new PathInterpolator(.5f, 0f, .9f, .4f);
    /** A lightly under-damped spring: quick, one small overshoot, then still. */
    static final TimeInterpolator SPRING = t -> t >= 1 ? 1 : (float) (1 - Math.exp(-6.6 * t) * (Math.cos(6.2 * t) + 1.06 * Math.sin(6.2 * t)));

    static int px(float v) { return Math.round(v * s); }

    private static final Typeface[] faces = new Typeface[10];

    static Typeface face(Context c, int weight) {
        int k = weight / 100;
        if (faces[k] == null) {
            faces[k] = new Typeface.Builder(c.getAssets(), "font.ttf").setFontVariationSettings("'wght' " + weight + ", 'wdth' 100").setWeight(weight).build();
            if (faces[k] == null) faces[k] = Typeface.DEFAULT;
        }
        return faces[k];
    }

    private U() {}
}

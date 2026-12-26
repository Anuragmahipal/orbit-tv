package tv.orbit.home;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.text.Layout;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.style.CharacterStyle;
import android.text.style.UpdateAppearance;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;

/** The note written across the sky. Words arrive one after another; the doodle redraws itself. */
final class NoteView extends FrameLayout {
    private static final class Word extends CharacterStyle implements UpdateAppearance {
        float a;
        @Override public void updateDrawState(TextPaint p) {
            p.setAlpha(Math.round(255 * a));
            p.setShadowLayer(U.s * 14, 0, U.s * 2, Color.argb(Math.round(110 * a), 0, 0, 0));
        }
    }

    static final int RIGHT = 1216, Y = 150, H = 166;
    final TextView words; final Doodle doodle; final Glass glass; private final float top;
    private final GradientDrawable ring = new GradientDrawable(); private ValueAnimator reveal;

    NoteView(Context c) { this(c, Y); }
    NoteView(Context c, float top) {
        super(c); this.top = top; glass = new Glass(RIGHT - 410, top, 26, 0x70000000); setBackground(glass); setPadding(U.px(24), U.px(12), U.px(20), U.px(12));
        words = new TextView(c); words.setTypeface(U.face(c, 600)); words.setTextColor(Color.WHITE); words.setIncludeFontPadding(false);
        words.setLetterSpacing(-.015f); words.setLineSpacing(0, 1.08f); words.setEllipsize(TextUtils.TruncateAt.END); words.setGravity(Gravity.CENTER_VERTICAL);
        doodle = new Doodle(c); addView(words); addView(doodle);
        ring.setCornerRadius(U.px(26)); ring.setStroke(U.px(4), Color.WHITE); ring.setAlpha(0); setForeground(ring);
    }

    void set(Note n, boolean play) {
        String t = n.text.trim(); boolean art = n.hasArt(), both = art && !t.isEmpty();
        if (t.isEmpty() && !art) t = "Write or draw from your phone";
        int len = t.length(), lines = t.split("\n", -1).length; float size = len < 46 && lines < 4 ? 32 : len < 100 && lines < 5 ? 25 : 20;
        words.setVisibility(art && !both ? GONE : VISIBLE); doodle.setVisibility(art ? VISIBLE : GONE);
        words.setTextSize(0, U.s * size); words.setMaxLines(size > 30 ? 3 : size > 22 ? 4 : 5);
        words.setLayoutParams(new LayoutParams(U.px(both ? 252 : 366), -1));
        doodle.setLayoutParams(new LayoutParams(U.px(186), U.px(140), Gravity.CENTER_VERTICAL | Gravity.END));
        int w = both ? 494 : art ? 230 : 410; setLayoutParams(place(w, top)); glass.moveTo(RIGHT - w); setContentDescription(art && !both ? "Doodle" : t);
        write(t, play); doodle.set(n, play);
    }

    static LayoutParams place(float w) { return place(w, Y); }
    private static LayoutParams place(float w, float top) { LayoutParams p = new LayoutParams(U.px(w), U.px(H)); p.leftMargin = U.px(RIGHT - w); p.topMargin = U.px(top); return p; }

    private void write(String t, boolean play) {
        if (reveal != null) reveal.cancel();
        SpannableString s = new SpannableString(t);
        List<Word> list = new ArrayList<>();
        for (int i = 0; i < t.length(); ) {
            int e = i;
            while (e < t.length() && !Character.isWhitespace(t.charAt(e))) e++;
            if (e > i) { Word w = new Word(); w.a = play ? 0 : 1; list.add(w); s.setSpan(w, i, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE); }
            i = e + 1;
        }
        words.setText(s);
        if (!play || list.isEmpty()) return;
        float step = Math.min(.5f, 5f / list.size()), end = 1 + step * (list.size() - 1);
        reveal = ValueAnimator.ofFloat(0, end);
        reveal.setDuration((long) (480 + 90f * Math.min(16, list.size())));
        reveal.setInterpolator(null);
        reveal.addUpdateListener(a -> {
            float v = (float) a.getAnimatedValue();
            for (int i = 0; i < list.size(); i++) list.get(i).a = U.OUT.getInterpolation(Math.max(0, Math.min(1, v - i * step)));
            words.invalidate();
        });
        reveal.start();
        words.setTranslationY(U.px(18));
        words.animate().translationY(0).setDuration(900).setInterpolator(U.OUT).start();
    }

    void focus(boolean on) {
        ring.setAlpha(on ? 255 : 0); setPivotX(getWidth()); setPivotY(0);
        animate().scaleX(on ? 1.05f : 1).scaleY(on ? 1.05f : 1).setDuration(520).setInterpolator(U.SPRING).start();
    }
}

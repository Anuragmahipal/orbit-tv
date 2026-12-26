package tv.orbit.home;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class App {
    /** Shown first, in this order. Everything else follows by name. */
    static final List<String> FIRST = Arrays.asList("com.google.android.youtube.tv", "com.netflix.ninja", "com.sonyliv", "com.amazon.amazonvideo.livingroom", "com.spotify.tv.android",
            "in.startv.hotstar", "com.crunchyroll.crunchyroid", "com.graymatrix.did", "com.jio.media.stb.ondemand", "com.google.android.youtube.tvmusic");
    static final int W = 320, H = 180;

    String pkg, label; ComponentName cn; Bitmap art, icon; int glow; private ActivityInfo info;
    static final int DOCK = 10;

    static List<App> load(Context c) {
        PackageManager pm = c.getPackageManager();
        Set<String> seen = new HashSet<>(Arrays.asList(c.getPackageName(), "com.android.tv.settings"));
        List<App> out = new ArrayList<>();
        for (String cat : new String[]{Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER}) {
            for (ResolveInfo r : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(cat), 0)) {
                ActivityInfo i = r.activityInfo;
                boolean system = (i.applicationInfo.flags & android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0;
                if (cat.equals(Intent.CATEGORY_LAUNCHER) && system) continue;
                if (!i.exported || !seen.add(i.packageName)) continue;
                App a = new App();
                a.pkg = i.packageName; a.cn = new ComponentName(i.packageName, i.name); a.label = String.valueOf(r.loadLabel(pm)).trim();
                a.art = art(c, pm, i, a.pkg); a.glow = glow(a.art); a.info = i;
                out.add(a);
            }
        }
        out.sort((x, y) -> { int p = rank(x), q = rank(y); return p != q ? Integer.compare(p, q) : x.label.compareToIgnoreCase(y.label); });
        for (int n = 0; n < Math.min(DOCK, out.size()); n++) out.get(n).icon = square(pm, out.get(n));
        return out;
    }

    /** A full-bleed square icon. Older round or loose icons sit on the app's own background colour. */
    private static Bitmap square(PackageManager pm, App a) {
        int q = 128; Bitmap b = Bitmap.createBitmap(q, q, Bitmap.Config.ARGB_8888); Canvas k = new Canvas(b); Drawable d = a.info.loadIcon(pm);
        k.drawColor(a.art.getPixel(a.art.getWidth() / 30, a.art.getHeight() / 2) | 0xFF000000);
        if (d instanceof android.graphics.drawable.AdaptiveIconDrawable) {
            android.graphics.drawable.AdaptiveIconDrawable v = (android.graphics.drawable.AdaptiveIconDrawable) d; int o = q / 4;
            for (Drawable l : new Drawable[]{v.getBackground(), v.getForeground()}) if (l != null) { l.setBounds(-o, -o, q + o, q + o); l.draw(k); }
        } else {
            Bitmap t = Bitmap.createBitmap(q, q, Bitmap.Config.ARGB_8888); d.setBounds(0, 0, q, q); d.draw(new Canvas(t)); int o = Color.alpha(t.getPixel(q / 12, q / 12)) < 200 ? q / 9 : 0; // round icons get a margin
            d.setBounds(o, o, q - o, q - o); d.draw(k);
        }
        return b;
    }

    private static int rank(App a) { int i = FIRST.indexOf(a.pkg); return i < 0 ? 99 : i; }

    static Bitmap bundled(Context c, String pkg, int w) {
        try (InputStream in = c.getAssets().open("art/" + pkg + ".jpg")) {
            Bitmap b = BitmapFactory.decodeStream(in);
            return w >= b.getWidth() ? b : Bitmap.createScaledBitmap(b, w, w * 9 / 16, true);
        } catch (Exception e) { return null; }
    }

    private static Bitmap art(Context c, PackageManager pm, ActivityInfo i, String pkg) {
        Bitmap b = bundled(c, pkg, W);
        if (b != null) return b;
        b = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas k = new Canvas(b);
        Drawable d = null;
        try { d = i.loadBanner(pm); if (d == null) d = i.applicationInfo.loadBanner(pm); } catch (RuntimeException ignored) {}
        if (d != null) {
            k.drawColor(0xFF1C1C1F);
            float w = Math.max(1, d.getIntrinsicWidth()), h = Math.max(1, d.getIntrinsicHeight()), s = Math.max(W / w, H / h);
            d.setBounds(Math.round((W - w * s) / 2), Math.round((H - h * s) / 2), Math.round((W + w * s) / 2), Math.round((H + h * s) / 2));
            d.draw(k);
            return b;
        }
        d = i.loadIcon(pm);
        Bitmap s = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888);
        d.setBounds(0, 0, 16, 16); d.draw(new Canvas(s));
        int g = glow(s); float[] v = new float[3]; Color.colorToHSV(g, v); v[2] = Math.min(v[2], .42f);
        k.drawColor(Color.HSVToColor(v));
        int q = 104; d.setBounds((W - q) / 2, (H - q) / 2, (W + q) / 2, (H + q) / 2); d.draw(k);
        return b;
    }

    /** The colour an app throws on the shelf: its average, weighted toward vivid pixels. */
    static int glow(Bitmap src) {
        Bitmap b = Bitmap.createScaledBitmap(src, 24, 14, true);
        float r = 0, g = 0, l = 0, w = .001f; float[] v = new float[3];
        for (int y = 0; y < b.getHeight(); y++) for (int x = 0; x < b.getWidth(); x++) {
            int p = b.getPixel(x, y);
            if (Color.alpha(p) < 128) continue;
            Color.colorToHSV(p, v); float q = v[1] * v[1] * v[2] + .0005f;
            r += Color.red(p) * q; g += Color.green(p) * q; l += Color.blue(p) * q; w += q;
        }
        Color.RGBToHSV((int) (r / w), (int) (g / w), (int) (l / w), v);
        if (v[1] > .2f) v[1] = Math.max(v[1], .65f);
        v[2] = Math.max(v[2], .85f);
        return Color.HSVToColor(v);
    }
}

package tv.orbit.home;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.ActivityOptions;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.format.DateFormat;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public final class Home extends Activity {
    private static final int COLS = 5, TOP = 142, PITCH = 192, STEP = 235, LEFT = 64, GAP = 90, DOCK_Y = 584;
    private static final String[] CAPS = {"Wallpaper", "Inputs", "Wi-Fi", "Sound", "Settings"};

    private final Handler h = new Handler(Looper.getMainLooper());
    private SharedPreferences prefs;
    private FrameLayout root, shelf, dock, notesPage, bar; private Sky sky; private ImageView veil, launch; private NoteView note; private LinearLayout caps, when; private Island island; private Playing playing;
    private View glow, panel; private Glass glass; private TextView time, date, wx, tag; private WxIcon wxIcon; private Weather weather; private Sync sync; private Intro intro; private Sound sound; private int repeat, pick; private long phoneAt; private Picker picker; private boolean picking; private String trying;
    private final List<Tile> tiles = new ArrayList<>(); private final List<Icon> icons = new ArrayList<>(); private final List<View> cards = new ArrayList<>();
    private Note[] notes = {new Note(), new Note(), new Note()};
    private int pinned, r = 2, c = 0, card, glowColor = 0xFFFF7A3C, dockCol; private float dockX;
    private boolean inNotes, asking, booted, launching, held; private TextView pill; private Ask.Reply reply; private long askedAt; private String shownTime = "", shownScene = "";
    private ValueAnimator glowAnim;

    private final BroadcastReceiver onApps = new BroadcastReceiver() { @Override public void onReceive(Context x, Intent i) { h.removeCallbacks(reload); h.postDelayed(reload, 700); } };
    private final BroadcastReceiver onTime = new BroadcastReceiver() { @Override public void onReceive(Context x, Intent i) { tick(); } };
    private final Runnable reload = this::loadApps, late = this::settle;

    // ---------------------------------------------------------------- build

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        U.s = getResources().getDisplayMetrics().widthPixels / 1280f;
        prefs = getSharedPreferences("orbit", 0);
        sound = new Sound(this, prefs);
        pinned = Math.floorMod(prefs.getInt("pinned", 0), 3);
        weather = new Weather(prefs, () -> { showDate(); sky.rain(weather.falling()); scene(1800); }); 
        try { notes = Note.parseAll(prefs.getString("notes", asset("notes.json"))); } catch (Exception ignored) {}

        sync = new Sync(this, prefs, this::fromPhone);

        root = new FrameLayout(this); root.setClipChildren(false);
        sky = new Sky(this); root.addView(sky, full());
        View floor = new View(this); floor.setBackground(shade()); root.addView(floor, full());
        note = new NoteView(this); note.setFocusable(true); note.setDefaultFocusHighlightEnabled(false); root.addView(note, NoteView.place(410));
        dock = new FrameLayout(this); dock.setClipChildren(false); root.addView(dock, full());
        veil = new ImageView(this); veil.setScaleType(ImageView.ScaleType.FIT_XY); veil.setColorFilter(0xFF6A6A6A, android.graphics.PorterDuff.Mode.MULTIPLY); veil.setAlpha(0f); veil.setVisibility(View.GONE); root.addView(veil, full());
        shelf = new FrameLayout(this); shelf.setClipChildren(false); shelf.setClipToPadding(false);
        FrameLayout.LayoutParams s = new FrameLayout.LayoutParams(U.px(1280), U.px(3000)); s.gravity = Gravity.TOP; root.addView(shelf, s);
        sky.onBlur = q -> { if (glass != null) glass.set(q); note.glass.set(q); veil.setImageBitmap(q); };
        sky.onRest = () -> { if (picking) closePicker(false); sound.awake(false); }; // the real rest is the screen saver's job
        picker = new Picker(this); root.addView(picker, full());
        buildBar();
        notesPage = new FrameLayout(this); notesPage.setClipChildren(false); notesPage.setAlpha(0); notesPage.setVisibility(View.GONE); root.addView(notesPage, full());
        pill = label(26, 600, Color.WHITE); pill.setMaxWidth(U.px(760)); pill.setEllipsize(android.text.TextUtils.TruncateAt.END); pill.setPadding(U.px(28), U.px(16), U.px(28), U.px(17)); pill.setAlpha(0); pill.setVisibility(View.GONE);
        GradientDrawable pg = new GradientDrawable(); pg.setCornerRadius(U.px(32)); pg.setColor(0xF01C1C20); pill.setBackground(pg);
        FrameLayout.LayoutParams pp = new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER_HORIZONTAL); pp.topMargin = U.px(446); root.addView(pill, pp);
        launch = new ImageView(this); launch.setScaleType(ImageView.ScaleType.FIT_XY); launch.setVisibility(View.GONE); root.addView(launch, full());
        setContentView(root);
        // The sky covers every pixel once it is up, so stop painting black underneath it.
        h.postDelayed(() -> getWindow().setBackgroundDrawable(null), 3000);

        note.setAlpha(0); bar.setAlpha(0); dock.setAlpha(0); shelf.setTranslationY(U.px(720)); shelf.setVisibility(View.INVISIBLE);
        config(getIntent()); tick(); loadApps();

        IntentFilter f = new IntentFilter(Intent.ACTION_PACKAGE_ADDED); f.addAction(Intent.ACTION_PACKAGE_REMOVED); f.addAction(Intent.ACTION_PACKAGE_CHANGED); f.addAction(Intent.ACTION_PACKAGE_REPLACED); f.addDataScheme("package");
        registerReceiver(onApps, f);
        IntentFilter t = new IntentFilter(Intent.ACTION_TIME_TICK); t.addAction(Intent.ACTION_TIME_CHANGED); t.addAction(Intent.ACTION_TIMEZONE_CHANGED); registerReceiver(onTime, t);
    }

    private static FrameLayout.LayoutParams full() { return new FrameLayout.LayoutParams(-1, -1); }

    private static android.graphics.drawable.Drawable shade() {
        android.graphics.drawable.PaintDrawable d = new android.graphics.drawable.PaintDrawable(); d.setShape(new android.graphics.drawable.shapes.RectShape());
        d.setShaderFactory(new android.graphics.drawable.ShapeDrawable.ShaderFactory() {
            @Override public Shader resize(int w, int h) { return new LinearGradient(0, 0, 0, h, new int[]{0x4D000000, 0x00000000, 0x00000000, 0x80000000}, new float[]{0, .2f, .55f, 1}, Shader.TileMode.CLAMP); }
        });
        return d;
    }

    private void buildBar() {
        bar = new FrameLayout(this); bar.setClipChildren(false);
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(U.px(1152), U.px(60)); p.leftMargin = U.px(LEFT); p.topMargin = U.px(38); root.addView(bar, p);
        time = label(27, 600, Color.WHITE); time.setAlpha(0); time.setGravity(Gravity.CENTER_VERTICAL); bar.addView(time, new FrameLayout.LayoutParams(-2, -1));
        when = new LinearLayout(this); when.setGravity(Gravity.CENTER_VERTICAL); bar.addView(when, new FrameLayout.LayoutParams(-2, -1));
        date = label(25, 600, Color.WHITE); wx = label(25, 500, 0xE0FFFFFF); wxIcon = new WxIcon(this);
        when.addView(date); LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(U.px(26), U.px(26)); ip.leftMargin = U.px(16); ip.rightMargin = U.px(8); when.addView(wxIcon, ip); when.addView(wx);
        caps = new LinearLayout(this); caps.setGravity(Gravity.CENTER_VERTICAL); caps.setPadding(U.px(6), 0, U.px(6), 0);
        GradientDrawable bg = new GradientDrawable(); bg.setCornerRadius(U.px(30)); bg.setColor(0x2EFFFFFF); bg.setStroke(Math.max(1, U.px(1)), 0x30FFFFFF); caps.setBackground(bg);
        for (int i = 0; i < CAPS.length; i++) caps.addView(new Cap(this, i), new LinearLayout.LayoutParams(-2, U.px(48)));
        ((Cap) caps.getChildAt(3)).sound(sound.on());
        bar.addView(caps, new FrameLayout.LayoutParams(-2, -1, Gravity.END));
        island = new Island(this, true, 60); bar.addView(island, new FrameLayout.LayoutParams(U.px(Island.WIDE), -1, Gravity.END)); playing = new Playing(this, island::set); sky.onBeat = island::step;
        for (View v : new View[]{when, caps, time}) v.addOnLayoutChangeListener((q, a, b, x, y, m, n, o, u) -> { if (a != m || x != o) h.post(() -> isle(0)); });
    }

    private TextView label(float size, int weight, int color) {
        TextView t = new TextView(this); t.setTypeface(U.face(this, weight)); t.setTextSize(0, U.px(size)); t.setTextColor(color); t.setIncludeFontPadding(false); t.setSingleLine(); t.setShadowLayer(U.s * 10, 0, U.s, 0x80000000); return t;
    }

    private void loadApps() {
        new Thread(() -> {
            List<App> a = App.load(this);
            h.post(() -> {
                if (isDestroyed()) return;
                String at = r >= 3 && index() < tiles.size() ? tiles.get(index()).app.pkg : null;
                shelf.removeAllViews(); tiles.clear();
                for (int i = 0; i < a.size(); i++) {
                    Tile t = new Tile(this, a.get(i));
                    FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(U.px(212), U.px(180)); p.leftMargin = U.px(LEFT + i % COLS * STEP); p.topMargin = U.px(TOP + i / COLS * PITCH);
                    shelf.addView(t, p); tiles.add(t);
                    if (a.get(i).pkg.equals(at)) { r = 3 + i / COLS; c = i % COLS; }
                }
                buildDock(a);
                clampFocus();
                if (!booted) { if (intro == null) first(); } else { place(false); enter(r, c, 0, 0); }
            });
        }).start();
    }

    // ---------------------------------------------------------------- motion

    private void buildDock(List<App> a) {
        dock.removeAllViews(); icons.clear(); int n = Math.min(App.DOCK, a.size()) + 1; float w = (n - 1) * GAP + Icon.SIZE + 34, x = (1280 - w) / 2; dockX = x + 17;
        glass = new Glass(x, DOCK_Y, 34, 0x59000000); android.graphics.drawable.Drawable d = veil.getDrawable(); if (d instanceof android.graphics.drawable.BitmapDrawable) glass.set(((android.graphics.drawable.BitmapDrawable) d).getBitmap());
        panel = new View(this); panel.setBackground(glass); at(panel, x, DOCK_Y, w, 108);
        glow = new Glow(this); glow.setAlpha(0); at(glow, dockX + 37 - 130, DOCK_Y - 26, 260, 160);
        for (int i = 0; i < n; i++) { Icon k = new Icon(this, i < n - 1 ? a.get(i) : null); at(k, dockX + i * GAP, DOCK_Y + 17, Icon.SIZE, Icon.SIZE); icons.add(k); }
        tag = label(20, 600, Color.WHITE); tag.setGravity(Gravity.CENTER); tag.setAlpha(0); at(tag, dockX + 37 - 130, DOCK_Y - 48, 260, 28);
    }
    private void at(View v, float x, float y, float w, float h) { FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(U.px(w), U.px(h)); p.leftMargin = U.px(x); p.topMargin = U.px(y); dock.addView(v, p); }

    /** The photo intro plays once after each full restart of the TV. */
    private void first() {
        int n = Settings.Global.getInt(getContentResolver(), Settings.Global.BOOT_COUNT, 0);
        if (n == prefs.getInt("introBoot", -1) && !getIntent().getBooleanExtra("intro", false) || !Intro.ready(this)) { boot(); return; }
        prefs.edit().putInt("introBoot", n).apply(); intro = new Intro(this, sound, () -> { intro = null; boot(); }); root.addView(intro, full()); intro.play();
    }

    /** Plays the whole start-up again, on request. */
    private void replay() {
        if (intro != null || !booted || launching || !Intro.ready(this)) return;
        if (inNotes) closeNotes(); if (r != 2 || c != 0) go(2, 0, 0, 0); leave();
        intro = new Intro(this, sound, () -> { intro = null; note.animate().cancel(); note.setAlpha(0); bar.setAlpha(0); shownScene = ""; boot(); }); root.addView(intro, full()); intro.play();
    }

    /** Power-on: the scene appears, the time rises from behind it, the dock comes up and the note writes itself. */
    private void boot() {
        booted = true; scene(1300);
        bar.setTranslationY(-U.px(24)); bar.animate().alpha(1).translationY(0).setStartDelay(1100).setDuration(900).setInterpolator(U.OUT).start();
        dock.setAlpha(1); panel.setTranslationY(U.px(150)); panel.animate().translationY(0).setStartDelay(900).setDuration(900).setInterpolator(U.OUT).start();
        for (int i = 0; i < icons.size(); i++) { Icon k = icons.get(i); k.setTranslationY(U.px(170)); k.animate().translationY(0).setStartDelay(980 + i * 45L).setDuration(780).setInterpolator(U.SPRING).start(); }
        h.postDelayed(() -> { note.setTranslationY(U.px(30)); note.animate().alpha(1).translationY(0).setDuration(700).setInterpolator(U.OUT).start(); note.set(notes[pinned], true); }, 1500);
        h.postDelayed(() -> { if (!inNotes) enter(r, c, 0, 0); }, 1100 + 780 + icons.size() * 45L - 150);
    }

    /** Shows the chosen scene, or the one that suits the hour. */
    private void scene(long ms) {
        String pick = trying != null ? trying : prefs.getString("scene", ""); Scene s = pick.isEmpty() ? Scene.now(java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY), weather.code) : Scene.of(pick);
        if (!booted || s.id.equals(shownScene)) return; shownScene = s.id; sky.show(s, ms);
    }

    private final Runnable preview = () -> scene(600);

    private void openPicker() {
        trying = prefs.getString("scene", ""); pick = Picker.find(trying); picking = true; leave(); sound.play(Sound.UP);
        dock.animate().alpha(0).translationY(U.px(40)).setDuration(220).setInterpolator(U.OUT).start(); caps.animate().alpha(0).setDuration(220).start(); isle(300);
        picker.open(pick, Scene.now(java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY), weather.code).id);
    }

    /** Shows the wallpaper itself once the remote rests on a picture for a moment. */
    private void pickScene(int to, int dx) {
        if (to < 0 || to >= Picker.COUNT) { if (repeat == 0) sound.play(Sound.BUMP, .8f, dx * .8f, 1); return; }
        pick = to; trying = Picker.id(to); tick(0, 2); picker.focus(to, true); h.removeCallbacks(preview); h.postDelayed(preview, 320);
    }

    private void closePicker(boolean keep) {
        picking = false; h.removeCallbacks(preview); if (keep) prefs.edit().putString("scene", trying).apply(); trying = null; scene(600); picker.close();
        dock.animate().alpha(1).translationY(0).setDuration(300).setInterpolator(U.OUT).start(); caps.animate().alpha(1).setDuration(300).start(); isle(300); enter(0, 0, 0, 0);
    }

    /** The island sits beside the buttons, and takes their place when they are gone. It only gets the room the date leaves. */
    private void isle(long ms) {
        if (island == null) return; boolean alone = picking; float next = alone ? 0 : caps.getWidth() + U.px(14), text = when.getRight() + (r > 2 ? time.getWidth() + U.px(24) : 0) + U.px(26);
        island.animate().translationX(-next).setStartDelay(0).setDuration(ms).setInterpolator(U.OUT).start(); island.room(Math.min(alone ? 400 : 345, (bar.getWidth() - next - text) / U.s));
    }

    /** Moves between the home screen and the app library, which slides up over frosted glass. */
    private void place(boolean animate) {
        boolean lib = r > 2, over = lib || inNotes; int lr = r - 3, last = Math.max(0, (tiles.size() + COLS - 1) / COLS - 3); float y = lib && !inNotes ? -Math.max(0, Math.min(lr - 1, last)) * PITCH : 720; long d = animate ? 420 : 0;
        shelf.setVisibility(View.VISIBLE); shelf.animate().translationY(U.px(y)).setDuration(d).setInterpolator(U.OUT).withEndAction(() -> { if (r <= 2 || inNotes) shelf.setVisibility(View.INVISIBLE); }).start();
        note.animate().alpha(over ? 0 : 1).translationY(over ? -U.px(60) : 0).setStartDelay(0).setDuration(d * 2 / 3).setInterpolator(U.OUT).start();
        dock.animate().alpha(over ? 0 : 1).translationY(over ? -U.px(90) : 0).setDuration(d * 2 / 3).setInterpolator(U.OUT).start();
        bar.animate().alpha(inNotes || y < 0 ? 0 : 1).translationY(0).setStartDelay(0).setDuration(d / 2).start(); time.animate().alpha(lib ? 1 : 0).setDuration(d / 2).start(); when.animate().translationX(lib ? time.getWidth() + U.px(24) : 0).setDuration(d).setInterpolator(U.OUT).start();
        if (over) veil.setVisibility(View.VISIBLE); else sky.setVisibility(View.VISIBLE);
        veil.animate().alpha(over ? 1 : 0).setDuration(d * 3 / 4).setInterpolator(U.OUT).withEndAction(() -> { boolean o = r > 2 || inNotes; sky.setVisibility(o ? View.INVISIBLE : View.VISIBLE); if (!o) veil.setVisibility(View.GONE); }).start(); isle(d);
    }

    /** The dock leans toward the focused app: it grows, its neighbours make room, its colour lights the glass. */
    private void dockPose(int f) {
        for (int i = 0; i < icons.size(); i++) { int d = i - f; icons.get(i).pose(f < 0 ? 0 : d == 0 ? 1 : Math.abs(d) == 1 ? .28f : 0, f < 0 || d == 0 ? 0 : Math.signum(d) * (Math.abs(d) == 1 ? 15 : 9)); icons.get(i).setTranslationZ(d == 0 ? 1 : 0); }
        if (tag == null) return;
        if (f < 0) { tag.animate().alpha(0).setDuration(150).start(); glow.animate().alpha(0).setDuration(300).start(); return; }
        App a = icons.get(f).app; tag.setText(a == null ? "All apps" : a.label);
        if (tag.getAlpha() < .1f) { tag.setTranslationX(U.px(f * GAP)); glow.setTranslationX(U.px(f * GAP)); }
        tag.animate().alpha(1).translationX(U.px(f * GAP)).setDuration(220).setInterpolator(U.OUT).start(); glow.animate().alpha(.75f).translationX(U.px(f * GAP)).setDuration(280).setInterpolator(U.OUT).start();
        int to = a == null ? 0xFFFFFFFF : a.glow, from = glowColor; ArgbEvaluator e = new ArgbEvaluator();
        if (glowAnim != null) glowAnim.cancel();
        glowAnim = ValueAnimator.ofFloat(0, 1); glowAnim.setDuration(240); glowAnim.addUpdateListener(q -> { glowColor = (int) e.evaluate((float) q.getAnimatedValue(), from, to); ((Glow) glow).color(glowColor); }); glowAnim.start();
    }

    // ---------------------------------------------------------------- focus

    private int index() { return (r - 3) * COLS + c; }
    private int rows() { return 3 + (tiles.size() + COLS - 1) / COLS; }
    private int cols(int row) { return row == 0 ? CAPS.length : row == 1 ? 1 : row == 2 ? Math.max(1, icons.size()) : Math.max(1, Math.min(COLS, tiles.size() - (row - 3) * COLS)); }
    private void clampFocus() { r = Math.max(0, Math.min(r, rows() - 1)); c = Math.max(0, Math.min(c, cols(r) - 1)); }
    /** The app under the remote, if there is one. */
    private App app() { return r == 2 && c < icons.size() ? icons.get(c).app : r > 2 && index() < tiles.size() ? tiles.get(index()).app : null; }

    private void leave() {
        if (r == 0) { ((Cap) caps.getChildAt(c)).focus(false); } else if (r == 1) note.focus(false); else if (r == 2) dockPose(-1); else if (index() < tiles.size()) tiles.get(index()).focus(false, 0, 0);
    }

    private void enter(int row, int col, int dx, int dy) {
        r = row; c = col; View v = null;
        if (r == 0) { Cap k = (Cap) caps.getChildAt(c); k.focus(true); v = k; } else if (r == 1) { note.focus(true); v = note; } else if (r == 2) { dockCol = c; if (c < icons.size()) { dockPose(c); v = icons.get(c); } }
        else if (index() < tiles.size()) { Tile t = tiles.get(index()); t.focus(true, dx, dy); v = t; }
        if (v != null) v.requestFocus();
    }

    private void move(int dx, int dy) {
        int nr = r + dy, nc = c + dx;
        if (dy != 0) {
            if (nr < 0 || nr >= rows()) { bump(0, dy); return; }
            nc = nr == 0 ? CAPS.length - 1 : nr == 1 ? 0 : nr == 2 ? dockCol : r == 2 ? Math.min(COLS - 1, c * COLS / Math.max(1, icons.size())) : Math.min(c, cols(nr) - 1);
        } else if (nc < 0 || nc >= cols(r)) { bump(dx, 0); return; }
        go(nr, nc, dx, dy);
    }

    private void go(int nr, int nc, int dx, int dy) {
        boolean page = Math.max(r, 2) != Math.max(nr, 2); leave(); r = nr; c = nc;
        if (dx != 0 || dy != 0) { if (page && (nr == 2 || r == 3 && dy > 0)) sound.play(dy > 0 ? Sound.UP : Sound.DOWN, repeat > 0 ? .5f : 1, 0, 1); else tick(side(nr, nc), nr); }
        if (page) place(true);
        enter(nr, nc, dx, dy);
    }

    /** Where a column sits on the screen, -1 left to 1 right. */
    private float side(int row, int col) { return row <= 1 ? .7f : 2f * col / Math.max(1, cols(row) - 1) - 1; }
    /** Quieter while a button is held, and never quite the same twice. */
    private void tick(float x, int row) { sound.play(Sound.TICK, repeat > 0 ? .5f : .9f, x, (row == 0 ? 1.12f : row == 1 ? .92f : 1) * (.985f + .03f * (float) Math.random())); }

    private void bump(int dx, int dy) { if (repeat == 0) sound.play(Sound.BUMP, .8f, dx * .8f, 1); if (r == 2 && dx != 0) icons.get(c).bump(dx); else if (r > 2 && index() < tiles.size()) tiles.get(index()).bump(dx, dy); }

    private void home() {
        if (inNotes || r != 2 || c != 0) sound.play(Sound.BACK);
        if (picking) closePicker(false);
        if (inNotes) closeNotes();
        if (r != 2 || c != 0) go(2, 0, 0, 0);
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int k = e.getKeyCode();
        boolean ok = k == KeyEvent.KEYCODE_DPAD_CENTER || k == KeyEvent.KEYCODE_ENTER || k == KeyEvent.KEYCODE_NUMPAD_ENTER;
        boolean mine = ok || k == KeyEvent.KEYCODE_BACK || k == KeyEvent.KEYCODE_ESCAPE || k == KeyEvent.KEYCODE_MENU || k >= KeyEvent.KEYCODE_DPAD_UP && k <= KeyEvent.KEYCODE_DPAD_RIGHT;
        if (!mine) return super.dispatchKeyEvent(e);
        sky.wake(); sound.awake(true); sky.hold(); if (e.getAction() == KeyEvent.ACTION_DOWN) repeat = e.getRepeatCount();
        if (intro != null) { if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0) { held = true; intro.skip(); } return true; }
        if (launching || !booted) return true;
        if (ok) {
            if (e.getAction() == KeyEvent.ACTION_DOWN) { if (e.getRepeatCount() == 0) { held = false; if (!inNotes && r == 2 && c < icons.size()) icons.get(c).dip(); } else if (e.isLongPress() && !picking && !inNotes && r >= 2) { held = true; details(); } }
            else if (!held && !e.isCanceled()) { if (picking) { sound.play(Sound.PICK); closePicker(true); } else press(); }
            return true;
        }
        if (e.getAction() != KeyEvent.ACTION_DOWN) return true;
        if (k == KeyEvent.KEYCODE_MENU) { if (!picking && !inNotes && r >= 2) details(); return true; }
        if (k == KeyEvent.KEYCODE_BACK || k == KeyEvent.KEYCODE_ESCAPE) { if (picking) { sound.play(Sound.BACK); closePicker(false); } else if (inNotes) { sound.play(Sound.BACK); closeNotes(); } else home(); return true; }
        int dx = k == KeyEvent.KEYCODE_DPAD_LEFT ? -1 : k == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : 0, dy = k == KeyEvent.KEYCODE_DPAD_UP ? -1 : k == KeyEvent.KEYCODE_DPAD_DOWN ? 1 : 0;
        if (picking) { if (dx != 0) pickScene(pick + dx, dx); return true; }
        if (inNotes) { if (dx != 0) pickCard(card + dx, dx); } else move(dx, dy);
        return true;
    }

    private void press() {
        if (inNotes && asking) { take(card); return; }
        if (inNotes) { pinned = card; prefs.edit().putInt("pinned", pinned).apply(); sync.pin(pinned); sound.play(Sound.PICK, 1, card * .7f - .7f, 1); closeNotes(); note.set(notes[pinned], true); return; }
        repeat = 0; if (r == 1) { sound.play(Sound.UP); openNotes(); return; }
        if (r == 2 && app() == null) { go(3, 0, 0, 1); return; }
        if (r >= 2) { open(); return; }
        if (c != 0) sound.play(Sound.PICK, .8f, .7f, 1);
        if (c == 0) { openPicker(); return; }
        else if (c == 1) go(new Intent("com.android.tv.action.VIEW_INPUTS"));
        else if (c == 2) go(new Intent(Settings.ACTION_WIFI_SETTINGS));
        else if (c == 3) { boolean o = !sound.on(); sound.set(o); if (o) sound.play(Sound.OPEN, 1, .6f, 1); ((Cap) caps.getChildAt(3)).sound(o); }
        else go(new Intent(Settings.ACTION_SETTINGS));
    }

    private boolean go(Intent i) {
        try { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return true; }
        catch (RuntimeException e) { Toast.makeText(this, "This couldn't be opened", Toast.LENGTH_SHORT).show(); return false; }
    }

    private void details() { App a = app(); if (a != null) go(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + a.pkg))); }

    /** Where the focused app is drawn right now. */
    private float[] spot() {
        View v = r == 2 && c < icons.size() ? icons.get(c) : r > 2 && index() < tiles.size() ? tiles.get(index()).art : null; if (v == null) return null;
        int[] p = new int[2]; v.getLocationInWindow(p); return new float[]{p[0], p[1], v.getWidth() * v.getScaleX() / root.getWidth(), v.getHeight() * v.getScaleY() / root.getHeight()};
    }

    /** The tile grows until it is the screen, then the app takes over. */
    private void open() { open(null); }
    private void open(Intent to) {
        App t = app(); float[] p = spot(); if (t == null || p == null) return;
        launching = true; sound.play(Sound.OPEN, 1, side(r, c), 1); Bitmap big = App.bundled(this, t.pkg, 512); launch.setImageBitmap(big != null ? big : t.art);
        launch.setPivotX(0); launch.setPivotY(0); launch.setTranslationX(p[0]); launch.setTranslationY(p[1]); launch.setScaleX(p[2]); launch.setScaleY(p[3]);
        launch.setAlpha(r == 2 ? .1f : 1f); launch.setVisibility(View.VISIBLE);
        launch.animate().alpha(1).translationX(0).translationY(0).scaleX(1).scaleY(1).setDuration(300).setInterpolator(U.OUT).start();
        h.postDelayed(() -> {
            Intent i = to != null ? to : new Intent(Intent.ACTION_MAIN).setComponent(t.cn).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
            try { startActivity(i, ActivityOptions.makeCustomAnimation(this, android.R.anim.fade_in, android.R.anim.fade_out).toBundle()); h.postDelayed(late, 6000); }
            catch (RuntimeException e) { settle(); Toast.makeText(this, t.label + " couldn't be opened", Toast.LENGTH_SHORT).show(); }
        }, 160);
    }

    /** Coming home: the app shrinks back into its tile. */
    private void settle() {
        if (!launching) return;
        launching = false; h.removeCallbacks(late); sound.play(Sound.BACK, .9f, side(r, c), 1);
        float[] p = spot();
        if (p != null) {
            launch.animate().translationX(p[0]).translationY(p[1]).scaleX(p[2]).scaleY(p[3]).alpha(0).setDuration(320).setInterpolator(U.OUT)
                    .withEndAction(() -> { if (launching) return; launch.setVisibility(View.GONE); launch.setImageDrawable(null); }).start();
        } else launch.setVisibility(View.GONE);
    }

    // ---------------------------------------------------------------- notes

    private void openNotes() {
        inNotes = true; asking = false; card = pinned; notesPage.removeAllViews(); cards.clear();
        TextView t = label(46, 600, Color.WHITE); t.setText("Notes"); t.setLetterSpacing(-.03f); FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-2, -2); p.leftMargin = U.px(LEFT); p.topMargin = U.px(88); notesPage.addView(t, p);
        for (int i = 0; i < 3; i++) {
            View v = cardFor(notes[i]); FrameLayout.LayoutParams q = new FrameLayout.LayoutParams(U.px(368), U.px(390)); q.leftMargin = U.px(LEFT + i * 392); q.topMargin = U.px(170);
            notesPage.addView(v, q); cards.add(v);
            v.setAlpha(0); v.setTranslationY(U.px(90)); v.animate().alpha(1).translationY(0).setStartDelay(60 + i * 70L).setDuration(700).setInterpolator(U.OUT).start();
        }
        TextView u = label(21, 500, 0xC0FFFFFF); u.setText("Press OK to put a note on the home screen. Back to close."); FrameLayout.LayoutParams q = new FrameLayout.LayoutParams(-2, -2); q.leftMargin = U.px(LEFT); q.topMargin = U.px(634); notesPage.addView(u, q);
        notesPage.setVisibility(View.VISIBLE); notesPage.animate().alpha(1).setDuration(300).withEndAction(null).start();
        place(true); pickCard(card, 0);
    }

    /** New words or strokes from the phone. The open note follows live; a different note writes itself in. */
    private void fromPhone(org.json.JSONObject o) {
        asked(o.optJSONObject("ask"));
        org.json.JSONObject all = o.optJSONObject("notes"); if (all == null) return; // nothing written yet: keep the starter notes
        Note.since(prefs, all.optJSONObject("n" + Math.max(0, Math.min(2, o.optInt("pin")))));
        org.json.JSONArray a = new org.json.JSONArray(); for (int i = 0; i < 3; i++) { org.json.JSONObject n = all.optJSONObject("n" + i); a.put(n == null ? new org.json.JSONObject() : n); notes[i] = Note.parse(n); }
        int was = pinned; pinned = Math.floorMod(o.optInt("pin", pinned), 3);
        String was2 = prefs.getString("notes", ""), json = "{\"notes\":" + a + "}"; if (was == pinned && was2.equals(json)) return;
        long t = android.os.SystemClock.uptimeMillis(); if (booted && t - phoneAt > 20000) sound.play(Sound.NOTE, .9f, .7f, 1); phoneAt = t; // once per message, not for every letter
        prefs.edit().putString("notes", json).putInt("pinned", pinned).apply();
        if (inNotes && asking) return;
        if (booted && note.getAlpha() > 0 && !inNotes) note.set(notes[pinned], was != pinned); else if (booted) h.postDelayed(() -> note.set(notes[pinned], false), 2500);
        if (inNotes) for (int i = 0; i < 3; i++) { FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) cards.get(i).getLayoutParams(); notesPage.removeView(cards.get(i)); View v = cardFor(notes[i]); notesPage.addView(v, p); cards.set(i, v); if (i == 2) pickCard(card, 0); }
    }

    // ---------------------------------------------------------------- ask

    /** A request from the phone. It runs once, and only if it was sent in the last two minutes. */
    private void asked(org.json.JSONObject o) {
        if (o == null) return; long at = o.optLong("at"); String q = Ask.cut(o.optString("q"), 200);
        if (at <= Math.max(askedAt, prefs.getLong("asked", 0)) || q.isEmpty()) return;
        askedAt = at; prefs.edit().putLong("asked", at).apply(); if (Math.abs(System.currentTimeMillis() - at) > 120_000) return;
        hear(at, q, 0);
    }

    private void hear(long at, String q, int tries) {
        if (at != askedAt) return;
        if (!booted || intro != null || launching) { if (tries < 12) h.postDelayed(() -> hear(at, q, tries + 1), 1000); return; }
        sky.wake(); sound.awake(true); if (picking) closePicker(false); if (inNotes) closeNotes();
        sound.play(Sound.NOTE, .9f, 0, 1); say("\u201C" + q + "\u201D");
        List<App> apps = new ArrayList<>(); for (Tile t : tiles) apps.add(t.app);
        new Thread(() -> { Ask.Reply a = Ask.run(prefs.getString("gemini", ""), q, apps); h.post(() -> { if (at == askedAt && !isDestroyed()) act(at, q, a, apps); }); }, "ask").start();
    }

    private void act(long at, String q, Ask.Reply a, List<App> apps) {
        App t = Ask.find(apps, a.app); Intent to = t == null || !a.action.equals("search") ? null : Ask.search(t.pkg, a.query); boolean goes = t != null && (a.action.equals("open") || a.action.equals("search"));
        if (a.say.isEmpty()) a.say = goes ? "Opening " + t.label : "I didn't understand that. Try saying it another way."; sync.answer(at, a.say);
        if (goes) { say(a.say); h.postDelayed(() -> { hush(); if (at == askedAt && hasWindowFocus() && !launching) show(t, to); }, 1500); return; }
        hush(); openAnswer(q, a);
    }

    /** Opens an app the way the remote would: the dock leans to it, then it grows into the screen. */
    private void show(App t, Intent to) {
        if (picking) closePicker(false); if (inNotes) closeNotes(); int at = -1; for (int i = 0; i < icons.size(); i++) if (icons.get(i).app == t || icons.get(i).app != null && icons.get(i).app.pkg.equals(t.pkg)) at = i;
        if (at < 0 || r > 2) { sound.play(Sound.OPEN); go(to != null ? to : new Intent(Intent.ACTION_MAIN).setComponent(t.cn)); return; }
        go(2, at, 0, 0); h.postDelayed(() -> { if (!launching && r == 2) open(to); }, 380);
    }

    private void say(String t) {
        pill.setText(t); if (pill.getVisibility() != View.VISIBLE) { pill.setVisibility(View.VISIBLE); pill.setTranslationY(U.px(16)); }
        pill.animate().cancel(); pill.animate().alpha(1).translationY(0).setDuration(300).setInterpolator(U.OUT).withEndAction(null).start();
    }
    private void hush() { pill.animate().alpha(0).setDuration(200).withEndAction(() -> pill.setVisibility(View.GONE)).start(); }

    /** The answer over frosted glass, with up to three things to pick from. */
    private void openAnswer(String q, Ask.Reply a) {
        if (picking) closePicker(false); if (r > 2) go(2, 0, 0, 0); leave(); r = 1; c = 0;
        inNotes = true; asking = true; reply = a; card = 0; notesPage.removeAllViews(); cards.clear(); int n = a.action.equals("suggest") ? Math.min(3, a.picks.length()) : 0;
        TextView ask = label(24, 500, 0xC0FFFFFF); ask.setText("\u201C" + q + "\u201D"); ask.setMaxWidth(U.px(1100)); ask.setEllipsize(android.text.TextUtils.TruncateAt.END); put(ask, n > 0 ? 88 : 210);
        TextView t = label(n > 0 ? 38 : 46, 600, Color.WHITE); t.setSingleLine(false); t.setMaxLines(n > 0 ? 2 : 6); t.setEllipsize(android.text.TextUtils.TruncateAt.END); t.setLetterSpacing(-.02f); t.setLineSpacing(0, 1.12f); t.setMaxWidth(U.px(1080)); t.setText(a.say); put(t, n > 0 ? 130 : 256);
        for (int i = 0; i < n; i++) {
            org.json.JSONObject p = a.picks.optJSONObject(i); if (p == null) p = new org.json.JSONObject();
            LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); l.setPadding(U.px(26), U.px(26), U.px(26), U.px(24)); l.setFocusable(true); l.setDefaultFocusHighlightEnabled(false); l.setBackground(cardBg(false));
            TextView x = label(30, 600, Color.WHITE); x.setSingleLine(false); x.setMaxLines(3); x.setEllipsize(android.text.TextUtils.TruncateAt.END); x.setText(Ask.cut(p.optString("title"), 80)); l.addView(x, new LinearLayout.LayoutParams(-1, -2));
            TextView y = label(23, 500, 0xD9FFFFFF); y.setSingleLine(false); y.setMaxLines(4); y.setEllipsize(android.text.TextUtils.TruncateAt.END); y.setLineSpacing(0, 1.15f); y.setText(Ask.cut(p.optString("why"), 120)); LinearLayout.LayoutParams yp = new LinearLayout.LayoutParams(-1, 0, 1); yp.topMargin = U.px(12); l.addView(y, yp);
            TextView z = label(21, 600, 0xC0FFFFFF); z.setText("Find on " + Ask.cut(p.optString("app"), 30)); l.addView(z, new LinearLayout.LayoutParams(-1, -2));
            FrameLayout.LayoutParams f = new FrameLayout.LayoutParams(U.px(368), U.px(290)); f.leftMargin = U.px(LEFT + i * 392); f.topMargin = U.px(262); notesPage.addView(l, f); cards.add(l);
            l.setAlpha(0); l.setTranslationY(U.px(90)); l.animate().alpha(1).translationY(0).setStartDelay(60 + i * 70L).setDuration(700).setInterpolator(U.OUT).start();
        }
        TextView u = label(21, 500, 0xC0FFFFFF); u.setText(n > 0 ? "Press OK to search for it. Back to close." : "Press Back to close."); put(u, 634);
        notesPage.setVisibility(View.VISIBLE); notesPage.animate().alpha(1).setDuration(300).withEndAction(null).start(); sound.play(Sound.UP); place(true); if (n > 0) pickCard(0, 0); else notesPage.requestFocus();
    }
    private void put(View v, float y) { FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-2, -2); p.leftMargin = U.px(LEFT); p.topMargin = U.px(y); notesPage.addView(v, p); }

    private void take(int i) {
        org.json.JSONObject p = cards.isEmpty() || reply == null ? null : reply.picks.optJSONObject(i); if (p == null) { sound.play(Sound.BACK); closeNotes(); return; }
        List<App> apps = new ArrayList<>(); for (Tile t : tiles) apps.add(t.app); App t = Ask.find(apps, p.optString("app")); if (t == null) { closeNotes(); return; }
        sound.play(Sound.PICK); closeNotes(); Intent to = Ask.search(t.pkg, Ask.cut(p.optString("query"), 100)); h.postDelayed(() -> { if (!launching && !inNotes) show(t, to); }, 260);
    }

    private View cardFor(Note n) {
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); l.setPadding(U.px(24), U.px(22), U.px(24), U.px(22)); l.setFocusable(true); l.setDefaultFocusHighlightEnabled(false);
        l.setBackground(cardBg(false));
        if (n.hasText() || !n.hasArt()) {
            TextView t = label(26, 500, Color.WHITE); t.setSingleLine(false); t.setMaxLines(n.hasArt() ? 3 : 10); t.setEllipsize(android.text.TextUtils.TruncateAt.END); t.setLineSpacing(0, 1.15f); t.setText(n.hasText() ? n.text.trim() : "Empty note"); l.addView(t, new LinearLayout.LayoutParams(-1, -2));
        }
        if (n.hasArt()) { Doodle d = new Doodle(this); d.set(n, false); l.addView(d, new LinearLayout.LayoutParams(-1, 0, 1)); }
        return l;
    }

    private GradientDrawable cardBg(boolean on) { GradientDrawable g = new GradientDrawable(); g.setCornerRadius(U.px(24)); g.setColor(on ? 0x42FFFFFF : 0x1FFFFFFF); if (on) g.setStroke(U.px(4), Color.WHITE); return g; }

    private void pickCard(int to, int dx) {
        int end = cards.size() - 1; if (end < 0) return;
        if (dx != 0) { if (to >= 0 && to <= end) tick(to * .7f - .7f, 2); else if (repeat == 0) sound.play(Sound.BUMP, .8f, dx * .8f, 1); }
        if (to < 0 || to > end) { View v = cards.get(card); v.setTranslationX(U.px(16) * dx); v.animate().translationX(0).setStartDelay(0).setDuration(560).setInterpolator(U.SPRING).start(); return; }
        for (int i = 0; i <= end; i++) { View v = cards.get(i); v.setBackground(cardBg(i == to)); v.animate().scaleX(i == to ? 1.05f : 1).scaleY(i == to ? 1.05f : 1).alpha(1).translationY(0).setDuration(560).setInterpolator(U.SPRING).start(); }
        card = to; cards.get(to).requestFocus();
    }

    private void closeNotes() {
        inNotes = false;
        notesPage.animate().alpha(0).setDuration(240).withEndAction(() -> { notesPage.setVisibility(View.GONE); notesPage.removeAllViews(); }).start();
        if (asking) { asking = false; r = 2; c = Math.min(dockCol, cols(2) - 1); place(true); enter(r, c, 0, 0); return; }
        place(true); note.requestFocus();
    }

    // ---------------------------------------------------------------- life

    private void tick() {
        Date now = new Date();
        String t = DateFormat.is24HourFormat(this) ? DateFormat.format("H:mm", now).toString() : DateFormat.format("h:mm", now).toString();
        showDate(); weather.refresh(); scene(4000);
        if (t.equals(shownTime)) return;
        shownTime = t; time.setText(t); sky.time(t);
    }

    private void showDate() {
        date.setText(DateFormat.format(DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEEdMMMM"), new Date())); String w = weather.text(); int v = w.isEmpty() ? View.GONE : View.VISIBLE;
        wx.setText(w); wx.setVisibility(v); wxIcon.setVisibility(v); wxIcon.set(weather);
    }

    /** Settings sent from the computer: am start -n tv.orbit.home/.Home --es place 28.61,77.21 */
    private void config(Intent i) { Ask.takeKey(this, prefs, i); String p = i.getStringExtra("place"); if (p != null && p.matches("-?[0-9.]+,-?[0-9.]+")) weather.place(p); int d = i.getIntExtra("demo", -1); if (d >= 0) { weather.code = d; weather.temp = 24; showDate(); sky.rain(weather.falling()); } String[] q = String.valueOf(i.getStringExtra("playing")).split(";"); if (q.length == 3) island.set(Playing.make(this, q[0], q[1], q[2], null)); }

    private String asset(String n) throws java.io.IOException {
        try (InputStream in = getAssets().open(n)) { ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[8192]; int k; while ((k = in.read(b)) > 0) o.write(b, 0, k); return o.toString("UTF-8"); }
    }

    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); config(i); if (i.getBooleanExtra("intro", false)) { replay(); return; } if (i.hasCategory(Intent.CATEGORY_HOME) && booted && !launching) home(); }
    @Override protected void onResume() { super.onResume(); phoneAt = android.os.SystemClock.uptimeMillis() - 16000; sound.awake(true); sync.start(); playing.start(); sky.run(true); tick(); if (launching) h.post(this::settle); }
    @Override protected void onPause() { super.onPause(); sound.awake(false); sync.stop(); playing.stop(); sky.run(false); }
    @Override protected void onDestroy() { super.onDestroy(); sound.release(); unregisterReceiver(onApps); unregisterReceiver(onTime); h.removeCallbacksAndMessages(null); }

    // ---------------------------------------------------------------- small views

    /** A soft light. The shape is drawn once and only its colour changes. */
    private static final class Glow extends View {
        private final Paint p = new Paint(Paint.FILTER_BITMAP_FLAG); private final Bitmap b = Bitmap.createBitmap(130, 80, Bitmap.Config.ALPHA_8); private final android.graphics.Rect to = new android.graphics.Rect();
        Glow(Context c) {
            super(c); Canvas q = new Canvas(b); Paint g = new Paint(); q.scale(130, 80);
            g.setShader(new RadialGradient(.5f, .5f, .5f, new int[]{0xFF000000, 0x70000000, 0}, new float[]{0, .42f, 1}, Shader.TileMode.CLAMP)); q.drawRect(0, 0, 1, 1, g); p.setColor(0xFFFF7A3C);
        }
        void color(int c) { p.setColor(c); invalidate(); }
        @Override protected void onDraw(Canvas c) { to.set(0, 0, getWidth(), getHeight()); c.drawBitmap(b, null, to, p); }
        @Override public boolean hasOverlappingRendering() { return false; }
    }

    /** Sun, moon, cloud, rain or snow. */
    static final class WxIcon extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); private int code; private boolean day = true;
        WxIcon(Context c) { super(c); p.setColor(Color.WHITE); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.8f); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND); }
        void set(Weather w) { code = w.code; day = w.day; invalidate(); }
        @Override protected void onDraw(Canvas q) {
            q.scale(getWidth() / 24f, getHeight() / 24f); android.graphics.Path a = new android.graphics.Path();
            if (code <= 1 && day) { q.drawCircle(12, 12, 4.2f, p); for (int i = 0; i < 8; i++) { q.drawLine(12, 2.2f, 12, 4.4f, p); q.rotate(45, 12, 12); } return; }
            if (code <= 1) { a.addArc(3.5f, 3.5f, 20.5f, 20.5f, 20, 230); a.quadTo(9.5f, 15.5f, 20, 14.9f); q.drawPath(a, p); return; }
            float y = code >= 51 ? -3 : 0; a.moveTo(7, 18 + y); a.cubicTo(1.6f, 18 + y, 1.8f, 11 + y, 6.6f, 11 + y); a.cubicTo(7.4f, 4.6f + y, 16.4f, 4.8f + y, 17, 10.6f + y); a.cubicTo(22.4f, 10.8f + y, 22, 18 + y, 17.4f, 18 + y); a.close(); q.drawPath(a, p);
            if (code >= 51) for (int i = 0; i < 3; i++) q.drawLine(8.4f + i * 4, 18.4f, 7.2f + i * 4, 21.6f, p);
        }
    }

    /** A control in the glass capsule: an icon that opens out to its name when focused. */
    private static final class Cap extends FrameLayout {
        final int kind; final TextView name; final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG); final GradientDrawable bg = new GradientDrawable(); final View icon; ValueAnimator w; int open; private boolean loud = true;
        Cap(Context c, int k) {
            super(c); kind = k; setFocusable(true); setDefaultFocusHighlightEnabled(false); setContentDescription(CAPS[k]);
            bg.setCornerRadius(U.px(24)); bg.setColor(0); setBackground(bg);
            pen.setStyle(Paint.Style.STROKE); pen.setStrokeCap(Paint.Cap.ROUND); pen.setStrokeJoin(Paint.Join.ROUND); pen.setColor(Color.WHITE);
            icon = new View(c) { @Override protected void onDraw(Canvas q) { q.scale(getWidth() / 24f, getHeight() / 24f); pen.setStrokeWidth(1.9f); glyph(q); } };
            LayoutParams i = new LayoutParams(U.px(26), U.px(26), Gravity.CENTER_VERTICAL); i.leftMargin = U.px(15); i.rightMargin = U.px(15); addView(icon, i);
            name = new TextView(c); name.setText(CAPS[k]); name.setTypeface(U.face(c, 600)); name.setTextSize(0, U.px(20)); name.setTextColor(Color.BLACK); name.setSingleLine(); name.setIncludeFontPadding(false); name.setAlpha(0);
            LayoutParams n = new LayoutParams(-2, -2, Gravity.CENTER_VERTICAL); n.leftMargin = U.px(50); addView(name, n);
            name.measure(0, 0); open = U.px(50) + name.getMeasuredWidth() + U.px(20);
        }
        @Override protected void onMeasure(int a, int b) { super.onMeasure(a, b); setMeasuredDimension(width(), getMeasuredHeight()); }
        private float t; private int width() { return Math.round(U.px(56) + (open - U.px(56)) * t); }
        void sound(boolean o) { loud = o; name.setText(o ? "Sound on" : "Sound off"); name.measure(0, 0); open = U.px(50) + name.getMeasuredWidth() + U.px(20); setContentDescription(name.getText()); icon.invalidate(); requestLayout(); }
        void focus(boolean on) {
            bg.setColor(on ? Color.WHITE : 0); pen.setColor(on ? Color.BLACK : Color.WHITE); icon.invalidate();
            if (w != null) w.cancel();
            w = ValueAnimator.ofFloat(t, on ? 1 : 0); w.setDuration(on ? 480 : 300); w.setInterpolator(on ? U.SPRING : U.OUT);
            w.addUpdateListener(a -> { t = (float) a.getAnimatedValue(); name.setAlpha(Math.max(0, Math.min(1, t * 1.6f - .6f))); requestLayout(); }); w.start();
        }
        private void glyph(Canvas q) {
            if (kind == 0) { q.drawRoundRect(3, 4.5f, 21, 19.5f, 3, 3, pen); q.drawCircle(8.3f, 9.4f, 1.5f, pen); android.graphics.Path p = new android.graphics.Path(); p.moveTo(3.6f, 17.6f); p.lineTo(9.2f, 13.4f); p.lineTo(12.2f, 15.8f); p.lineTo(16.2f, 11.4f); p.lineTo(20.6f, 15.6f); q.drawPath(p, pen); }
            else if (kind == 1) { q.drawRoundRect(3, 4.5f, 21, 16.5f, 2.4f, 2.4f, pen); q.drawLine(8.5f, 20, 15.5f, 20, pen); }
            else if (kind == 2) { q.drawArc(1.4f, 5.2f, 22.6f, 26.4f, 224, 92, false, pen); q.drawArc(5, 9.4f, 19, 22.4f, 222, 96, false, pen); q.drawArc(8.6f, 13.6f, 15.4f, 20.4f, 220, 100, false, pen); q.drawPoint(12, 18.6f, pen); }
            else if (kind == 3) { android.graphics.Path p = new android.graphics.Path(); p.moveTo(3.4f, 9.6f); p.lineTo(6.8f, 9.6f); p.lineTo(11.4f, 5.4f); p.lineTo(11.4f, 18.6f); p.lineTo(6.8f, 14.4f); p.lineTo(3.4f, 14.4f); p.close(); q.drawPath(p, pen); if (loud) { q.drawArc(10.8f, 8.4f, 17.2f, 15.6f, -52, 104, false, pen); q.drawArc(9.4f, 4.6f, 21.6f, 19.4f, -50, 100, false, pen); } else { q.drawLine(15.6f, 9.6f, 20.4f, 14.4f, pen); q.drawLine(20.4f, 9.6f, 15.6f, 14.4f, pen); } }
            else { q.drawLine(4, 8, 12.6f, 8, pen); q.drawLine(18.6f, 8, 20, 8, pen); q.drawCircle(15.6f, 8, 2.7f, pen); q.drawLine(4, 16, 5.4f, 16, pen); q.drawLine(11.4f, 16, 20, 16, pen); q.drawCircle(8.4f, 16, 2.7f, pen); }
        }
    }
}

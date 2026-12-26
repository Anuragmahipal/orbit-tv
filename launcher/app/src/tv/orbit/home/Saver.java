package tv.orbit.home;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.service.dreams.DreamService;
import android.text.format.DateFormat;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** The screen saver: every place in turn, with the time standing in it, family photos on the right, and a new message from the phone above them. Any button wakes the TV, and so does a request from the phone. */
public final class Saver extends DreamService {
    private static final long STAY = 150_000, NEWS = 4 * 3600_000L; private static final int NOTE = 47, LOW = NOTE + NoteView.H + 20, MID = (720 - Frame.H) / 2;
    private final Handler h = new Handler(Looper.getMainLooper()); private final List<Scene> order = new ArrayList<>(); private int next; private boolean listening;
    private SharedPreferences prefs; private Sky sky; private Weather weather; private Sync sync; private TextView date, wx, place; private Home.WxIcon icon; private LinearLayout top; private Frame frame; private NoteView note; private boolean noted; private String said = ""; private Island island; private Playing playing;
    private final BroadcastReceiver onTime = new BroadcastReceiver() { @Override public void onReceive(Context x, Intent i) { tick(); } };
    private final Runnable turn = this::turn;

    @Override public void onAttachedToWindow() {
        super.onAttachedToWindow(); setInteractive(false); setFullscreen(true);
        U.s = getResources().getDisplayMetrics().widthPixels / 1280f; prefs = getSharedPreferences("orbit", 0);
        FrameLayout root = new FrameLayout(this); root.setBackgroundColor(Color.BLACK); sky = new Sky(this); sky.always = true; root.addView(sky, new FrameLayout.LayoutParams(-1, -1));
        View shade = new View(this); shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0x4D000000, 0, 0, 0x59000000})); root.addView(shade, new FrameLayout.LayoutParams(-1, -1));
        top = new LinearLayout(this); top.setGravity(Gravity.CENTER_VERTICAL); top.setAlpha(0); date = label(25, 600, Color.WHITE); wx = label(25, 500, 0xE0FFFFFF); icon = new Home.WxIcon(this);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(U.px(26), U.px(26)); ip.leftMargin = U.px(16); ip.rightMargin = U.px(8); top.addView(date); top.addView(icon, ip); top.addView(wx);
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-2, U.px(60)); p.leftMargin = U.px(64); p.topMargin = U.px(38); root.addView(top, p);
        place = label(22, 500, 0xD9FFFFFF); place.setAlpha(0); FrameLayout.LayoutParams q = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.START); q.leftMargin = U.px(64); q.bottomMargin = U.px(44); root.addView(place, q);
        frame = new Frame(this); FrameLayout.LayoutParams f = new FrameLayout.LayoutParams(U.px(Frame.W), U.px(Frame.H)); f.leftMargin = U.px(NoteView.RIGHT - Frame.W); f.topMargin = U.px(MID); root.addView(frame, f);
        note = new NoteView(this, NOTE); note.setAlpha(0); root.addView(note); sky.onBlur = note.glass::set; noted = false; said = "";
        island = new Island(this, false, 72); island.room(Island.WIDE); FrameLayout.LayoutParams l = new FrameLayout.LayoutParams(U.px(Island.WIDE), U.px(72), Gravity.BOTTOM | Gravity.START); l.leftMargin = U.px(64); l.bottomMargin = U.px(47); root.addView(island, l);
        playing = new Playing(this, n -> { island.set(n); place.setVisibility(n == null ? View.VISIBLE : View.INVISIBLE); }); sky.onBeat = island::step;
        setContentView(root);
        weather = new Weather(prefs, () -> { sky.rain(weather.falling()); tick(); }); sync = new Sync(this, prefs, o -> { heard(o); asked(o); });

        // Start where the home screen is, then visit the rest in a new order every time.
        String own = prefs.getString("scene", ""); Scene first = own.isEmpty() ? Scene.now(Calendar.getInstance().get(Calendar.HOUR_OF_DAY), -1) : Scene.of(own);
        order.clear(); order.addAll(Arrays.asList(Scene.ALL)); order.remove(first); Collections.shuffle(order); order.add(0, first); next = 0;
    }

    private TextView label(float size, int weight, int color) {
        TextView t = new TextView(this); t.setTypeface(U.face(this, weight)); t.setTextSize(0, U.px(size)); t.setTextColor(color); t.setIncludeFontPadding(false); t.setSingleLine(); t.setShadowLayer(U.s * 10, 0, U.s, 0x80000000); return t;
    }

    @Override public void onDreamingStarted() {
        super.onDreamingStarted(); IntentFilter f = new IntentFilter(Intent.ACTION_TIME_TICK); f.addAction(Intent.ACTION_TIME_CHANGED); f.addAction(Intent.ACTION_TIMEZONE_CHANGED); registerReceiver(onTime, f); listening = true;
        tick(); sky.run(true); sync.start(); turn(); frame.run(true); playing.start(); top.animate().alpha(1).setStartDelay(900).setDuration(1400).start();
    }
    @Override public void onDreamingStopped() { super.onDreamingStopped(); stop(); }
    @Override public void onDetachedFromWindow() { super.onDetachedFromWindow(); stop(); }
    private void stop() { h.removeCallbacksAndMessages(null); if (sky != null) sky.run(false); if (frame != null) frame.run(false); if (playing != null) playing.stop(); if (sync != null) sync.stop(); if (listening) { listening = false; unregisterReceiver(onTime); } }

    /** On to the next place. The words at the top move a little each time, so nothing sits on the same pixels all night. */
    private void turn() {
        Scene s = order.get(next); next = (next + 1) % order.size(); sky.show(s, 2600);
        place.animate().alpha(0).setStartDelay(0).setDuration(500).withEndAction(() -> { place.setText(s.name.startsWith("Space: ") ? Character.toUpperCase(s.name.charAt(7)) + s.name.substring(8) : s.name); place.animate().alpha(1).setStartDelay(1400).setDuration(1400).withEndAction(null).start(); }).start();
        top.animate().translationY(U.px((float) Math.random() * 8 - 4)).setDuration(2600).start(); h.removeCallbacks(turn); h.postDelayed(turn, STAY);
    }

    /** A message is shown while it is news. Then the photo gets the space back. */
    private void heard(org.json.JSONObject o) {
        org.json.JSONObject all = o.optJSONObject("notes"), n = all == null ? null : all.optJSONObject("n" + Math.max(0, Math.min(2, o.optInt("pin")))); long at = Note.since(prefs, n); Note m = Note.parse(n); String now = prefs.getString("said", "");
        boolean show = (m.hasText() || m.hasArt()) && System.currentTimeMillis() - at < NEWS; if (show && !now.equals(said)) { said = now; note.set(m, !noted); } if (show != noted) place(show);
    }
    private void place(boolean show) {
        noted = show; frame.animate().translationY(show ? U.px(LOW - MID) : 0).setStartDelay(0).setDuration(1100).setInterpolator(U.OUT).start();
        note.setTranslationY(show ? -U.px(24) : 0); note.animate().alpha(show ? 1 : 0).translationY(0).setStartDelay(show ? 350 : 0).setDuration(900).setInterpolator(U.OUT).start();
    }

    private void tick() {
        if (noted && System.currentTimeMillis() - prefs.getLong("saidAt", 0) >= NEWS) place(false); Date now = new Date(); weather.refresh(); sky.time((DateFormat.is24HourFormat(this) ? DateFormat.format("H:mm", now) : DateFormat.format("h:mm", now)).toString());
        date.setText(DateFormat.format(DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEEdMMMM"), now)); String w = weather.text(); int v = w.isEmpty() ? View.GONE : View.VISIBLE; wx.setText(w); wx.setVisibility(v); icon.setVisibility(v); icon.set(weather);
    }

    /** Someone asked for something: go to the home screen, which then answers it. */
    private void asked(org.json.JSONObject o) {
        org.json.JSONObject a = o.optJSONObject("ask"); if (a == null) return; long at = a.optLong("at");
        if (at <= prefs.getLong("asked", 0) || Math.abs(System.currentTimeMillis() - at) > 110_000) return;
        sync.stop(); try { startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setClass(this, Home.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (RuntimeException ignored) {} wakeUp();
    }
}

package tv.orbit.home;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.Iterator;
import org.json.JSONException;
import org.json.JSONObject;

/** Keeps the notes in step with the phone page over one open connection, only while the home screen or the screen saver is showing. */
final class Sync {
    interface Listener { void changed(JSONObject orbit); }
    private final String key, db; // from orbit.json; empty means no phone page
    private final SharedPreferences prefs; private final Listener listener; private final Handler h = new Handler(Looper.getMainLooper());
    private volatile int run; private volatile HttpURLConnection live; private String token; private long tokenEnds;

    Sync(Context c, SharedPreferences p, Listener l) { prefs = p; listener = l; JSONObject f = Config.of(c).optJSONObject("firebase"); key = f == null ? "" : f.optString("apiKey"); String d = f == null ? "" : f.optString("databaseURL"); db = d.isEmpty() || key.isEmpty() ? "" : d.replaceAll("/+$", "") + "/orbit"; }

    void start() { if (db.isEmpty()) return; int me = ++run; new Thread(() -> loop(me), "notes").start(); }
    void stop() { run++; HttpURLConnection c = live; live = null; if (c != null) new Thread(c::disconnect).start(); }

    private void loop(int me) {
        long wait = 2000;
        while (me == run) {
            long t = System.currentTimeMillis();
            try { listen(me); } catch (Exception ignored) {}
            if (System.currentTimeMillis() - t > 60_000) wait = 2000;
            try { Thread.sleep(wait); } catch (InterruptedException e) { return; }
            wait = Math.min(wait * 2, 120_000);
        }
    }

    private synchronized String token() throws IOException, JSONException {
        if (token != null && System.currentTimeMillis() < tokenEnds) return token;
        String r = prefs.getString("refresh", null); JSONObject o;
        if (r == null) {
            o = new JSONObject(send("https://identitytoolkit.googleapis.com/v1/accounts:signUp?key=" + key, "POST", "application/json", "{\"returnSecureToken\":true}"));
            prefs.edit().putString("refresh", o.getString("refreshToken")).putString("uid", o.getString("localId")).apply(); token = o.getString("idToken");
        } else {
            o = new JSONObject(send("https://securetoken.googleapis.com/v1/token?key=" + key, "POST", "application/x-www-form-urlencoded", "grant_type=refresh_token&refresh_token=" + URLEncoder.encode(r, "UTF-8")));
            token = o.getString("id_token");
        }
        tokenEnds = System.currentTimeMillis() + 50 * 60_000; return token;
    }

    private static String send(String url, String method, String type, String body) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        try {
            c.setConnectTimeout(10_000); c.setReadTimeout(15_000); c.setRequestMethod(method); c.setDoOutput(true); c.setRequestProperty("Content-Type", type);
            try (OutputStream o = c.getOutputStream()) { o.write(body.getBytes("UTF-8")); }
            StringBuilder s = new StringBuilder(); try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"))) { String l; while ((l = r.readLine()) != null) s.append(l); }
            return s.toString();
        } finally { c.disconnect(); }
    }

    private void listen(int me) throws IOException, JSONException {
        HttpURLConnection c = (HttpURLConnection) new URL(db + ".json?auth=" + token()).openConnection(); live = c;
        try {
            if (me != run) return;
            c.setConnectTimeout(10_000); c.setReadTimeout(75_000); c.setRequestProperty("Accept", "text/event-stream");
            if (c.getResponseCode() == 401) { token = null; return; }
            JSONObject all = new JSONObject(); String event = "", l;
            try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"))) {
                while (me == run && (l = r.readLine()) != null) {
                    if (l.startsWith("event:")) { event = l.substring(6).trim(); if (event.equals("auth_revoked")) { token = null; return; } if (event.equals("cancel")) return; }
                    else if (l.startsWith("data:") && (event.equals("put") || event.equals("patch"))) {
                        JSONObject d = new JSONObject(l.substring(5)); String p = d.getString("path"); Object v = d.opt("data");
                        if (event.equals("patch") && v instanceof JSONObject) { JSONObject q = (JSONObject) v; for (Iterator<String> k = q.keys(); k.hasNext(); ) { String n = k.next(); all = put(all, p + "/" + n, q.opt(n)); } } else all = put(all, p, v);
                        String copy = all.toString(); h.post(() -> { if (me != run) return; try { listener.changed(new JSONObject(copy)); } catch (JSONException ignored) {} });
                    }
                }
            }
        } finally { c.disconnect(); }
    }

    private static JSONObject put(JSONObject all, String path, Object v) throws JSONException {
        JSONObject at = all; String last = null;
        for (String k : path.split("/")) { if (k.isEmpty()) continue; if (last != null) { JSONObject n = at.optJSONObject(last); if (n == null) at.put(last, n = new JSONObject()); at = n; } last = k; }
        if (last == null) return v instanceof JSONObject ? (JSONObject) v : new JSONObject();
        if (v == null || v == JSONObject.NULL) at.remove(last); else at.put(last, v);
        return all;
    }

    /** What the TV did with a request, for the phone that sent it. */
    void answer(long at, String say) {
        if (db.isEmpty()) return;
        new Thread(() -> { try { send(db + "/answer.json?auth=" + token(), "PUT", "application/json", new JSONObject().put("at", at).put("say", say).toString()); } catch (Exception ignored) {} }).start();
    }

    /** The TV chose another note, so the phone opens the same one. */
    void pin(int i) { if (db.isEmpty()) return; new Thread(() -> { try { send(db + "/pin.json?auth=" + token(), "PUT", "application/json", String.valueOf(i)); } catch (Exception ignored) {} }).start(); }
}

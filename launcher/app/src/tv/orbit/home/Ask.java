package tv.orbit.home;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.provider.Settings;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Turns a request from the phone into something this TV can do. Gemini only ever sees the request and the app names. */
final class Ask {
    static final class Reply { String action = "answer", say = "", app = "", query = ""; JSONArray picks = new JSONArray(); }
    /** The cheapest current model: these are small jobs. The older one only steps in when it is busy. */
    private static final String AT = "https://generativelanguage.googleapis.com/v1beta/models/", LITE = "gemini-3.5-flash-lite", SPARE = "gemini-3.1-flash-lite";
    /** Apps whose search can be opened from outside, each tried on this TV. */
    private static final Map<String, String> SEARCH = new LinkedHashMap<>();
    static {
        SEARCH.put("com.google.android.youtube.tv", "https://www.youtube.com/results?search_query=");
        SEARCH.put("com.amazon.amazonvideo.livingroom", "https://app.primevideo.com/search?phrase=");
        SEARCH.put("com.spotify.tv.android", "spotify:search:");
        SEARCH.put("com.android.vending", "market://search?q=");
    }
    private static final String RULES = "You are the voice of a home TV. Someone typed or spoke a request on their phone. Choose one action.\n"
            + "open: they want an app. Set app.\n"
            + "search: they want to watch or hear something specific, or a kind of thing right now. Set app and query (short, the words to type in that app's search box). Only apps marked (search) can do this. If they name another app, use open with that app and tell them in say what to look for. Music goes to Spotify, films and series to Prime Video, everything else to YouTube, unless they name an app or that app is missing. To install an app, search Google Play Store.\n"
            + "suggest: they ask what to watch or hear, or want ideas. Give exactly 3 picks. Each pick has a title, a why of at most 9 words, an app marked (search) and a query that finds it there. This is a shared family TV: unless they ask otherwise, pick things a whole family can watch, and mix the apps.\n"
            + "answer: a question, a chat, or something this TV cannot do (volume, power, pausing, pressing buttons inside apps). Say so plainly.\n"
            + "say: always filled in, one or two short plain sentences in the language they used, no markdown. A search only shows results, it does not start playing, so never say playing. Only name films, series and songs you are sure exist. You do not know what each service has today, so never promise a title is there.\n"
            + "Apps on this TV, use these exact names without the bracket:\n";

    private Ask() {}

    /** The key comes from the computer (am start ... --es gemini KEY), stays in Orbit's private storage, and is only taken while debugging is on. */
    static void takeKey(Context c, SharedPreferences prefs, Intent i) {
        String k = i.getStringExtra("gemini"); if (k == null) return; i.removeExtra("gemini");
        if (Settings.Global.getInt(c.getContentResolver(), Settings.Global.ADB_ENABLED, 0) == 1 && k.trim().matches("[A-Za-z0-9_.\\-]{30,200}")) prefs.edit().putString("gemini", k.trim()).apply();
    }

    static Intent search(String pkg, String query) {
        String u = SEARCH.get(pkg); return u == null || query.isEmpty() ? null : new Intent(Intent.ACTION_VIEW, Uri.parse(u + Uri.encode(query))).setPackage(pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    }

    static App find(List<App> apps, String label) { for (App a : apps) if (a.label.equalsIgnoreCase(label)) return a; return null; }

    /** Runs off the main thread. Always comes back with something to say. */
    static Reply run(String key, String question, List<App> apps) {
        Reply r = new Reply(); if (key.isEmpty()) { r.say = "Ask has no Gemini key yet."; return r; }
        try {
            int code = call(LITE, key, question, apps, 20_000, r);
            for (int go = 0; go < 2 && code >= 500; go++) { Thread.sleep(1000 + go * 1500); code = call(LITE, key, question, apps, 20_000, r); }
            if (code >= 500 || code == 429) code = call(SPARE, key, question, apps, 8_000, r);
            if (code == 200) return r;
            r.say = code == 429 ? "Gemini's free limit is used up for now. Try again in a minute, or tomorrow." : code == 400 || code == 401 || code == 403 ? "Gemini did not accept the key." : "Gemini is busy. Try again in a moment."; return r;
        } catch (JSONException e) { r = new Reply(); r.say = "I didn't understand that. Try saying it another way."; }
        catch (Exception e) { r = new Reply(); r.say = "The TV could not reach Gemini. Check the internet."; }
        return r;
    }

    private static int call(String model, String key, String question, List<App> apps, int patience, Reply r) throws IOException, JSONException {
        HttpURLConnection c = (HttpURLConnection) new URL(AT + model + ":generateContent").openConnection(); long t = System.currentTimeMillis(); int code = 0;
        try {
            c.setConnectTimeout(Math.min(patience, 10_000)); c.setReadTimeout(patience); c.setDoOutput(true); c.setRequestProperty("Content-Type", "application/json"); c.setRequestProperty("x-goog-api-key", key);
            try (OutputStream o = c.getOutputStream()) { o.write(body(question, apps).getBytes("UTF-8")); }
            code = c.getResponseCode(); if (code == 200) read(new JSONObject(text(c.getInputStream())), r); return code;
        } finally { c.disconnect(); android.util.Log.i("OrbitAsk", model + " " + code + " in " + (System.currentTimeMillis() - t) + " ms"); }
    }

    private static void read(JSONObject d, Reply r) throws JSONException {
        JSONObject o = new JSONObject(d.getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text"));
        r.action = o.optString("action", "answer"); r.app = o.optString("app"); r.query = cut(o.optString("query"), 100); r.say = cut(o.optString("say"), 400); JSONArray p = o.optJSONArray("picks"); if (p != null) r.picks = p;
    }

    static String cut(String s, int n) { s = s.trim(); return s.length() > n ? s.substring(0, n) : s; }

    private static String body(String question, List<App> apps) throws JSONException {
        StringBuilder l = new StringBuilder(RULES); JSONArray all = new JSONArray(), can = new JSONArray();
        for (App a : apps) { boolean s = SEARCH.containsKey(a.pkg); l.append(a.label).append(s ? " (search)\n" : "\n"); all.put(a.label); if (s) can.put(a.label); }
        JSONObject pick = object(new JSONObject().put("title", string()).put("why", string()).put("app", string().put("enum", can)).put("query", string()), "title", "why", "app", "query");
        JSONObject shape = object(new JSONObject().put("action", string().put("enum", new JSONArray().put("open").put("search").put("suggest").put("answer"))).put("app", string().put("enum", all)).put("query", string()).put("say", string())
                .put("picks", new JSONObject().put("type", "ARRAY").put("maxItems", 3).put("items", pick)), "action", "say");
        return new JSONObject().put("systemInstruction", words(l.toString())).put("contents", new JSONArray().put(words(question).put("role", "user")))
                .put("generationConfig", new JSONObject().put("responseMimeType", "application/json").put("responseSchema", shape).put("maxOutputTokens", 1200)).toString();
    }
    private static JSONObject string() throws JSONException { return new JSONObject().put("type", "STRING"); }
    private static JSONObject object(JSONObject p, String... need) throws JSONException { JSONArray n = new JSONArray(); for (String s : need) n.put(s); return new JSONObject().put("type", "OBJECT").put("properties", p).put("required", n); }
    private static JSONObject words(String t) throws JSONException { return new JSONObject().put("parts", new JSONArray().put(new JSONObject().put("text", t))); }
    private static String text(InputStream in) throws IOException { ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[8192]; int k; while ((k = in.read(b)) > 0) o.write(b, 0, k); return o.toString("UTF-8"); }
}

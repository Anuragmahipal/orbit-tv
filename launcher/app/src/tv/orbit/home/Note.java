package tv.orbit.home;

import android.graphics.Color;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

/** One note: words, a doodle, or both. Doodle points live on a 400 x 300 sheet. */
final class Note {
    static final class Stroke {
        int color; float width; float[] p;
    }

    String text = "";
    final List<Stroke> strokes = new ArrayList<>();

    boolean hasText() { return !text.trim().isEmpty(); }
    boolean hasArt() { return !strokes.isEmpty(); }

    static Note parse(JSONObject o) {
        Note n = new Note();
        if (o == null) return n;
        n.text = o.optString("t", "");
        if (n.text.length() > 500) n.text = n.text.substring(0, 500);
        JSONArray s = o.optJSONArray("s");
        if (s == null) try { s = new JSONArray(o.optString("s", "[]")); } catch (JSONException e) { s = null; } // the phone sends strokes as text
        for (int i = 0; s != null && i < s.length() && i < 600; i++) {
            JSONArray k = s.optJSONArray(i);
            JSONArray q = k == null ? null : k.optJSONArray(2);
            if (q == null || q.length() < 2) continue;
            Stroke st = new Stroke();
            try { st.color = Color.parseColor(k.optString(0)); } catch (RuntimeException e) { st.color = Color.WHITE; }
            st.width = Math.max(2, Math.min(30, (float) k.optDouble(1, 6)));
            st.p = new float[q.length() / 2 * 2];
            for (int j = 0; j < st.p.length; j++) st.p[j] = Math.max(0, Math.min(400, (float) q.optDouble(j, 0)));
            n.strokes.add(st);
        }
        return n;
    }

    /** Remembers when the message on the TV last changed, so the screen saver can show it while it is news. */
    static long since(android.content.SharedPreferences p, JSONObject note) {
        String now = note == null ? "" : note.optString("t") + "|" + note.optString("s"); if (!now.equals(p.getString("said", null))) p.edit().putString("said", now).putLong("saidAt", System.currentTimeMillis()).apply();
        return p.getLong("saidAt", 0);
    }

    static Note[] parseAll(String json) throws JSONException {
        JSONArray a = new JSONObject(json).getJSONArray("notes");
        Note[] r = new Note[3];
        for (int i = 0; i < 3; i++) r[i] = parse(a.optJSONObject(i));
        return r;
    }
}

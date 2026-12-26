package tv.orbit.home;

import android.content.Context;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import org.json.JSONObject;

/** What belongs to one home: assets/orbit.json, made from orbit.example.json. Everything in it is optional. */
final class Config {
    private static JSONObject all;
    static JSONObject of(Context c) {
        if (all != null) return all;
        try (InputStream in = c.getAssets().open("orbit.json")) { ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[4096]; int k; while ((k = in.read(b)) > 0) o.write(b, 0, k); all = new JSONObject(o.toString("UTF-8")); } catch (Exception e) { all = new JSONObject(); }
        return all;
    }
    private Config() {}
}

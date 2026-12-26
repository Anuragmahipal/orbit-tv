package tv.orbit.home;

import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import org.json.JSONObject;

/** Weather from Open-Meteo: free, no account. Nothing is sent until a place has been chosen. */
final class Weather {
    int code = -1, temp; boolean day = true; private long at; private boolean busy;
    private final SharedPreferences prefs; private final Runnable changed; private final Handler h = new Handler(Looper.getMainLooper());
    Weather(SharedPreferences p, Runnable r) { prefs = p; changed = r; }

    void place(String latLon) { prefs.edit().putString("place", latLon).apply(); at = 0; refresh(); }

    void refresh() {
        String[] p = prefs.getString("place", "").split(",");
        if (busy || p.length != 2 || at != 0 && System.currentTimeMillis() - at < 30 * 60_000) return;
        busy = true;
        new Thread(() -> {
            JSONObject c = null;
            try {
                HttpURLConnection u = (HttpURLConnection) new URL("https://api.open-meteo.com/v1/forecast?latitude=" + Float.parseFloat(p[0]) + "&longitude=" + Float.parseFloat(p[1]) + "&current=temperature_2m,weather_code,is_day").openConnection();
                u.setConnectTimeout(8000); u.setReadTimeout(8000);
                try (InputStream in = u.getInputStream()) { ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[4096]; int k; while ((k = in.read(b)) > 0) o.write(b, 0, k); c = new JSONObject(o.toString("UTF-8")).getJSONObject("current"); }
                finally { u.disconnect(); }
            } catch (Exception ignored) {}
            JSONObject r = c;
            h.post(() -> { busy = false; if (r == null) return; at = System.currentTimeMillis(); temp = (int) Math.round(r.optDouble("temperature_2m")); code = r.optInt("weather_code"); day = r.optInt("is_day", 1) == 1; changed.run(); });
        }).start();
    }

    String text() {
        if (code < 0) return "";
        return temp + "° " + (code == 0 ? "Clear" : code <= 2 ? "Partly cloudy" : code == 3 ? "Cloudy" : code <= 48 ? "Foggy" : code <= 57 ? "Drizzle" : code <= 67 ? "Rain" : code <= 77 ? "Snow" : code <= 82 ? "Showers" : code <= 86 ? "Snow showers" : "Thunderstorm");
    }
    /** 0 dry, 1 rain, 2 snow. */
    int falling() { return code < 51 ? 0 : code >= 71 && code <= 77 || code == 85 || code == 86 ? 2 : 1; }
}

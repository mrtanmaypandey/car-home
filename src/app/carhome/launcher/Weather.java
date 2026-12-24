package app.carhome.launcher;

import android.content.Context;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Air quality and weather from Open-Meteo, which is free and needs no account. Only a rough position is sent, to about 1 km. */
final class Weather {
    int aqi;
    /** India has its own air quality scale; everywhere else uses the US one. */
    boolean india;
    double temp;
    Logic.Sky sky;
    long at;
    /** The next hours: time, icon, temperature, note. */
    String[][] hours = {};

    static Weather saved(Context c) {
        try { return parse(new JSONObject(Store.prefs(c).getString("weather", ""))); } catch (JSONException | RuntimeException e) { return null; }
    }

    /** Never call on the main thread. Null when offline. */
    static Weather fetch(Context c, double lat, double lon) {
        String at = String.format(Locale.ROOT, "latitude=%.2f&longitude=%.2f", lat, lon) + "&timezone=auto";
        try {
            JSONObject both = new JSONObject();
            both.put("sky", new JSONObject(get("https://api.open-meteo.com/v1/forecast?" + at
                + "&current=temperature_2m,weather_code,visibility,wind_gusts_10m,is_day&minutely_15=precipitation,weather_code&forecast_minutely_15=12"
                + "&hourly=temperature_2m,weather_code,visibility,precipitation_probability&forecast_hours=7")));
            try {
                both.put("air", new JSONObject(get("https://air-quality-api.open-meteo.com/v1/air-quality?" + at + "&current=us_aqi&hourly=pm2_5,pm10&past_hours=24&forecast_hours=1")));
            } catch (IOException e) { /* Weather is still worth showing. */ }
            both.put("at", Store.now());
            Weather w = parse(both);
            Store.prefs(c).edit().putString("weather", both.toString()).apply();
            return w;
        } catch (IOException | JSONException | RuntimeException e) {
            return null;
        }
    }

    private static String get(String url) throws IOException {
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
        h.setConnectTimeout(10000);
        h.setReadTimeout(10000);
        try (InputStream in = h.getInputStream()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] b = new byte[8192];
            for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n);
            return out.toString("UTF-8");
        } finally {
            h.disconnect();
        }
    }

    private static Weather parse(JSONObject both) throws JSONException {
        Weather w = new Weather();
        JSONObject f = both.getJSONObject("sky"), now = f.getJSONObject("current"), quarter = f.getJSONObject("minutely_15"), hour = f.getJSONObject("hourly");
        w.at = both.getLong("at");
        w.temp = now.getDouble("temperature_2m");
        // The list starts on the hour; keep from the quarter that is ending now.
        JSONArray times = quarter.getJSONArray("time");
        int from = 0;
        while (from < times.length() - 1 && times.getString(from).compareTo(now.getString("time")) < 0) from++;
        double[] rain = tail(quarter.getJSONArray("precipitation"), from, 0);
        double[] raw = tail(quarter.getJSONArray("weather_code"), from, 0);
        int[] codes = new int[raw.length];
        for (int i = 0; i < raw.length; i++) codes[i] = (int) raw[i];
        w.sky = Logic.sky(w.temp, now.optInt("weather_code"), now.optDouble("visibility"), now.optDouble("wind_gusts_10m", 0), now.optInt("is_day", 1) == 1, rain, codes);
        String zone = f.optString("timezone", "UTC");
        w.india = zone.equals("Asia/Kolkata") || zone.equals("Asia/Calcutta");
        JSONObject air = both.optJSONObject("air");
        if (air != null && !w.india) {
            w.aqi = (int) Math.round(air.getJSONObject("current").optDouble("us_aqi", 0));
        } else if (air != null) {
            JSONObject h = air.getJSONObject("hourly");
            w.aqi = Logic.aqi(tail(h.getJSONArray("pm2_5"), Math.max(0, h.getJSONArray("pm2_5").length() - 24), Double.NaN),
                tail(h.getJSONArray("pm10"), Math.max(0, h.getJSONArray("pm10").length() - 24), Double.NaN));
        }
        JSONArray t = hour.getJSONArray("time");
        int n = Math.min(6, t.length() - 1);
        w.hours = new String[Math.max(0, n)][];
        for (int i = 0; i < n; i++) {
            int k = i + 1, h = Integer.parseInt(t.getString(k).substring(11, 13)), code = hour.getJSONArray("weather_code").optInt(k);
            double see = hour.getJSONArray("visibility").optDouble(k);
            int chance = hour.getJSONArray("precipitation_probability").optInt(k);
            boolean fog = see < 500;
            w.hours[i] = new String[] {Logic.hour(h), fog ? "fog" : Logic.icon(code, Logic.isDay(LocalDateTime.parse(t.getString(k)).atZone(ZoneOffset.ofTotalSeconds(f.optInt("utc_offset_seconds"))).toInstant().toEpochMilli(), f.getDouble("latitude"), f.getDouble("longitude"))),
                Logic.deg(hour.getJSONArray("temperature_2m").optDouble(k, w.temp)), fog ? "Fog" : chance >= 20 ? (Logic.icon(code, true).equals("snow") ? "Snow " : "Rain ") + chance + "%" : Logic.word(code)};
        }
        return w;
    }

    private static double[] tail(JSONArray a, int from, double missing) {
        double[] out = new double[a.length() - from];
        for (int i = 0; i < out.length; i++) out[i] = a.isNull(from + i) ? missing : a.optDouble(from + i, missing);
        return out;
    }
}

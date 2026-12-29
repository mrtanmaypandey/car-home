package app.carhome.launcher;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigInteger;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The rules behind the home screen. Plain Java with no Android in it, so test/LogicTest.java can check it on a computer. */
final class Logic {
    private Logic() {}

    /** Java's own versions of these two need Android 7. */
    interface To<T> { void accept(T t); }
    interface From<T> { T get(); }

    /** A local time such as 2026-12-31T18:00, that many seconds ahead of UTC. */
    static long time(String local, int ahead) {
        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.ROOT);
        f.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
        try { return f.parse(local).getTime() - ahead * 1000L; } catch (java.text.ParseException e) { throw new IllegalArgumentException(e); }
    }

    // ---- Air quality, on India's scale (CPCB breakpoints, 24 hour averages in µg/m³) ----
    private static final double[][] PM25 = {{30, 50}, {60, 100}, {90, 200}, {120, 300}, {250, 400}, {380, 500}};
    private static final double[][] PM10 = {{50, 50}, {100, 100}, {250, 200}, {350, 300}, {430, 400}, {510, 500}};
    static final int[] AQI_TOP = {50, 100, 200, 300, 400, 500};
    static final String[] AQI_WORD = {"good", "satisfactory", "moderate", "poor", "very poor", "severe"};
    static final int[] AQI_COLOUR = {0xFF4FA84B, 0xFF9CC24A, 0xFFE8CF2E, 0xFFEE9330, 0xFFE2392F, 0xFFA01C4C};

    private static double sub(double v, double[][] table) {
        double lo = 0, index = 0;
        for (double[] step : table) {
            if (v <= step[0]) return index + (v - lo) * (step[1] - index) / (step[0] - lo);
            lo = step[0];
            index = step[1];
        }
        return 500;
    }

    /** 0 means not known: India's rule asks for at least 16 of the 24 hours. */
    static int aqi(double[] pm25, double[] pm10) {
        double a = average(pm25), b = average(pm10);
        if (Double.isNaN(a) && Double.isNaN(b)) return 0;
        double worst = Math.max(Double.isNaN(a) ? 0 : sub(a, PM25), Double.isNaN(b) ? 0 : sub(b, PM10));
        return (int) Math.max(1, Math.round(worst));
    }

    private static double average(double[] hours) {
        double sum = 0;
        int n = 0;
        for (double h : hours) if (!Double.isNaN(h) && h >= 0) { sum += h; n++; }
        return n < 16 ? Double.NaN : sum / n;
    }

    /** The US scale, used outside India. */
    static final int[] US_TOP = {50, 100, 150, 200, 300, 500};
    static final String[] US_WORD = {"good", "moderate", "poor", "unhealthy", "very bad", "hazardous"};

    static int band(int aqi, int[] top) {
        for (int i = 0; i < top.length; i++) if (aqi <= top[i]) return i;
        return top.length - 1;
    }

    // ---- Units ----
    static final int METRIC = 0, US = 1, UK = 2;
    static final String[] UNITS = {"km, km/h, °C", "Miles, mph, °F", "Miles, mph, °C"};
    static int units = METRIC;
    static boolean h24;

    static double dist(double km) { return units == METRIC ? km : km / 1.609344; }
    static String distUnit() { return units == METRIC ? "km" : "mi"; }
    static String speedUnit() { return units == METRIC ? "km/h" : "mph"; }
    static String deg(double celsius) { return Math.round(units == US ? celsius * 9 / 5 + 32 : celsius) + "°"; }
    // CNG is sold by the kilogram everywhere, so with kg only the distance follows the units.
    static double volume(double amount, boolean cng) { return cng ? amount : volume(amount); }
    static String volumeUnit(boolean cng) { return cng ? "kg" : volumeUnit(); }
    static double economy(double kmpl, boolean cng) { return cng ? dist(kmpl) : economy(kmpl); }
    static String economyUnit(boolean cng) { return !cng ? economyUnit() : units == METRIC ? "km per kg" : "miles per kg"; }
    static double volume(double litres) { return units == METRIC ? litres : litres / (units == US ? 3.785411784 : 4.54609); }
    static String volumeUnit() { return units == METRIC ? "L" : "gal"; }
    static double economy(double kmpl) { return units == METRIC ? kmpl : dist(kmpl) * (units == US ? 3.785411784 : 4.54609); }
    static String economyUnit() { return units == METRIC ? "km per litre" : "miles per gal"; }
    static String hour(int h) { return h24 ? String.format(Locale.ROOT, "%02d:00", h) : (h % 12 == 0 ? 12 : h % 12) + (h < 12 ? " AM" : " PM"); }

    // ---- The layout: seven panels that fill any screen ----
    static final int CAR = 0, MAP = 1, AIR = 2, ROWS = 3, MUSIC = 4, MUTE = 5, APPS = 6, SHEET = 7;

    /**
     * Drawn for 1280x660 (or 912x1046 upright) and then enlarged or reduced as a whole to the largest size that fits.
     * Whatever is left over is shared between the panels, so there are no bars at the sides.
     */
    static final class Grid {
        final boolean tall;
        /** Real pixels for each layout unit. */
        final float scale;
        /** x, y, width and height of each panel, in layout units. */
        final int[][] at = new int[8][];
        /** The same for a page that needs the whole screen. */
        final int[] whole;

        Grid(int width, int height) {
            float wide = Math.min(width / 1280f, height / 660f), up = Math.min(width / 912f, height / 1046f);
            tall = up > wide;
            scale = Math.max(.1f, tall ? up : wide);
            int w = Math.max(tall ? 912 : 1280, (int) (width / scale)), h = Math.max(tall ? 1046 : 660, (int) (height / scale)), g = 12, m = 16;
            whole = new int[] {m, m, w - 2 * m, h - 2 * m};
            int ex = w - (tall ? 912 : 1280), ey = h - (tall ? 1046 : 660);
            if (tall) {
                int l = 440 + ex / 2, r = w - 2 * m - g - l, x = m + l + g, more = Math.round(ey * .6f);
                int car = 628 + more, map = 250 + Math.round(more * .4f), air = 112 + Math.round(more * .2f);
                int y = m + car + g, rest = h - m - y, music = Math.round((rest - g) * .69f);
                at[CAR] = new int[] {m, m, l, car};
                at[MAP] = new int[] {x, m, r, map};
                at[AIR] = new int[] {x, m + map + g, r, air};
                at[ROWS] = new int[] {x, m + map + air + 2 * g, r, car - map - air - 2 * g};
                at[APPS] = new int[] {m, y, l, rest};
                at[MUSIC] = new int[] {x, y, r, music};
                at[MUTE] = new int[] {x, y + music + g, r, rest - music - g};
                at[SHEET] = new int[] {m, m, w - 2 * m, car};
            } else {
                int a = 440 + Math.round(ex * .34f), b = 428 + Math.round(ex * .36f), c = w - 2 * m - 2 * g - a - b;
                int h1 = 250 + Math.round(ey * .4f), h2 = 112 + Math.round(ey * .2f), h3 = h - 2 * m - 2 * g - h1 - h2;
                int x2 = m + a + g, x3 = x2 + b + g, y2 = m + h1 + g, y3 = y2 + h2 + g;
                at[CAR] = new int[] {m, m, a, h - 2 * m};
                at[MAP] = new int[] {x2, m, b, h1};
                at[AIR] = new int[] {x2, y2, b, h2};
                at[ROWS] = new int[] {x2, y3, b, h3};
                at[MUSIC] = new int[] {x3, m, c, h1};
                at[MUTE] = new int[] {x3, y2, c, h2};
                at[APPS] = new int[] {x3, y3, c, h3};
                at[SHEET] = new int[] {m, m, a + g + b, h - 2 * m};
            }
        }
    }

    // ---- Weather: an alert only when it matters, most dangerous first ----
    static final class Sky {
        /** Null when there is nothing to warn about. */
        String alert;
        String text;
        String icon;
    }

    /**
     * rain and codes are 15 minute steps: [0] is the 15 minutes up to now, [1] the next 15 minutes, up to [4].
     * Visibility in metres, NaN when unknown.
     */
    static Sky sky(double temp, int code, double visibility, double gust, boolean day, double[] rain, int[] codes) {
        Sky s = new Sky();
        String t = deg(temp);
        boolean cold = temp <= 1, snowing = code >= 71 && code <= 77 || code == 85 || code == 86;
        int storm = -1, wet = -1;
        for (int i = 0; i < codes.length && i <= 4 && storm < 0; i++) if (codes[i] >= 95) storm = i;
        if (code >= 95) storm = 0;
        for (int i = 1; i < rain.length && i <= 4 && wet < 0; i++) if (rain[i] >= 0.2) wet = i;
        boolean raining = rain.length > 0 && rain[0] >= 0.1;
        if (visibility < 500) {
            s.alert = visibility < 200 ? "Dense fog" : "Fog";
            s.text = "See " + Math.max(10, Math.round(visibility * (units == METRIC ? 1 : 1.0936) / 10) * 10) + (units == METRIC ? " m, " : " yd, ") + t;
            s.icon = "fog";
        } else if (storm >= 0) {
            s.alert = storm == 0 ? "Storm now" : "Storm soon";
            s.text = when(storm, "Drive slowly") + ", " + t;
            s.icon = "storm";
        } else if (code == 56 || code == 57 || code == 66 || code == 67) {
            s.alert = "Icy rain";
            s.text = "Slippery, " + t;
            s.icon = "snow";
        } else if (snowing) {
            s.alert = "Snow";
            s.text = "Now, " + t;
            s.icon = "snow";
        } else if (raining && cold) {
            s.alert = "Icy roads";
            s.text = "Slippery, " + t;
            s.icon = "snow";
        } else if (raining && rain[0] >= 1.9) {
            s.alert = "Heavy rain";
            s.text = "Now, " + t;
            s.icon = "rain";
        } else if (!raining && wet > 0) {
            s.alert = cold ? "Snow soon" : "Rain soon";
            s.text = when(wet, "") + ", " + t;
            s.icon = cold ? "snow" : "rain";
        } else if (gust >= 50) {
            s.alert = "Strong wind";
            s.text = Math.round(dist(gust)) + " " + speedUnit() + ", " + t;
            s.icon = "wind";
        } else if (temp >= 42) {
            s.alert = "Very hot";
            s.text = t + " outside";
            s.icon = "hot";
        } else {
            s.text = word(code);
            s.icon = icon(code, day);
        }
        return s;
    }

    private static String when(int step, String now) {
        return step == 0 ? now : step == 1 ? "In a few min" : "In " + (step - 1) * 15 + " min";
    }

    static String word(int c) {
        return c <= 1 ? "Clear" : c == 2 ? "Some cloud" : c == 3 ? "Cloudy" : c <= 48 ? "Misty" : c <= 57 ? "Drizzle"
            : c <= 67 ? "Rain" : c <= 77 ? "Snow" : c <= 82 ? "Rain" : c <= 86 ? "Snow" : "Storm";
    }

    static String icon(int c, boolean day) {
        return c <= 1 ? (day ? "sun" : "moon") : c <= 3 ? "cloud" : c <= 48 ? "fog" : c >= 95 ? "storm" : c >= 71 && c <= 77 || c == 85 || c == 86 ? "snow" : "rain";
    }

    // ---- Day or night, from the sun's height above the horizon ----
    static boolean isDay(long now, double lat, double lon) {
        double d = now / 86400000.0 - 10957.5; // Days since noon on 1 January 2000, UTC.
        double g = Math.toRadians(357.529 + 0.98560028 * d), q = 280.459 + 0.98564736 * d;
        double l = Math.toRadians(q + 1.915 * Math.sin(g) + 0.020 * Math.sin(2 * g)), e = Math.toRadians(23.439);
        double ra = Math.atan2(Math.cos(e) * Math.sin(l), Math.cos(l)), dec = Math.asin(Math.sin(e) * Math.sin(l));
        double hour = Math.toRadians((18.697374558 + 24.06570982441908 * d) % 24 * 15 + lon) - ra, la = Math.toRadians(lat);
        return Math.toDegrees(Math.asin(Math.sin(la) * Math.sin(dec) + Math.cos(la) * Math.cos(dec) * Math.cos(hour))) > -0.833;
    }

    // ---- Kilometres driven, remembered with their time so fuel used since any refuel can be worked out ----
    static final class DriveLog {
        private final List<long[]> times = new ArrayList<>();
        private final List<Double> totals = new ArrayList<>();
        double total;

        static DriveLog parse(String saved) {
            DriveLog l = new DriveLog();
            try {
                for (String part : saved.split(";")) {
                    if (part.isEmpty()) continue;
                    int i = part.indexOf(':');
                    if (i < 0) l.total = Double.parseDouble(part);
                    else l.mark(Long.parseLong(part.substring(0, i)), Double.parseDouble(part.substring(i + 1)));
                }
            } catch (NumberFormatException e) { /* Keep what was readable. */ }
            if (!l.totals.isEmpty()) l.total = Math.max(l.total, l.totals.get(l.totals.size() - 1));
            return l;
        }

        String save() {
            StringBuilder b = new StringBuilder(String.format(Locale.ROOT, "%.3f", total));
            for (int i = 0; i < times.size(); i++) b.append(String.format(Locale.ROOT, ";%d:%.3f", times.get(i)[0], totals.get(i)));
            return b.toString();
        }

        void add(long time, double km) {
            if (times.isEmpty()) mark(time, total);
            total += km;
            if (total - totals.get(totals.size() - 1) >= 2) mark(time, total);
        }

        /** A new time earlier than the last one means the clock moved back; the kilometres still count. */
        private void mark(long time, double at) {
            if (!times.isEmpty()) time = Math.max(time, times.get(times.size() - 1)[0]);
            times.add(new long[] {time});
            totals.add(at);
        }

        double since(long asOf) {
            if (times.isEmpty()) return 0;
            int i = times.size() - 1;
            while (i >= 0 && times.get(i)[0] > asOf) i--;
            if (i < 0) return total - totals.get(0);
            return total - totals.get(i);
        }

        /** Forgets the detail from before the last refuel, which is never needed again. */
        void forgetBefore(long asOf) {
            while (times.size() > 1 && (times.get(1)[0] <= asOf || times.size() > 3000)) { times.remove(0); totals.remove(0); }
        }

        int size() { return times.size(); }
    }

    // ---- Driving, or parked ----
    static final class Trip {
        static final int READY = 0, DRIVE = 1, PARKED = 2;
        int mode = READY;
        double km;
        private long started, still = -1, parked, last;
        private int fast;

        /** Times are milliseconds since the display started. kmh is below 0 when there is no satellite signal. Returns true on a change. */
        boolean update(long now, double kmh, double addKm) {
            int before = mode;
            last = now;
            fast = kmh > 8 ? fast + 1 : 0;
            if (fast >= 2 && mode != DRIVE) {
                // A long red light or jam is still the same trip.
                if (mode == READY || now - parked > 10 * 60000L) { km = 0; started = now; }
                mode = DRIVE;
            }
            km += addKm;
            if (mode == DRIVE) {
                if (kmh >= 3) still = -1;
                else if (still < 0) still = now;
                else if (now - still >= (kmh < 0 ? 120000 : 60000)) { mode = PARKED; parked = still; }
            }
            if (mode != DRIVE) still = -1;
            return mode != before;
        }

        long minutes() { return mode == READY ? 0 : Math.max(1, Math.round(((mode == DRIVE ? last : parked) - started) / 60000.0)); }
    }

    /** Some displays report positions without a speed. It then comes from the distance, if that is more than GPS drift and believable. */
    static double kmh(double seconds, double metres, boolean hasSpeed, double metresPerSecond, double accuracy) {
        if (hasSpeed) return metresPerSecond * 3.6;
        double v = seconds > 0 && seconds <= 5 && accuracy < 50 ? metres / seconds : 0;
        return v < 2 || v > 60 ? 0 : v * 3.6;
    }

    /** Kilometres between two position reports. Ignores the small drift GPS shows while standing still. */
    static double kmBetween(double seconds, double metres, boolean hasSpeed, double metresPerSecond, double accuracy) {
        if (seconds <= 0 || seconds > 1800) return 0;
        if (hasSpeed && seconds <= 5) return metresPerSecond < 0.8 ? 0 : metresPerSecond * seconds / 1000;
        if (seconds <= 5) return kmh(seconds, metres, false, 0, accuracy) * seconds / 3600;
        // After a gap such as an underpass, use the straight line, if it is believable.
        return accuracy < 50 && metres > 50 && metres / seconds < 45 ? metres / 1000 : 0;
    }

    // ---- Downloads ----
    /** Copies a file and fails unless it is exactly the one expected: its size, and its sum if there is one. Reports the percentage done. */
    static void copyExactly(InputStream in, OutputStream out, int size, String sha256, To<Integer> percent) throws IOException {
        MessageDigest d;
        try { d = MessageDigest.getInstance("SHA-256"); } catch (NoSuchAlgorithmException e) { throw new IOException(e); }
        byte[] b = new byte[65536];
        int all = 0, last = 0;
        for (int n; (n = in.read(b)) > 0; ) {
            all += n;
            if (all > size) break;
            d.update(b, 0, n);
            out.write(b, 0, n);
            int now = (int) (all * 100L / size);
            if (now != last) percent.accept(last = now);
        }
        if (all != size || sha256 != null && !String.format(Locale.ROOT, "%064x", new BigInteger(1, d.digest())).equals(sha256)) throw new IOException("Not the expected file");
    }

    /** "1.2.3" from an address that ends in /releases/tag/v1.2.3 */
    static String release(String address) throws IOException {
        String v = address.substring(address.lastIndexOf('/') + 1);
        if (!address.contains("/releases/tag/") || !v.matches("v\\d{1,6}(\\.\\d{1,6}){0,3}")) throw new IOException("No release");
        return v.substring(1);
    }

    /** The numbers a version starts with: "1.2" from "1.2-beta". "0" if there are none. */
    static String version(String name) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("^v?(\\d{1,9}(\\.\\d{1,9})*)").matcher(name == null ? "" : name);
        return m.find() ? m.group(1) : "0";
    }

    /** The name of the first file under that path on a page of GitHub's that one of the patterns fits, best pattern first. */
    static String file(String page, String path, String... patterns) throws IOException {
        for (String p : patterns) {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("/" + java.util.regex.Pattern.quote(path) + "(" + p + ")\"").matcher(page);
            if (m.find()) return m.group(1);
        }
        throw new IOException("No file for this display");
    }

    /** What LocalSend calls the first kind of processor this display supports. "none" fits no file. */
    static String processor(String[] abis) {
        for (String a : abis) {
            if (a.equals("arm64-v8a")) return "arm64v8";
            if (a.equals("armeabi-v7a")) return "arm32v7";
            if (a.equals("x86_64")) return "x64";
        }
        return "none";
    }

    /** Whether version a comes after version b, number by number: 1.10 is after 1.9, and 1.1 is the same as 1.1.0. */
    static boolean newer(String a, String b) {
        String[] x = a.split("\\."), y = b.split("\\.");
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int m = i < x.length ? Integer.parseInt(x[i]) : 0, n = i < y.length ? Integer.parseInt(y[i]) : 0;
            if (m != n) return m > n;
        }
        return false;
    }

    // ---- Fuel meter ----
    static final int DOTS = 84;

    /** Lit columns of dots for one of the five rows, giving the slanted edge of the design. */
    static int lit(double share, int row) {
        int steps = (int) Math.round(Math.max(0, Math.min(1, share)) * DOTS);
        if (steps == 0) return 0;
        long lean = Math.round((4 - row * 2) * Math.min(1, (DOTS - steps) / 8.0));
        return (int) Math.max(1, Math.min(DOTS, steps + lean));
    }

    // ---- Startup voice ----
    /** After every start, or only after ten minutes off. An unset clock says nothing about the gap, so it plays. */
    static boolean welcome(long now, long lastAlive, boolean every) { return every || lastAlive == 0 || now < lastAlive || now - lastAlive >= 10 * 60000L; }

    /** The same for a display that sleeps instead, from two readings of its total sleep. Under half a minute is a blink, not a start. */
    static boolean newDrive(long sleptBefore, long sleptNow, boolean every) { return sleptNow - sleptBefore >= (every ? 30000L : 10 * 60000L); }

    // ---- Words ----
    static String greeting(int hour) { return hour >= 4 && hour < 12 ? "Good morning" : hour >= 12 && hour < 17 ? "Good afternoon" : "Good evening"; }

    /** Both times already shifted to local time, so "yesterday" changes at midnight here. */
    static String ago(long now, long then) {
        long days = Math.floorDiv(now, 86400000L) - Math.floorDiv(then, 86400000L);
        return days < 0 ? "" : days == 0 ? "today" : days == 1 ? "yesterday" : days + " days ago";
    }

    static String expiry(long days) {
        return days < 0 ? "Expired " + -days + (days == -1 ? " day ago" : " days ago") : days == 0 ? "Expires today" : days == 1 ? "Expires tomorrow" : "Expires in " + days + " days";
    }

    static String timer(long ms) {
        long s = Math.max(0, ms / 1000);
        return s >= 3600 ? String.format(Locale.ROOT, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60) : String.format(Locale.ROOT, "%d:%02d", s / 60, s % 60);
    }

    /** Whole amounts. Lakh and crore grouping for rupees, thousands for the rest. */
    static String money(String sign, double v) {
        int step = sign.equals("₹") ? 2 : 3;
        String d = String.valueOf(Math.round(Math.abs(v)));
        StringBuilder out = new StringBuilder(d.length() > 3 ? d.substring(d.length() - 3) : d);
        for (int end = d.length() - 3; end > 0; end -= step) out.insert(0, d.substring(Math.max(0, end - step), end) + ",");
        return (v <= -0.5 ? "-" : "") + sign + out;
    }
}

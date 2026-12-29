package app.carhome.launcher;

import static org.junit.Assert.*;
import java.util.Arrays;
import org.junit.Test;

public class LogicTest {
    static double[] h(double v) { double[] a = new double[24]; Arrays.fill(a, v); return a; }
    static final double[] DRY = {0, 0, 0, 0, 0};
    static final int[] CALM = {0, 0, 0, 0, 0};
    static Logic.Sky sky(double t, int c, double vis, double gust, double[] r, int[] k) { return Logic.sky(t, c, vis, gust, true, r, k); }

    @Test public void aqiMatchesIndianBands() {
        assertEquals(50, Logic.aqi(h(30), h(20)));
        assertEquals(100, Logic.aqi(h(60), h(20)));
        assertEquals(300, Logic.aqi(h(120), h(20)));
        assertEquals(200, Logic.aqi(h(10), h(250)));
        assertEquals(412, Logic.aqi(h(266), h(289)), 1);   // Delhi, 24 December 2026
        assertEquals(500, Logic.aqi(h(900), h(900)));
        assertEquals("severe", Logic.AQI_WORD[Logic.band(412, Logic.AQI_TOP)]);
        assertEquals("satisfactory", Logic.AQI_WORD[Logic.band(100, Logic.AQI_TOP)]);
        assertEquals("moderate", Logic.AQI_WORD[Logic.band(101, Logic.AQI_TOP)]);
    }
    @Test public void aqiNeedsEnoughHours() {
        double[] few = h(Double.NaN); for (int i = 0; i < 15; i++) few[i] = 100;
        assertEquals(0, Logic.aqi(few, h(Double.NaN)));
        few[15] = 100; assertTrue(Logic.aqi(few, h(Double.NaN)) > 0);
        assertEquals(50, Logic.aqi(h(Double.NaN), h(50)));
    }
    @Test public void calmWeatherHasNoAlert() {
        Logic.Sky s = sky(24, 0, 5000, 16, DRY, CALM);
        assertNull(s.alert); assertEquals("Clear", s.text); assertEquals("sun", s.icon);
        assertEquals("moon", Logic.sky(12, 0, 5000, 5, false, DRY, CALM).icon);
        assertNull(sky(41.9, 0, 5000, 49, DRY, CALM).alert);
        assertNull(sky(20, 45, 900, 5, DRY, CALM).alert);
        assertNull("unknown visibility is not fog", sky(20, 0, Double.NaN, 5, DRY, CALM).alert);
        assertNull("light rain already falling is no news", sky(20, 61, 5000, 5, new double[] {0.5, 0.5, 0.5, 0, 0}, CALM).alert);
    }
    @Test public void alerts() {
        Logic.Sky f = sky(9, 45, 150, 5, DRY, CALM);
        assertEquals("Dense fog", f.alert); assertEquals("See 150 m, 9°", f.text);
        assertEquals("Fog", sky(9, 45, 200, 5, DRY, CALM).alert);
        assertEquals("Fog", sky(9, 45, 499, 5, DRY, CALM).alert);
        Logic.Sky r = sky(24, 3, 5000, 5, new double[] {0, 0, 0, 0.4, 1}, CALM);
        assertEquals("Rain soon", r.alert); assertEquals("In 30 min, 24°", r.text);
        assertEquals("Heavy rain", sky(24, 65, 5000, 5, new double[] {3, 3, 3, 3, 3}, CALM).alert);
        assertEquals("Storm soon", sky(27, 3, 5000, 5, new double[] {0, 0, 1, 1, 1}, new int[] {3, 3, 95, 95, 95}).alert);
        assertEquals("Storm now", sky(27, 96, 5000, 90, DRY, CALM).alert);
        assertEquals("Strong wind", sky(45, 0, 5000, 50, DRY, CALM).alert);
        assertEquals("Very hot", sky(42, 0, 5000, 10, DRY, CALM).alert);
        assertEquals("fog comes first", "Dense fog", sky(9, 95, 100, 90, new double[] {5, 5, 5, 5, 5}, CALM).alert);
    }
    static long ist(int y, int mo, int d, int h, int mi) { return java.time.ZonedDateTime.of(y, mo, d, h, mi, 0, 0, java.time.ZoneId.of("Asia/Kolkata")).toInstant().toEpochMilli(); }
    @Test public void sunriseAndSunsetInDelhi() { // 24 Dec: about 7:11 and 17:30. 21 June: about 5:24 and 19:22.
        assertFalse(Logic.isDay(ist(2026, 12, 24, 7, 3), 28.6, 77.2)); assertTrue(Logic.isDay(ist(2026, 12, 24, 7, 19), 28.6, 77.2));
        assertTrue(Logic.isDay(ist(2026, 12, 24, 17, 22), 28.6, 77.2)); assertFalse(Logic.isDay(ist(2026, 12, 24, 17, 38), 28.6, 77.2));
        assertFalse(Logic.isDay(ist(2026, 6, 21, 5, 16), 28.6, 77.2)); assertTrue(Logic.isDay(ist(2026, 6, 21, 5, 32), 28.6, 77.2));
        assertTrue(Logic.isDay(ist(2026, 6, 21, 19, 14), 28.6, 77.2)); assertFalse(Logic.isDay(ist(2026, 6, 21, 19, 30), 28.6, 77.2));
    }
    @Test public void kilometresSinceARefuel() {
        Logic.DriveLog l = new Logic.DriveLog();
        assertEquals(0, l.since(0), 0);
        for (int i = 1; i <= 1000; i++) l.add(i * 1000L, 0.05);           // 50 km
        assertEquals(50, l.since(0), 1e-6);
        assertEquals(25, l.since(500_000), 2.1);
        assertEquals(0, l.since(2_000_000), 2.1);
        Logic.DriveLog back = Logic.DriveLog.parse(l.save());
        assertEquals(l.total, back.total, 0.001); assertEquals(l.since(500_000), back.since(500_000), 0.002);
        back.forgetBefore(500_000);
        assertTrue(back.size() < l.size()); assertEquals(l.since(500_000), back.since(500_000), 0.002);
    }
    @Test public void driveLogSurvivesBadData() {
        assertEquals(0, Logic.DriveLog.parse("").total, 0);
        assertEquals(12.5, Logic.DriveLog.parse("12.5;1000:x").total, 0);
        Logic.DriveLog l = new Logic.DriveLog(); l.add(5_000_000, 3); l.add(1_000, 3);   // clock jumped back
        assertEquals(6, l.total, 0); assertEquals(6, l.since(0), 0);
    }
    @Test public void tripStartsStopsAndSurvivesAJam() {
        Logic.Trip t = new Logic.Trip(); long n = 0;
        assertFalse("one odd reading is not driving", t.update(n += 1000, 30, 0)); assertFalse(t.update(n += 1000, 0, 0));
        t.update(n += 1000, 20, 0.005); assertTrue(t.update(n += 1000, 20, 0.005)); assertEquals(Logic.Trip.DRIVE, t.mode);
        for (int i = 0; i < 600; i++) t.update(n += 1000, 36, 0.01);
        assertEquals(6, t.km, 0.02); assertEquals(10, t.minutes());
        for (int i = 0; i < 59; i++) t.update(n += 1000, 0, 0);
        assertEquals("a short stop is still driving", Logic.Trip.DRIVE, t.mode);
        t.update(n += 1000, 0, 0); t.update(n += 1000, 0, 0); assertEquals(Logic.Trip.PARKED, t.mode); assertEquals(10, t.minutes());
        for (int i = 0; i < 300; i++) t.update(n += 1000, 0, 0);
        t.update(n += 1000, 20, 0); t.update(n += 1000, 20, 0); assertEquals("five minutes in a jam: same trip", 6, t.km, 0.02);
        for (int i = 0; i < 700; i++) t.update(n += 1000, 0, 0);
        t.update(n += 1000, 20, 0); t.update(n += 1000, 20, 0); assertEquals("after a long stop: new trip", 0, t.km, 0.001);
        for (int i = 0; i < 100; i++) t.update(n += 1000, -1, 0);
        assertEquals("no signal in an underpass", Logic.Trip.DRIVE, t.mode);
    }
    @Test public void distanceIgnoresDriftAndJumps() {
        assertEquals(0.01, Logic.kmBetween(1, 9, true, 10, 5), 1e-9);
        assertEquals(0, Logic.kmBetween(1, 3, true, 0.5, 5), 0);
        assertEquals(0.6, Logic.kmBetween(60, 600, true, 10, 10), 1e-9);
        assertEquals("a jump", 0, Logic.kmBetween(10, 5000, false, 0, 10), 0);
        assertEquals(0, Logic.kmBetween(-1, 100, true, 10, 5), 0);
    }
    @Test public void speedWithoutSpeed() {
        assertEquals(36, Logic.kmh(1, 3, true, 10, 5), 1e-9);
        assertEquals("from the distance", 36, Logic.kmh(1, 10, false, 0, 10), 1e-9);
        assertEquals("drift", 0, Logic.kmh(1, 1.5, false, 0, 10), 0); assertEquals("a jump", 0, Logic.kmh(1, 400, false, 0, 10), 0); assertEquals("not exact", 0, Logic.kmh(1, 10, false, 0, 80), 0);
        assertEquals(0.01, Logic.kmBetween(1, 10, false, 0, 10), 1e-9);
    }
    @Test public void photo() {
        int w = 60, h = 40;
        int[] a = new int[w * h];
        for (int i = 0; i < a.length; i++) { int x = i % w, y = i / w; a[i] = x >= 10 && x < 50 && y >= 15 && y < 30 ? 0xFFB9202B : 0xFFF0F0F0 + (i % 5); }
        a[20 * w + 30] = 0xFFF0F0F0; // White inside the car stays.
        assertFalse(Cutout.clear(a, w, h)); assertTrue(Cutout.clean(a, w, h)); assertTrue(Cutout.clear(a, w, h));
        assertEquals(0, a[0]); assertEquals(0xFFB9202B, a[18 * w + 20]); assertEquals(0xFFF0F0F0, a[20 * w + 30]);
        assertArrayEquals(new int[] {10, 15, 40, 15}, Cutout.box(a, w, h));
        int[] street = new int[w * h];
        for (int i = 0; i < street.length; i++) street[i] = 0xFF000000 | i * 7919;
        int[] same = street.clone();
        assertFalse(Cutout.clean(street, w, h)); assertArrayEquals(same, street);
        int[] plain = new int[w * h]; java.util.Arrays.fill(plain, 0xFFFFFFFF);
        assertFalse("nothing but background", Cutout.clean(plain, w, h));
    }
    @Test public void meter() {
        for (int r = 0; r < 5; r++) { assertEquals(0, Logic.lit(0, r)); assertEquals(84, Logic.lit(1, r)); assertEquals(84, Logic.lit(1.4, r)); assertTrue(Logic.lit(0.01, r) >= 1); }
        assertTrue(Logic.lit(0.5, 0) > Logic.lit(0.5, 4));
    }
    @Test public void greeting() {
        assertEquals("Good evening", Logic.greeting(3)); assertEquals("Good morning", Logic.greeting(4)); assertEquals("Good morning", Logic.greeting(11));
        assertEquals("Good afternoon", Logic.greeting(12)); assertEquals("Good evening", Logic.greeting(17));
    }

    @Test public void welcomeVoice() {
        long now = 1_800_000_000_000L;
        assertTrue(Logic.welcome(now, 0, false)); assertFalse(Logic.welcome(now, now - 9 * 60000, false)); assertTrue(Logic.welcome(now, now - 10 * 60000, false)); assertTrue(Logic.welcome(1_640_000_000_000L, now, false));
        assertTrue("every start", Logic.welcome(now, now - 5000, true));
        assertFalse("stayed awake", Logic.newDrive(5000, 5000, true)); assertFalse("a short stop", Logic.newDrive(5000, 5000 + 9 * 60000, false)); assertTrue("overnight", Logic.newDrive(5000, 5000 + 9 * 3600000L, false));
        assertTrue("a short stop counts too", Logic.newDrive(5000, 5000 + 60000, true)); assertFalse("a blink", Logic.newDrive(5000, 5000 + 5000, true));
    }
    @Test public void words() {
        assertEquals("1:05", Logic.timer(65_000)); assertEquals("1:01:05", Logic.timer(3_665_000)); assertEquals("0:00", Logic.timer(-5));
        assertEquals("Expires in 12 days", Logic.expiry(12)); assertEquals("Expired 1 day ago", Logic.expiry(-1)); assertEquals("Expires today", Logic.expiry(0));
        assertEquals("₹1,02,940", Logic.money("₹", 102940)); assertEquals("₹2,940", Logic.money("₹", 2940.4)); assertEquals("₹0", Logic.money("₹", 0)); assertEquals("₹999", Logic.money("₹", 999)); assertEquals("₹1,23,45,678", Logic.money("₹", 12345678));
        assertEquals("yesterday", Logic.ago(86400000L * 5 + 1, 86400000L * 5 - 1)); assertEquals("6 days ago", Logic.ago(86400000L * 9, 86400000L * 3)); assertEquals("", Logic.ago(0, 86400000L * 3));
    }
    @Test public void usAirQuality() {
        assertEquals("good", Logic.US_WORD[Logic.band(50, Logic.US_TOP)]); assertEquals("moderate", Logic.US_WORD[Logic.band(51, Logic.US_TOP)]);
        assertEquals("unhealthy", Logic.US_WORD[Logic.band(151, Logic.US_TOP)]); assertEquals("hazardous", Logic.US_WORD[Logic.band(900, Logic.US_TOP)]);
        assertEquals(Logic.US_TOP.length, Logic.US_WORD.length);
    }
    @Test public void winterAlerts() {
        assertEquals("Snow", sky(-2, 73, 5000, 5, DRY, CALM).alert); assertEquals("snow", Logic.icon(73, true));
        assertEquals("Icy rain", sky(0, 66, 5000, 5, DRY, CALM).alert);
        assertEquals("Icy roads", sky(1, 61, 5000, 5, new double[] {0.5, 0, 0, 0, 0}, CALM).alert);
        assertEquals("Snow soon", sky(-1, 3, 5000, 5, new double[] {0, 0, 1, 1, 1}, CALM).alert);
    }
    @Test public void cngStaysInKg() {
        try {
            assertEquals("kg", Logic.volumeUnit(true)); assertEquals("L", Logic.volumeUnit(false)); assertEquals("km per kg", Logic.economyUnit(true)); assertEquals(26, Logic.economy(26, true), 1e-9);
            Logic.units = Logic.US;
            assertEquals(6, Logic.volume(6, true), 1e-9); assertEquals("miles per kg", Logic.economyUnit(true)); assertEquals(16.2, Logic.economy(26, true), .05);
            assertEquals("gal", Logic.volumeUnit(false)); assertEquals(35.3, Logic.economy(15, false), .05);
        } finally { Logic.units = Logic.METRIC; }
    }
    @Test public void units() {
        try {
            Logic.units = Logic.US;
            assertEquals(62.1, Logic.dist(100), .05); assertEquals("70\u00b0", Logic.deg(21)); assertEquals(35.3, Logic.economy(15), .05); assertEquals(1, Logic.volume(3.785411784), 1e-9);
            assertTrue("no signal stays below zero", Logic.dist(-1) < 0);
            Logic.units = Logic.UK;
            assertEquals("21\u00b0", Logic.deg(21)); assertEquals(42.4, Logic.economy(15), .05);
        } finally { Logic.units = Logic.METRIC; }
        assertEquals("$1,234,567", Logic.money("$", 1234567)); assertEquals("\u20b912,34,567", Logic.money("\u20b9", 1234567)); assertEquals("$950", Logic.money("$", 950));
    }
    /** Any window a car display could give: panels inside the screen, none overlapping, none smaller than designed. */
    @Test public void panelsFitEveryScreen() {
        int[][] least = {{440, 628}, {428, 250}, {396, 112}, {396, 242}, {356, 250}, {356, 112}, {356, 242}, {880, 628}};
        for (int w = 320; w <= 3840; w += 47) for (int h = 240; h <= 2400; h += 41) {
            Logic.Grid g = new Logic.Grid(w, h);
            for (int i = 0; i < 8; i++) {
                int[] a = g.at[i]; String at = w + "x" + h + " panel " + i;
                assertTrue(at, a[0] >= 16 && a[1] >= 16 && (a[0] + a[2]) * g.scale <= w + 1 && (a[1] + a[3]) * g.scale <= h + 1);
                assertTrue(at + " too small", a[2] >= (i == 1 ? 396 : least[i][0]) - 1 && a[3] >= least[i][1] - 3);
                for (int j = 0; j < i && i < 7; j++) { int[] b = g.at[j]; assertFalse(at + " covers " + j, a[0] < b[0] + b[2] && b[0] < a[0] + a[2] && a[1] < b[1] + b[3] && b[1] < a[1] + a[3]); }
            }
        }
    }
    // Downloads
    private static String copy(byte[] in, int size, String sum) {
        java.util.List<Integer> done = new java.util.ArrayList<>();
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        try { Logic.copyExactly(new java.io.ByteArrayInputStream(in), out, size, sum, done::add); } catch (java.io.IOException e) { return "refused"; }
        assertArrayEquals(in, out.toByteArray());
        assertEquals("ends at 100%", 100, (int) done.get(done.size() - 1));
        return "copied";
    }
    @Test public void onlyTheExactFileIsInstalled() throws Exception {
        byte[] file = new byte[200_000];
        for (int i = 0; i < file.length; i++) file[i] = (byte) (i * 31);
        StringBuilder sum = new StringBuilder();
        for (byte b : java.security.MessageDigest.getInstance("SHA-256").digest(file)) sum.append(String.format("%02x", b));
        assertEquals("copied", copy(file, file.length, sum.toString()));
        assertEquals("cut short", "refused", copy(java.util.Arrays.copyOf(file, 199_999), file.length, sum.toString()));
        assertEquals("too long", "refused", copy(java.util.Arrays.copyOf(file, 200_001), file.length, sum.toString()));
        file[100_000]++;
        assertEquals("one byte changed", "refused", copy(file, file.length, sum.toString()));
        assertEquals("no sum given", "copied", copy(file, file.length, null));
        assertEquals("no sum given, cut short", "refused", copy(java.util.Arrays.copyOf(file, 199_999), file.length, null));
        // A sum that starts with zeros must keep them: SHA-256 of "39" begins with 0b.
        assertEquals("copied", copy("39".getBytes(), 2, "0b918943df0962bc7a1824c0555a389347b4febdc7cf9d1254406d80ce44e3f9"));
    }

    @Test public void findsTheNewestRelease() throws Exception {
        assertEquals("1.0.1", Logic.release("/mrtanmaypandey/car-home/releases/tag/v1.0.1"));
        for (String no : new String[] {"/mrtanmaypandey/car-home/releases", "/mrtanmaypandey/car-home/releases/tag/v1.2-beta", "/mrtanmaypandey/car-home/releases/tag/v", "/login", ""}) {
            try { Logic.release(no); fail(no); } catch (java.io.IOException expected) { }
        }
        assertTrue(Logic.newer("1.1.0", "1.0.1"));
        assertTrue("numbers, not letters", Logic.newer("1.10.0", "1.9.9"));
        assertTrue(Logic.newer("1.1.1", "1.1"));
        assertFalse("the same", Logic.newer("1.1", "1.1.0"));
        assertFalse("older", Logic.newer("1.0.1", "1.1.0"));
        assertFalse("older", Logic.newer("1.9", "2.0"));
    }

    @Test public void findsTheRightFileOfARecommendedApp() throws Exception {
        String path = "localsend/localsend/releases/download/v1.19.1/", page = "";
        for (String kind : new String[] {"google-play", "arm32v7", "arm64v8", "x64"}) page += "<a href=\"/" + path + "LocalSend-1.19.1-android-" + kind + ".apk\">";
        String[][] kinds = {{"arm32v7", "armeabi-v7a", "armeabi"}, {"arm64v8", "arm64-v8a", "armeabi-v7a"}, {"x64", "x86_64", "x86"}};
        for (String[] k : kinds) {
            String abi = Logic.processor(java.util.Arrays.copyOfRange(k, 1, k.length));
            assertEquals("LocalSend-1.19.1-android-" + k[0] + ".apk", Logic.file(page, path, "LocalSend-[0-9.]+-android-" + abi + "\\.apk"));
        }
        assertEquals("none", Logic.processor(new String[] {"x86"}));
        String two = "href=\"/a/b/Metrolist.apk\" href=\"/a/b/Metrolist-foss.apk\"";
        assertEquals("best first", "Metrolist-foss.apk", Logic.file(two, "a/b/", "Metrolist-foss\\.apk", "Metrolist\\.apk"));
        assertEquals("else the next", "Metrolist.apk", Logic.file(two, "a/b/", "Metrolist-izzy\\.apk", "Metrolist\\.apk"));
        for (String[] no : new String[][] {{two, "a/c/"}, {"", "a/b/"}, {"href=\"/a/b/Metrolist.apk.sha256\"", "a/b/"}}) {
            try { Logic.file(no[0], no[1], "Metrolist\\.apk"); fail(no[0]); } catch (java.io.IOException expected) { }
        }
    }

    @Test public void readsAnyVersionName() {
        assertEquals("0.29.3", Logic.version("0.29.3"));
        assertEquals("1.2", Logic.version("v1.2-beta3"));
        for (String no : new String[] {null, "", "nightly"}) assertEquals("0", Logic.version(no));
    }

    @Test public void localTimes() {
        assertEquals(java.time.Instant.parse("2026-12-31T12:30:00Z").toEpochMilli(), Logic.time("2026-12-31T18:00", 19800));
        assertEquals(java.time.Instant.parse("2027-01-01T02:00:00Z").toEpochMilli(), Logic.time("2026-12-31T18:00", -28800));
    }
}

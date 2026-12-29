package app.carhome.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.os.Handler;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.HashMap;

/** Draws the real home screen code at any screen size: Preview <folder>. Fails when a word does not fit. */
public class Preview {
    static File out;
    static boolean bad;

    static void base() {
        Context.P.m.clear();
        Context.P.m.put("set up", true);
        int hour = java.time.LocalTime.now().getHour();
        Context.P.m.put("day", hour >= 7 && hour < 18);
        Context.P.m.put("light", false);
        Logic.units = Logic.METRIC;
        Fuel.here = true;
        Fuel.m = new HashMap<>();
        long now = System.currentTimeMillis();
        Object[] f = {"currency", "$", "as_of", now, "litres_left", 24.5, "litres_known", 1, "kmpl", 15.8, "month_fuel", 1280.0, "last_fill", now - 3 * 86400000L, "service_km_left", 2400.0,
            "service_title", "Engine oil", "service_status", "OK", "doc_title", "Insurance", "doc_status", "DUE_SOON", "doc_days_left", 12};
        for (int i = 0; i < f.length; i += 2) Fuel.m.put((String) f[i], f[i + 1]);
        Media.on = true;
        DriveService.trip = new Logic.Trip();
        DriveService.log = new Logic.DriveLog();
        DriveService.kmh = 0;
        weather(21, 0, 5000, 62, false);
        Home.on = true; Home.way = Home.LIST;
        Auto.on = Auto.here = Auto.live = Install.busy = Install.newest = false; Install.percent = -1; Install.app = ""; Auto.app = Auto.APP;
        Auto.old = false; Welcome.choice = 0; Boot.on = false; Boot.may = true; android.location.LocationManager.on = true;
        Welcome.starts = Diag.full = false; Diag.crash = null; Diag.voice = "Played"; android.animation.ValueAnimator.hold = -1;
        Obd.car = null; Obd.warning = null; Obd.state = 0; Obd.may = true; Obd.list.clear();
    }

    /** A plug in use, with everything as long as it gets. */
    static void plug(boolean trouble) {
        Context.P.m.put("obd", "x");
        Obd.state = Obd.LIVE;
        Elm e = Obd.car = new Elm(null, null);
        e.temp = trouble ? 116 : 88; e.volts = 14.1; e.rpm = trouble ? 6250 : 1840; e.load = 100; e.kmh = trouble ? 128 : 52; e.fuel = trouble ? 12.4 : 3.1;
        e.needsSize = true;
        e.codes = trouble ? java.util.Arrays.asList("P0301", "P1351", "U0100?") : new java.util.ArrayList<>();
        if (trouble) Obd.warning = "Engine too hot"; else Context.P.m.put("engine", 1.0f);
    }

    static void cng(double kg) { Fuel.m.put("fuel_unit", "kg"); Fuel.m.put("litres_left", kg); Fuel.m.put("tank_litres", 9.0); Fuel.m.put("kmpl", 26.4); }

    static void weather(double temp, int code, double see, int aqi, boolean india) {
        Weather w = new Weather();
        w.at = System.currentTimeMillis();
        w.temp = temp; w.aqi = aqi; w.india = india;
        w.sky = Logic.sky(temp, code, see, 10, true, new double[] {0, 0, 0, 0, 0}, new int[] {0, 0, 0, 0, 0});
        w.hours = new String[][] {{Logic.hour(9), "sun", Logic.deg(22), "Clear"}, {Logic.hour(10), "cloud", Logic.deg(23), "Some cloud"}, {Logic.hour(11), "rain", Logic.deg(22), "Rain 60%"}, {Logic.hour(12), "storm", Logic.deg(20), "Rain 100%"}, {Logic.hour(13), "fog", Logic.deg(19), "Fog"}, {Logic.hour(14), "moon", Logic.deg(18), "Clear"}};
        Weather.W = w;
    }

    static void drive(double kmh, double km) {
        for (int i = 0; i < 1500; i++) DriveService.trip.update(i * 1000L, kmh, km / 1500);
        DriveService.kmh = kmh;
    }

    static View find(View v, String name) {
        if (v.desc != null && v.click != null && v.desc.startsWith(name)) return v;
        if (v instanceof ViewGroup) for (View c : ((ViewGroup) v).ch) { View f = find(c, name); if (f != null) return f; }
        return null;
    }

    static void turn(android.app.Activity a, int w, int h) throws Exception {
        for (int i = 0; i < 4; i++) {
            a.content.layout(0, 0, w, h);
            Thread.sleep(25);
            for (Runnable r; (r = Handler.Q.poll()) != null; ) r.run();
        }
        a.content.layout(0, 0, w, h);
    }

    static void scrollDown(View v) {
        if (!(v instanceof ViewGroup)) return;
        for (View c : ((ViewGroup) v).ch) { if (v instanceof android.widget.ScrollView) c.y = Math.min(0, v.h - c.h); scrollDown(c); }
    }

    /** Draw the end of a long page, not its start. */
    static boolean below;

    static void shot(String name, int w, int h, String... taps) throws Exception {
        TextView.CUT.clear();
        HomeActivity a = new HomeActivity();
        a.onCreate(null);
        turn(a, w, h);
        a.onResume();
        turn(a, w, h);
        for (String t : taps) {
            View v = find(a.content, t);
            if (v == null) throw new IllegalStateException(name + ": no button " + t);
            v.click.onClick(v);
            turn(a, w, h);
        }
        if (below) scrollDown(a.content);
        BufferedImage i = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        a.content.paint(new Canvas(i.createGraphics()));
        javax.imageio.ImageIO.write(i, "png", new File(out, name + ".png"));
        if (!TextView.CUT.isEmpty()) { bad = true; System.out.println(name + " does not fit: " + TextView.CUT); }
        a.onPause();
    }

    /** Preview <folder> <part> <parts>: a part of the sizes, so several can run at once. */
    public static void main(String[] s) {
        try { all(s); } catch (Throwable e) { e.printStackTrace(); System.exit(2); }
    }

    static void all(String[] s) throws Exception {
        out = new File(s[0]);
        out.mkdirs();
        int[][] sizes = {{800, 432}, {1024, 552}, {1024, 600}, {1280, 660}, {1280, 752}, {1920, 660}, {1920, 1020}, {2000, 1140}, {1280, 432}, {2560, 1380}, {768, 964}, {1080, 1860}, {1200, 1870}, {600, 976}, {960, 960}};
        int part = Integer.parseInt(s[1]), parts = Integer.parseInt(s[2]);
        for (int k = part; k < sizes.length; k += parts) {
            int[] z = sizes[k];
            String n = z[0] + "x" + z[1];
            base(); shot(n + "-home", z[0], z[1]);
            for (String sheet : new String[] {"All apps", "Air quality", "Choose your car", "Work"}) { base(); shot(n + "-" + sheet.toLowerCase().replace(' ', '-'), z[0], z[1], sheet); }
            base(); Fuel.here = false; drive(94, 38.4); Context.P.m.put("limit", 90); Logic.units = Logic.METRIC; shot(n + "-driving", z[0], z[1]);
            base(); Context.P.m.remove("set up"); Media.on = false; Context.P.m.put("nogps", true); Weather.W = null; Home.on = false; Context.P.m.put("home asked", true); shot(n + "-first-start", z[0], z[1]);
            base(); Context.P.m.remove("set up"); Context.P.m.put("car shape", 1); Context.P.m.put("light", true); android.location.LocationManager.on = false; Home.on = false; Home.way = Home.PAGE; shot(n + "-setup-half", z[0], z[1]);
            base(); Context.P.m.remove("set up"); Context.P.m.put("car shape", 1); Context.P.m.put("voice", 3); shot(n + "-setup-done", z[0], z[1]);
            for (int way = 0; way < 3; way++) { base(); Home.on = false; Home.way = way; Context.P.m.put("light", way == 1); shot(n + "-home-popup-" + way, z[0], z[1]); }
            base(); shot(n + "-about", z[0], z[1], "All apps", "Settings", "About and privacy, Open");
            base(); Auto.on = true; shot(n + "-auto-new", z[0], z[1]);
            base(); Auto.on = Auto.here = Auto.live = true; shot(n + "-auto-on", z[0], z[1]);
            base(); Auto.on = Auto.here = true; Auto.app = "z/z"; shot(n + "-auto-other", z[0], z[1], "ZLink");
            base(); shot(n + "-auto-page", z[0], z[1], "All apps", "Settings", "Android Auto, Set up");
            base(); Auto.on = Auto.here = Auto.old = true; shot(n + "-auto-older", z[0], z[1], "All apps", "Settings", "Android Auto, On");
            base(); Auto.on = true; Install.app = Auto.APP; Install.percent = 100; shot(n + "-auto-loading", z[0], z[1]);
            base(); Auto.on = Install.busy = true; shot(n + "-auto-installing", z[0], z[1], "All apps", "Settings", "Android Auto, On");
            base(); below = true; shot(n + "-update", z[0], z[1], "All apps", "Settings");
            base(); Install.newest = true; shot(n + "-up-to-date", z[0], z[1], "All apps", "Settings"); below = false;
            base(); for (Picks.Pick x : Picks.ALL) Picks.missing.add(x.pkg); shot(n + "-picks-new", z[0], z[1], "All apps", "Settings", "Recommended apps, Open");
            Picks.missing.remove(Picks.ALL[0].pkg); Picks.missing.remove(Picks.ALL[3].pkg); Picks.newer.put(Picks.ALL[3].pkg, "10.19.12"); Install.app = Picks.ALL[2].pkg; Install.percent = 46;
            shot(n + "-picks", z[0], z[1], "All apps", "Settings", "Recommended apps, Open"); Install.percent = -1; Picks.missing.clear(); Picks.newer.clear();
            base(); for (String x : new String[] {"OBDII", "My phone"}) { Obd.Plug d = new Obd.Plug(); d.name = x; Obd.list.add(d); } shot(n + "-plug-choose", z[0], z[1], "All apps", "Settings", "Engine data, Set up");
            base(); Obd.may = false; shot(n + "-plug-allow", z[0], z[1], "All apps", "Settings", "Engine data, Set up");
            base(); plug(false); shot(n + "-engine", z[0], z[1], "Open engine data");
            base(); plug(true); Logic.units = Logic.US; Context.P.m.put("units", Logic.US); shot(n + "-engine-trouble", z[0], z[1], "Open engine data"); below = true; shot(n + "-engine-codes", z[0], z[1], "Open engine data"); below = false;
            for (String x : new String[] {"P0301", "P1351", "U0100"}) shot(n + "-fault-" + x, z[0], z[1], "Open engine data", x);
            base(); plug(false); Obd.warning = "Battery not charging"; drive(62, 9.1); shot(n + "-engine-warning", z[0], z[1]);
            for (int x = 1; x < 4; x++) { base(); plug(false); Obd.state = x; shot(n + "-engine-state-" + x, z[0], z[1], "Open engine data"); }
            base(); shot(n + "-diag", z[0], z[1], "All apps", "Settings", "Diagnostics, Open");
            base(); Home.on = false; Context.P.m.put("home asked", true); Diag.voice = "No, opened late"; Context.P.m.put("light", true); shot(n + "-diag-trouble", z[0], z[1], "All apps", "Settings", "Diagnostics, Open");
            base(); android.location.LocationManager.on = false; shot(n + "-diag-one", z[0], z[1], "All apps", "Settings", "Diagnostics, Open");
            base(); Diag.full = true; Diag.crash = "NullPointerException, HomeActivity 1234"; Home.on = false; Context.P.m.put("home asked", true); shot(n + "-diag-crash", z[0], z[1], "All apps", "Settings", "Diagnostics, Open");
            base(); Welcome.starts = true; for (float t : new float[] {.7f, 2.4f, 3.1f}) { android.animation.ValueAnimator.hold = t; shot(n + "-start-" + t, z[0], z[1]); }
            base(); shot(n + "-voice", z[0], z[1], "All apps", "Settings", "Welcome voice, Off");
            base(); Welcome.choice = 3; below = true; shot(n + "-voice-on", z[0], z[1], "All apps", "Settings", "Welcome voice, Car Home voice"); below = false;
            base(); Home.on = false; Boot.on = true; Boot.may = false; android.location.LocationManager.on = false; shot(n + "-settings-off", z[0], z[1], "All apps", "Settings");
            base(); Home.on = false; Context.P.m.put("was home", true); Context.P.m.put("home asked", true); Boot.may = false; shot(n + "-home-lost", z[0], z[1]);
        }
        if (part == 0) looks();
        System.exit(bad ? 1 : 0);
    }

    /** Turning the display while the app runs must give the same picture as starting it that way. */
    static void turned() throws Exception {
        base();
        HomeActivity a = new HomeActivity();
        a.onCreate(null);
        turn(a, 1280, 660);
        a.onResume();
        for (int[] z : new int[][] {{768, 964}, {1024, 552}, {1280, 660}}) {
            turn(a, z[0], z[1]);
            Logic.Grid g = new Logic.Grid(z[0], z[1]);
            View mute = find(a.content, "Mute");
            if (mute == null || Math.abs(mute.w - g.at[Logic.MUTE][2] * g.scale) > 2) { bad = true; System.out.println("Not laid out again at " + z[0] + "x" + z[1]); }
        }
    }

    static void check(boolean ok, String what) { if (!ok) { bad = true; System.out.println(what); } }

    static HomeActivity open(int w, int h) throws Exception { HomeActivity a = new HomeActivity(); a.onCreate(null); turn(a, w, h); a.onResume(); turn(a, w, h); return a; }

    static void tap(HomeActivity a, String label) throws Exception { View v = find(a.content, label); v.click.onClick(v); turn(a, 1280, 660); }

    /** The question about the home screen: asked once, kept while the display turns, and never when there is no need. */
    static void question() throws Exception {
        String yes = "Yes, use Car Home";
        base(); check(find(open(1280, 660).content, yes) == null, "Asked although it is the home screen");
        Home.on = false;
        HomeActivity a = open(1280, 660);
        check(find(a.content, yes) != null, "Not asked");
        turn(a, 768, 964);
        check(find(a.content, yes) != null, "Question lost when turned");
        turn(a, 1280, 660);
        tap(a, "Not now");
        check(find(a.content, yes) == null, "Not closed");
        check(find(open(1280, 660).content, yes) == null, "Asked twice");
        tap(a, "All apps"); tap(a, "Settings"); tap(a, "Home screen, Choose");
        check(find(a.content, yes) != null, "Not asked from Settings");
        Home.asks = 0; tap(a, yes);
        check(Home.asks == 1 && find(a.content, yes) == null, "Yes doesn't ask Android");
        base(); Home.on = false; a = open(1280, 660); Home.on = true; a.onPause(); a.onResume();
        check(find(a.content, yes) == null, "Question stays after it became the home screen");
        base(); Home.on = false; drive(46, 12.3);
        check(find(open(1280, 660).content, yes) == null, "Asked while driving");
    }

    /** Back goes to the page before, and changing the units leaves Settings open with its way back. */
    static void back() throws Exception {
        base();
        HomeActivity a = open(1280, 660);
        tap(a, "All apps"); check(find(a.content, "Back") == null, "Back on the first page");
        tap(a, "Settings"); check(find(a.content, "Back") != null, "No Back in Settings");
        tap(a, "Units"); check(Logic.units == Logic.US && find(a.content, "Units, " + Logic.UNITS[Logic.US]) != null && find(a.content, "Back") != null, "Units lost the page or its Back");
        for (String page : new String[] {"Your car", "Welcome voice", "About and privacy", "Diagnostics", "Set up Car Home", "Android Auto", "Engine data", "Recommended apps", "Maps app"}) {
            tap(a, page + ", "); check(find(a.content, "Units, ") == null, page + " did not open");
            tap(a, "Back"); check(find(a.content, "Units, ") != null, "Back from " + page + " is not Settings");
        }
        tap(a, "Your car, "); a.onBackPressed(); turn(a, 1280, 660); check(find(a.content, "Units, ") != null, "The Back key is not Settings");
        tap(a, "Back"); check(find(a.content, "Units, ") == null && find(a.content, "Settings") != null, "Back from Settings is not All apps");
        a.onBackPressed(); turn(a, 1280, 660); check(find(a.content, "Close") == null, "Did not close");
        tap(a, "All apps"); check(find(a.content, "Back") == null, "Old pages remembered");
        Logic.units = Logic.METRIC;
    }

    /** Every explanation has to fit its page, and Back leads to the engine data. */
    static void faults() throws Exception {
        base(); plug(true);
        Obd.car.codes = new java.util.ArrayList<>(java.util.Arrays.asList(Faults.codes()));
        java.util.Collections.addAll(Obd.car.codes, "P0312", "P0212", "P0362", "P0735", "P3400", "B1234", "C1234", "P0999", "P2999", "P1351");
        TextView.CUT.clear();
        HomeActivity a = open(1280, 660);
        tap(a, "Open engine data");
        a.content.paint(new Canvas(new BufferedImage(1280, 660, 1).createGraphics()));
        for (String c : Obd.car.codes) {
            tap(a, c + ", ");
            a.content.paint(new Canvas(new BufferedImage(1280, 660, 1).createGraphics()));
            if (!TextView.CUT.isEmpty()) { bad = true; System.out.println(c + " does not fit: " + TextView.CUT); TextView.CUT.clear(); }
            tap(a, "Back");
        }
        check(find(a.content, "Fault codes") != null, "Back from a code is not the engine data");
    }

    /** The steps of a new installation: ticks, the way back to them, and what follows. */
    static void setup() throws Exception {
        base(); Context.P.m.remove("set up"); Home.on = false; Media.on = false;
        HomeActivity a = open(1280, 660);
        check(find(a.content, "Finish later") != null && find(a.content, "Make it your home screen, Choose") != null, "No setup page");
        check(find(a.content, "Yes, use Car Home") == null, "Question over the setup page");
        Home.asks = 0; tap(a, "Make it your home screen"); check(Home.asks == 1, "Step 1 doesn't ask Android");
        Home.on = true; a.onNewIntent(null); turn(a, 1280, 660); check(find(a.content, "Make it your home screen, done") != null, "Setup lost after choosing the home screen");
        tap(a, "Choose your car"); tap(a, "SUV"); tap(a, "Back"); check(find(a.content, "Choose your car, done") != null, "No tick for the car");
        tap(a, "Choose a welcome voice"); tap(a, "Back"); check(find(a.content, "Choose a welcome voice, done") != null, "No tick for the voice");
        turn(a, 768, 964); check(find(a.content, "Finish later") != null, "Setup lost when turned"); turn(a, 1280, 660);
        android.animation.ValueAnimator.hold = 1; tap(a, "Finish later"); check(find(a.content, "Skip") != null, "No welcome after setup");
        android.animation.ValueAnimator.hold = -1; check(find(open(1280, 660).content, "Finish later") == null, "Setup comes back");
        base(); Context.P.m.remove("set up"); Home.on = false; a = open(1280, 660); tap(a, "Finish later"); check(find(a.content, "Yes, use Car Home") != null, "Not asked after setup");
        base(); a = open(1280, 660); tap(a, "All apps"); tap(a, "Settings"); tap(a, "Set up Car Home, "); check(find(a.content, "Back") != null, "No way back to Settings"); a.onNewIntent(null); turn(a, 1280, 660); check(find(a.content, "Close") == null, "Home doesn't close it later");
    }

    /** The start-up screen: once at a start, gone after a tap or its end, and never over a question, a page or a drive. */
    static void intro() throws Exception {
        base(); android.animation.ValueAnimator.hold = 1; check(find(open(1280, 660).content, "Skip") == null, "Start-up screen without a start");
        Welcome.starts = true; HomeActivity a = open(1280, 660);
        check(find(a.content, "Skip") != null, "No start-up screen");
        turn(a, 768, 964); check(find(a.content, "Skip") != null, "Start-up screen lost when the size changed");
        tap(a, "Skip"); check(find(a.content, "Skip") == null, "Tap doesn't skip");
        a.onPause(); a.onResume(); check(find(a.content, "Skip") == null, "Plays again");
        android.animation.ValueAnimator.hold = -1; check(find(open(1280, 660).content, "Skip") == null, "Start-up screen stays");
        android.animation.ValueAnimator.hold = 1; Context.P.m.put("intro", false); check(find(open(1280, 660).content, "Skip") == null, "Plays although off");
        Context.P.m.remove("intro"); Home.on = false; check(find(open(1280, 660).content, "Skip") == null, "Plays over the question");
        Home.on = true; drive(46, 12.3); check(find(open(1280, 660).content, "Skip") == null, "Plays while driving");
        base(); Context.P.m.put("intro", false); a = open(1280, 660); android.animation.ValueAnimator.hold = 1; tap(a, "All apps"); tap(a, "Settings"); tap(a, "Start-up screen, Off");
        check(find(a.content, "Skip") != null, "Not shown when switched on");
    }

    static void looks() throws Exception {
        intro();
        setup();
        faults();
        turned();
        back();
        question();
        base(); Context.P.m.put("light", true); Context.P.m.put("car colour", 5); shot("light", 1280, 660);
        base(); Welcome.starts = true; android.animation.ValueAnimator.hold = 2.4f; Fuel.here = false; Context.P.m.put("light", true); Context.P.m.put("car shape", 1); Context.P.m.put("car colour", 4); shot("start-no-fuel-log", 1280, 660);
        base(); drive(46, 12.3); shot("driving", 1280, 660);
        base(); Fuel.here = false; Context.P.m.put("light", true); Context.P.m.put("car shape", 1); Context.P.m.put("car colour", 4); shot("no-fuel-log", 1280, 660);
        base(); cng(6.4); shot("cng", 1280, 660);
        base(); cng(6.4); Fuel.m.put("litres_known", 0); shot("cng-upright", 720, 1280);
        base(); cng(1.5); Context.P.m.put("units", Logic.US); shot("cng-low-miles", 1024, 600);
        base(); Context.P.m.put("units", Logic.US); Fuel.m.put("litres_left", 3.0); weather(-3, 73, 5000, 250, false); Context.P.m.put("car shape", 2); shot("miles-low-snow", 1280, 660);
        base(); weather(9, 45, 150, 350, true); Fuel.m.put("currency", "₹"); Fuel.m.put("month_fuel", 123456.0); shot("india-fog", 1280, 660);
        base(); weather(9, 0, 5000, 90, true); shot("india-satisfactory", 1280, 660);
    }
}

package app.carhome.launcher;

import android.app.ActivityManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.media.session.MediaController;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.Build;
import android.os.SystemClock;
import android.util.DisplayMetrics;
import android.view.WindowManager;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

/** What the Diagnostics page shows. Made to be photographed and sent to a stranger: no position, places, network names, songs or serial numbers. */
final class Diag {
    static final String NAME = "Diagnostics";
    private Diag() {}

    /** Writes down what stopped Car Home, then lets Android do what it always does. */
    static void watch(Context any) {
        Context c = any.getApplicationContext();
        Thread.UncaughtExceptionHandler before = Thread.getDefaultUncaughtExceptionHandler();
        if (before instanceof Watch) return;
        Thread.setDefaultUncaughtExceptionHandler(new Watch(c, before));
    }

    private static final class Watch implements Thread.UncaughtExceptionHandler {
        private final Context c;
        private final Thread.UncaughtExceptionHandler before;
        Watch(Context c, Thread.UncaughtExceptionHandler before) { this.c = c; this.before = before; }
        @Override public void uncaughtException(Thread t, Throwable e) {
            try {
                Throwable why = e;
                while (why.getCause() != null && why.getCause() != why) why = why.getCause();
                String at = "";
                for (StackTraceElement s : why.getStackTrace()) if (s.getClassName().startsWith("app.carhome.")) { at = ", " + s.getFileName().replace(".java", "") + " " + s.getLineNumber(); break; }
                // Only the kind of error and the line: its message could hold anything.
                Store.prefs(c).edit().putString("crash", why.getClass().getSimpleName() + at).putLong("crash at", Store.now()).putString("crash in", Install.version(c)).commit();
            } catch (Throwable x) { /* Never stand in the way of the real one. */ }
            if (before != null) before.uncaughtException(t, e);
        }
    }

    /** What went wrong in this version, else null. */
    static String crash(Context c) { return Install.version(c).equals(Store.prefs(c).getString("crash in", "")) ? Store.prefs(c).getString("crash", null) : null; }

    static String crashDay(Context c) { return new SimpleDateFormat("d MMM", Locale.ENGLISH).format(Store.prefs(c).getLong("crash at", 0)); }

    static String now(Context c) { return Store.clockSet(c) ? new SimpleDateFormat("d MMM yyyy, ", Locale.ENGLISH).format(Store.now()) + time(Store.now()) : "Clock not set yet"; }

    private static String time(long at) { return new SimpleDateFormat(Logic.h24 ? "HH:mm" : "h:mm a", Locale.ENGLISH).format(at); }

    static long freeStorage(Context c) { return c.getFilesDir().getUsableSpace(); }

    /** Three groups of rows: name, value, and "!" for something to look at. */
    static String[][][] rows(Context c, Media media, boolean allowed, boolean gps) {
        SharedPreferences s = Store.prefs(c);
        ActivityManager.MemoryInfo m = new ActivityManager.MemoryInfo();
        ((ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE)).getMemoryInfo(m);
        DisplayMetrics d = new DisplayMetrics();
        ((WindowManager) c.getSystemService(Context.WINDOW_SERVICE)).getDefaultDisplay().getRealMetrics(d);
        NetworkInfo net = ((ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE)).getActiveNetworkInfo();
        long free = freeStorage(c);

        long opened = s.getLong("opened after", -1), woke = s.getLong("woke at", 0);
        String voice = Welcome.choice(c) == Welcome.OFF ? "Off" : s.getString("voice note", "Not yet"), crash = crash(c);

        MediaController p = media.allowed ? media.current() : null;
        String player = !media.allowed ? "--" : p != null ? Apps.name(c, p.getPackageName()) : "None yet", buttons = p == null ? "--" : Media.buttons(p);
        String auto = "Off";
        if (Auto.on(c) && Auto.app(c).equals(Auto.APP)) {
            try { auto = c.getPackageManager().getPackageInfo(Auto.APP, 0).versionName + (Auto.live ? ", phone on" : ", no phone"); } catch (PackageManager.NameNotFoundException e) { auto = "Not installed"; }
        } else if (Auto.on(c)) auto = Auto.name(c);
        boolean on = s.getBoolean("key on", false), off = s.getBoolean("key off", false), home = Home.on(c);

        return new String[][][] {{
            {"Model", Build.MODEL, ""},
            {"Chip", Build.HARDWARE, ""},
            {"Android", Build.VERSION.RELEASE, ""},
            {"Screen", d.widthPixels + " \u00d7 " + d.heightPixels, ""},
            {"Free memory", (m.availMem >> 20) + " of " + (m.totalMem >> 20) + " MB", m.lowMemory ? "!" : ""},
            {"Free storage", free >= 1 << 30 ? String.format(Locale.ROOT, "%.1f GB", free / 1073741824.0) : (free >> 20) + " MB", free < LITTLE ? "!" : ""},
            {"Internet", net == null || !net.isConnected() ? "None" : net.getType() == ConnectivityManager.TYPE_WIFI ? "Wi-Fi" : net.getType() == ConnectivityManager.TYPE_MOBILE ? "Mobile" : "Connected", ""},
        }, {
            {"Started", !Store.clockSet(c) ? "Clock not set" : woke != 0 ? time(woke) + ", woke up" : time(Store.now() - SystemClock.elapsedRealtime()) + ", restarted", ""},
            {"App opened", opened < 0 ? "--" : "after " + (opened < 120 ? opened + " s" : opened / 60 + " min"), ""},
            {"Welcome voice", voice.replace("Not played: ", "No, "), !voice.endsWith("short stop") && (voice.startsWith("Not played") || voice.startsWith("Volume")) ? "!" : ""},
            {"Home screen", home ? "Car Home" : "Another app", home ? "" : "!"},
            {"Open at every start", !Boot.on(c) ? "Off" : Boot.allowed(c) ? "On" : "Not allowed", Boot.on(c) && !Boot.allowed(c) ? "!" : ""},
            {"Last crash", crash == null ? "None" : crashDay(c), crash == null ? "" : "!"},
        }, {
            {"Song names", media.allowed ? "On" : "Off", media.allowed ? "" : "!"},
            {"Player", player, ""},
            {"Its buttons", buttons, buttons.startsWith("No") ? "!" : ""},
            {"Location", !allowed ? "Not allowed" : gps ? "On" : "Off", allowed && gps ? "" : "!"},
            {"GPS", !allowed || !gps ? "--" : DriveService.kmh < 0 ? "No signal" : DriveService.satellites > 0 ? DriveService.satellites + " satellites" : "Working", ""},
            {"Android Auto", auto, ""},
            {"Ignition signal", on && off ? "On and off" : on ? "On only" : off ? "Off only" : "None seen", ""},
        }};
    }

    static final long LITTLE = 200L << 20;
}

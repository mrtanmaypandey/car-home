package app.carhome.launcher;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;

/** Saved settings, and a clock that can be trusted: many car displays forget the time at every start until they are online. */
final class Store {
    private Store() {}

    /** Satellite time minus time since startup, once known. */
    private static long gpsOffset;

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("car", Context.MODE_PRIVATE); }

    static void satelliteTime(Context c, long utc) {
        if (utc <= 1_790_000_000_000L) return;
        if (gpsOffset == 0 && prefs(c).getLong("alive", 0) > utc) prefs(c).edit().remove("alive").apply(); // Saved while the clock was wrongly ahead.
        gpsOffset = utc - SystemClock.elapsedRealtime();
    }

    static long now() { return gpsOffset != 0 ? gpsOffset + SystemClock.elapsedRealtime() : System.currentTimeMillis(); }

    /** False while the display still shows a date from before the last time it was running. */
    static boolean clockSet(Context c) { return now() >= Math.max(1_790_000_000_000L, prefs(c).getLong("alive", 0)); }

    /** Remembers that the car is on, to know later how long it was off. */
    static void alive(Context c) { if (clockSet(c)) prefs(c).edit().putLong("alive", now()).apply(); }
}

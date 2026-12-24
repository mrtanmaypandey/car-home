package app.carhome.launcher;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;

/** Follows speed and distance by GPS while the car is on, whichever app is in front. */
public class DriveService extends Service implements LocationListener {
    static final Logic.Trip trip = new Logic.Trip();
    static Logic.DriveLog log;
    /** km/h, or -1 without a satellite signal. */
    static double kmh = -1;
    static Runnable onChange;

    private final Handler main = new Handler(Looper.getMainLooper());
    private Location last;
    private long lastFix, lastSave;
    private boolean listening;

    static Logic.DriveLog log(Context c) {
        if (log == null) log = Logic.DriveLog.parse(Store.prefs(c).getString("km", ""));
        return log;
    }

    /** Newer Android allows this only with the location permission, and only from the screen in front. */
    static void start(Context c) {
        if (c.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) return;
        try { c.startForegroundService(new Intent(c, DriveService.class)); } catch (RuntimeException e) { /* Tried again the next time the home screen shows. */ }
    }

    @Override public void onCreate() {
        super.onCreate();
        log(this);
        getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel("drive", "Trip and speed", NotificationManager.IMPORTANCE_MIN));
        try {
            startForeground(1, new Notification.Builder(this, "drive").setSmallIcon(R.drawable.ic_maps).setContentTitle("Following your trip").build());
        } catch (RuntimeException e) { // Android restarted it in the background, which newer versions refuse.
            stopSelf();
            return;
        }
        main.post(tick);
    }

    @Override public int onStartCommand(Intent i, int flags, int id) { listen(); return START_STICKY; }

    /** Closed from the recent apps list: stop using GPS. */
    @Override public void onTaskRemoved(Intent i) { save(); stopSelf(); }

    @Override public void onDestroy() {
        main.removeCallbacks(tick);
        getSystemService(LocationManager.class).removeUpdates(this);
        kmh = -1;
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent i) { return null; }

    private void listen() {
        if (listening || checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) return;
        try {
            getSystemService(LocationManager.class).requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 0, this);
            listening = true;
        } catch (RuntimeException e) { /* No GPS: the screen shows the fuel meter without a speed. */ }
    }

    /** Notices a lost signal, and saves now and then because the power goes without warning. */
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            long t = SystemClock.elapsedRealtime();
            if (t - lastFix > 5000) {
                kmh = -1;
                if (trip.update(t, -1, 0)) save();
                changed();
            }
            if (t - lastSave > 30000) save();
            main.postDelayed(this, 2000);
        }
    };

    @Override public void onLocationChanged(Location l) {
        long t = SystemClock.elapsedRealtime();
        Store.satelliteTime(this, l.getTime());
        double km = 0;
        if (last != null) {
            km = Logic.kmBetween((l.getElapsedRealtimeNanos() - last.getElapsedRealtimeNanos()) / 1e9, last.distanceTo(l), l.hasSpeed(), l.getSpeed(), l.getAccuracy());
        }
        last = l;
        lastFix = t;
        kmh = l.hasSpeed() ? l.getSpeed() * 3.6 : 0;
        if (km > 0) log.add(l.getTime(), km);
        if (trip.update(t, kmh, km)) save();
        changed();
    }

    private void save() {
        lastSave = SystemClock.elapsedRealtime();
        Store.prefs(this).edit().putString("km", log.save()).apply();
        Store.alive(this);
    }

    private static void changed() { if (onChange != null) onChange.run(); }

    @Override public void onStatusChanged(String p, int s, Bundle b) {}
    @Override public void onProviderEnabled(String p) {}
    @Override public void onProviderDisabled(String p) { kmh = -1; }
}

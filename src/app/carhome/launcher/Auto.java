package app.carhome.launcher;

import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Build;

/**
 * Android Auto. A separate free app, Open Headunit, shows the phone's screen. Car Home fetches it if the driver asks,
 * opens it, and hears from it when a phone connects. None of its code is in here.
 */
final class Auto {
    static final String NAME = "Android Auto", APP = "com.andrerinas.headunitrevived", HELP = "carhome.bytanmay.com/android-auto";
    /** The release Car Home installs. Raise all three together: it looks for newer ones only when asked in its own settings. */
    static final String VERSION = "4.2.3";
    static final String FILE = "https://github.com/andreknieriem/open-headunit/releases/download/v." + VERSION + "/com.andrerinas.headunitrevived_" + VERSION + ".apk";
    static final String SHA256 = "820ea2605824c291de0bc6ed36878ebdfc05d06cbd65d51b81181e2f4581ce7e";
    static final int SIZE = 23321723;

    /** A phone is connected. */
    static boolean live;
    /** A phone has just connected and its screen has not opened yet. */
    static boolean waiting;
    /** Runs on the main thread after any of these or Install changed. Set by the home screen that is in front. */
    static Runnable onChange;

    private Auto() {}

    /** Open Headunit is here, in an older version than the one Car Home knows. */
    static boolean older(Context c) {
        try {
            String v = c.getPackageManager().getPackageInfo(APP, 0).versionName;
            return v != null && v.matches("[0-9]+(\\.[0-9]+)+") && Logic.newer(VERSION, v);
        } catch (PackageManager.NameNotFoundException e) { return false; }
    }

    static boolean on(Context c) { return Store.prefs(c).getBoolean("auto", false); }

    /** The app behind the button: the icon the driver chose, else Open Headunit. */
    static String app(Context c) {
        String chosen = Store.prefs(c).getString("auto app", APP);
        if (!chosen.equals(APP)) for (ResolveInfo r : Apps.all(c)) if (Apps.id(r).equals(chosen)) return chosen;
        return APP;
    }

    static String name(Context c) {
        String app = app(c);
        if (app.equals(APP)) return NAME;
        PackageManager pm = c.getPackageManager();
        try { return pm.getActivityInfo(ComponentName.unflattenFromString(app), 0).loadLabel(pm).toString(); } catch (PackageManager.NameNotFoundException e) { return NAME; }
    }

    /** Opens that app. Null without Open Headunit. */
    static Intent open(Context c) {
        String app = app(c);
        return app.equals(APP) ? c.getPackageManager().getLaunchIntentForPackage(APP) : Apps.intent(app);
    }

    /** The phone's screen, as Open Headunit's own notification opens it. With no phone it goes to its main screen. */
    static Intent screen() { return new Intent().setClassName(APP, "com.andrerinas.openheadunit.aap.AapProjectionActivity"); }

    static void changed() { if (onChange != null) onChange.run(); }

    // ---- Is a phone connected? ----
    static void listen(Context c) {
        IntentFilter f = new IntentFilter(APP + ".SESSION_STATE");
        if (Build.VERSION.SDK_INT >= 33) c.registerReceiver(phone, f, Context.RECEIVER_EXPORTED); else c.registerReceiver(phone, f);
    }

    static void stop(Context c) { c.unregisterReceiver(phone); }

    /** Open Headunit tells every app. Another app could pretend to be it, so this may only ever open Open Headunit. */
    private static final BroadcastReceiver phone = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            String state;
            try { state = i.getStringExtra("state"); } catch (RuntimeException e) { return; }
            waiting = "connected".equals(state);
            live = waiting || "projecting".equals(state);
            changed();
        }
    };

    /** Open Headunit says nothing if Android stops it by force, so it is asked. Only while a phone was last heard of: asking would start it. */
    static void check(Context c) {
        if (!live) return;
        Intent ask = new Intent("com.andrerinas.openheadunit.ACTION_QUERY_STATE").setClassName(APP, "com.andrerinas.openheadunit.automation.AutomationReceiver").addFlags(Intent.FLAG_RECEIVER_FOREGROUND);
        c.sendOrderedBroadcast(ask, null, new BroadcastReceiver() {
            @Override public void onReceive(Context x, Intent i) {
                String said = getResultData();
                if (said != null && said.contains("\"connected\":true")) return;
                live = waiting = false;
                changed();
            }
        }, null, 0, null, null);
    }
}

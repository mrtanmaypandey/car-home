package app.carhome.launcher;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Downloads an app and hands it to Android, which asks the driver before it installs.
 * Only after a tap, and only for two apps: a newer Car Home, and Open Headunit.
 */
final class Install {
    /** Each release must be tagged v1.2.3 and hold a file CarHome-1.2.3.apk, or displays can't find it. */
    private static final String RELEASES = "https://github.com/mrtanmaypandey/car-home/releases/";

    /** The app that percent is about, and the session Android has of it, else -1. */
    private static String app = "";
    private static volatile int session = -1;
    /** 0 to 100 from the tap until Android answers, else -1. Shown once a second. */
    static volatile int percent = -1;
    /** Car Home was looked up and this is the newest. */
    static boolean newest;
    /** Android's question whether to install, until the driver has seen it, and the app it is about. */
    static Intent question;
    static String asksFor;
    /** When that question was opened, else 0. A slow display takes a while to show it, and a second tap would start over. */
    static long asked;
    /** What the driver should know, until it has been shown. */
    static String message;
    private static final Handler main = new Handler(Looper.getMainLooper());

    private Install() {}

    static int percent(String pkg) { return pkg.equals(app) ? percent : -1; }

    /** How far Android says an install is: it has the whole file at .8, and the driver has said yes at .9. The same from Android 8 to 16. */
    private static final float WHOLE = .79f, AGREED = .85f;

    /** The driver has said yes and Android is at work. */
    static boolean running(Context c, String pkg) {
        for (PackageInstaller.SessionInfo s : c.getPackageManager().getPackageInstaller().getMySessions()) if (pkg.equals(s.getAppPackageName()) && s.getProgress() > AGREED) return true;
        return false;
    }

    static void start(Context any, String pkg) {
        if (percent >= 0) {
            if (!pkg.equals(app)) { message = "Wait until the other download has finished"; Auto.changed(); }
            return;
        }
        if (asked != 0 && SystemClock.elapsedRealtime() - asked < 5000) return;
        Context c = any.getApplicationContext();
        boolean self = pkg.equals(c.getPackageName());
        app = pkg;
        percent = 0;
        session = -1;
        newest = false;
        Auto.changed();
        new Thread(() -> {
            boolean asked = false, same = false;
            String wrong = null;
            try {
                if (!running(c, pkg)) {
                    if (!self) {
                        if (!askAgain(c, pkg, true)) fetch(c, pkg, Auto.FILE, Auto.SIZE, Auto.SHA256);
                        asked = true;
                    } else {
                        String there = Logic.release(address(RELEASES + "latest"));
                        same = !Logic.newer(there, version(c));
                        if (!same) {
                            askAgain(c, pkg, false);
                            // Android itself refuses an update that isn't signed with the same key as this app.
                            fetch(c, pkg, RELEASES + "download/v" + there + "/CarHome-" + there + ".apk", 0, null);
                            asked = true;
                        }
                    }
                }
            } catch (IOException | RuntimeException e) {
                asked = false;
                wrong = self ? "Couldn't get the update. Check the internet, the date and the free space" : "Couldn't download it. Check the internet, the date and the free space";
            }
            boolean wait = asked, done = same;
            String said = wrong;
            main.post(() -> {
                if (!wait) percent = -1;
                if (said != null) message = said;
                newest = done;
                Auto.changed();
            });
        }).start();
    }

    static String version(Context c) {
        try { return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName; } catch (PackageManager.NameNotFoundException e) { return ""; }
    }

    /** Where a page leads in the end. GitHub sends "latest" on to the newest release, whose name is in its address. */
    private static String address(String page) throws IOException {
        HttpURLConnection h = open(page);
        try {
            h.setRequestMethod("HEAD");
            int code = h.getResponseCode();
            if (code != 200) throw new IOException("GitHub answered " + code);
            return h.getURL().getPath();
        } finally {
            h.disconnect();
        }
    }

    private static HttpURLConnection open(String url) throws IOException {
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
        h.setConnectTimeout(20000);
        h.setReadTimeout(20000);
        h.setRequestProperty("User-Agent", "CarHome"); // Else Android sends the display's model.
        h.setRequestProperty("Accept-Encoding", "identity"); // Else the size may be missing.
        return h;
    }

    /** True if Android has the whole file already, because its question was closed: it asks again, and nothing is downloaded twice. Anything else left over is thrown away. */
    private static boolean askAgain(Context c, String pkg, boolean keep) {
        PackageInstaller installer = c.getPackageManager().getPackageInstaller();
        for (PackageInstaller.SessionInfo old : installer.getMySessions()) {
            if (!pkg.equals(old.getAppPackageName())) continue;
            try {
                if (keep && old.getProgress() > WHOLE) {
                    try (PackageInstaller.Session s = installer.openSession(old.getSessionId())) { commit(c, s, old.getSessionId(), pkg); }
                    return true;
                }
                installer.abandonSession(old.getSessionId()); // It still takes up space.
            } catch (IOException | RuntimeException e) { /* Already gone. */ }
        }
        return false;
    }

    /** Android's answers come to the receiver below, which reads the app from the action. */
    private static void commit(Context c, PackageInstaller.Session s, int id, String pkg) {
        session = id;
        if (pkg.equals(c.getPackageName())) Store.prefs(c).edit().putBoolean("updating", true).commit(); // Android stops this app without warning.
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0); // Android writes its answer into it.
        s.commit(PendingIntent.getBroadcast(c, 0, new Intent(c, Answer.class).setAction(pkg), flags).getIntentSender());
    }

    /** With a sum, only that exact file goes to Android. A size of 0 means the one GitHub gives. */
    private static void fetch(Context c, String pkg, String url, int size, String sha256) throws IOException {
        PackageInstaller installer = c.getPackageManager().getPackageInstaller();
        HttpURLConnection h = open(url);
        int id = -1;
        try (InputStream in = h.getInputStream()) {
            int all = size > 0 ? size : h.getContentLength();
            if (all <= 0) throw new IOException("No size");
            PackageInstaller.SessionParams p = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
            p.setAppPackageName(pkg);
            p.setSize(all);
            id = installer.createSession(p);
            try (PackageInstaller.Session s = installer.openSession(id)) {
                try (OutputStream out = s.openWrite("app", 0, all)) {
                    Logic.copyExactly(in, out, all, sha256, n -> percent = n);
                    s.fsync(out);
                }
                commit(c, s, id, pkg);
                id = -1;
            }
        } finally {
            h.disconnect();
            if (id >= 0) installer.abandonSession(id);
        }
    }

    /** Android's answers while installing, and its notice after an update of Car Home. Not exported, so no other app can send one. */
    public static final class Answer extends BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) {
            if (Intent.ACTION_MY_PACKAGE_REPLACED.equals(i.getAction())) { updated(c); return; }
            int status = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
            boolean now = i.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1) == session; // Else it is about the other app, or a leftover that was thrown away.
            if (now) { percent = -1; asked = 0; }
            boolean self = c.getPackageName().equals(i.getAction());
            if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                question = i.getParcelableExtra(Intent.EXTRA_INTENT);
                asksFor = i.getAction();
            } else if (status != PackageInstaller.STATUS_SUCCESS && status != PackageInstaller.STATUS_FAILURE_ABORTED) {
                message = status == PackageInstaller.STATUS_FAILURE_STORAGE ? "Not enough free space. Remove an app or some files and try again" : self ? "This display didn't install the update. Get it from carhome.bytanmay.com/setup" : "This display didn't install it. The page under How to connect has other ways";
            }
            Auto.changed();
        }

        /** Runs in the new version. Up to Android 9 another home screen may have come up while this one was being replaced. */
        private static void updated(Context c) {
            message = "Car Home is now version " + version(c);
            boolean asked = Store.prefs(c).getBoolean("updating", false);
            Store.prefs(c).edit().remove("updating").apply();
            if (asked && Build.VERSION.SDK_INT < 29) {
                Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                ResolveInfo r = c.getPackageManager().resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY);
                // Android opens a named screen as an ordinary app. As the home screen it must stay unnamed, or there would be two of it.
                if (r == null || !r.activityInfo.packageName.equals(c.getPackageName())) home.setClass(c, HomeActivity.class);
                c.startActivity(home);
            }
            Auto.changed();
        }
    }
}

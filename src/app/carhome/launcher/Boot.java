package app.carhome.launcher;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;

/** Opens Car Home after the display started, if the driver switched that on. Some displays bring their own home screen back at every start. */
public class Boot extends BroadcastReceiver {
    static boolean on(Context c) { return Store.prefs(c).getBoolean("open at start", false); }

    /** Newer Android lets an app open itself only with this permission. */
    static boolean allowed(Context c) { return Build.VERSION.SDK_INT < 29 || Settings.canDrawOverlays(c); }

    @Override public void onReceive(Context any, Intent i) {
        if (!Intent.ACTION_BOOT_COMPLETED.equals(i.getAction())) return;
        Context c = any.getApplicationContext();
        if (!on(c)) return;
        PendingResult wait = goAsync();
        // The display's own home screen may still be opening, even over Car Home. The later one stays in front.
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            try { if (!Obd.home) c.startActivity(new Intent(c, HomeActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (RuntimeException e) { /* This display doesn't let apps open themselves. */ }
            wait.finish();
        }, 4000);
    }
}

package app.carhome.launcher;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** Finds the apps on this display. Car displays differ, so nothing here depends on one maker's apps. */
final class Apps {
    static final String FUEL = "fuellog.mileage", GOOGLE_MAPS = "com.google.android.apps.maps";
    static final int VIDEOS = 0, MUSIC = 1, THIRD = 2, BLUETOOTH = 3;
    private static final String[] MAPS = {GOOGLE_MAPS, "com.google.android.apps.mapslite", "com.waze", "com.mmi.maps", "app.organicmaps", "net.osmand", "net.osmand.plus"};
    private static final String[][] FIRST = {
        {"com.google.android.youtube", "org.schabi.newpipe", "InfinityLoop1309.NewPipeEnhanced", "org.videolan.vlc"},
        {"com.spotify.music", "com.google.android.apps.youtube.music", "com.jio.media.jiobeats", "com.gaana", "com.metrolist.music", "org.oxycblt.auxio"},
        {FUEL}, {},
    };
    /** Makers name their own apps differently, but nearly always with one of these words. */
    private static final Pattern[] LIKE = {
        Pattern.compile("video"), Pattern.compile("music"), Pattern.compile("radio|\\.fm(\\.|$)"), Pattern.compile("bluetooth|\\.bt(\\.|$)|btphone"),
    };
    private static final Map<String, Object[]> KNOWN = new HashMap<>();
    static {
        Object[][] k = {
            {FUEL, "Fuel log", R.drawable.ic_pump}, {"com.android.settings", "Settings", R.drawable.ic_settings}, {"com.android.vending", "Play Store", R.drawable.ic_store},
            {GOOGLE_MAPS, "Google Maps", R.drawable.ic_pin}, {"com.android.chrome", "Chrome", R.drawable.ic_web}, {"com.android.bluetooth", "Bluetooth", R.drawable.ic_bluetooth},
        };
        for (Object[] o : k) KNOWN.put((String) o[0], new Object[] {o[1], o[2]});
    }

    static final class App {
        String name, id;
        int icon;
        Drawable own;
        boolean hidden;
        Intent intent() { return Apps.intent(id); }
    }

    private Apps() {}

    static Intent intent(String id) { return new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(ComponentName.unflattenFromString(id)); }

    static List<ResolveInfo> all(Context c) {
        List<ResolveInfo> out = new ArrayList<>(c.getPackageManager().queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0));
        out.removeIf(r -> r.activityInfo.packageName.equals(c.getPackageName()));
        return out;
    }

    static String id(ResolveInfo r) { return new ComponentName(r.activityInfo.packageName, r.activityInfo.name).flattenToString(); }

    static Set<String> hidden(Context c) { return new HashSet<>(Store.prefs(c).getStringSet("hidden", new HashSet<>())); }

    /** Slow with many apps: not for the main thread. */
    static List<App> list(Context c, boolean withHidden) {
        PackageManager pm = c.getPackageManager();
        Set<String> hidden = hidden(c);
        List<App> out = new ArrayList<>();
        for (ResolveInfo r : all(c)) {
            App a = new App();
            a.id = id(r);
            a.hidden = hidden.contains(a.id);
            if (a.hidden && !withHidden) continue;
            Object[] k = KNOWN.get(r.activityInfo.packageName);
            a.name = k != null ? (String) k[0] : r.loadLabel(pm).toString();
            if (k != null) a.icon = (Integer) k[1]; else a.own = r.loadIcon(pm);
            out.add(a);
        }
        out.sort((a, b) -> a.name.compareToIgnoreCase(b.name));
        return out;
    }

    static String name(Context c, String pkg) {
        Object[] k = KNOWN.get(pkg);
        if (k != null) return (String) k[0];
        try { return c.getPackageManager().getApplicationLabel(c.getPackageManager().getApplicationInfo(pkg, 0)).toString(); } catch (PackageManager.NameNotFoundException e) { return "another app"; }
    }

    static String pkg(String id) { return id.substring(0, id.indexOf('/')); }

    static boolean installed(Context c, String pkg) { return c.getPackageManager().getLaunchIntentForPackage(pkg) != null; }

    /** The app for one of the four buttons: the driver's choice, else a likely one, else null. */
    static String button(Context c, int slot) {
        List<ResolveInfo> all = all(c);
        String chosen = Store.prefs(c).getString("button " + slot, null);
        if (chosen != null) for (ResolveInfo r : all) if (id(r).equals(chosen)) return chosen;
        for (String pkg : FIRST[slot]) for (ResolveInfo r : all) if (r.activityInfo.packageName.equals(pkg)) return id(r);
        for (ResolveInfo r : all) if (LIKE[slot].matcher(r.activityInfo.packageName.toLowerCase(Locale.ROOT)).find()) return id(r);
        return null;
    }

    /** The package used for maps, or null to let Android choose. */
    static String maps(Context c) {
        String chosen = Store.prefs(c).getString("maps", null);
        return chosen != null && installed(c, chosen) ? chosen : anyMap(c);
    }

    /**
     * A known maps app, or null to let Android choose. With Open Headunit on the display Android may not, because that
     * answers for places too but only opens itself: then it is the driver's usual one, else any, else null for none.
     */
    static String anyMap(Context c) {
        for (String m : MAPS) if (installed(c, m)) return m;
        if (!installed(c, Auto.APP)) return null;
        PackageManager pm = c.getPackageManager();
        List<ResolveInfo> can = new ArrayList<>(pm.queryIntentActivities(place(""), PackageManager.MATCH_DEFAULT_ONLY));
        ResolveInfo usual = pm.resolveActivity(place(""), PackageManager.MATCH_DEFAULT_ONLY);
        if (usual != null) can.add(0, usual); // Without a usual one this is Android's own chooser, which has no icon.
        for (ResolveInfo r : can) {
            String pkg = r.activityInfo.packageName;
            if (!pkg.equals(Auto.APP) && installed(c, pkg)) return pkg;
        }
        return null;
    }

    static Intent search(Context c, String what) { return place(what).setPackage(maps(c)); }

    static Intent place(String to) { return new Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(to))); }

    /** Turn-by-turn where the maps app allows it; other apps show the place first. */
    static Intent directions(Context c, String to) {
        String m = maps(c);
        boolean point = to.matches("-?[0-9.]+,-?[0-9.]+");
        if (GOOGLE_MAPS.equals(m) || "com.google.android.apps.mapslite".equals(m)) return new Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=" + Uri.encode(to))).setPackage(m);
        if ("com.waze".equals(m) && point) return new Intent(Intent.ACTION_VIEW, Uri.parse("https://waze.com/ul?ll=" + to + "&navigate=yes")).setPackage(m);
        return new Intent(Intent.ACTION_VIEW, Uri.parse(point ? "geo:" + to + "?q=" + to : "geo:0,0?q=" + Uri.encode(to))).setPackage(m);
    }
}

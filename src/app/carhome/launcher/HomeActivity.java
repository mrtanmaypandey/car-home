package app.carhome.launcher;

import android.Manifest;
import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.location.Location;
import android.location.LocationManager;
import android.media.AudioManager;
import android.media.session.MediaController;
import android.media.session.PlaybackState;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.PathInterpolator;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TimeZone;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** The home screen. All positions are in the units of {@link Logic.Grid}, which fits them to any display. */
public class HomeActivity extends Activity {
    private static final int LOCATION = 1, PICTURE = 2, SOUND = 3, HOME = 4, BLUETOOTH = 5, FILES = 6;
    private static final String NO_PAGE = "Press the home button and choose Car Home";
    private static final int[] LIMITS = {0, 40, 50, 60, 70, 80, 90, 100, 110, 120, 130};

    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService background = Executors.newSingleThreadExecutor();
    private Palette p;
    private Typeface figures, bold, medium;
    /** Fills the window; root is drawn again inside it whenever the size changes. */
    private FrameLayout frame;
    private FrameLayout root;
    private Logic.Grid grid = new Logic.Grid(1280, 660);
    private Gauge gauge;
    private TextView range, rangeText, song, songState, aqi, aqiWord, wxTitle, wxText, muteText;
    private final TextView[] stat = new TextView[3], statText = new TextView[3], rowTitle = new TextView[2], rowText = new TextView[2];
    private final ImageView[] rowIcon = new ImageView[2];
    private ImageView prev, play, next, wxIcon, muteIcon, appsIcon;
    private TextView appsText, autoText, autoValue, updateValue;
    private final TextView[] pickValue = new TextView[Picks.ALL.length];
    private String autoName;
    /** The page with engine data: six figures, a line about the plug, and what was on it when it was drawn. */
    private final TextView[] engine = new TextView[6];
    private TextView engineText;
    private String engineShown;
    private int wxTop;
    private View aqiStripe, wxPanel, weatherTile, muteTile;
    private FrameLayout sheet;
    private String sheetName;
    /** The pages that led to the open one, itself last. Back goes the same way. */
    private final java.util.ArrayList<String> trail = new java.util.ArrayList<>();
    /** The screen is being drawn again, so the open page must not slide in once more. */
    private boolean redraw;
    private int filesFor;
    /** When another app was asked to choose a file, else 0. */
    private long picking;
    /** The question whether Car Home may be the home screen. In front of everything else, and null when it is not asked. */
    private FrameLayout offer;

    /** The start-up screen while it plays, else null, and until when it may still begin. */
    private Intro intro;
    private long introBy;
    private float gaugeX, gaugeY;

    private Media media;
    private Fuel fuel;
    private Weather weather;
    private boolean fuelLog;
    private boolean visible, fetching, reading, muted, showHidden;
    private long nextWeather, fuelRead, asked;

    // ---- Life ----
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        Diag.watch(this);
        bold = font("barlow_semibold.ttf", "sans-serif-medium");
        medium = font("barlow_medium.ttf", "sans-serif-medium");
        figures = font("barlow_semicondensed.ttf", "sans-serif-condensed");
        Logic.units = Store.prefs(this).getInt("units", Logic.METRIC); // Kilometres everywhere, until the driver changes it.
        Logic.h24 = android.text.format.DateFormat.is24HourFormat(this);
        media = new Media(this, this::showMedia);
        fuel = Fuel.saved(this);
        fuelLog = Fuel.installed(this);
        weather = Weather.saved(this);
        DriveService.log(this);
        Auto.listen(this);
        frame = new FrameLayout(this);
        frame.setBackgroundColor(Color.BLACK);
        // Newer Android draws apps behind its own bars; keep clear of them.
        frame.setOnApplyWindowInsetsListener((v, i) -> {
            v.setPadding(i.getSystemWindowInsetLeft(), i.getSystemWindowInsetTop(), i.getSystemWindowInsetRight(), i.getSystemWindowInsetBottom());
            return i;
        });
        frame.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> main.post(this::fit));
        setContentView(frame);
        if (Store.prefs(this).getBoolean("muted", false)) volume(true); // The power went while muted.
        Store.prefs(this).edit().putBoolean("muted", false).apply();
        Welcome.started = () -> main.post(() -> { introBy = SystemClock.elapsedRealtime() + 30000; playIntro(); });
        Welcome.maybe(getApplicationContext());
        Welcome.listen(this);
    }

    /** Lays the screen out again if the room for it changed: first start, turned, or split screen. */
    private void fit() {
        int w = frame.getWidth() - frame.getPaddingLeft() - frame.getPaddingRight(), h = frame.getHeight() - frame.getPaddingTop() - frame.getPaddingBottom();
        if (w <= 0 || h <= 0 || root != null && root.getTag().equals(w + "x" + h)) return;
        grid = new Logic.Grid(w, h);
        rebuild();
        root.setTag(w + "x" + h);
        boolean fresh = !Store.prefs(this).getBoolean("set up", false);
        if (sheet == null && fresh) openSetup();
        // Asked once, and never on the move. After that it is a line in Settings.
        if (!fresh && offer == null && DriveService.trip.mode != Logic.Trip.DRIVE && !Home.on(this) && (!Store.prefs(this).getBoolean("home asked", false) || lost())) offerHome();
        playIntro();
    }

    /** Once after the car starts, and only over the plain home screen of a car that stands still. */
    private void playIntro() {
        if (intro != null || !visible || root == null || SystemClock.elapsedRealtime() > introBy) return;
        introBy = 0;
        if (!Store.prefs(this).getBoolean("intro", true) || sheet != null || offer != null || DriveService.trip.mode == Logic.Trip.DRIVE) return;
        showCar();
        java.util.Calendar now = java.util.Calendar.getInstance();
        now.setTimeInMillis(Store.now());
        boolean set = Store.clockSet(this), level = fuelLog && !"--".contentEquals(range.getText());
        String below = level ? range.getText() + (fuel.cng() ? " of CNG left" : " of fuel left") : set ? new java.text.SimpleDateFormat(Logic.h24 ? "HH:mm" : "h:mm a", Locale.ENGLISH).format(now.getTime()) : "";
        intro = new Intro(this, p, gauge, CarArt.chosen(this), figures, medium, set ? Logic.greeting(now.get(java.util.Calendar.HOUR_OF_DAY)) : "Welcome", below, grid.scale, gaugeX, gaugeY, this::endIntro);
        frame.addView(intro, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        intro.start();
    }

    private void endIntro() {
        if (intro == null) return;
        Intro i = intro;
        intro = null;
        frame.removeView(i);
    }

    /** It was the home screen once, and the display has put its own back since. Asked once. */
    private boolean lost() { return Store.prefs(this).getBoolean("was home", false) && !Boot.on(this); }

    private Typeface font(String file, String otherwise) {
        try { return Typeface.createFromAsset(getAssets(), file); } catch (RuntimeException e) { return Typeface.create(otherwise, otherwise.endsWith("condensed") ? Typeface.BOLD : Typeface.NORMAL); }
    }

    @Override protected void onResume() {
        super.onResume();
        visible = true;
        Install.asked = 0; // The driver is back from it.
        Logic.h24 = android.text.format.DateFormat.is24HourFormat(this);
        DriveService.start(this);
        DriveService.onChange = this::showCar;
        media.start();
        boolean had = fuelLog;
        fuelLog = Fuel.installed(this);
        boolean other = had != fuelLog || autoText != null && !autoName.equals(Auto.name(this)); // An app came or went.
        if (root != null && other) rebuild();
        else if (root != null && "Settings".equals(sheetName)) openSettings();
        if (Home.on(this)) {
            if (offer != null) closeOffer();
            Store.prefs(this).edit().putBoolean("was home", true).apply();
        }
        Auto.onChange = this::showAuto;
        if (Auto.NAME.equals(sheetName)) openAuto();
        if (Picks.NAME.equals(sheetName)) openPicks();
        if (Obd.NAME.equals(sheetName)) openEngine();
        if (Diag.NAME.equals(sheetName)) openDiag();
        if (SETUP.equals(sheetName)) openSetup();
        Obd.home = true;
        Obd.start(this);
        showAuto();
        Auto.check(this);
        if (fuelLog && SystemClock.elapsedRealtime() > fuelRead) readFuel();
        if (!fuelLog) DriveService.log(this).forgetBefore(Store.now() - 40 * 86400000L);
        main.removeCallbacks(everySecond);
        main.post(everySecond);
        playIntro();
    }

    @Override protected void onPause() {
        visible = Obd.home = Obd.open = false;
        if (intro != null) { // Something came in front, such as the display's own home screen. It may play once more if that goes soon.
            intro.finish();
            introBy = SystemClock.elapsedRealtime() + 15000;
        }
        DriveService.onChange = Auto.onChange = null;
        main.removeCallbacks(everySecond);
        media.stop();
        super.onPause();
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        // Choosing Car Home as the home screen opens it again. The steps after that one are still to come.
        if (trail.contains(SETUP) && !Store.prefs(this).getBoolean("set up", false)) openSetup(); else closeSheet();
    }

    @Override protected void onDestroy() {
        if (muted) muted(false);
        audio().abandonAudioFocus(focus);
        Auto.stop(this);
        Welcome.stop(this);
        Welcome.started = null;
        Obd.stop();
        background.shutdown();
        super.onDestroy();
    }

    @Override public void onRequestPermissionsResult(int code, String[] names, int[] results) {
        if (code == BLUETOOTH) {
            if (SystemClock.elapsedRealtime() - asked < 500 && !Obd.allowed(this)) go(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.fromParts("package", getPackageName(), null)));
            if (Obd.NAME.equals(sheetName)) openEngine();
            return;
        }
        if (code == FILES) {
            if (Old.allowed(this, Manifest.permission.READ_EXTERNAL_STORAGE)) openFiles(filesFor);
            else if (SystemClock.elapsedRealtime() - asked < 500) go(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.fromParts("package", getPackageName(), null)));
            else say("Allow storage, so Car Home can show your files");
            return;
        }
        DriveService.start(this);
        // An answer this quick means Android showed nothing, because it was refused for good. Only the system's own page can allow it now.
        if (SystemClock.elapsedRealtime() - asked < 500 && !located() && Build.VERSION.SDK_INT >= 23 && !shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION)) {
            go(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.fromParts("package", getPackageName(), null)));
        }
        nextWeather = 0;
        if ("Settings".equals(sheetName)) openSettings();
        if (SETUP.equals(sheetName)) openSetup();
    }

    /** Location can be allowed for Car Home and still be switched off for the whole display. */
    private boolean gps() {
        try { return ((LocationManager) getSystemService(LOCATION_SERVICE)).isProviderEnabled(LocationManager.GPS_PROVIDER); } catch (RuntimeException e) { return false; }
    }

    private boolean located() { return Old.allowed(this, Manifest.permission.ACCESS_FINE_LOCATION); }

    @Override public void onBackPressed() { if (intro != null) intro.finish(); else if (offer != null) closeOffer(); else back(); }

    private final Runnable everySecond = new Runnable() {
        @Override public void run() {
            if (!visible) return;
            main.postDelayed(this, 1000 - SystemClock.elapsedRealtime() % 1000);
            if (root == null) return;
            if (intro == null && wantLight() != p.light) rebuild();
            showCar();
            Obd.open = Obd.NAME.equals(sheetName);
            if (Obd.open) showEngine();
            if (Install.percent >= 0 || Auto.NAME.equals(sheetName) || Picks.NAME.equals(sheetName) || "Settings".equals(sheetName)) showAuto();
            long t = SystemClock.elapsedRealtime();
            if (t > nextWeather && !fetching) fetchWeather();
        }
    };

    // ---- Background work ----
    private void readFuel() {
        if (reading) return;
        reading = true;
        background.execute(() -> {
            Fuel f = Fuel.read(getApplicationContext());
            main.post(() -> {
                reading = false;
                fuelRead = SystemClock.elapsedRealtime() + (f == null ? 0 : 30 * 60000);
                if (f == null) return;
                fuel = f;
                if (f.has("as_of")) DriveService.log(this).forgetBefore(f.time("as_of"));
                showCar();
            });
        });
    }

    private void fetchWeather() {
        double[] at = place();
        if (at == null) { nextWeather = SystemClock.elapsedRealtime() + 10000; showWeather(); return; }
        fetching = true;
        background.execute(() -> {
            Weather w = Weather.fetch(getApplicationContext(), at[0], at[1]);
            main.post(() -> {
                fetching = false;
                // Offline right after startup is normal: the connection takes a moment.
                nextWeather = SystemClock.elapsedRealtime() + (w == null ? 20000 : 15 * 60000);
                if (w != null) weather = w;
                showWeather();
            });
        });
    }

    /** Last known position, else the one saved before, else null. */
    private double[] place() {
        Location best = null;
        try {
            LocationManager m = ((LocationManager) getSystemService(LOCATION_SERVICE));
            for (String provider : m.getProviders(true)) {
                Location l = m.getLastKnownLocation(provider);
                if (l != null && (best == null || l.getElapsedRealtimeNanos() > best.getElapsedRealtimeNanos())) best = l;
            }
        } catch (SecurityException e) { /* Not allowed yet. */ }
        if (best != null) Store.prefs(this).edit().putFloat("lat", (float) best.getLatitude()).putFloat("lon", (float) best.getLongitude()).apply();
        if (!Store.prefs(this).contains("lat")) return null;
        return new double[] {Store.prefs(this).getFloat("lat", 0), Store.prefs(this).getFloat("lon", 0)};
    }

    /** Light by day and dark by night. The button overrides that until the next sunrise or sunset. */
    private boolean wantLight() {
        boolean day = Store.prefs(this).getBoolean("day", false);
        if (Store.clockSet(this)) {
            int hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
            boolean now = Store.prefs(this).contains("lat") ? Logic.isDay(Store.now(), Store.prefs(this).getFloat("lat", 0), Store.prefs(this).getFloat("lon", 0)) : hour >= 7 && hour < 18;
            if (now != day || !Store.prefs(this).contains("day")) Store.prefs(this).edit().putBoolean("day", now).remove("light").apply();
            day = now;
        }
        return Store.prefs(this).getBoolean("light", day);
    }

    // ---- Building blocks ----
    private int px(float units) { return Math.round(units * grid.scale); }

    private <V extends View> V put(ViewGroup in, V v, int x, int y, int w, int h) {
        FrameLayout.LayoutParams l = new FrameLayout.LayoutParams(Math.max(1, px(x + w) - px(x)), Math.max(1, px(y + h) - px(y)));
        l.leftMargin = px(x);
        l.topMargin = px(y);
        in.addView(v, l);
        return v;
    }

    private FrameLayout panel(int which) { int[] a = grid.at[which]; return panel(root, a[0], a[1], a[2], a[3]); }

    private FrameLayout panel(ViewGroup in, int x, int y, int w, int h) {
        FrameLayout f = new FrameLayout(this);
        GradientDrawable g = new GradientDrawable();
        g.setColor(p.panel);
        g.setCornerRadius(px(14));
        f.setBackground(g);
        f.setClipToOutline(true);
        return put(in, f, x, y, w, h);
    }

    private TextView text(ViewGroup in, String s, int x, int y, int w, int h, int size, Typeface face, int colour, int gravity) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, px(size));
        t.setTypeface(face);
        t.setTextColor(colour);
        t.setIncludeFontPadding(false);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setGravity(gravity | Gravity.CENTER_VERTICAL);
        t.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return put(in, t, x, y, w, h);
    }

    private ImageView icon(ViewGroup in, int res, int x, int y, int size, int colour) {
        ImageView i = new ImageView(this);
        i.setScaleType(ImageView.ScaleType.FIT_CENTER);
        i.setImageResource(res);
        i.setImageTintList(ColorStateList.valueOf(colour));
        return put(in, i, x, y, size, size);
    }

    private FrameLayout button(ViewGroup in, String label, int x, int y, int w, int h, Runnable tap) {
        FrameLayout b = new FrameLayout(this);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x4796786E), null, new ColorDrawable(Color.WHITE)));
        b.setContentDescription(label);
        b.setOnClickListener(v -> tap.run());
        return put(in, b, x, y, w, h);
    }

    private void line(ViewGroup in, int x, int y, int w, int h) {
        View v = new View(this);
        v.setBackgroundColor(p.line);
        put(in, v, x, y, w, h);
    }

    private static void set(TextView t, String s) { if (!TextUtils.equals(t.getText(), s)) t.setText(s); }

    private static void tint(ImageView i, int colour) { i.setImageTintList(ColorStateList.valueOf(colour)); }

    // ---- The screen ----
    /** Draws everything again in new colours or units, keeping an open sheet open. */
    private void rebuild() {
        String open = sheetName;
        ScrollView list = sheet == null ? null : sheet.findViewWithTag("list") instanceof ScrollView ? (ScrollView) sheet.findViewWithTag("list") : null;
        int at = list == null ? 0 : list.getScrollY();
        build();
        fitTag();
        redraw = true;
        if (open == null || !open(open)) trail.clear();
        redraw = false;
        if (at > 0 && sheet != null && sheet.findViewWithTag("list") instanceof ScrollView) scrollTo((ScrollView) sheet.findViewWithTag("list"), at);
    }

    private static void scrollTo(ScrollView list, int at) { list.post(() -> list.scrollTo(0, at)); }

    /** Opens a page by its name. False for one that only makes sense where it was opened, such as a list to choose from. */
    private boolean open(String name) {
        switch (name) {
            case SETUP: openSetup(); return true;
            case "Settings": openSettings(); return true;
            case "All apps": openApps(); return true;
            case Auto.NAME: openAuto(); return true;
            case Obd.NAME: openEngine(); return true;
            case Picks.NAME: openPicks(); return true;
            case "Your car": openCar(); return true;
            case "Welcome voice": openVoice(); return true;
            case Diag.NAME: openDiag(); return true;
            case "About and privacy": openAbout(); return true;
            default:
                if (!name.matches("[PCBU][0-3][0-9A-F]{3}")) return false;
                openFault(name);
                return true;
        }
    }

    /** One page back, or to the home screen from the first. */
    private void back() {
        while (trail.size() > 1) {
            trail.remove(trail.size() - 1);
            if (open(trail.get(trail.size() - 1))) return;
        }
        closeSheet();
    }

    private void build() {
        if (intro != null) { intro.finish(); introBy = SystemClock.elapsedRealtime() + 5000; } // Its meter is about to go. Start again on the new one.
        p = new Palette(wantLight());
        sheet = null;
        sheetName = null;
        root = new FrameLayout(this);
        root.setTag("");
        root.setBackgroundColor(p.bg);
        frame.setBackgroundColor(p.light ? Color.BLACK : p.bg);

        // The car, the meter around it, and three figures.
        int w = grid.at[Logic.CAR][2], h = grid.at[Logic.CAR][3];
        FrameLayout car = panel(Logic.CAR);
        float g = Math.min(1.7f, Math.min(w / 440f, (h - 258) / 370f));
        int gw = Math.round(440 * g), gh = Math.round(370 * g), base = h - 128, up = Math.round(338 * g), top = Math.max(0, (base - up - 134) / 2);
        gauge = put(car, new Gauge(this, p, figures, bold, CarArt.chosen(this), g * grid.scale), (w - gw) / 2, top, gw, gh);
        gaugeX = px(grid.at[Logic.CAR][0]) + px((w - gw) / 2);
        gaugeY = px(grid.at[Logic.CAR][1]) + px(top);
        boolean plug = Obd.plug(this) != null;
        button(car, plug ? "Open engine data" : "Choose your car", 0, 0, w, top + up, plug ? this::openEngine : this::openCar);
        FrameLayout level = button(car, "Fuel left", 0, top + up, w, 130, () -> {
            if (!fuelLog) openCar(); else if (fuel.has("litres_left")) nearby(fuel.cng() ? "CNG station" : "fuel station"); else openFuel("refuel");
        });
        range = text(level, "", 0, 16, w, 84, 72, figures, p.ink, Gravity.CENTER);
        rangeText = text(level, "", 0, 100, w, 29, 24, medium, p.ink, Gravity.CENTER);
        line(car, 20, base, w - 40, 2);
        for (int i = 0; i < 3; i++) {
            int x = 20 + i * (w - 40) / 3, sw = (w - 40) / 3;
            stat[i] = text(car, "", x, base + 20, sw, 42, 36, figures, p.ink, Gravity.CENTER);
            statText[i] = text(car, "", x, base + 62, sw, 24, 19, medium, p.soft, Gravity.CENTER);
        }
        button(car, "Figures", 0, base + 2, w, 126, () -> { if (fuelLog) openFuel("dashboard"); });

        // Maps, with two places.
        w = grid.at[Logic.MAP][2];
        h = grid.at[Logic.MAP][3] - 96;
        FrameLayout go = panel(Logic.MAP);
        String maps = Apps.maps(this), mapsName = maps == null ? "your maps app" : Apps.name(this, maps);
        autoText = null;
        if (Auto.on(this)) { // Two equal buttons.
            half(go, 0, "Map", mapsName, R.drawable.ic_maps, this::openMaps);
            line(go, w / 2 - 1, 0, 2, h);
            autoText = half(go, 1, autoName = Auto.name(this), "", R.drawable.ic_auto, this::tapAuto);
            ((View) autoText.getParent()).setOnLongClickListener(v -> { openAuto(); return true; });
        } else {
            FrameLayout map = button(go, "Open " + mapsName, 0, 0, w, h, this::openMaps);
            text(map, "Map", 28, h / 2 - 61, w - 170, 88, 68, figures, p.ink, Gravity.START);
            text(map, "Open " + mapsName, 28, h / 2 + 23, w - 150, 28, 23, medium, p.soft, Gravity.START);
            icon(map, R.drawable.ic_maps, w - 112, h / 2 - 42, 84, p.accent);
        }
        line(go, 0, h, w, 2);
        line(go, w / 2 - 1, h, 2, 96);
        place(go, "Work", 0, h + 2, w / 2 - 1, 94);
        place(go, "Home", w / 2 + 1, h + 2, w - w / 2 - 1, 94);

        // Air and weather.
        w = grid.at[Logic.AIR][2];
        h = grid.at[Logic.AIR][3];
        int mid = Math.round(w * .43f), y = (h - 112) / 2;
        FrameLayout air = panel(Logic.AIR);
        aqiStripe = put(air, new View(this), 0, 0, 12, h);
        aqi = text(air, "", 28, y + 15, mid - 30, 56, 56, figures, p.ink, Gravity.START);
        aqiWord = text(air, "", 28, y + 71, mid - 30, 26, 20, medium, p.soft, Gravity.START);
        wxPanel = put(air, new View(this), mid, 0, w - mid, h);
        line(air, mid, 0, 2, h);
        wxIcon = icon(air, R.drawable.ic_cloud, mid + 18, y + 31, 50, p.accent);
        wxTop = y;
        wxTitle = text(air, "", mid + 80, y + 16, w - mid - 84, 48, 46, bold, p.ink, Gravity.START);
        wxText = text(air, "", mid + 80, y + 64, w - mid - 84, 26, 21, medium, p.soft, Gravity.START);
        weatherTile = button(air, "Weather", 0, 0, w, h, this::openWeather);

        // Two lines that change with the drive.
        w = grid.at[Logic.ROWS][2];
        h = grid.at[Logic.ROWS][3] / 2;
        FrameLayout rows = panel(Logic.ROWS);
        for (int i = 0; i < 2; i++) {
            int n = i;
            FrameLayout r = button(rows, "", 0, i * h, w, h, () -> tapRow(n));
            rowTitle[i] = text(r, "", 28, h / 2 - 34, w - 118, 36, 30, bold, p.ink, Gravity.START);
            rowText[i] = text(r, "", 28, h / 2 + 5, w - 118, 26, 21, medium, p.soft, Gravity.START);
            rowIcon[i] = icon(r, R.drawable.ic_pump, w - 76, h / 2 - 24, 48, p.accent);
        }
        line(rows, 0, h - 1, w, 2);

        // What is playing.
        w = grid.at[Logic.MUSIC][2];
        h = grid.at[Logic.MUSIC][3];
        int side = Math.round(w * .3f), centre = w - 2 * side, bh = h - 96;
        FrameLayout music = panel(Logic.MUSIC);
        FrameLayout now = button(music, "Open the music app", 0, 0, w, 96, this::openPlayer);
        song = text(now, "", 24, 14, w - 48, 36, 28, bold, p.ink, Gravity.START);
        songState = text(now, "", 24, 50, w - 48, 28, 21, medium, p.soft, Gravity.START);
        prev = icon(button(music, "Previous song", 0, 96, side, bh, () -> key(KeyEvent.KEYCODE_MEDIA_PREVIOUS)), R.drawable.ic_prev, (side - 52) / 2, bh / 2 - 26, 52, p.accent);
        play = icon(button(music, "Play or pause", side, 96, centre, bh, () -> key(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)), R.drawable.ic_play, (centre - 92) / 2, bh / 2 - 46, 92, p.accent);
        next = icon(button(music, "Next song", side + centre, 96, side, bh, () -> key(KeyEvent.KEYCODE_MEDIA_NEXT)), R.drawable.ic_next, (side - 52) / 2, bh / 2 - 26, 52, p.accent);

        w = grid.at[Logic.MUTE][2];
        h = grid.at[Logic.MUTE][3];
        muteTile = panel(Logic.MUTE);
        FrameLayout m = button((ViewGroup) muteTile, "Mute", 0, 0, w, h, this::mute);
        muteIcon = icon(m, R.drawable.ic_sound, w / 2 - 86, h / 2 - 30, 60, p.ink);
        muteText = text(m, "", w / 2 - 6, h / 2 - 25, w / 2, 50, 38, bold, p.ink, Gravity.START);

        FrameLayout apps = panel(Logic.APPS);
        appButton(apps, 0, Apps.VIDEOS, "Videos", R.drawable.ic_video);
        appButton(apps, 1, Apps.MUSIC, "Music", R.drawable.ic_music);
        appButton(apps, 2, Apps.THIRD, fuelLog ? "Fuel log" : "Radio", fuelLog ? R.drawable.ic_pump : R.drawable.ic_radio);
        appButton(apps, 3, Apps.BLUETOOTH, "Bluetooth", R.drawable.ic_bluetooth);
        shortcut(apps, 4, p.light ? "Dark" : "Light", p.light ? R.drawable.ic_moon : R.drawable.ic_sun, () -> {
            Store.prefs(this).edit().putBoolean("light", !p.light).apply();
            rebuild();
        });
        shortcut(apps, 5, "All apps", R.drawable.ic_apps, () -> { if (sheet != null) closeSheet(); else openApps(); });

        frame.removeAllViews();
        frame.addView(root, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        if (offer != null) offerHome(); // Still waiting for an answer.
        gauge.driving(DriveService.trip.mode == Logic.Trip.DRIVE, false);
        showCar();
        showWeather();
        showMedia();
        showMute();
        showAuto();
    }

    /** Half of the space Map has when it is alone. Returns the lower line. */
    private TextView half(ViewGroup in, int n, String name, String sub, int icon, Runnable tap) {
        int w = grid.at[Logic.MAP][2] / 2, h = grid.at[Logic.MAP][3] - 96, y = (h - 126) / 2;
        FrameLayout b = button(in, name, n * w, 0, w, h, tap);
        icon(b, icon, (w - 58) / 2, y, 58, p.accent);
        text(b, name, 4, y + 64, w - 8, 34, 28, bold, p.ink, Gravity.CENTER);
        return text(b, sub, 4, y + 99, w - 8, 27, 21, medium, p.soft, Gravity.CENTER);
    }

    private ImageView shortcut(ViewGroup in, int n, String name, int icon, Runnable tap) {
        int[] a = grid.at[Logic.APPS];
        int w = a[2] / 3, h = a[3] / 2, x = n % 3 * w, y = n / 3 * h, t = (h - 78) / 2;
        FrameLayout b = button(in, name, x, y, w, h, tap);
        ImageView i = icon(b, icon, (w - 46) / 2, t, 46, p.accent);
        TextView label = text(b, name, 2, t + 51, w - 4, 26, 20, bold, p.ink, Gravity.CENTER);
        if (n == 5) { appsIcon = i; appsText = label; }
        return i;
    }

    /** One of the four buttons the driver can point at any app: hold it to change. */
    private void appButton(ViewGroup in, int n, int slot, String name, int icon) {
        String chosen = Store.prefs(this).getString("button " + slot, null), label = name;
        Drawable own = null;
        if (chosen != null && chosen.equals(Apps.button(this, slot))) {
            try {
                android.content.pm.ActivityInfo a = getPackageManager().getActivityInfo(ComponentName.unflattenFromString(chosen), 0);
                label = a.loadLabel(getPackageManager()).toString();
                own = a.loadIcon(getPackageManager());
            } catch (PackageManager.NameNotFoundException e) { /* Removed since: the usual app takes over. */ }
        }
        ImageView i = shortcut(in, n, label, icon, () -> openButton(slot, name));
        if (own != null) { i.setImageTintList(null); i.setImageDrawable(own); }
        ((View) i.getParent()).setOnLongClickListener(v -> { chooseButton(slot, name); return true; });
    }

    private void openButton(int slot, String name) {
        String id = Apps.button(this, slot);
        if (id != null && Apps.pkg(id).equals(Apps.FUEL)) { openFuel(null); return; }
        if (id != null && go(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(ComponentName.unflattenFromString(id)))) return;
        if (slot == Apps.BLUETOOTH && go(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS))) return;
        chooseButton(slot, name);
    }

    private void chooseButton(int slot, String name) {
        openPicker("App for " + name, a -> {
            Store.prefs(this).edit().putString("button " + slot, a.id).apply();
            rebuild();
            say("Hold the button to change it");
        });
    }

    // ---- What it shows ----
    private static String figure(double v, int decimals) { return String.format(Locale.ROOT, "%." + decimals + "f", v); }

    private void showCar() {
        if (root == null) return;
        Logic.Trip t = DriveService.trip;
        boolean drive = t.mode == Logic.Trip.DRIVE;
        int limit = Store.prefs(this).getInt("limit", 0);
        double v = Logic.dist(DriveService.kmh), kmpl = fuelLog ? fuel.kmpl() : 0, since = 0;
        boolean over = limit > 0 && v > limit;
        gauge.speed(v < 0 ? "--" : String.valueOf(Math.round(v)), v < 0 ? gps() ? "no GPS signal" : "location is off" : over ? Logic.speedUnit() + ", limit " + limit : Logic.speedUnit(), over);
        gauge.driving(drive, visible);
        String tripKm = figure(Logic.dist(t.km), 1) + " " + Logic.distUnit(), minutes = t.minutes() + " min";

        if (fuelLog) {
            since = fuel.has("as_of") ? DriveService.log(this).since(fuel.time("as_of")) : 0;
            double litres = fuel.litres(since);
            boolean cng = fuel.cng();
            boolean known = !Double.isNaN(litres);
            double km = known ? litres * kmpl : 0;
            boolean low = known && (kmpl > 0 ? km < 60 : litres < (cng ? 2 : 5));
            gauge.level(known ? Math.round(litres / fuel.tank() * 200) / 200.0 : 0, low, true);
            set(range, !known ? "--" : kmpl > 0 ? Math.round(Logic.dist(km)) + " " + Logic.distUnit() : Math.round(Logic.volume(litres, cng)) + " " + Logic.volumeUnit(cng));
            range.setTextColor(low ? p.warn : p.ink);
            set(rangeText, !known ? "Tap to add a refuel" : low ? (cng ? "Low CNG" : "Low fuel") + ", tap to find a station" : (fuel.num("litres_known") == 0 ? "or more of " : "of ") + (cng ? "CNG left" : "fuel left"));
            if (t.mode != Logic.Trip.READY) {
                stats(tripKm, "this trip", minutes, "time", kmpl > 0 ? figure(Logic.volume(t.km / kmpl, cng), 1) + " " + Logic.volumeUnit(cng) : "--", cng ? "CNG used" : "fuel used");
            } else {
                boolean service = fuel.has("service_km_left");
                double left = fuel.num("service_km_left") - since;
                stats(kmpl > 0 ? figure(Logic.economy(kmpl, cng), 1) : "--", Logic.economyUnit(cng),
                    fuel.has("month_fuel") ? Logic.money(fuel.text("currency"), fuel.num("month_fuel")) : "--", "this month",
                    service ? Math.abs(Math.round(Logic.dist(left))) + " " + Logic.distUnit() : "--", service && left < 0 ? "service late" : "to service");
            }
        } else {
            // Without Fuel log: a clock, the distance driven, and dots that follow the speed.
            gauge.level(drive && v > 0 ? Math.round(v / (Logic.units == Logic.METRIC ? 160 : 100) * Logic.DOTS) / (double) Logic.DOTS : 0, over, false);
            range.setTextColor(p.ink);
            boolean set = Store.clockSet(this);
            java.util.Calendar now = java.util.Calendar.getInstance();
            now.setTimeInMillis(Store.now());
            set(range, set ? new java.text.SimpleDateFormat(Logic.h24 ? "HH:mm" : "h:mm", Locale.ROOT).format(now.getTime()) : "--:--");
            set(rangeText, set ? new java.text.SimpleDateFormat("EEEE, d MMMM", Locale.ENGLISH).format(now.getTime()) : "Waiting for the time");
            now.set(java.util.Calendar.HOUR_OF_DAY, 0);
            now.set(java.util.Calendar.MINUTE, 0);
            now.set(java.util.Calendar.SECOND, 0);
            now.set(java.util.Calendar.MILLISECOND, 0);
            long midnight = now.getTimeInMillis();
            Logic.DriveLog log = DriveService.log(this);
            String week = Math.round(Logic.dist(log.since(midnight - 6 * 86400000L))) + " " + Logic.distUnit();
            if (t.mode != Logic.Trip.READY) stats(tripKm, "this trip", minutes, "time", week, "last 7 days");
            else stats(Math.round(Logic.dist(log.since(midnight))) + " " + Logic.distUnit(), "today", week, "last 7 days", Math.round(Logic.dist(log.total)) + " " + Logic.distUnit(), "since installed");
        }

        long timer = Store.prefs(this).getLong("parked", 0);
        if (drive && timer != 0) { Store.prefs(this).edit().remove("parked").apply(); timer = 0; }
        String trouble = Obd.warning;
        if (drive) {
            if (trouble != null) row(0, trouble, "Tap to see", R.drawable.ic_engine, true);
            else row(0, "Fuel station", "Nearest on the map", R.drawable.ic_pump, false);
            row(1, "Parking", "Nearest on the map", R.drawable.ic_park, false);
            return;
        }
        if (trouble != null) {
            row(0, trouble, "Tap to see", R.drawable.ic_engine, true);
        } else if (timer != 0) {
            long gone = Store.now() - timer;
            row(0, gone < 0 ? "Parked" : "Parked " + Logic.timer(gone), "Tap to stop", R.drawable.ic_clock, false);
        } else if (t.mode == Logic.Trip.PARKED || !fuelLog) {
            row(0, "Parking timer", "Tap to start", R.drawable.ic_clock, false);
        } else {
            long zone = TimeZone.getDefault().getOffset(Store.now());
            String ago = fuel.has("last_fill") && Store.clockSet(this) ? Logic.ago(Store.now() + zone, fuel.time("last_fill") + zone) : "";
            row(0, "Log fuel", ago.isEmpty() ? "Add a refuel" : "Last filled " + ago, R.drawable.ic_pump, false);
        }
        String service = fuel.text("service_status"), paper = fuel.text("doc_status");
        if (!fuelLog) {
            row(1, "Fuel station", "Nearest on the map", R.drawable.ic_pump, false);
        } else if (!paper.isEmpty() && (!paper.equals("OK") || service.isEmpty() || service.equals("OK"))) {
            row(1, fuel.text("doc_title"), Logic.expiry((long) fuel.num("doc_days_left")), R.drawable.ic_paper, !paper.equals("OK"));
        } else if (!service.isEmpty()) {
            row(1, fuel.text("service_title"), service.equals("OVERDUE") ? "Overdue" : service.equals("DUE_SOON") ? "Due soon" : "Not due yet", R.drawable.ic_car, !service.equals("OK"));
        } else {
            row(1, "Papers and service", "Add the dates in Fuel log", R.drawable.ic_paper, false);
        }
    }

    private void stats(String... s) {
        for (int i = 0; i < 3; i++) {
            if (!TextUtils.equals(stat[i].getText(), s[i * 2])) {
                stat[i].setText(s[i * 2]);
                stat[i].setTextSize(TypedValue.COMPLEX_UNIT_PX, px(s[i * 2].length() > 8 ? 28 : 36)); // Large amounts of money.
            }
            set(statText[i], s[i * 2 + 1]);
        }
    }

    private void row(int n, String title, String sub, int icon, boolean warn) {
        if (!TextUtils.equals(rowTitle[n].getText(), title)) {
            rowTitle[n].setText(title);
            rowIcon[n].setImageResource(icon);
            ((View) rowTitle[n].getParent()).setContentDescription(title + ", " + sub);
        }
        set(rowText[n], sub);
        rowText[n].setTextColor(warn ? p.warn : p.soft);
    }

    private void tapRow(int n) {
        boolean drive = DriveService.trip.mode == Logic.Trip.DRIVE;
        if (n == 0 && Obd.warning != null) { openEngine(); return; }
        if (drive || n == 1 && !fuelLog) { nearby(drive && n == 1 ? "parking" : "fuel station"); return; }
        if (n == 1) { openFuel("reminders"); return; }
        if (Store.prefs(this).getLong("parked", 0) != 0) Store.prefs(this).edit().remove("parked").apply();
        else if (DriveService.trip.mode == Logic.Trip.PARKED || !fuelLog) Store.prefs(this).edit().putLong("parked", Store.now()).apply();
        else { openFuel("refuel"); return; }
        showCar();
    }

    private int drawable(String icon) { return getResources().getIdentifier("ic_" + icon, "drawable", getResources().getResourcePackageName(R.drawable.ic_cloud)); }

    private void showWeather() {
        if (root == null) return;
        Weather w = weather;
        long age = w == null ? Long.MAX_VALUE : Math.max(0, Store.now() - w.at);
        // Until the clock is set, the age is unknown, so an old reading is not passed off as a new one.
        if (w == null || age > 2 * 3600000L || !Store.clockSet(this)) w = null;
        boolean known = w != null && w.aqi > 0, alert = w != null && w.sky.alert != null && age < 3600000L, old = w != null && age > 30 * 60000L;
        int band = known ? Logic.band(w.aqi, w.india ? Logic.AQI_TOP : Logic.US_TOP) : 0;
        String word = known ? (w.india ? Logic.AQI_WORD : Logic.US_WORD)[band] : "not known";
        aqiStripe.setBackgroundColor(known ? Logic.AQI_COLOUR[band] : p.line);
        set(aqi, known ? String.valueOf(w.aqi) : "--");
        set(aqiWord, "AQI " + word);
        wxPanel.setBackgroundColor(alert ? p.warn : Color.TRANSPARENT);
        boolean small = w == null || alert;
        ((FrameLayout.LayoutParams) wxTitle.getLayoutParams()).topMargin = px(wxTop + (small ? 24 : 16));
        wxTitle.getLayoutParams().height = px(small ? 34 : 48);
        wxTitle.setTextSize(TypedValue.COMPLEX_UNIT_PX, px(small ? 26 : 46));
        wxTitle.setText(w == null ? "Weather" : alert ? w.sky.alert : Logic.deg(w.temp));
        wxText.setText(w == null ? (fetching ? "Loading" : !Store.prefs(this).contains("lat") ? !located() ? "Needs location" : gps() ? "Waiting for GPS" : "Location is off" : "No internet") : old && !alert ? age / 60000 + " min ago" : w.sky.alert != null && !alert ? "" : w.sky.text);
        wxTitle.setTextColor(alert ? p.warnInk : p.ink);
        wxText.setTextColor(alert ? p.warnInk : p.soft);
        wxIcon.setImageResource(drawable(w == null ? "offline" : w.sky.icon));
        tint(wxIcon, alert ? p.warnInk : p.accent);
        weatherTile.setContentDescription((known ? "Air quality " + w.aqi + ", " + word : "Air quality not known") + ". " + wxTitle.getText() + ", " + wxText.getText());
    }

    private void showMedia() {
        if (root == null) return;
        MediaController m = media.allowed ? media.current() : null;
        boolean on = m != null ? Media.playing(m) : !media.allowed && audio().isMusicActive();
        if (!media.allowed) {
            set(song, "Show song names");
            set(songState, "Tap to allow");
        } else if (m == null) {
            set(song, "Nothing playing");
            set(songState, media.lastApp().isEmpty() ? "Play music in any app" : "Play opens " + Apps.name(this, media.lastApp()));
        } else {
            String title = Media.title(m), app = Apps.name(this, m.getPackageName());
            set(song, title == null ? app : title);
            set(songState, (muted ? "Muted in " : on ? "Playing in " : "Paused in ") + app);
        }
        play.setImageResource(on && !muted ? R.drawable.ic_pause : R.drawable.ic_play);
        tint(prev, !media.allowed || Media.shows(m, PlaybackState.ACTION_SKIP_TO_PREVIOUS) ? p.accent : p.line);
        tint(next, !media.allowed || Media.shows(m, PlaybackState.ACTION_SKIP_TO_NEXT) ? p.accent : p.line);
    }

    private void showMute() {
        if (root == null) return;
        int ink = muted ? Color.WHITE : p.ink;
        ((GradientDrawable) muteTile.getBackground()).setColor(muted ? p.alert : p.panel);
        muteText.setTextColor(ink);
        set(muteText, muted ? "Unmute" : "Mute");
        ((View) muteText.getParent()).setContentDescription(muted ? "Unmute" : "Mute");
        muteIcon.setImageResource(muted ? R.drawable.ic_muted : R.drawable.ic_sound);
        tint(muteIcon, ink);
    }

    // ---- Android Auto, with the separate app Open Headunit or another one the display has ----
    private void showAuto() {
        boolean ours = Auto.app(this).equals(Auto.APP);
        if (visible && Install.message != null) { Toast.makeText(this, Install.message, Toast.LENGTH_LONG).show(); Install.message = null; }
        if (visible && Install.question != null) {
            // Not while Android installs it, because a second yes would break that. An older question must close first, or Android shows that one again.
            if (!Install.running(this, Install.asksFor) && go(Install.question.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK))) Install.asked = SystemClock.elapsedRealtime();
            Install.question = null;
        } else if (visible && Auto.waiting && Auto.on(this) && ours) { Auto.waiting = false; go(Auto.screen()); }
        if (autoValue != null && Auto.NAME.equals(sheetName)) set(autoValue, autoValue());
        if (updateValue != null && "Settings".equals(sheetName)) set(updateValue, updateValue());
        if (Picks.NAME.equals(sheetName)) for (int i = 0; i < pickValue.length; i++) {
            set(pickValue[i], pickValue(Picks.ALL[i]));
            ((View) pickValue[i].getParent()).setContentDescription(Picks.ALL[i].title + ", " + pickValue[i].getText());
        }
        if (autoText != null) set(autoText, ours && Install.percent(Auto.APP) >= 0 ? "Loading " + Install.percent + "%" : Auto.open(this) == null ? Install.running(this, Auto.APP) ? "Installing" : "Tap to set up" : ours && Auto.live ? "Phone connected" : "Tap to open");
    }

    private void tapAuto() {
        Intent i = Auto.open(this);
        if (Auto.live && Auto.app(this).equals(Auto.APP) && go(Auto.screen()) || i != null && go(i)) { if (muted) say("The sound is still muted"); } else openAuto();
    }

    private String autoValue() {
        return Install.percent(Auto.APP) >= 0 ? Install.percent + "%" : !Apps.installed(this, Auto.APP) ? Install.running(this, Auto.APP) ? "Installing" : "Install" : !Auto.app(this).equals(Auto.APP) ? "Use this" : Auto.older(this) ? Install.running(this, Auto.APP) ? "Installing" : "Update" : "Open";
    }

    private String updateValue() {
        int n = Install.percent(getPackageName());
        return n == 0 ? "Checking" : n > 0 ? n + "%" : Install.running(this, getPackageName()) ? "Installing" : Install.newest ? "Up to date" : "Update";
    }

    private void openAuto() {
        FrameLayout s = openSheet(Auto.NAME);
        boolean ours = Auto.app(this).equals(Auto.APP);
        settingY = 98;
        autoValue = setting(s, "Open Headunit", ours && Auto.older(this) ? "Version " + Auto.VERSION + " fixes some wireless problems" : "Free app by Andr\u00e9 Rinas, 23 MB from GitHub", autoValue(), () -> {
            if (Install.percent(Auto.APP) >= 0) return;
            if (!Apps.installed(this, Auto.APP)) { useForAuto(Auto.APP); Install.start(this, Auto.APP); }
            else if (ours && Auto.older(this)) { if (!Install.running(this, Auto.APP)) Install.start(this, Auto.APP); }
            else if (ours) tapAuto();
            else useForAuto(Auto.APP);
        });
        setting(s, "Use another app", "If this display has one, such as ZLink or AutoKit", ours ? "Choose" : Auto.name(this), () -> openPicker("Choose an app", a -> useForAuto(Apps.pkg(a.id).equals(Auto.APP) ? Auto.APP : a.id)));
        setting(s, "Button next to Map", "Hold it to come back to this page", Auto.on(this) ? "On" : "Off", () -> autoButton(!Auto.on(this)));
        setting(s, "How to connect", "See " + Auto.HELP, "Open", () -> { if (!go(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://" + Auto.HELP)))) say("On your phone, open " + Auto.HELP); });
    }

    // ---- Recommended apps, each from its maker's own GitHub page ----
    private String pickValue(Picks.Pick p) {
        int n = Install.percent(p.pkg);
        if (n >= 0) return n == 0 ? "Starting" : n + "%";
        if (Install.running(this, p.pkg)) return "Installing";
        if (!Apps.installed(this, p.pkg)) return "Install";
        String newer = Picks.update(this, p);
        return newer == null ? "Open" : "Update to " + newer;
    }

    private void openPicks() {
        FrameLayout s = openSheet(Picks.NAME);
        settingY = 98;
        for (int i = 0; i < Picks.ALL.length; i++) {
            Picks.Pick p = Picks.ALL[i];
            pickValue[i] = setting(s, p.title, p.about, pickValue(p), () -> {
                if (Install.percent(p.pkg) >= 0 || Install.running(this, p.pkg)) return;
                if (!Apps.installed(this, p.pkg) || Picks.update(this, p) != null) Install.start(this, p.pkg);
                else { Intent open = getPackageManager().getLaunchIntentForPackage(p.pkg); if (open == null || !go(open)) say("Couldn't open " + p.title); }
            });
        }
        Picks.check(this);
    }

    private void useForAuto(String app) {
        Store.prefs(this).edit().putString("auto app", app).apply();
        autoButton(true);
    }

    private void autoButton(boolean on) {
        Store.prefs(this).edit().putBoolean("auto", on).apply();
        build();
        fitTag();
        openAuto();
    }

    // ---- Music and sound ----
    private void openPlayer() {
        if (!media.allowed) {
            allowSongs();
            return;
        }
        MediaController m = media.current();
        openApp(m == null ? media.lastApp() : m.getPackageName());
    }

    private void openApp(String pkg) {
        if (pkg.equals(Auto.APP) && Auto.live && go(Auto.screen())) return;
        if (pkg.isEmpty()) { openButton(Apps.MUSIC, "Music"); return; }
        if (pkg.equals("com.android.bluetooth")) { openButton(Apps.BLUETOOTH, "Bluetooth"); return; }
        Intent i = getPackageManager().getLaunchIntentForPackage(pkg);
        if (i == null || !go(i)) openButton(Apps.MUSIC, "Music");
    }

    private void allowSongs() {
        if (!go(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))) say("This display's settings have no page for notification access");
    }

    private void key(int code) {
        boolean sent = media.press(code);
        if (sent || code != KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) return;
        // Nothing was playing. If the last player does not wake up by itself, open it.
        main.postDelayed(() -> {
            if (visible && !Media.playing(media.current()) && !audio().isMusicActive()) openApp(media.lastApp());
        }, 2500);
    }

    /**
     * Mute holds audio focus: players pause, then resume when it is released. Many car displays refuse volume changes
     * from added apps, so this works where a volume mute would not. The volume is muted too, where that is allowed.
     */
    private final AudioManager.OnAudioFocusChangeListener focus = change -> {
        // Something else was started on purpose, so we are no longer muting. Short prompts give focus back by themselves.
        if (change == AudioManager.AUDIOFOCUS_LOSS) muted(false);
    };

    private void mute() {
        AudioManager am = audio();
        if (muted) { am.abandonAudioFocus(focus); muted(false); media.unhush(); return; }
        muted(am.requestAudioFocus(focus, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED);
        main.postDelayed(() -> { if (muted) media.hush(); }, 700);
    }

    private AudioManager audio() { return (AudioManager) getSystemService(AUDIO_SERVICE); }

    private void volume(boolean on) {
        try {
            if (Build.VERSION.SDK_INT < 23) { audio().setStreamMute(AudioManager.STREAM_MUSIC, !on); return; }
            audio().adjustStreamVolume(AudioManager.STREAM_MUSIC, on ? AudioManager.ADJUST_UNMUTE : AudioManager.ADJUST_MUTE, 0);
        } catch (RuntimeException e) { /* Not allowed here: pausing the player is enough. */ }
    }

    private void muted(boolean on) {
        muted = on;
        volume(!on);
        Store.prefs(this).edit().putBoolean("muted", on).apply();
        showMute();
        showMedia();
    }

    // ---- Opening things ----
    private void say(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    private void openMaps() {
        String m = Apps.maps(this);
        Intent i = m != null ? getPackageManager().getLaunchIntentForPackage(m) : Apps.installed(this, Auto.APP) ? null : new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("geo:0,0"));
        if (i == null || !go(i)) say("Install a maps app first, such as Google Maps");
    }

    private boolean go(Intent i) {
        try {
            startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | (Intent.ACTION_MAIN.equals(i.getAction()) ? Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED : 0)));
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private void openFuel(String page) {
        fuelRead = 0; // Something may have been added, so ask again on the way back.
        Intent i = new Intent(Intent.ACTION_MAIN).setComponent(new ComponentName(Apps.FUEL, "app.fuellog.MainActivity")).putExtra("dark", !p.light);
        if (page != null) i.putExtra("open", page);
        if (!go(i)) say("Fuel log isn't installed");
    }

    private void nearby(String what) { map(Apps.search(this, what), what); }

    /** If the chosen app can't show places, any other maps app may, but not Open Headunit, which would only open itself. */
    private void map(Intent i, String to) {
        boolean ohu = Apps.installed(this, Auto.APP);
        String other = ohu ? Apps.anyMap(this) : null;
        boolean none = ohu && other == null;
        if (none && Apps.maps(this) == null || (Auto.APP.equals(i.getPackage()) || !go(i)) && (none || !go(Apps.place(to).setPackage(other)))) say("Install a maps app first, such as Google Maps");
    }

    /** Work and Home: directions to a place saved here, or to the one saved in the maps app. Hold to change. */
    private void place(ViewGroup in, String name, int x, int y, int w, int h) {
        FrameLayout b = button(in, name, x, y, w, h, () -> {
            String to = Store.prefs(this).getString("place " + name, null);
            if (to == null) choosePlace(name);
            else map(Apps.directions(this, to), to);
        });
        b.setOnLongClickListener(v -> { choosePlace(name); return true; });
        text(b, name, 0, 0, w, h, 30, bold, p.ink, Gravity.CENTER);
    }

    private void choosePlace(String name) {
        FrameLayout s = openSheet("Where is " + name.toLowerCase(Locale.ROOT) + "?");
        choice(s, 98, "The car is there now", "Save this place", R.drawable.ic_pin, () -> {
            Location l = null;
            try { l = ((LocationManager) getSystemService(LOCATION_SERVICE)).getLastKnownLocation(LocationManager.GPS_PROVIDER); } catch (RuntimeException e) { /* Handled below. */ }
            if (l == null || SystemClock.elapsedRealtimeNanos() - l.getElapsedRealtimeNanos() > 60_000_000_000L) say(located() ? "No GPS signal here. Try again outside" : "Allow location in Settings first");
            else savePlace(name, String.format(Locale.ROOT, "%.6f,%.6f", l.getLatitude(), l.getLongitude()));
        });
        choice(s, 240, "Use my maps app", "Searches for the place you saved there as " + name, R.drawable.ic_maps, () -> savePlace(name, name));
    }

    private void choice(FrameLayout in, int y, String title, String sub, int icon, Runnable tap) {
        int w = grid.at[Logic.SHEET][2];
        FrameLayout b = button(in, title, 0, y, w, 140, tap);
        text(b, title, 32, 32, w - 180, 42, 34, bold, p.ink, Gravity.START);
        text(b, sub, 32, 76, w - 180, 30, 24, medium, p.soft, Gravity.START);
        icon(b, icon, w - 100, 38, 64, p.accent);
        line(in, 0, y + 140, w, 2);
    }

    private void savePlace(String name, String to) {
        Store.prefs(this).edit().putString("place " + name, to).apply();
        closeSheet();
        say(name + " saved. Hold the button to change it");
    }

    // ---- Sheets over the larger side of the screen ----
    private FrameLayout openSheet(String name) {
        boolean again = name.equals(sheetName);
        if (sheet != null) { root.removeView(sheet); sheet = null; }
        sheetName = name;
        int[] at = name.equals(Diag.NAME) || name.equals(SETUP) ? grid.whole : grid.at[Logic.SHEET];
        int known = trail.indexOf(name), w = at[2];
        if (known < 0) trail.add(name); else while (trail.size() > known + 1) trail.remove(trail.size() - 1);
        boolean back = trail.size() > 1;
        sheet = panel(root, at[0], at[1], at[2], at[3]);
        sheet.setClickable(true);
        text(sheet, name, back ? 106 : 32, 12, name.equals("All apps") ? 290 : w - (back ? 214 : 150), 72, 52, figures, p.ink, Gravity.START);
        if (back) icon(button(sheet, "Back", 0, 0, 100, 96, this::back), R.drawable.ic_back, 28, 27, 42, p.accent);
        icon(button(sheet, "Close", w - 100, 0, 100, 96, this::closeSheet), R.drawable.ic_close, 29, 27, 42, p.accent);
        line(sheet, w - 102, 0, 2, 96);
        line(sheet, 0, 96, w, 2);
        if (!again && !redraw && !back) {
            sheet.setAlpha(0);
            sheet.setTranslationY(px(40));
            sheet.animate().alpha(1).translationY(0).setDuration(300).setInterpolator(new PathInterpolator(.3f, .7f, .25f, 1)).withLayer();
        }
        appsText.setText("Close");
        appsIcon.setImageResource(R.drawable.ic_close);
        return sheet;
    }

    private void closeSheet() {
        if (sheet == null) return;
        FrameLayout s = sheet;
        Store.prefs(this).edit().putBoolean("set up", true).apply(); // The setup page comes back until it is closed once.
        sheet = null;
        sheetName = null;
        codesAt = 0;
        trail.clear();
        s.setClickable(false);
        s.animate().alpha(0).translationY(px(40)).setDuration(200).withLayer().withEndAction(() -> { if (s.getParent() != null) ((ViewGroup) s.getParent()).removeView(s); });
        appsText.setText("All apps");
        appsIcon.setImageResource(R.drawable.ic_apps);
    }

    private void openWeather() {
        if (weather == null || Store.now() - weather.at > 2 * 3600000L) {
            nextWeather = 0;
            say(place() == null ? "Allow location in Settings to see the weather here" : "Needs internet. Trying again");
            return;
        }
        FrameLayout s = openSheet("Next few hours");
        int n = weather.hours.length, all = grid.at[Logic.SHEET][2], h = grid.at[Logic.SHEET][3], top = 98 + (h - 98 - 420) / 2;
        for (int i = 0; i < n; i++) {
            int w = all / n, x = i * w;
            if (i > 0) line(s, x, 98, 2, h - 158);
            text(s, weather.hours[i][0], x, top, w, 34, 26, medium, p.soft, Gravity.CENTER);
            icon(s, drawable(weather.hours[i][1]), x + (w - 72) / 2, top + 80, 72, p.accent);
            text(s, weather.hours[i][2], x, top + 200, w, 60, 54, figures, p.ink, Gravity.CENTER);
            text(s, weather.hours[i][3], x + 4, top + 280, w - 8, 30, 21, medium, p.soft, Gravity.CENTER);
        }
        line(s, 0, h - 60, all, 2);
        text(s, "Weather and air quality from Open-Meteo.com", 32, h - 48, all - 64, 36, 20, medium, p.soft, Gravity.START);
    }

    // ---- The question whether Car Home may be the home screen ----
    private void offerHome() {
        if (offer != null) frame.removeView(offer);
        offer = new FrameLayout(this);
        offer.setBackgroundColor(0xB3000000);
        offer.setClickable(true); // Nothing behind it can be tapped.
        frame.addView(offer, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        int all = Math.round((frame.getWidth() - frame.getPaddingLeft() - frame.getPaddingRight()) / grid.scale), high = Math.round((frame.getHeight() - frame.getPaddingTop() - frame.getPaddingBottom()) / grid.scale);
        int w = 800, h = 376, way = Home.way(this);
        boolean lost = lost();
        FrameLayout card = panel(offer, (all - w) / 2, (high - h) / 2, w, h);
        text(card, lost ? "Open Car Home at every start?" : "Make Car Home your home screen?", 40, 32, w - 80, 60, 40, figures, p.ink, Gravity.START);
        text(card, lost ? "Your display brought its own home screen back." : "It then opens by itself when the display starts.", 40, 104, w - 80, 34, 26, medium, p.soft, Gravity.START);
        text(card, lost ? "Car Home can still open by itself each time." : "Your old home screen stays on the display.", 40, 142, w - 80, 34, 26, medium, p.soft, Gravity.START);
        text(card, lost ? Boot.allowed(this) ? "This takes one tap." : "Next, allow Car Home over other apps." : way == Home.QUESTION ? "Next, tap Car Home, then Set as default." : way == Home.LIST ? "Next, tap Car Home, then Always." : "Next, choose Car Home in the display's settings.", 40, 196, w - 80, 36, 28, bold, p.accent, Gravity.START);
        FrameLayout yes = panel(card, 40, 260, 460, 84), no = panel(card, 516, 260, w - 556, 84);
        ((GradientDrawable) yes.getBackground()).setColor(p.accent);
        ((GradientDrawable) no.getBackground()).setColor(p.line);
        text(button(yes, "Yes, use Car Home", 0, 0, 460, 84, () -> {
            closeOffer();
            if (lost) { atStart(true); return; }
            asked = SystemClock.elapsedRealtime();
            if (!Home.ask(this, HOME)) say(NO_PAGE);
        }), "Yes, use Car Home", 0, 0, 460, 84, 32, bold, p.panel, Gravity.CENTER);
        text(button(no, "Not now", 0, 0, w - 556, 84, () -> { closeOffer(); say("You can change this in Settings"); }), "Not now", 0, 0, w - 556, 84, 32, bold, p.ink, Gravity.CENTER);
    }

    private void closeOffer() {
        Store.prefs(this).edit().putBoolean("home asked", true).remove("was home").apply();
        frame.removeView(offer);
        offer = null;
    }

    private void atStart(boolean on) {
        Store.prefs(this).edit().putBoolean("open at start", on).apply();
        if ("Settings".equals(sheetName)) openSettings();
        if (!on) return;
        if (Boot.allowed(this)) say("Car Home opens a few seconds after each start");
        else if (!go(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, android.net.Uri.fromParts("package", getPackageName(), null)))) say("This display doesn't let apps open themselves");
    }

    private void allowLocation() {
        asked = SystemClock.elapsedRealtime();
        if (located() && !go(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))) say("This display has no page for location");
        if (!located() && Build.VERSION.SDK_INT >= 23) requestPermissions(new String[] {Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, LOCATION);
    }

    // ---- Setup: the first thing a new user sees ----
    private static final String SETUP = "Set up Car Home";

    private boolean opens() { return Home.on(this) || Boot.on(this) && Boot.allowed(this); }

    /** Which steps are finished. The last two have a working choice from the start, so having looked is enough. */
    private boolean[] steps() {
        android.content.SharedPreferences s = Store.prefs(this);
        return new boolean[] {opens(), located() && gps(), media.allowed, s.getBoolean("car seen", false) || s.contains("car shape"), s.getBoolean("voice seen", false) || s.contains("voice")};
    }

    private int finished() { int n = 0; for (boolean b : steps()) if (b) n++; return n; }

    private void openSetup() {
        FrameLayout s = openSheet(SETUP);
        int w = grid.whole[2], h = grid.whole[3], count = finished(), way = Home.way(this);
        boolean[] done = steps();
        String[] title = {"Make it your home screen", "Allow location", "Show song names", "Choose your car", "Choose a welcome voice"};
        String[] sub = {done[0] ? "Car Home opens when the display starts" : way == Home.QUESTION ? "Next, tap Car Home, then Set as default" : way == Home.LIST ? "Next, tap Car Home, then Always" : "Next, choose Car Home in the display's settings",
            located() && !gps() ? "Switched off in the display's own settings" : "For speed, distance and local weather", done[2] ? "On. No notification is read" : "Next, switch on Car Home in the list",
            "Shape and colour, or your own picture", "It greets you when the car starts, or stays off"};
        String[] act = {"Choose", located() ? "Turn on" : "Allow", "Allow", "Choose", "Choose"};
        Runnable[] tap = {() -> { asked = SystemClock.elapsedRealtime(); if (done[0] ? !Home.page(this) : !Home.ask(this, HOME)) say(NO_PAGE); }, this::allowLocation, this::allowSongs,
            () -> { Store.prefs(this).edit().putBoolean("car seen", true).apply(); openCar(); }, () -> { Store.prefs(this).edit().putBoolean("voice seen", true).apply(); openVoice(); }};
        text(s, count + " of 5 done", w - 410, 12, 284, 72, 26, bold, p.soft, Gravity.END);
        int foot = 92, high = Math.min(150, (h - 98 - foot) / 5), next = 0;
        while (next < 5 && done[next]) next++;
        for (int i = 0; i < 5; i++) {
            int y = 98 + i * high, mid = y + high / 2;
            button(s, title[i] + ", " + (done[i] ? "done" : act[i]), 0, y, w, high - 2, tap[i]);
            View circle = new View(this);
            GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.OVAL);
            g.setColor(done[i] ? p.accent : p.panel);
            g.setStroke(px(3), done[i] || i == next ? p.accent : p.line);
            circle.setBackground(g);
            put(s, circle, 32, mid - 27, 54, 54);
            if (done[i]) icon(s, R.drawable.ic_tick, 41, mid - 18, 36, p.panel);
            else text(s, String.valueOf(i + 1), 32, mid - 27, 54, 54, 28, bold, i == next ? p.accent : p.soft, Gravity.CENTER);
            text(s, title[i], 112, mid - 34, w - 370, 38, 30, bold, done[i] ? p.soft : p.ink, Gravity.START);
            text(s, sub[i], 112, mid + 4, w - 370, 30, 22, medium, p.soft, Gravity.START);
            if (i == next) ((GradientDrawable) panel(s, w - 226, mid - 32, 194, 64).getBackground()).setColor(p.accent);
            text(s, done[i] ? "Done" : act[i], w - 226, mid - 32, 194, 64, 26, bold, i == next ? p.panel : done[i] ? p.soft : p.accent, Gravity.CENTER);
            line(s, 0, y + high - 2, w, 2);
        }
        String end = count == 5 ? "Finish" : "Finish later";
        text(button(s, end, 0, h - foot, w, foot, this::endSetup), count == 5 ? "Finish" : "Finish later. The steps stay in Settings", 32, 0, w - 64, foot, 28, bold, count == 5 ? p.accent : p.ink, Gravity.CENTER);
    }

    /** The first time, the car drives in as a welcome, or the question about the home screen follows. */
    private void endSetup() {
        boolean first = !Store.prefs(this).getBoolean("set up", false);
        closeSheet();
        if (!first) return;
        if (!opens() && !Store.prefs(this).getBoolean("home asked", false)) { offerHome(); return; }
        introBy = SystemClock.elapsedRealtime() + 1000;
        playIntro();
    }

    // ---- Settings ----
    private int settingY;

    private void openSettings() {
        ScrollView old = sheet == null || !"Settings".equals(sheetName) ? null : sheet.findViewWithTag("list");
        int at = old == null ? 0 : old.getScrollY();
        FrameLayout s = openSheet("Settings"), list = new FrameLayout(this);
        ScrollView scroll = new ScrollView(this);
        scroll.setTag("list");
        scroll.addView(list);
        settingY = 0;
        boolean gps = gps();
        setting(list, "Location", !located() || gps ? "For speed, distance and local weather" : "Switched off in the display's own settings", !located() ? "Allow" : gps ? "On" : "Turn on", this::allowLocation);
        setting(list, "Song names", "Needs notification access. No notification is read", media.allowed ? "On" : "Allow", this::allowSongs);
        boolean isHome = Home.on(this);
        setting(list, "Home screen", "Open Car Home when the display starts", isHome ? "On" : "Choose", () -> { if (!isHome) offerHome(); else if (!Home.page(this)) say(NO_PAGE); });
        boolean starts = Boot.on(this);
        setting(list, "Open at every start", "If the display brings its own home screen back", !starts ? "Off" : Boot.allowed(this) ? "On" : "Allow", () -> atStart(!starts || !Boot.allowed(this)));
        setting(list, Auto.NAME, "Maps, music and calls from an Android phone", Auto.on(this) ? "On" : "Set up", this::openAuto);
        setting(list, Obd.NAME, "From a small plug in the car's OBD-II socket", Obd.plug(this) != null ? "On" : "Set up", this::openEngine);
        int shape = Store.prefs(this).getInt("car shape", 0);
        setting(list, "Your car", "Shape and colour, or your own picture", shape < 0 ? "Your picture" : CarArt.COLOUR[Store.prefs(this).getInt("car colour", 1)] + " " + CarArt.SHAPE[shape].toLowerCase(Locale.ROOT).replace("suv", "SUV"), this::openCar);
        setting(list, "Units", "Fuel log itself always uses km, litres and kg", Logic.UNITS[Logic.units], () -> {
            Logic.units = (Logic.units + 1) % Logic.UNITS.length;
            Store.prefs(this).edit().putInt("units", Logic.units).remove("limit").apply();
            weather = Weather.saved(this);
            rebuild();
        });
        int limit = Store.prefs(this).getInt("limit", 0);
        setting(list, "Speed warning", "The speed turns red above this", limit == 0 ? "Off" : limit + " " + Logic.speedUnit(), () -> {
            int i = 0;
            while (i < LIMITS.length - 1 && LIMITS[i] != limit) i++;
            Store.prefs(this).edit().putInt("limit", LIMITS[(i + 1) % LIMITS.length]).apply();
            openSettings();
        });
        String maps = Apps.maps(this);
        setting(list, "Maps app", "Used by Map, Work, Home and nearby places", maps == null ? "Choose" : Apps.name(this, maps), () -> openPicker("Maps app", a -> {
            Store.prefs(this).edit().putString("maps", Apps.pkg(a.id)).apply();
            build();
            fitTag();
            openSettings();
        }));
        boolean moves = Store.prefs(this).getBoolean("intro", true);
        setting(list, "Start-up screen", "Your car drives in when the car starts", moves ? "On" : "Off", () -> {
            Store.prefs(this).edit().putBoolean("intro", !moves).apply();
            if (moves) { openSettings(); return; }
            closeSheet(); // Switched on: show it.
            introBy = SystemClock.elapsedRealtime() + 1000;
            playIntro();
        });
        setting(list, "Welcome voice", isHome || starts || Welcome.choice(this) == Welcome.OFF ? "Plays when the car starts" : "Needs Car Home as the home screen", new String[] {"Off", "Spoken", "Your recording", "Car Home voice"}[Welcome.choice(this)], this::openVoice);
        setting(list, Picks.NAME, "Free video, music and file sharing apps", "Open", this::openPicks);
        updateValue = setting(list, "Update Car Home", "Version " + Install.version(this) + ". Gets the newest from GitHub", updateValue(), () -> Install.start(this, getPackageName()));
        int ready = finished();
        setting(list, SETUP, "The steps from the first start", ready == 5 ? "Done" : ready + " of 5", this::openSetup);
        setting(list, Diag.NAME, "Something not working? Look here first", "Open", this::openDiag);
        setting(list, "About and privacy", "What leaves this display, and credits", "Open", this::openAbout);
        list.setMinimumHeight(px(settingY));
        put(s, scroll, 0, 98, grid.at[Logic.SHEET][2], grid.at[Logic.SHEET][3] - 98);
        if (at > 0) scroll.post(() -> scroll.scrollTo(0, at));
    }

    private void fitTag() { root.setTag((frame.getWidth() - frame.getPaddingLeft() - frame.getPaddingRight()) + "x" + (frame.getHeight() - frame.getPaddingTop() - frame.getPaddingBottom())); }

    /** Returns the word on the right. */
    private TextView setting(FrameLayout in, String title, String sub, String value, Runnable tap) {
        int w = grid.at[Logic.SHEET][2], y = settingY;
        FrameLayout b = button(in, title + ", " + value, 0, y, w, 104, tap);
        text(b, title, 32, 18, w - 370, 36, 30, bold, p.ink, Gravity.START);
        text(b, sub, 32, 56, w - 370, 28, 21, medium, p.soft, Gravity.START);
        TextView v = text(b, value, w - 332, 0, 300, 104, 26, bold, value.equals("On") ? p.soft : p.accent, Gravity.END);
        line(in, 0, y + 104, w, 2);
        settingY += 106;
        return v;
    }

    // ---- Diagnostics: one page to photograph and send ----
    private final java.util.ArrayList<Object[]> problems = new java.util.ArrayList<>();

    private void problem(String title, String sub, Runnable tap) { problems.add(new Object[] {title, sub, tap}); }

    /** Drawn once, for the moment written at the top. */
    private void openDiag() {
        FrameLayout s = openSheet(Diag.NAME);
        int w = grid.whole[2], h = grid.whole[3];
        text(s, "Car Home " + Install.version(this), w - 510, 14, 384, 34, 24, bold, p.ink, Gravity.END);
        text(s, Diag.now(this), w - 510, 48, 384, 32, 22, medium, p.soft, Gravity.END);

        String[][][] all = Diag.rows(this, media, located(), gps());
        problems.clear();
        String crash = Diag.crash(this);
        if (crash != null) problem("Car Home stopped on " + Diag.crashDay(this), crash, () -> say("Photograph this page and send it"));
        if (!Home.on(this) && !(Boot.on(this) && Boot.allowed(this))) problem("Car Home isn't the home screen", "Tap to choose it", this::offerHome);
        if (!located()) problem("Location isn't allowed", "Tap for Settings", this::openSettings);
        else if (!gps()) problem("Location is switched off", "Tap to switch it on", () -> { if (!go(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))) say("This display has no page for location"); });
        if (!media.allowed) problem("Song names are off", "Tap to allow them", this::allowSongs);
        if (!all[1][2][2].isEmpty()) problem("The welcome voice was silent", all[1][2][1].replace("No, ", "Not played: "), this::openVoice);
        if (Diag.freeStorage(this) < Diag.LITTLE) problem("Storage is nearly full", "Updates may not install", () -> { if (!go(new Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS))) say("Remove apps you don't use"); });
        if (!all[2][2][2].isEmpty()) problem("This player reports no buttons", "Pause and skip may not work", () -> say("Another music app may work better"));

        int y = 98, n = Math.min(grid.tall ? 2 : 3, problems.size());
        if (n == 0) {
            text(s, "Nothing to fix here", 28, y + 16, w - 56, 38, 27, bold, p.ink, Gravity.START);
            text(s, "Still a problem? Photograph this page and send it with your question", 28, y + 56, w - 56, 32, 22, medium, p.soft, Gravity.START);
        }
        for (int i = 0; i < n; i++) {
            Object[] o = problems.get(i);
            int x = i * w / n, cw = (i + 1) * w / n - x;
            FrameLayout b = button(s, o[0] + ", " + o[1], x, y, cw, 104, (Runnable) o[2]);
            text(b, (String) o[0], 28, 16, cw - 30, 38, n == 3 ? 24 : 27, bold, p.warn, Gravity.START);
            text(b, (String) o[1], 28, 56, cw - 30, 32, 20, medium, p.soft, Gravity.START);
            if (i > 0) line(s, x, y, 2, 104);
        }
        y += 104;
        line(s, 0, y, w, 2);
        y += 2;
        int bottom = h - 48, room = bottom - y - 12;
        line(s, 0, bottom, w, 2);
        text(s, grid.tall ? "Without your position, places or network names. Nothing is sent." : "Leaves out your position, saved places and network names. Nothing is sent from here.", 28, bottom + 4, w - 56, 40, 20, medium, p.soft, Gravity.START);
        String[] names = {"Display", "Last start", "Music and signals"};
        int rows = 0, most = 0;
        for (String[][] g : all) { rows += g.length; most = Math.max(most, g.length); }
        // Side by side, or on an upright display below each other. Always all of it at once, for one photo.
        int high = grid.tall ? (room - 3 * 48) / rows : (room - 44) / most;
        high = Math.min(high, 58);
        int size = high >= 40 ? 24 : 22, cw = grid.tall ? w : w / 3;
        for (int k = 0; k < 3; k++) {
            int x = grid.tall ? 0 : k * w / 3, at = y + 10;
            if (!grid.tall && k > 0) line(s, x, y, 2, bottom - y);
            text(s, names[k], x + 26, at, cw - 52, 34, 24, bold, p.accent, Gravity.START);
            at += 36;
            for (String[] r : all[k]) {
                int label = Math.round(r[0].length() * size * .52f) + 18;
                text(s, r[0], x + 26, at, label, high, size, medium, p.soft, Gravity.START);
                text(s, r[1], x + 26 + label, at, cw - 52 - label, high, size, bold, r[2].isEmpty() ? p.ink : p.warn, Gravity.END);
                at += high;
            }
            y = grid.tall ? at + 2 : y;
        }
    }

    // ---- Engine data ----
    private void openEngine() {
        ScrollView old = sheet == null || !Obd.NAME.equals(sheetName) ? null : sheet.findViewWithTag("list");
        int at = old == null ? codesAt : old.getScrollY();
        codesAt = 0;
        FrameLayout s = openSheet(Obd.NAME), list = new FrameLayout(this);
        ScrollView scroll = new ScrollView(this);
        scroll.setTag("list");
        scroll.addView(list);
        put(s, scroll, 0, 98, grid.at[Logic.SHEET][2], grid.at[Logic.SHEET][3] - 98);
        engineShown = null;
        if (Obd.plug(this) == null) { choosePlug(list); return; }

        int w = grid.at[Logic.SHEET][2], third = w / 3;
        engineText = text(list, "", 32, 0, w - 64, 64, 24, bold, p.accent, Gravity.START);
        line(list, 0, 64, w, 2);
        String[] names = {"Engine temperature", "Battery", "Engine speed", "Engine load", "Fuel use", "Speed"};
        for (int i = 0; i < 6; i++) {
            int x = i % 3 * third, y = 66 + i / 3 * 142;
            engine[i] = text(list, "--", x + 4, y + 22, third - 8, 62, 52, figures, p.ink, Gravity.CENTER);
            text(list, names[i], x + 4, y + 90, third - 8, 28, 21, medium, p.soft, Gravity.CENTER);
            if (i % 3 > 0) line(list, x, y, 2, 140);
            if (i % 3 == 0) line(list, 0, y + 140, w, 2);
        }
        settingY = 350;
        Elm e = Obd.car;
        List<String> codes = e == null ? null : e.codes;
        setting(list, "Fault codes", codes == null ? "Not known yet" : codes.isEmpty() ? "The car reports no faults" : "Tap a code to see what it means", codes == null || codes.isEmpty() ? "Check" : "Check again", () -> { Obd.again = true; say("Reading the fault codes"); });
        if (codes != null) for (String c : codes) {
            boolean waiting = c.endsWith("?");
            String code = waiting ? c.substring(0, 5) : c;
            setting(list, code, Faults.of(c).title, waiting ? "Seen once" : "Stored", () -> openFault(code));
        }
        if (e != null && e.needsSize) {
            float size = Obd.litres(this);
            setting(list, "Engine size", "To work out the fuel use of a petrol engine", size == 0 ? "Choose" : size + " litres", () -> {
                int i = 0;
                while (i < Obd.SIZES.length - 1 && Obd.SIZES[i] != size) i++;
                Store.prefs(this).edit().putFloat("engine", Obd.SIZES[(i + 1) % Obd.SIZES.length]).apply();
                openEngine();
            });
        }
        setting(list, Obd.name(this), "Stop using this plug", "Turn off", () -> choosePlug(null, null));
        list.setMinimumHeight(px(settingY));
        engineShown = engineKey();
        showEngine();
        if (at > 0) scroll.post(() -> scroll.scrollTo(0, at));
    }

    /** How far down the engine page was when a code was tapped, for the way back. */
    private int codesAt;

    /** One fault code in plain words. */
    private void openFault(String code) {
        if (sheet != null && Obd.NAME.equals(sheetName)) codesAt = sheet.findViewWithTag("list").getScrollY();
        FrameLayout s = openSheet(code), list = new FrameLayout(this);
        ScrollView scroll = new ScrollView(this);
        scroll.setTag("list");
        scroll.addView(list);
        put(s, scroll, 0, 98, grid.at[Logic.SHEET][2], grid.at[Logic.SHEET][3] - 98);
        Faults.Fault f = Faults.of(code);
        Elm e = Obd.car;
        boolean waiting = e != null && e.codes != null && e.codes.contains(code + "?");
        int w = grid.at[Logic.SHEET][2] - 64;
        text(list, f.title, 32, 16, w, 44, f.title.length() > 44 ? 30 : 34, bold, p.ink, Gravity.START);
        text(list, waiting ? "Seen once. The car confirms it if it happens again" : "Confirmed and stored by the car", 32, 62, w, 30, 22, medium, p.soft, Gravity.START);
        line(list, 0, 106, w + 64, 2);
        part(list, 122, f.known ? "Often caused by" : "What to do", f.causes, p.ink);
        line(list, 0, 242, w + 64, 2);
        part(list, 258, "Can I drive on?", f.drive, f.serious ? p.warn : p.ink);
        line(list, 0, 408, w + 64, 2);
        TextView t = text(list, "A code tells what the car noticed, not which part is broken. Have it checked before you buy parts. Car Home only reads codes and never clears them.", 32, 422, w, 88, 21, medium, p.soft, Gravity.START);
        t.setSingleLine(false);
        t.setGravity(Gravity.TOP | Gravity.START);
        list.setMinimumHeight(px(520));
    }

    private void part(FrameLayout in, int y, String title, String words, int colour) {
        int w = grid.at[Logic.SHEET][2] - 64;
        text(in, title, 32, y, w, 30, 22, bold, p.accent, Gravity.START);
        TextView t = text(in, words, 32, y + 34, w, 100, 25, medium, colour, Gravity.START);
        t.setSingleLine(false);
        t.setGravity(Gravity.TOP | Gravity.START);
    }

    private void choosePlug(FrameLayout list) {
        int y = 0;
        if (Obd.hasBluetooth()) {
            if (!Obd.allowed(this)) {
                choice(list, y, "Allow Bluetooth", "Android asks before Car Home may use a paired plug", R.drawable.ic_bluetooth, () -> {
                    asked = SystemClock.elapsedRealtime();
                    if (Build.VERSION.SDK_INT >= 31) requestPermissions(new String[] {Manifest.permission.BLUETOOTH_CONNECT}, BLUETOOTH);
                });
                y += 142;
            } else for (Obd.Plug d : Obd.paired()) {
                choice(list, y, d.name, "Tap if this is your plug", R.drawable.ic_engine, () -> choosePlug(d.id, d.name));
                y += 142;
            }
            choice(list, y, "Pair a Bluetooth plug", "In Android's settings. The PIN is often 1234 or 0000", R.drawable.ic_bluetooth, () -> { if (!go(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS))) say("This display has no Bluetooth settings"); });
            y += 142;
        }
        choice(list, y, "Use a Wi-Fi plug", "First join the plug's own Wi-Fi in Android's settings", R.drawable.ic_web, () -> choosePlug(Obd.WIFI, "Wi-Fi plug"));
        int w = grid.at[Logic.SHEET][2];
        TextView t = text(list, "You need an ELM327 plug for the OBD-II socket, usually under the steering wheel. Choose one with normal Bluetooth or Wi-Fi. Those for iPhone with Bluetooth LE don't work here.", 32, y + 160, w - 64, 110, 23, medium, p.soft, Gravity.START);
        t.setSingleLine(false);
        t.setGravity(Gravity.TOP | Gravity.START);
    }

    private void choosePlug(String id, String name) {
        Obd.choose(this, id, name);
        build(); // Tapping the car opens this page while a plug is in use.
        fitTag();
        openEngine();
    }

    /** What decides which lines the page has. */
    private String engineKey() { Elm e = Obd.car; return e == null ? "" : e.codes + " " + e.needsSize; }

    private void showEngine() {
        if (engineShown == null) return;
        if (!engineShown.equals(engineKey())) { openEngine(); return; }
        Elm e = Obd.car;
        boolean live = Obd.state == Obd.LIVE && e != null, plug = live || Obd.state == Obd.NO_CAR && e != null;
        String trouble = Obd.warning;
        set(engineText, trouble != null ? trouble + (trouble.startsWith("Engine") ? ". Stop when it is safe and let it cool" : ". Have it checked") : live ? "Connected to the car"
            : Obd.state == Obd.NO_CAR ? "The plug works. Turn on the ignition" : Obd.state == Obd.NO_PLUG ? "Can't reach the plug. Trying again" : "Looking for the plug");
        engineText.setTextColor(trouble != null ? p.warn : live ? p.soft : p.accent);
        boolean hot = trouble != null && trouble.startsWith("Engine");
        set(engine[0], live && !Double.isNaN(e.temp) ? Logic.deg(e.temp) : "--");
        engine[0].setTextColor(hot ? p.warn : p.ink);
        set(engine[1], plug && !Double.isNaN(e.volts) ? figure(e.volts, 1) + " V" : "--");
        engine[1].setTextColor(trouble != null && !hot ? p.warn : p.ink);
        set(engine[2], live && !Double.isNaN(e.rpm) ? Math.round(e.rpm) + " rpm" : "--");
        set(engine[3], live && !Double.isNaN(e.load) ? Math.round(e.load) + "%" : "--");
        set(engine[4], live && !Double.isNaN(e.fuel) ? figure(Logic.volume(e.fuel), Logic.units == Logic.METRIC ? 1 : 2) + " " + Logic.volumeUnit() + "/h" : "--");
        set(engine[5], live && !Double.isNaN(e.kmh) ? Math.round(Logic.dist(e.kmh)) + " " + Logic.speedUnit() : "--");
    }

    private void saveCar(int shape, int colour) {
        Store.prefs(this).edit().putInt("car shape", shape).putInt("car colour", colour).apply();
        build();
        fitTag();
        openCar();
    }

    private void openCar() {
        int w = grid.at[Logic.SHEET][2], h = grid.at[Logic.SHEET][3], shape = Store.prefs(this).getInt("car shape", 0), colour = Store.prefs(this).getInt("car colour", 1), third = w / 3;
        boolean own = shape < 0;
        FrameLayout s = openSheet("Your car");
        for (int i = 0; i < 3; i++) {
            int n = i;
            CarArt art = new CarArt(i, colour, null);
            FrameLayout b = button(s, CarArt.SHAPE[i], i * third, 98, third, 212, () -> saveCar(n, colour));
            float k = grid.scale;
            put(b, new View(this) {
                @Override protected void onDraw(android.graphics.Canvas c) { c.scale(k, k); art.draw(c, 0, 0, 255); }
            }, (third - 236) / 2, 24, 236, 124);
            text(b, CarArt.SHAPE[i], 0, 160, third, 34, 26, bold, n == shape ? p.ink : p.soft, Gravity.CENTER);
            if (n == shape) mark(s, i * third + third / 2 - 40, 302, 80);
        }
        line(s, 0, 310, w, 2);
        int step = (w - 40) / 8;
        for (int i = 0; i < 8; i++) {
            int n = i;
            FrameLayout b = button(s, CarArt.COLOUR[i], 20 + i * step, 312, step, 152, () -> saveCar(Math.max(0, shape), n));
            GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.OVAL);
            g.setColor(CarArt.PAINT[i]);
            g.setStroke(px(2), p.line);
            View dot = new View(this);
            dot.setBackground(g);
            put(b, dot, (step - 60) / 2, 28, 60, 60);
            text(b, CarArt.COLOUR[i], 0, 100, step, 30, 21, bold, !own && n == colour ? p.ink : p.soft, Gravity.CENTER);
            if (!own && n == colour) mark(s, 20 + i * step + step / 2 - 30, 456, 60);
        }
        line(s, 0, 464, w, 2);
        FrameLayout b = button(s, "Use your own picture", 0, 466, w, Math.min(162, h - 466), () -> pick(PICTURE, "image/*"));
        text(b, "Use your own picture", 32, 40, w - 180, 40, 32, bold, p.ink, Gravity.START);
        text(b, own ? "In use now. Tap to change it" : "A PNG without a background looks best", 32, 84, w - 180, 30, 23, medium, p.soft, Gravity.START);
        icon(b, R.drawable.ic_plus, w - 96, 49, 60, p.accent);
    }

    private void mark(ViewGroup in, int x, int y, int w) {
        View v = new View(this);
        v.setBackgroundColor(p.accent);
        put(in, v, x, y, w, 6);
    }

    private void openVoice() {
        ScrollView old = sheet == null || !"Welcome voice".equals(sheetName) ? null : sheet.findViewWithTag("list");
        int at = old == null ? 0 : old.getScrollY();
        FrameLayout s = openSheet("Welcome voice"), list = new FrameLayout(this);
        ScrollView scroll = new ScrollView(this);
        scroll.setTag("list");
        if (at > 0) scrollTo(scroll, at);
        scroll.addView(list);
        choice(list, 0, "Off", "No sound when the car starts", R.drawable.ic_muted, () -> voice(Welcome.OFF));
        choice(list, 142, "Car Home voice", "\u201cGood to have you on board!\u201d In English", R.drawable.ic_sound, () -> voice(Welcome.RECORDED));
        choice(list, 284, "Spoken by this display", "\u201cWelcome aboard. All systems are ready.\u201d", R.drawable.ic_sound, () -> voice(Welcome.SPOKEN));
        choice(list, 426, "Your own recording", "Choose a short sound file", R.drawable.ic_plus, () -> pick(SOUND, "audio/*"));
        settingY = 568;
        boolean every = Welcome.every(this);
        setting(list, "When it plays", every ? "Each time the car starts" : "Not after a stop of under 10 minutes", every ? "Every start" : "Longer stops", () -> { Store.prefs(this).edit().putBoolean("voice every", !every).apply(); openVoice(); });
        int wait = Welcome.wait(this);
        setting(list, "Wait before it plays", "Longer if the beginning is cut off", wait + " seconds", () -> {
            int i = 0;
            while (i < Welcome.WAITS.length - 1 && Welcome.WAITS[i] != wait) i++;
            Store.prefs(this).edit().putInt("voice wait", Welcome.WAITS[(i + 1) % Welcome.WAITS.length]).apply();
            openVoice();
        });
        if (Welcome.choice(this) != Welcome.OFF) setting(list, "Try it", "Plays it now", "Play", this::tryVoice);
        list.setMinimumHeight(px(settingY));
        put(s, scroll, 0, 98, grid.at[Logic.SHEET][2], grid.at[Logic.SHEET][3] - 98);
    }

    private void voice(int choice) {
        Store.prefs(this).edit().putInt("voice", choice).apply();
        if (choice == Welcome.OFF) { back(); return; }
        openVoice();
        tryVoice();
    }

    private void tryVoice() {
        if (muted) { say("Tap Unmute first"); return; }
        if (audio().getStreamVolume(AudioManager.STREAM_MUSIC) == 0) say("The volume is at 0. Turn it up to hear it");
        boolean own = Welcome.choice(this) == Welcome.OWN;
        Welcome.play(getApplicationContext(), () -> say(own ? "This display can't play that file. Try an MP3" : "This display has no voice installed. Use the Car Home voice"));
    }

    private void openAbout() {
        FrameLayout s = openSheet("About and privacy");
        int w = grid.at[Logic.SHEET][2];
        String[] lines = {
            "Car Home has no account, no ads and no tracking. Trips, places, engine data and settings stay on this display.",
            "For weather, your position to about 1 km goes to Open-Meteo.com.",
            "Work, Home and nearby places open in your maps app, which then knows where you go.",
            "GitHub is contacted only by Update, Install and Recommended apps.",
            "Notification access is used only to see which song is playing.",
            "Weather and air quality data by Open-Meteo.com, licence CC BY 4.0.",
            "Speed comes from GPS. Trust your car's own speedometer.",
            "Open Headunit, by Andr\u00e9 Rinas (AGPL-3.0), shows Android Auto. Google made or approved neither app.",
        };
        TextView t = text(s, TextUtils.join("\n\n", lines), 32, 120, w - 64, grid.at[Logic.SHEET][3] - 140, 23, medium, p.ink, Gravity.START);
        t.setSingleLine(false);
        t.setGravity(Gravity.TOP | Gravity.START);
    }

    // ---- The driver's own picture and sound, copied into this app so the original can be moved ----
    private void pick(int what, String type) {
        try {
            picking = SystemClock.elapsedRealtime();
            startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).setType(type), what);
        } catch (RuntimeException e) {
            picking = 0; // Android also reports this as a cancelled choice.
            openFiles(what);
        }
    }

    /** Car Home's own list of pictures or sounds. */
    private void openFiles(int what) {
        boolean pictures = what == PICTURE;
        filesFor = what;
        if (Build.VERSION.SDK_INT > 32) { say("This display has no app for choosing files"); return; }
        if (Build.VERSION.SDK_INT >= 23 && !Old.allowed(this, Manifest.permission.READ_EXTERNAL_STORAGE)) {
            asked = SystemClock.elapsedRealtime();
            requestPermissions(new String[] {Manifest.permission.READ_EXTERNAL_STORAGE}, FILES);
            return;
        }
        FrameLayout s = openSheet(pictures ? "Choose a picture" : "Choose a sound");
        background.execute(() -> {
            List<Apps.App> list = Files.list(getApplicationContext(), pictures);
            main.post(() -> {
                if (sheet != s) return;
                if (list.isEmpty()) {
                    TextView t = text(s, pictures ? "No pictures found. Copy one to the display or plug in a USB stick, wait a minute and try again." : "No sounds found. Copy one to the display or plug in a USB stick, wait a minute and try again.", 32, 130, grid.at[Logic.SHEET][2] - 64, 120, 26, medium, p.ink, Gravity.START);
                    t.setSingleLine(false);
                    t.setGravity(Gravity.TOP | Gravity.START);
                } else showApps(s, list, a -> use(what, android.net.Uri.parse(a.id)), null);
            });
        });
    }

    @Override protected void onActivityResult(int what, int result, Intent data) {
        if (what == HOME) {
            // As with location: an answer this quick means Android didn't ask, because it was refused before.
            if (result != RESULT_OK && SystemClock.elapsedRealtime() - asked < 500 && !Home.page(this)) say(NO_PAGE);
            return;
        }
        if (result != RESULT_OK || data == null || data.getData() == null) {
            boolean dummy = picking != 0 && SystemClock.elapsedRealtime() - picking < 700; // The app for files closed at once.
            picking = 0;
            if (dummy) openFiles(what);
            return;
        }
        use(what, data.getData());
    }

    private void use(int what, android.net.Uri from) {
        background.execute(() -> {
            boolean ok = what == PICTURE ? copyPicture(from) : copySound(from);
            main.post(() -> {
                if (root == null) build(); // Android closed the app while the file was being chosen.
                if (!ok) say(what == PICTURE ? "Couldn't open that picture" : "Couldn't use that file. Choose a sound under 5 MB");
                else if (what == PICTURE) saveCar(-1, Store.prefs(this).getInt("car colour", 1));
                else voice(Welcome.OWN);
            });
        });
    }

    private boolean copyPicture(android.net.Uri from) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            try (InputStream in = getContentResolver().openInputStream(from)) { BitmapFactory.decodeStream(in, null, o); }
            if (o.outWidth <= 0) return false;
            o.inJustDecodeBounds = false;
            o.inSampleSize = 1;
            while (Math.max(o.outWidth, o.outHeight) / o.inSampleSize > 1400) o.inSampleSize *= 2;
            Bitmap b;
            try (InputStream in = getContentResolver().openInputStream(from)) { b = BitmapFactory.decodeStream(in, null, o); }
            if (b == null) return false;
            float k = Math.min(1, 700f / Math.max(b.getWidth(), b.getHeight()));
            b = Bitmap.createScaledBitmap(b, Math.max(1, Math.round(b.getWidth() * k)), Math.max(1, Math.round(b.getHeight() * k)), true);
            int w = b.getWidth(), h = b.getHeight();
            int[] px = new int[w * h];
            b.getPixels(px, 0, w, 0, 0, w, h);
            if (Cutout.clear(px, w, h) || Cutout.clean(px, w, h)) {
                int[] at = Cutout.box(px, w, h);
                b = Bitmap.createBitmap(px, at[1] * w + at[0], w, at[2], at[3], Bitmap.Config.ARGB_8888);
            } else b = framed(b);
            File part = new File(getFilesDir(), "part");
            try (OutputStream out = new FileOutputStream(part)) { b.compress(Bitmap.CompressFormat.PNG, 100, out); }
            return part.renameTo(CarArt.file(this));
        } catch (IOException | RuntimeException e) {
            return false;
        }
    }

    /** A photo with scenery: cut to the shape of the space for the car, with round corners, so it doesn't look like a stray square. */
    private static Bitmap framed(Bitmap b) {
        int w = Math.min(b.getWidth(), Math.round(b.getHeight() * 1.6f)), h = Math.min(b.getHeight(), Math.round(w / 1.6f));
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        android.graphics.BitmapShader s = new android.graphics.BitmapShader(b, android.graphics.Shader.TileMode.CLAMP, android.graphics.Shader.TileMode.CLAMP);
        android.graphics.Matrix m = new android.graphics.Matrix();
        m.setTranslate((w - b.getWidth()) / 2f, (h - b.getHeight()) / 2f);
        s.setLocalMatrix(m);
        paint.setShader(s);
        new android.graphics.Canvas(out).drawRoundRect(new android.graphics.RectF(0, 0, w, h), w * .09f, w * .09f, paint);
        return out;
    }

    private boolean copySound(android.net.Uri from) {
        File part = new File(getFilesDir(), "part");
        try (InputStream in = getContentResolver().openInputStream(from); OutputStream out = new FileOutputStream(part)) {
            byte[] b = new byte[16384];
            long all = 0;
            for (int n; (n = in.read(b)) > 0; ) {
                all += n;
                if (all > 5_000_000) return false;
                out.write(b, 0, n);
            }
        } catch (IOException | RuntimeException e) {
            return false;
        }
        return part.renameTo(Welcome.file(this));
    }

    // ---- All apps ----
    private void openApps() {
        showHidden = false;
        FrameLayout s = openSheet("All apps");
        int w = grid.at[Logic.SHEET][2];
        toggle(s, w - 550, () -> showHidden ? "Hide extras" : "Show hidden", () -> { showHidden = !showHidden; loadApps(s); });
        toggle(s, w - 326, () -> "Settings", () -> { Install.newest = false; openSettings(); });
        loadApps(s);
    }

    private void toggle(ViewGroup in, int x, Logic.From<String> label, Runnable tap) {
        TextView[] t = new TextView[1];
        FrameLayout b = button(in, label.get(), x, 0, 224, 96, () -> { tap.run(); t[0].setText(label.get()); });
        t[0] = text(b, label.get(), 0, 0, 224, 96, 22, bold, p.accent, Gravity.CENTER);
    }

    /** Asked for each time, so new installs appear by themselves. Hold an app to hide it or bring it back. */
    private void loadApps(FrameLayout s) {
        load(s, showHidden, a -> { closeSheet(); if (!go(a.intent())) say("Couldn't open " + a.name); }, a -> {
            Set<String> hidden = Apps.hidden(this);
            boolean hide = hidden.add(a.id);
            if (!hide) hidden.remove(a.id);
            Store.prefs(this).edit().putStringSet("hidden", hidden).apply();
            say(a.name + (hide ? " hidden. Find it under Show hidden" : " is back"));
            loadApps(s);
        });
    }

    private void openPicker(String title, Logic.To<Apps.App> chosen) { load(openSheet(title), true, chosen, null); }

    private void load(FrameLayout s, boolean all, Logic.To<Apps.App> tap, Logic.To<Apps.App> hold) {
        background.execute(() -> {
            List<Apps.App> list = Apps.list(getApplicationContext(), all);
            main.post(() -> { if (sheet == s) showApps(s, list, tap, hold); });
        });
    }

    private void showApps(FrameLayout s, List<Apps.App> list, Logic.To<Apps.App> tap, Logic.To<Apps.App> hold) {
        View old = s.findViewWithTag("list");
        if (old != null) s.removeView(old);
        int w = grid.at[Logic.SHEET][2], columns = w / 170, cw = w / columns;
        GridView g = new GridView(this);
        g.setTag("list");
        g.setNumColumns(columns);
        g.setSelector(new ColorDrawable(Color.TRANSPARENT));
        g.setPadding(0, px(6), 0, px(28));
        g.setClipToPadding(false);
        g.setVerticalFadingEdgeEnabled(true);
        g.setFadingEdgeLength(px(56));
        g.setAdapter(new BaseAdapter() {
            @Override public int getCount() { return list.size(); }
            @Override public Object getItem(int n) { return list.get(n); }
            @Override public long getItemId(int n) { return n; }
            @Override public View getView(int n, View v, ViewGroup parent) {
                Apps.App a = list.get(n);
                FrameLayout cell = new FrameLayout(HomeActivity.this);
                cell.setLayoutParams(new GridView.LayoutParams(px(cw), px(152)));
                FrameLayout b = button(cell, a.name, 0, 0, cw, 152, () -> tap.accept(a));
                if (hold != null) b.setOnLongClickListener(x -> { hold.accept(a); return true; });
                ImageView i = icon(b, R.drawable.ic_apps, (cw - 64) / 2, 25, 64, p.accent);
                if (a.own != null) { i.setImageTintList(null); i.setImageDrawable(a.own); } else i.setImageResource(a.icon);
                text(b, a.name, 6, 103, cw - 12, 28, 23, bold, a.hidden ? p.soft : p.ink, Gravity.CENTER);
                if (a.hidden) b.setAlpha(.5f);
                return cell;
            }
        });
        put(s, g, 0, 98, w, grid.at[Logic.SHEET][3] - 98);
    }
}

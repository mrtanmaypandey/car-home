package app.carhome.launcher;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import java.io.File;

/** An optional greeting, once after the car starts: when the display starts, or wakes up if it only sleeps while the car is off. Skipped when muted and, if the driver wants, after a short stop. */
final class Welcome {
    static final int OFF = 0, SPOKEN = 1, OWN = 2, RECORDED = 3;
    private static final String LINE = "Welcome aboard. All systems are ready. Please fasten your seatbelt, and enjoy the drive.";
    /** Kept here while it plays, or Android may throw it away halfway. */
    private static MediaPlayer playing;
    private static BroadcastReceiver waking;
    private Welcome() {}

    static File file(Context c) { return new File(c.getFilesDir(), "welcome"); }

    static int choice(Context c) { return Store.prefs(c).getInt("voice", OFF); }

    /** Seconds before it plays: many displays switch their speakers on some time after the screen. */
    static final int[] WAITS = {2, 4, 6, 8, 12, 16, 20};

    static int wait(Context c) { return Store.prefs(c).getInt("voice wait", 4); }

    /** After every start, or only when the car was off for ten minutes. */
    static boolean every(Context c) { return Store.prefs(c).getBoolean("voice every", true); }

    /** Tells the home screen that the car was just started, whether or not the voice is on. */
    static Runnable started;

    private static void started() { if (started != null) started.run(); }

    /** For the Diagnostics page: what became of the voice at the last start. */
    private static void note(Context c, String what) { Store.prefs(c).edit().putString("voice note", what).apply(); }

    static void maybe(Context c) {
        int boot = Old.boot(c);
        boolean heard = Store.prefs(c).getInt("boot", -1) == boot;
        if (heard) { woke(c, false); return; } // Some displays close every app before they sleep.
        Store.prefs(c).edit().putInt("boot", boot).putLong("slept", slept()).putLong("opened after", SystemClock.elapsedRealtime() / 1000).remove("off").remove("woke at").apply();
        boolean late = SystemClock.elapsedRealtime() > 300000;
        if (!late) started();
        note(c, late ? "Not played: opened late" : Store.prefs(c).getBoolean("muted", false) ? "Not played: muted" : "Not played: closed");
        // Later than five minutes is not a startup: the app was just installed or restarted.
        if (choice(c) == OFF || late || Store.prefs(c).getBoolean("muted", false)) return;
        long alive = Store.prefs(c).getLong("alive", 0);
        Handler h = new Handler(Looper.getMainLooper());
        h.postDelayed(new Runnable() {
            private int tries;
            @Override public void run() {
                // The clock may be wrong until the display is online. Wait a little for it, to tell a short stop from a new drive.
                if (!every(c) && alive > 0 && Store.now() < alive && tries++ < 20) { h.postDelayed(this, 1000); return; }
                if (Logic.welcome(Store.now(), alive, every(c))) greet(c); else note(c, "Not played: short stop");
            }
        }, wait(c) * 1000L);
    }

    /** What makers of displays send when the ignition goes on or off. Not all do, and the names differ. */
    private static final String[] KEY = {"android.intent.action.ACC_ON", "com.android.action.ACC_ON", "com.android.action.acc_on", "xy.android.acc.on", "com.xyauto.acc.on", "com.xy.acc.on"};

    static void listen(Context any) {
        if (waking != null) return;
        Context c = any.getApplicationContext();
        waking = new BroadcastReceiver() {
            @Override public void onReceive(Context x, Intent i) {
                String a = String.valueOf(i.getAction()).toLowerCase(java.util.Locale.ROOT);
                if (!a.contains("screen")) Store.prefs(c).edit().putBoolean(a.endsWith("off") ? "key off" : "key on", true).apply();
                if (a.endsWith("off")) { if (!Store.prefs(c).contains("off")) Store.prefs(c).edit().putLong("off", SystemClock.elapsedRealtime()).apply(); }
                else woke(c, !a.endsWith("screen_on"));
            }
        };
        IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_ON);
        f.addAction(Intent.ACTION_SCREEN_OFF);
        for (String on : KEY) { f.addAction(on); f.addAction(on.substring(0, on.length() - 2) + (on.endsWith("ON") ? "OFF" : "off")); }
        // Another app could send these too. All it would get is this greeting.
        if (android.os.Build.VERSION.SDK_INT >= 33) c.registerReceiver(waking, f, Context.RECEIVER_EXPORTED); else c.registerReceiver(waking, f);
    }

    static void stop(Context any) {
        if (waking != null) any.getApplicationContext().unregisterReceiver(waking);
        waking = null;
    }

    /** How long the display has been asleep since it started, all together. Doesn't depend on its clock, and stands still while the car is on. */
    private static long slept() { return SystemClock.elapsedRealtime() - SystemClock.uptimeMillis(); }

    /** The screen came on, or with key the ignition did. A display either slept while the car was off, or only darkened its screen. */
    private static void woke(Context c, boolean key) {
        long now = slept(), before = Store.prefs(c).getLong("slept", now), off = Store.prefs(c).getLong("off", -1), dark = off < 0 ? 0 : SystemClock.elapsedRealtime() - off;
        Store.prefs(c).edit().putLong("slept", now).remove("off").apply();
        boolean parked = key || DriveService.trip.mode != Logic.Trip.DRIVE;
        if (Logic.newDrive(before, now, true) || Logic.newDrive(0, dark, true) && parked) {
            Store.prefs(c).edit().putLong("woke at", Store.now()).apply();
            note(c, "Not played: short stop");
            started();
        }
        boolean asleep = Logic.newDrive(before, now, every(c));
        // Someone can darken the screen on the road as well, so then the trip must have ended too, unless the ignition says so.
        boolean darkened = Logic.newDrive(0, dark, every(c)) && parked;
        if (choice(c) == OFF || !asleep && !darkened) return;
        // Time for the sound to wake up as well, and for GPS to tell a parked car from one on the road with its screen just switched on.
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            boolean ours = Obd.home || Home.on(c); // Not on a phone where Car Home is only being tried out.
            if (ours && DriveService.kmh < 10) greet(c); else note(c, ours ? "Not played: driving" : "Not played: not home");
        }, Math.max(3, wait(c)) * 1000L);
    }

    private static long greeted;

    /** Once, even if the display reports its start in more than one way. */
    private static void greet(Context c) {
        long t = SystemClock.elapsedRealtime();
        if (Store.prefs(c).getBoolean("muted", false)) { note(c, "Not played: muted"); return; }
        if (greeted != 0 && t - greeted < 60000) return;
        greeted = t;
        boolean silent = ((AudioManager) c.getSystemService(Context.AUDIO_SERVICE)).getStreamVolume(AudioManager.STREAM_MUSIC) == 0;
        note(c, silent ? "Volume was at 0" : "Played");
        play(c, null);
    }

    /** failed runs when this display can't play the chosen one. Without it, at the start of a drive, Car Home's own recording steps in. */
    static void play(Context c, Runnable failed) { play(c, choice(c), failed != null ? failed : () -> play(c, RECORDED, () -> note(c, "Not played: no sound"))); }

    private static void end(AudioManager am, AudioManager.OnAudioFocusChangeListener f) {
        if (playing != null) playing.release();
        playing = null;
        am.abandonAudioFocus(f);
    }

    private static void play(Context c, int which, Runnable failed) {
        AudioManager am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
        AudioAttributes a = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build();
        AudioManager.OnAudioFocusChangeListener f = change -> {};
        if (which == OWN || which == RECORDED) {
            int session = am.generateAudioSessionId();
            if (playing != null) end(am, f);
            MediaPlayer p = which == OWN ? MediaPlayer.create(c, Uri.fromFile(file(c)), null, a, session) : MediaPlayer.create(c, R.raw.welcome, a, session);
            if (p == null) { failed.run(); return; }
            p.setOnCompletionListener(x -> end(am, f));
            p.setOnErrorListener((x, what, extra) -> { end(am, f); failed.run(); return true; });
            am.requestAudioFocus(f, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK);
            playing = p;
            p.start();
            return;
        }
        Handler main = new Handler(Looper.getMainLooper());
        TextToSpeech[] t = new TextToSpeech[1];
        t[0] = new TextToSpeech(c, status -> main.post(() -> {
            if (status != TextToSpeech.SUCCESS || t[0].setLanguage(java.util.Locale.ENGLISH) < 0) {
                t[0].shutdown();
                failed.run();
                return;
            }
            t[0].setAudioAttributes(a);
            t[0].setSpeechRate(.92f);
            t[0].setOnUtteranceProgressListener(new UtteranceProgressListener() {
                private void end() { main.post(() -> { am.abandonAudioFocus(f); t[0].shutdown(); }); }
                @Override public void onStart(String id) {}
                @Override public void onDone(String id) { end(); }
                @Override public void onError(String id) { end(); }
            });
            am.requestAudioFocus(f, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK);
            if (t[0].speak(LINE, TextToSpeech.QUEUE_FLUSH, null, "welcome") != TextToSpeech.SUCCESS) { am.abandonAudioFocus(f); t[0].shutdown(); }
        }));
    }
}

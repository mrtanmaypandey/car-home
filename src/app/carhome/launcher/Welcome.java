package app.carhome.launcher;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import java.io.File;

/** An optional greeting, once after the car starts. Skipped after a short stop and when muted. */
final class Welcome {
    static final int OFF = 0, SPOKEN = 1, OWN = 2;
    private static final String LINE = "Welcome aboard. All systems are ready. Please fasten your seatbelt, and enjoy the drive.";
    /** Kept here while it plays, or Android may throw it away halfway. */
    private static MediaPlayer playing;
    private Welcome() {}

    static File file(Context c) { return new File(c.getFilesDir(), "welcome"); }

    static int choice(Context c) { return Store.prefs(c).getInt("voice", OFF); }

    static void maybe(Context c) {
        int boot = Settings.Global.getInt(c.getContentResolver(), Settings.Global.BOOT_COUNT, 0);
        boolean heard = Store.prefs(c).getInt("boot", -1) == boot;
        Store.prefs(c).edit().putInt("boot", boot).apply();
        // Later than three minutes is not a startup: the app was just installed or restarted.
        if (heard || choice(c) == OFF || SystemClock.elapsedRealtime() > 180000 || Store.prefs(c).getBoolean("muted", false)) return;
        long alive = Store.prefs(c).getLong("alive", 0);
        Handler h = new Handler(Looper.getMainLooper());
        h.postDelayed(new Runnable() {
            private int tries;
            @Override public void run() {
                // The clock may be wrong until the display is online. Wait a little for it, to tell a short stop from a new drive.
                if (alive > 0 && Store.now() < alive && tries++ < 20) { h.postDelayed(this, 1000); return; }
                if (Logic.welcome(Store.now(), alive) && !Store.prefs(c).getBoolean("muted", false)) play(c, null);
            }
        }, 1500);
    }

    /** failed runs when there is nothing on this display that can say it. */
    static void play(Context c, Runnable failed) {
        AudioManager am = c.getSystemService(AudioManager.class);
        AudioAttributes a = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build();
        AudioFocusRequest f = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(a).build();
        if (choice(c) == OWN) {
            MediaPlayer p = MediaPlayer.create(c, Uri.fromFile(file(c)), null, a, am.generateAudioSessionId());
            if (p == null) { if (failed != null) failed.run(); return; }
            p.setOnCompletionListener(x -> { x.release(); playing = null; am.abandonAudioFocusRequest(f); });
            am.requestAudioFocus(f);
            playing = p;
            p.start();
            return;
        }
        Handler main = new Handler(Looper.getMainLooper());
        TextToSpeech[] t = new TextToSpeech[1];
        t[0] = new TextToSpeech(c, status -> main.post(() -> {
            if (status != TextToSpeech.SUCCESS || t[0].setLanguage(java.util.Locale.ENGLISH) < 0) {
                t[0].shutdown();
                if (failed != null) failed.run();
                return;
            }
            t[0].setAudioAttributes(a);
            t[0].setSpeechRate(.92f);
            t[0].setOnUtteranceProgressListener(new UtteranceProgressListener() {
                private void end() { main.post(() -> { am.abandonAudioFocusRequest(f); t[0].shutdown(); }); }
                @Override public void onStart(String id) {}
                @Override public void onDone(String id) { end(); }
                @Override public void onError(String id) { end(); }
            });
            am.requestAudioFocus(f);
            if (t[0].speak(LINE, TextToSpeech.QUEUE_FLUSH, null, "welcome") != TextToSpeech.SUCCESS) { am.abandonAudioFocusRequest(f); t[0].shutdown(); }
        }));
    }
}

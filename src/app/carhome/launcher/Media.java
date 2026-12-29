package app.carhome.launcher;

import android.content.ComponentName;
import android.content.Context;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSession;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.text.TextUtils;
import android.view.KeyEvent;
import java.util.ArrayList;
import java.util.List;

/** Follows whichever app is playing, and controls that app. */
final class Media {
    private final Context c;
    private final Runnable onChange;
    private final List<MediaController> watched = new ArrayList<>();
    private MediaSession.Token newest;
    private boolean listening;
    /** False until notification access is allowed; the buttons then work as plain media keys. */
    boolean allowed;

    Media(Context c, Runnable onChange) { this.c = c; this.onChange = onChange; }

    private final MediaSessionManager.OnActiveSessionsChangedListener changed = this::watch;

    void start() {
        MediaSessionManager m = (MediaSessionManager) c.getSystemService(Context.MEDIA_SESSION_SERVICE);
        ComponentName me = new ComponentName(c, MediaAccess.class);
        try {
            if (!listening) m.addOnActiveSessionsChangedListener(changed, me);
            listening = allowed = true;
            watch(m.getActiveSessions(me));
        } catch (SecurityException e) {
            allowed = false;
            onChange.run();
        }
    }

    void stop() {
        if (listening) ((MediaSessionManager) c.getSystemService(Context.MEDIA_SESSION_SERVICE)).removeOnActiveSessionsChangedListener(changed);
        listening = false;
        watch(null);
    }

    private void watch(List<MediaController> now) {
        for (MediaController m : watched) m.unregisterCallback(callback(m));
        watched.clear();
        callbacks.clear();
        if (now != null) {
            for (MediaController m : now) {
                if (m.getPackageName().equals("com.android.server.telecom")) continue; // Headset button, not music.
                watched.add(m);
                m.registerCallback(callback(m));
            }
        }
        onChange.run();
    }

    private final java.util.Map<MediaController, MediaController.Callback> callbacks = new java.util.HashMap<>();

    private MediaController.Callback callback(MediaController m) {
        MediaController.Callback k = callbacks.get(m);
        if (k == null) {
            k = new MediaController.Callback() {
                private boolean was = playing(m);
                @Override public void onPlaybackStateChanged(PlaybackState s) {
                    boolean is = playing(m);
                    if (is && !was) newest = m.getSessionToken();
                    was = is;
                    onChange.run();
                }
                @Override public void onMetadataChanged(MediaMetadata d) { onChange.run(); }
            };
            callbacks.put(m, k);
        }
        return k;
    }

    static boolean playing(MediaController m) {
        PlaybackState s = m == null ? null : m.getPlaybackState();
        return s != null && (s.getState() == PlaybackState.STATE_PLAYING || s.getState() == PlaybackState.STATE_BUFFERING);
    }

    /** The phone in Android Auto was the last one playing. */
    private boolean phoneLast;

    /** The newest app playing; else the one used last, even if paused; else a connected phone; else null. */
    MediaController current() {
        MediaController first = null, paused = null, phone = null;
        String last = lastApp();
        for (MediaController m : watched) {
            if (playing(m)) {
                if (m.getSessionToken().equals(newest)) return remember(m);
                if (first == null) first = m;
            } else if (m.getPackageName().equals(Auto.APP)) {
                if (Auto.live || phoneLast) phone = m; // It also has a player while it waits for a phone.
            } else if (paused == null && m.getPackageName().equals(last) && (title(m) != null || bluetooth(m))) {
                paused = m;
            }
        }
        return first != null ? remember(first) : phone != null && (phoneLast || paused == null) ? phone : paused;
    }

    /** The phone only until Car Home closes: without it, Open Headunit has nothing to play. */
    private MediaController remember(MediaController m) {
        phoneLast = m.getPackageName().equals(Auto.APP);
        if (!phoneLast && !m.getPackageName().equals(lastApp())) Store.prefs(c).edit().putString("player", m.getPackageName()).apply();
        return m;
    }

    /** Music from a phone over Bluetooth. Such players often report no title, and not which buttons they understand. */
    private static boolean bluetooth(MediaController m) { return m.getPackageName().contains("bluetooth") || m.getPackageName().contains(".bt"); }

    String lastApp() { return Store.prefs(c).getString("player", ""); }

    static String title(MediaController m) {
        MediaMetadata d = m.getMetadata();
        if (d == null) return null;
        CharSequence t = d.getText(MediaMetadata.METADATA_KEY_DISPLAY_TITLE);
        if (TextUtils.isEmpty(t)) t = d.getText(MediaMetadata.METADATA_KEY_TITLE);
        return TextUtils.isEmpty(t) ? null : t.toString();
    }

    static boolean can(MediaController m, long action) { return m != null && m.getPlaybackState() != null && (m.getPlaybackState().getActions() & action) != 0; }

    /** Whether to show the button as working. A player that reports no buttons at all may still know them. */
    static boolean shows(MediaController m, long action) { return can(m, action) || m != null && (m.getPlaybackState() == null || m.getPlaybackState().getActions() == 0); }

    /** In words, for the Diagnostics page. */
    static String buttons(MediaController m) {
        boolean pause = can(m, PlaybackState.ACTION_PAUSE | PlaybackState.ACTION_PLAY_PAUSE | PlaybackState.ACTION_PLAY), skip = can(m, PlaybackState.ACTION_SKIP_TO_NEXT);
        return pause && skip ? "All" : pause ? "Pause only" : skip ? "Skip only" : "None reported";
    }

    private static void button(MediaController m, int key) {
        m.dispatchMediaButtonEvent(new KeyEvent(KeyEvent.ACTION_DOWN, key));
        m.dispatchMediaButtonEvent(new KeyEvent(KeyEvent.ACTION_UP, key));
    }

    /** The player that kept playing although Car Home holds the sound, and was paused for it. */
    private MediaController hushed;

    /** Most players stop by themselves on Mute. Some, such as Bluetooth music on many displays, have to be told. */
    void hush() {
        MediaController m = allowed ? current() : null;
        if (m == null || !playing(m) || m.getPackageName().equals(Auto.APP)) return;
        hushed = m;
        if (can(m, PlaybackState.ACTION_PAUSE)) m.getTransportControls().pause(); else button(m, KeyEvent.KEYCODE_MEDIA_PAUSE);
    }

    void unhush() {
        MediaController m = hushed;
        hushed = null;
        if (m == null || playing(m)) return;
        if (can(m, PlaybackState.ACTION_PLAY)) m.getTransportControls().play(); else button(m, KeyEvent.KEYCODE_MEDIA_PLAY);
    }

    /** Returns false if there was nothing to control, so the caller can open an app instead. */
    boolean press(int key) {
        MediaController m = allowed ? current() : null;
        if (m == null) {
            AudioManager a = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
            boolean active = a.isMusicActive();
            a.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, key));
            a.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, key));
            return active;
        }
        MediaController.TransportControls t = m.getTransportControls();
        if (key == KeyEvent.KEYCODE_MEDIA_NEXT) { if (can(m, PlaybackState.ACTION_SKIP_TO_NEXT)) t.skipToNext(); else if (shows(m, 0)) button(m, key); }
        else if (key == KeyEvent.KEYCODE_MEDIA_PREVIOUS) { if (can(m, PlaybackState.ACTION_SKIP_TO_PREVIOUS)) t.skipToPrevious(); else if (shows(m, 0)) button(m, key); }
        else if (m.getPackageName().equals(Auto.APP)) button(m, key); // It often doesn't know whether the phone is playing. The phone does.
        else if (!can(m, playing(m) ? PlaybackState.ACTION_PAUSE : PlaybackState.ACTION_PLAY)) button(m, can(m, PlaybackState.ACTION_PLAY_PAUSE) || shows(m, 0) ? key : playing(m) ? KeyEvent.KEYCODE_MEDIA_PAUSE : KeyEvent.KEYCODE_MEDIA_PLAY);
        else if (playing(m)) t.pause();
        else t.play();
        return true;
    }
}

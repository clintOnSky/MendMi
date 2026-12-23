package app.mendme;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.os.SystemClock;

/**
 * Lets an earbud tap end an app call.
 *
 * Android answers the tap by closing the earbuds' call audio, and WhatsApp carries on through the phone. No app is
 * told about the tap, so it is worked out from the order of events: a tap closes the audio first and the app changes
 * route afterwards, while someone moving the sound changes the route first. That order isn't always visible, so a call
 * now on the loudspeaker is left alone too: a tap only ever sends it to the earpiece. Main thread only.
 */
final class HangUp {
    /** The new route has taken up to 1.3 s to show. Also covers earbuds going back in their case. */
    private static final long CHECK_MS = 1500;
    /** Call audio can drop and return while an app connects. */
    private static final long STEADY_MS = 2000;
    private static HangUp now;

    private final Context c;
    private final AudioManager am;
    private final String key, app;
    private PendingIntent button;
    private long onSince, routeLeft;
    private final AudioManager.OnCommunicationDeviceChangedListener route = d -> {
        if (d == null || !bluetooth(d)) routeLeft = SystemClock.elapsedRealtime();
    };
    private final BroadcastReceiver audio = new BroadcastReceiver() {
        @Override public void onReceive(Context x, Intent i) {
            int s = i.getIntExtra(AudioManager.EXTRA_SCO_AUDIO_STATE, -1);
            if (s == AudioManager.SCO_AUDIO_STATE_CONNECTED) onSince = SystemClock.elapsedRealtime();
            else if (s == AudioManager.SCO_AUDIO_STATE_DISCONNECTED && !isInitialStickyBroadcast()) dropped();
        }
    };

    private HangUp(Context c, String key, String app) {
        this.c = c; this.key = key; this.app = app;
        am = c.getSystemService(AudioManager.class);
        am.addOnCommunicationDeviceChangedListener(c.getMainExecutor(), route);
        c.registerReceiver(audio, new IntentFilter(AudioManager.ACTION_SCO_AUDIO_STATE_UPDATED), Context.RECEIVER_NOT_EXPORTED);
    }

    /** An app call is going on, and this button ends it. */
    static void follow(Context c, String key, String app, PendingIntent button) {
        if (!Events.hangUp(c)) { stop(); return; }
        if (now != null && !now.key.equals(key)) stop();
        if (now == null) { now = new HangUp(c, key, app); Events.add(c, app + ": call on, an earbud tap can end it"); }
        now.button = button;
    }

    static void over(String key) { if (now != null && now.key.equals(key)) stop(); }

    static void stop() {
        if (now == null) return;
        now.am.removeOnCommunicationDeviceChangedListener(now.route);
        now.c.unregisterReceiver(now.audio);
        now = null;
    }

    private void dropped() {
        long at = SystemClock.elapsedRealtime(), on = onSince;
        onSince = 0;
        if (on == 0 || at - on < STEADY_MS) return;
        boolean moved = at - routeLeft < STEADY_MS;
        Bridge.MAIN.postDelayed(() -> {
            if (now != this || am.getMode() != AudioManager.MODE_IN_COMMUNICATION) return;
            String seen = "route " + (routeLeft == 0 ? "unchanged" : (routeLeft - at) + " ms from the drop");
            if (moved) Events.add(c, app + ": sound was moved, call left alone (" + seen + ")");
            else if (onSince != 0) Events.add(c, app + ": earbud audio came back, call left alone");
            else if (speaker()) Events.add(c, app + ": on the loudspeaker, call left alone (" + seen + ")");
            else if (!buds()) Events.add(c, app + ": earbuds gone, call left alone");
            else {
                Events.add(c, app + ": earbud tap, hanging up (" + seen + ")");
                Bridge.press(c, button, "hang up");
            }
        }, CHECK_MS);
    }

    private boolean speaker() {
        AudioDeviceInfo d = am.getCommunicationDevice();
        return d != null && d.getType() == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER;
    }

    private boolean buds() {
        for (AudioDeviceInfo d : am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)) if (bluetooth(d)) return true;
        return false;
    }

    private static boolean bluetooth(AudioDeviceInfo d) {
        int t = d.getType();
        return t == AudioDeviceInfo.TYPE_BLUETOOTH_SCO || t == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || t == AudioDeviceInfo.TYPE_BLE_HEADSET;
    }
}

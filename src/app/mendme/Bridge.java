package app.mendme;

import android.app.ActivityOptions;
import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Context;
import android.media.AudioDeviceCallback;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.telecom.DisconnectCause;
import android.telecom.PhoneAccount;
import android.telecom.PhoneAccountHandle;
import android.telecom.TelecomManager;

/** Mirrors one ringing app call into Android's phone system. Main thread only. */
final class Bridge {
    static final class Ring {
        final String key, app, caller;
        final PendingIntent answer, decline;
        boolean announced;
        BridgeConnection connection;
        QuietRing quiet;
        Ring(String key, String app, String caller, PendingIntent answer, PendingIntent decline) {
            this.key = key; this.app = app; this.caller = caller; this.answer = answer; this.decline = decline;
        }
    }

    static final Handler MAIN = new Handler(Looper.getMainLooper());
    static final long SAFETY_MS = 120_000;
    /** Watches seem to ignore a call with no number. From the range UK regulator Ofcom reserves for TV and film. */
    static final String NUMBER = "+447700900123";
    static final Uri CALLER = Uri.fromParts("tel", NUMBER, null);
    static Ring current;
    private static final long JOIN_MS = 1000;
    /** Ringing with nothing connected to answer it from yet. */
    static Ring waiting;
    private static AudioDeviceCallback budsCheck;
    private static Runnable stopCheck;
    /** Notification already dealt with. Apps keep reusing it, Answer button and all, while connecting. */
    static String handledKey;

    static PhoneAccountHandle handle(Context c) {
        return new PhoneAccountHandle(new ComponentName(c, BridgeService.class), "mendme");
    }

    static void start(Context c, Ring r) {
        if (current != null) return;
        TelecomManager t = c.getSystemService(TelecomManager.class);
        try {
            if (t.isInCall()) {
                Events.add(c, r.app + ": phone system already has a call, leaving it alone");
                return;
            }
        } catch (SecurityException e) {
            Events.add(c, "Phone permission is off, can't check for other calls");
            return;
        }
        if (!bluetoothAudio(c)) {
            Events.add(c, r.app + ": ringing, waiting for earbuds to connect");
            waitForBuds(c, r);
            return;
        }
        current = r;
        MAIN.postDelayed(() -> { if (current == r) end(c, DisconnectCause.MISSED, "timed out"); }, SAFETY_MS);
        r.quiet = new QuietRing();
        // Name the caller first, but never let a slow contacts app hold up the ring.
        Runnable announce = () -> announce(c, t, r);
        if (Events.watch(c)) {
            CallerCard.set(c, Labels.caller(r.caller, r.app), announce);
            MAIN.postDelayed(announce, 500);
        } else announce.run();
    }

    /** Earbuds are often taken out because the phone is ringing, so they can turn up partway through. */
    private static void waitForBuds(Context c, Ring r) {
        stopWaiting();
        waiting = r;
        AudioManager am = c.getSystemService(AudioManager.class);
        budsCheck = new AudioDeviceCallback() {
            @Override public void onAudioDevicesAdded(AudioDeviceInfo[] added) {
                if (waiting != r || !bluetoothAudio(c)) return;
                // Music and call links connect one after the other. Ring once both have had time to.
                MAIN.postDelayed(() -> {
                    if (waiting != r || !bluetoothAudio(c)) return;
                    stopWaiting();
                    Events.add(c, r.app + ": earbuds connected while ringing");
                    start(c, r);
                }, JOIN_MS);
            }
        };
        stopCheck = () -> am.unregisterAudioDeviceCallback(budsCheck);
        am.registerAudioDeviceCallback(budsCheck, MAIN);
    }

    static void stopWaiting() {
        if (waiting == null) return;
        waiting = null;
        stopCheck.run();
    }

    private static void announce(Context c, TelecomManager t, Ring r) {
        if (current != r || r.announced) return;
        r.announced = true;
        try {
            t.registerPhoneAccount(PhoneAccount.builder(handle(c), "MendMi")
                    .setCapabilities(PhoneAccount.CAPABILITY_SELF_MANAGED).build());
            Bundle b = new Bundle();
            if (Events.watch(c)) b.putParcelable(TelecomManager.EXTRA_INCOMING_CALL_ADDRESS, CALLER);
            t.addNewIncomingCall(handle(c), b);
            Events.add(c, r.app + ": ringing, told the " + Events.from(c));
        } catch (RuntimeException e) {
            current = null;
            r.quiet.stop();
            Events.add(c, "Couldn't announce the call: " + e.getClass().getSimpleName());
        }
    }

    static void answered(Context c) { answered(c, "asked to ANSWER"); }
    static void declined(Context c) { declined(c, "asked to DECLINE"); }

    static void answered(Context c, String why) {
        Ring r = current;
        if (r == null) return;
        // Release our call first, so the real app can take over the earbuds.
        // Never make it active, even briefly. WhatsApp drops a ringing call, and holds a connected one, while the phone
        // reports any other call in progress. The cost: a watch may list the call as missed.
        end(c, DisconnectCause.ANSWERED_ELSEWHERE, why);
        press(c, r.answer, "answer");
    }

    static void declined(Context c, String why) {
        Ring r = current;
        if (r == null) return;
        end(c, DisconnectCause.REJECTED, why);
        press(c, r.decline, "decline");
    }

    static void end(Context c, int cause, String why) {
        Ring r = current;
        if (r == null) return;
        current = null;
        handledKey = r.key;
        Events.add(c, r.app + ": " + why);
        Events.call(c, r.app, cause == DisconnectCause.ANSWERED_ELSEWHERE ? "Answered hands-free"
                : cause == DisconnectCause.REJECTED ? "Declined hands-free" : "Not answered hands-free");
        MAIN.postDelayed(() -> { if (current == null && Events.watch(c)) CallerCard.set(c, CallerCard.IDLE, null); }, 5000);
        if (r.connection != null) r.connection.finish(cause);
        MAIN.postDelayed(r.quiet::stop, QuietRing.OUTLAST_MS);
    }

    static void press(Context c, PendingIntent pi, String what) {
        if (pi == null) { Events.add(c, "No " + what + " button to press (normal for a test)"); return; }
        try {
            Bundle o = ActivityOptions.makeBasic().setPendingIntentBackgroundActivityStartMode(
                    ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED).toBundle();
            pi.send(c, 0, null, null, null, null, o);
            Events.add(c, "Pressed the app's " + what + " button");
        } catch (PendingIntent.CanceledException e) {
            Events.add(c, "The app's " + what + " button had expired");
        }
    }

    private static boolean bluetoothAudio(Context c) {
        for (AudioDeviceInfo d : c.getSystemService(AudioManager.class).getDevices(AudioManager.GET_DEVICES_OUTPUTS)) {
            int t = d.getType();
            if (t == AudioDeviceInfo.TYPE_BLUETOOTH_SCO || t == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP
                    || t == AudioDeviceInfo.TYPE_BLE_HEADSET) return true;
        }
        return false;
    }
}

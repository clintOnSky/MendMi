package app.mendme;

import android.app.Notification;
import android.app.PendingIntent;
import android.app.Person;
import android.content.ComponentName;
import android.content.Context;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.telecom.DisconnectCause;
import android.telecom.TelecomManager;

public final class CallWatcher extends NotificationListenerService {
    /** Gives apps that register calls properly time to do so before we step in. */
    private static final long SETTLE_MS = 400;
    static boolean live;
    private String pendingKey, unreadableKey;

    /** Asks Android to reconnect us after the phone has killed the app. */
    static void reconnect(Context c) {
        ComponentName me = new ComponentName(c, CallWatcher.class);
        try {
            requestUnbind(me);
            requestRebind(me);
        } catch (RuntimeException e) {
            Events.add(c, "Couldn't reconnect: " + e.getClass().getSimpleName());
        }
    }

    @Override public void onListenerConnected() { live = true; KeepAlive.start(this); Events.add(this, "Watching for calls"); }

    @Override public void onListenerDisconnected() {
        live = false; Events.changed();
        pendingKey = null;
        HangUp.stop();
        Bridge.stopWaiting();
        Bridge.end(this, DisconnectCause.CANCELED, "notification access lost");
    }

    @Override public void onNotificationPosted(StatusBarNotification s) {
        Notification n = s.getNotification();
        if (!Notification.CATEGORY_CALL.equals(n.category) || s.getPackageName().equals(getPackageName())) return;
        String key = s.getKey();
        Bridge.Ring r = Events.enabled(this) ? ringing(s) : null;
        if (r == null && Events.enabled(this)) ongoing(s);
        if (r == null) { gone(key, "no longer ringing"); return; }
        if (key.equals(Bridge.handledKey)) return;
        // A repost with an Answer button is still ringing, even on another channel: WhatsApp moves to a quiet
        // channel when its full-screen call page opens, for example on a locked phone.
        if (Bridge.current != null || key.equals(pendingKey)) return;
        if (Bridge.waiting != null && key.equals(Bridge.waiting.key)) return;
        pendingKey = key;
        Bridge.MAIN.postDelayed(() -> {
            if (!key.equals(pendingKey)) return;
            pendingKey = null;
            Bridge.start(getApplicationContext(), r);
        }, SETTLE_MS);
    }

    @Override public void onNotificationRemoved(StatusBarNotification s) {
        if (s.getKey().equals(unreadableKey)) unreadableKey = null;
        HangUp.over(s.getKey());
        gone(s.getKey(), "stopped ringing");
        if (s.getKey().equals(Bridge.handledKey)) Bridge.handledKey = null;
    }

    private void ongoing(StatusBarNotification s) {
        if (s.getPackageName().equals(getSystemService(TelecomManager.class).getDefaultDialerPackage())) return;
        Notification n = s.getNotification();
        PendingIntent end = n.extras.getParcelable(Notification.EXTRA_HANG_UP_INTENT, PendingIntent.class);
        if (end == null && n.actions != null) {
            CharSequence[] titles = new CharSequence[n.actions.length];
            for (int i = 0; i < titles.length; i++) titles[i] = n.actions[i].title;
            int h = Buttons.hangUp(titles);
            if (h >= 0) end = n.actions[h].actionIntent;
        }
        if (end != null) HangUp.follow(getApplicationContext(), s.getKey(), label(s.getPackageName()), end);
    }

    private void gone(String key, String why) {
        if (key.equals(pendingKey)) pendingKey = null;
        if (Bridge.waiting != null && key.equals(Bridge.waiting.key)) Bridge.stopWaiting();
        if (Bridge.current != null && key.equals(Bridge.current.key)) Bridge.end(this, DisconnectCause.MISSED, why);
    }

    private Bridge.Ring ringing(StatusBarNotification s) {
        String pkg = s.getPackageName();
        if (pkg.equals(getSystemService(TelecomManager.class).getDefaultDialerPackage())) return null;
        Notification n = s.getNotification();
        Bundle x = n.extras;
        PendingIntent answer = x.getParcelable(Notification.EXTRA_ANSWER_INTENT, PendingIntent.class);
        PendingIntent decline = x.getParcelable(Notification.EXTRA_DECLINE_INTENT, PendingIntent.class);
        int count = n.actions == null ? 0 : n.actions.length;
        if (answer == null && count > 0) {
            CharSequence[] titles = new CharSequence[count];
            for (int i = 0; i < count; i++) titles[i] = n.actions[i].title;
            int a = Buttons.answer(titles), d = Buttons.decline(titles);
            if (a >= 0) answer = n.actions[a].actionIntent;
            if (d >= 0) decline = n.actions[d].actionIntent;
        }
        String app = label(pkg);
        if (answer == null) {
            if (count >= 2 && !s.getKey().equals(unreadableKey)) {
                unreadableKey = s.getKey();
                Events.add(this, app + ": call notification without a clear Answer button");
            }
            return null;
        }
        CharSequence title = x.getCharSequence(Notification.EXTRA_TITLE);
        Person who = x.getParcelable(Notification.EXTRA_CALL_PERSON, Person.class);
        if (who != null && who.getName() != null) title = who.getName();
        return new Bridge.Ring(s.getKey(), app, title == null ? app : title.toString(), answer, decline);
    }

    private String label(String pkg) {
        try {
            return getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(pkg, 0)).toString();
        } catch (Exception e) { return "App"; }
    }
}

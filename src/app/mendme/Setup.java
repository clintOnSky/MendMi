package app.mendme;

import android.Manifest;
import android.app.Activity;
import android.app.AppOpsManager;
import android.app.NotificationManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Process;
import android.os.PowerManager;
import android.provider.Settings;
import java.util.ArrayList;
import java.util.List;

/** What the calls fix needs. Nothing is asked for until the person opens its page. */
final class Setup {
    static final class Step {
        final int icon; final String title, why; final boolean done, optional; final Runnable open;
        Step(int icon, String title, String why, boolean done, boolean optional, Runnable open) {
            this.icon = icon; this.title = title; this.why = why; this.done = done; this.optional = optional; this.open = open;
        }
    }

    static boolean listening(Context c) {
        return c.getSystemService(NotificationManager.class)
                .isNotificationListenerAccessGranted(new ComponentName(c, CallWatcher.class));
    }

    static List<Step> steps(Activity a) {
        Uri me = Uri.parse("package:" + a.getPackageName());
        List<Step> s = new ArrayList<>();
        s.add(new Step(R.drawable.ms_notifications, "Notification access", "To notice an incoming call and press Answer for you.", listening(a), false,
                () -> a.startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(
                        Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                        new ComponentName(a, CallWatcher.class).flattenToString()))));
        s.add(new Step(R.drawable.ms_call, "Phone", "To stay out of the way of normal calls.",
                a.checkSelfPermission(Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED, false,
                () -> a.requestPermissions(new String[]{Manifest.permission.READ_PHONE_STATE}, 1)));
        s.add(new Step(R.drawable.ms_layers, "Display over other apps", "To open the call when you answer hands-free.",
                Settings.canDrawOverlays(a), false,
                () -> a.startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, me))));
        s.add(new Step(R.drawable.ms_battery_full, "Run without battery limits", "So your phone doesn't freeze MendMi between calls.",
                a.getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(a.getPackageName()), false,
                () -> a.startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, me))));
        if (xiaomi()) s.add(new Step(R.drawable.ms_rocket_launch, "Autostart", "So MendMi comes back after a restart. Turn it on for MendMi in the list.",
                autostart(a), false, () -> openAutostart(a, me)));
        if (Events.watch(a)) s.add(new Step(R.drawable.ms_contacts, "Caller names on your watch", "Shows who is calling and from which app. Adds one contact of its own and leaves the rest alone.",
                CallerCard.allowed(a), true, () -> a.requestPermissions(
                new String[]{Manifest.permission.READ_CONTACTS, Manifest.permission.WRITE_CONTACTS}, 2)));
        return s;
    }

    static int left(Activity a) {
        int n = 0;
        for (Step s : steps(a)) if (!s.done && !s.optional) n++;
        return n;
    }

    private static boolean xiaomi() { return "xiaomi".equalsIgnoreCase(android.os.Build.MANUFACTURER); }

    /** Xiaomi keeps Autostart in a private app-op. If it can't be read, trust that the person has visited the page. */
    private static boolean autostart(Context c) {
        try {
            Object mode = AppOpsManager.class.getMethod("checkOpNoThrow", int.class, int.class, String.class)
                    .invoke(c.getSystemService(AppOpsManager.class), 10008, Process.myUid(), c.getPackageName());
            return (Integer) mode == AppOpsManager.MODE_ALLOWED;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return Events.prefs(c).getBoolean("autostartSeen", false);
        }
    }

    private static void openAutostart(Activity a, Uri me) {
        Events.prefs(a).edit().putBoolean("autostartSeen", true).apply();
        try {
            a.startActivity(new Intent().setClassName("com.miui.securitycenter",
                    "com.miui.permcenter.autostart.AutoStartManagementActivity"));
        } catch (RuntimeException e) {
            a.startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, me));
        }
    }
}

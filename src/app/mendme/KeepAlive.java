package app.mendme;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.IBinder;

/** Keeps the phone from freezing the app between calls. */
public final class KeepAlive extends Service {
    static void start(Context c) {
        try {
            c.startForegroundService(new Intent(c, KeepAlive.class));
        } catch (RuntimeException e) {
            Events.add(c, "Couldn't stay awake: " + e.getClass().getSimpleName());
        }
    }

    @Override public int onStartCommand(Intent i, int flags, int id) {
        getSystemService(NotificationManager.class).createNotificationChannel(
                new NotificationChannel("watch", "Watching for calls", NotificationManager.IMPORTANCE_MIN));
        Notification n = new Notification.Builder(this, "watch").setSmallIcon(R.drawable.ic_mark)
                .setContentTitle("Ready for calls").setOngoing(true).build();
        startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        return START_STICKY;
    }

    @Override public IBinder onBind(Intent i) { return null; }
}

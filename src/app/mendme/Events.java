package app.mendme;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Settings, recent calls and a troubleshooting log. Stays on the phone and never holds caller names. */
final class Events {
    static final class Call {
        final long time; final String app, outcome;
        Call(long time, String app, String outcome) { this.time = time; this.app = app; this.outcome = outcome; }
    }

    private static final int MAX_LOG = 6000, MAX_CALLS = 20;
    static Runnable onChange;

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("app", 0); }

    static synchronized void add(Context c, String msg) {
        Log.i("MendMi", msg);
        String all = new SimpleDateFormat("MMM d HH:mm:ss", Locale.US).format(new Date()) + "  " + msg + "\n" + log(c);
        prefs(c).edit().putString("log", all.length() > MAX_LOG ? all.substring(0, MAX_LOG) : all).apply();
        changed();
    }

    static synchronized void call(Context c, String app, String outcome) {
        StringBuilder b = new StringBuilder().append(System.currentTimeMillis()).append('\t')
                .append(app.replaceAll("[\\t\\n]", " ")).append('\t').append(outcome);
        String[] old = prefs(c).getString("calls", "").split("\n");
        for (int i = 0; i < old.length && i < MAX_CALLS - 1; i++) if (!old[i].isEmpty()) b.append('\n').append(old[i]);
        prefs(c).edit().putString("calls", b.toString()).apply();
        changed();
    }

    static List<Call> calls(Context c) {
        List<Call> out = new ArrayList<>();
        for (String l : prefs(c).getString("calls", "").split("\n")) {
            String[] p = l.split("\t");
            if (p.length == 3) out.add(new Call(Long.parseLong(p[0]), p[1], p[2]));
        }
        return out;
    }

    static void changed() { Runnable r = onChange; if (r != null) Bridge.MAIN.post(r); }
    static String log(Context c) { return prefs(c).getString("log", ""); }
    /** Off unless asked for: it needs a stand-in number and a contact, which only get in the way without a watch. */
    static boolean watch(Context c) { return prefs(c).getBoolean("watch", CallerCard.allowed(c)); }
    static void setWatch(Context c, boolean on) {
        prefs(c).edit().putBoolean("watch", on).apply();
        if (!on) CallerCard.remove(c);
        else if (CallerCard.allowed(c)) CallerCard.set(c, CallerCard.IDLE, null);
        changed();
    }
    /** Off unless asked for: it is worked out from timing, so it could end a call by mistake. */
    static boolean hangUp(Context c) { return prefs(c).getBoolean("hangUp", false); }
    static void setHangUp(Context c, boolean on) {
        prefs(c).edit().putBoolean("hangUp", on).apply();
        if (!on) HangUp.stop();
        changed();
    }
    /** What to call the things that can answer. */
    static String from(Context c) { return watch(c) ? "earbuds or watch" : "earbuds"; }
    static boolean enabled(Context c) { return prefs(c).getBoolean("on", true); }
    static void setEnabled(Context c, boolean on) { prefs(c).edit().putBoolean("on", on).apply(); changed(); }
}

package app.mendme;

import java.util.Locale;

/** Works out which notification button answers and which declines. No Android types, so it can be tested on a Mac. */
final class Buttons {
    private static final String[] ANSWER = {"answer", "accept", "pick up", "répondre", "accepter", "contestar",
            "aceptar", "responder", "atender", "aceitar", "annehmen", "rispondi", "accetta"};
    private static final String[] DECLINE = {"decline", "reject", "ignore", "dismiss", "hang up", "end call", "refuser",
            "rechazar", "recusar", "ablehnen", "rifiuta"};

    private static final String[] HANG_UP = {"hang up", "end call", "leave", "raccrocher", "colgar", "desligar",
            "encerrar", "auflegen", "riaggancia"};

    private Buttons() {}

    /** Index of the answer button, or -1. Never guesses: a wrong guess would decline the call. */
    static int answer(CharSequence[] titles) { return only(titles, ANSWER, DECLINE); }

    static int decline(CharSequence[] titles) { return only(titles, DECLINE, ANSWER); }

    /** Index of the button that ends a call in progress, or -1. */
    static int hangUp(CharSequence[] titles) { return only(titles, HANG_UP, ANSWER); }

    private static int only(CharSequence[] titles, String[] want, String[] avoid) {
        int found = -1;
        for (int i = 0; i < titles.length; i++) {
            if (!has(titles[i], want) || has(titles[i], avoid)) continue;
            if (found >= 0) return -1;
            found = i;
        }
        return found;
    }

    private static boolean has(CharSequence t, String[] words) {
        if (t == null) return false;
        String s = t.toString().toLowerCase(Locale.ROOT);
        for (String w : words) if (s.contains(w)) return true;
        return false;
    }
}

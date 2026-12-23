package app.mendme;

/** What a watch shows for a call. No Android types, so it can be tested on a Mac. */
final class Labels {
    private Labels() {}

    static String caller(String name, String app) {
        String n = name == null ? "" : name.trim();
        return n.isEmpty() || n.equalsIgnoreCase(app) ? app + " call" : n + " · " + app;
    }
}

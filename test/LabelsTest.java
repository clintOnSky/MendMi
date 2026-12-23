package app.mendme;
public class LabelsTest {
    static void eq(String w, String g) { if (!w.equals(g)) throw new AssertionError(w + " != " + g); System.out.println("ok " + g); }
    public static void main(String[] a) {
        eq("Ada · WhatsApp", Labels.caller("Ada", "WhatsApp"));
        eq("WhatsApp call", Labels.caller(null, "WhatsApp"));
        eq("Telegram call", Labels.caller("telegram", "Telegram"));
        eq("Tunde · Telegram", Labels.caller(" Tunde ", "Telegram"));
    }
}

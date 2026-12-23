package app.mendme;
public class ButtonsTest {
    static void eq(int want, int got, String n) { if (want != got) throw new AssertionError(n + ": " + got); System.out.println("ok " + n); }
    public static void main(String[] a) {
        eq(1, Buttons.answer(new CharSequence[]{"Decline", "Answer"}), "answer second");
        eq(0, Buttons.decline(new CharSequence[]{"Decline", "Answer"}), "decline first");
        eq(0, Buttons.answer(new CharSequence[]{"ACCEPT", "Reject"}), "uppercase");
        eq(-1, Buttons.answer(new CharSequence[]{"Hang up"}), "ongoing call");
        eq(-1, Buttons.answer(new CharSequence[]{"Mute", "Speaker"}), "unknown buttons never guessed");
        eq(-1, Buttons.answer(new CharSequence[]{"Answer", "Answer video"}), "ambiguous never guessed");
        eq(1, Buttons.answer(new CharSequence[]{null, "Répondre"}), "null and French");
        eq(1, Buttons.hangUp(new CharSequence[]{"Mute", "Hang up"}), "hang up");
        eq(-1, Buttons.hangUp(new CharSequence[]{"Mute", "Speaker"}), "no hang up button");
    }
}

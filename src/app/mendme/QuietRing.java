package app.mendme;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;

/**
 * A silent "ringtone" that outlasts the announced call.
 *
 * Mi Fitness decides you muted a call if ringtone playback stops while the phone still counts as ringing. It
 * then tells the watch, which tells the phone to go silent. The calling app stops its ringtone just before
 * Mi Fitness hears our call has ended, so it guesses wrong every time. Keeping one ringtone player going
 * until after that means it never sees the ringtone stop early.
 */
final class QuietRing {
    /** Mi Fitness has taken about half a second to hear that a call ended. */
    static final long OUTLAST_MS = 3000;
    private static final int RATE = 8000;
    private AudioTrack track;

    QuietRing() {
        try {
            track = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                    .setAudioFormat(new AudioFormat.Builder().setSampleRate(RATE)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(RATE * 2).build();
            track.write(new short[RATE], 0, RATE);
            track.setLoopPoints(0, RATE, -1);
            track.play();
        } catch (RuntimeException e) {
            stop(); // answering matters more than this
        }
    }

    void stop() {
        if (track != null) track.release();
        track = null;
    }
}

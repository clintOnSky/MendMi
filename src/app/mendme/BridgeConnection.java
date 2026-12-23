package app.mendme;

import android.content.Context;
import android.telecom.Connection;
import android.telecom.DisconnectCause;
import android.telecom.TelecomManager;

final class BridgeConnection extends Connection {
    private final Context c;
    private boolean done;

    BridgeConnection(Context c, String caller) {
        this.c = c;
        setConnectionProperties(PROPERTY_SELF_MANAGED);
        setAudioModeIsVoip(true);
        // Without a number there is nothing to list or call back. Only a watch needs one.
        if (Events.watch(c)) setAddress(Bridge.CALLER, TelecomManager.PRESENTATION_ALLOWED);
        else setAddress(null, TelecomManager.PRESENTATION_UNKNOWN);
        setCallerDisplayName(caller, TelecomManager.PRESENTATION_ALLOWED);
        setRinging();
    }

    @Override public void onAnswer() { Bridge.answered(c); }
    @Override public void onAnswer(int videoState) { Bridge.answered(c); }
    @Override public void onReject() { Bridge.declined(c); }
    @Override public void onReject(int reason) { Bridge.declined(c); }
    @Override public void onDisconnect() { Bridge.declined(c); }
    @Override public void onAbort() { Bridge.end(c, DisconnectCause.CANCELED, "phone system cancelled"); }
    @Override public void onShowIncomingCallUi() { /* the real app already shows the call */ }

    void finish(int cause) {
        if (done) return;
        done = true;
        setDisconnected(new DisconnectCause(cause));
        destroy();
    }
}

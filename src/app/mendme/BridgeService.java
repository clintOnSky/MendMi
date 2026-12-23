package app.mendme;

import android.telecom.Connection;
import android.telecom.ConnectionRequest;
import android.telecom.ConnectionService;
import android.telecom.DisconnectCause;
import android.telecom.PhoneAccountHandle;

public final class BridgeService extends ConnectionService {
    @Override public Connection onCreateIncomingConnection(PhoneAccountHandle h, ConnectionRequest req) {
        Bridge.Ring r = Bridge.current;
        if (r == null) return Connection.createFailedConnection(new DisconnectCause(DisconnectCause.CANCELED));
        r.connection = new BridgeConnection(getApplicationContext(), r.caller);
        return r.connection;
    }

    @Override public void onCreateIncomingConnectionFailed(PhoneAccountHandle h, ConnectionRequest req) {
        Bridge.end(getApplicationContext(), DisconnectCause.ERROR, "phone system refused the call");
    }
}

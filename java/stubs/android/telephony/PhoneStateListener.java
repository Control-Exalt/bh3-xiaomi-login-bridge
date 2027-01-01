package android.telephony;
public class PhoneStateListener {
    public static final int LISTEN_NONE = 0, LISTEN_CALL_STATE = 32, LISTEN_CELL_LOCATION = 16, LISTEN_DATA_CONNECTION_STATE = 2, LISTEN_SIGNAL_STRENGTHS = 256, LISTEN_SERVICE_STATE = 1;
    public void onSignalStrengthsChanged(SignalStrength signalStrength) {}
}

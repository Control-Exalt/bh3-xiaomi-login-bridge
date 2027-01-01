package android.telephony;
public class SignalStrength {
    public boolean isGsm() { return true; }
    public int getGsmSignalStrength() { return 25; }
    public int getCdmaDbm() { return -80; }
    public int getCdmaEcio() { return -10; }
    public int getEvdoDbm() { return -80; }
    public int getEvdoSnr() { return 15; }
    public int getDbm() { return -65; }
    public int getLevel() { return 4; }
}

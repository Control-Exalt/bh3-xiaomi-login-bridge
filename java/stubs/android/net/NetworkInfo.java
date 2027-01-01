package android.net;
public class NetworkInfo {
    public enum State { CONNECTED, DISCONNECTED, CONNECTING, DISCONNECTING, SUSPENDED, UNKNOWN }
    private int type;
    public NetworkInfo(int type) { this.type = type; }
    public int getType() { return type; }
    public String getTypeName() { return type == 1 ? "WIFI" : "MOBILE"; }
    public int getSubtype() { return 0; }
    public String getExtraInfo() { return ""; }
    public String getSubtypeName() { return ""; }
    public State getState() { return State.CONNECTED; }
    public boolean isConnected() { return true; }
    public boolean isConnectedOrConnecting() { return true; }
    public boolean isAvailable() { return true; }
    public boolean isRoaming() { return false; }
}

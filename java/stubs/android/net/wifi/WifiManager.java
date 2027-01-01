package android.net.wifi;
public class WifiManager {
    public WifiInfo getConnectionInfo() { return new WifiInfo(); }
    public android.net.DhcpInfo getDhcpInfo() { android.net.DhcpInfo d = new android.net.DhcpInfo(); d.dns1 = 0x050505df; d.dns2 = 0x1d1d771b; return d; }
    public boolean isWifiEnabled() { return true; }
    public static int calculateSignalLevel(int rssi, int numLevels) { return 4; }
    public int getSignalLevel(int rssi) { return 4; }
}

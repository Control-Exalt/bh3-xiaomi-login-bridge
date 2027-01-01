package android.net;
import java.util.*;
public class ConnectivityManager {
    public static final int TYPE_MOBILE = 0, TYPE_WIFI = 1, TYPE_ETHERNET = 9, TYPE_MOBILE_MMS = 2;
    public NetworkInfo getActiveNetworkInfo() { return new NetworkInfo(TYPE_WIFI); }
    public NetworkInfo getNetworkInfo(int networkType) { return new NetworkInfo(networkType); }
    public NetworkInfo[] getAllNetworkInfo() { return new NetworkInfo[]{ new NetworkInfo(TYPE_WIFI) }; }
    public Network getActiveNetwork() { return new Network(); }
    public Network[] getAllNetworks() { return new Network[]{ new Network() }; }
    public LinkProperties getLinkProperties(Network network) { return new LinkProperties(); }
}

package android.net;
import java.net.*;
import java.util.*;
public class LinkProperties {
    public List<InetAddress> getDnsServers() {
        try { return Arrays.asList(InetAddress.getByName("223.5.5.5"), InetAddress.getByName("119.29.29.29")); }
        catch (Exception e) { return new ArrayList<>(); }
    }
    public ProxyInfo getHttpProxy() { return null; }
    public String getDomainName() { return null; }
}

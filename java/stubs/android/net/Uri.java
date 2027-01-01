package android.net;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
public class Uri {
    private final String raw;
    private Uri(String raw) { this.raw = raw; }
    public static Uri parse(String str) { return new Uri(str == null ? "" : str); }
    public static Uri decode(String s) { return parse(s); }
    public String toString() { return raw; }
    public String getScheme() { try { return new URL(raw).getProtocol(); } catch (Exception e) { return null; } }
    public String getHost() { try { return new URL(raw).getHost(); } catch (Exception e) { return null; } }
    public String getPath() { try { return new URL(raw).getPath(); } catch (Exception e) { return null; } }
    public String getQuery() { try { return new URL(raw).getQuery(); } catch (Exception e) { return null; } }
    public String getQueryParameter(String key) {
        String q = getQuery();
        if (q == null) return null;
        for (String p : q.split("&")) {
            int i = p.indexOf('=');
            String k = i > 0 ? p.substring(0, i) : p;
            if (URLDecoder.decode(k, StandardCharsets.UTF_8).equals(key)) return i > 0 ? URLDecoder.decode(p.substring(i + 1), StandardCharsets.UTF_8) : "";
        }
        return null;
    }
}

package android.os;
import java.util.*;
public class Bundle {
    private final Map<String, Object> map = new HashMap<>();
    public Bundle() {}
    public Bundle(int capacity) {}
    public Bundle(Bundle b) { if (b != null) map.putAll(b.map); }
    public void putString(String key, String value) { map.put(key, value); }
    public String getString(String key) { Object v = map.get(key); return v == null ? null : v.toString(); }
    public String getString(String key, String def) { String v = getString(key); return v == null ? def : v; }
    public void putInt(String key, int value) { map.put(key, value); }
    public int getInt(String key) { return getInt(key, 0); }
    public int getInt(String key, int def) { Object v = map.get(key); return v instanceof Number ? ((Number)v).intValue() : def; }
    public void putLong(String key, long value) { map.put(key, value); }
    public long getLong(String key) { return getLong(key, 0); }
    public long getLong(String key, long def) { Object v = map.get(key); return v instanceof Number ? ((Number)v).longValue() : def; }
    public void putBoolean(String key, boolean value) { map.put(key, value); }
    public boolean getBoolean(String key) { return getBoolean(key, false); }
    public boolean getBoolean(String key, boolean def) { Object v = map.get(key); return v instanceof Boolean ? (Boolean)v : def; }
    public void putFloat(String key, float value) { map.put(key, value); }
    public float getFloat(String key, float def) { Object v = map.get(key); return v instanceof Number ? ((Number)v).floatValue() : def; }
    public void putParcelable(String key, Parcelable value) { map.put(key, value); }
    public <T extends Parcelable> T getParcelable(String key) { return (T) map.get(key); }
    public void putBundle(String key, Bundle value) { map.put(key, value); }
    public Bundle getBundle(String key) { return (Bundle) map.get(key); }
    public void putStringArray(String key, String[] value) { map.put(key, value); }
    public String[] getStringArray(String key) { return (String[]) map.get(key); }
    public void putByteArray(String key, byte[] value) { map.put(key, value); }
    public byte[] getByteArray(String key) { return (byte[]) map.get(key); }
    public boolean containsKey(String key) { return map.containsKey(key); }
    public Object get(String key) { return map.get(key); }
    public void putAll(Bundle bundle) { if (bundle != null) map.putAll(bundle.map); }
    public int size() { return map.size(); }
    public boolean isEmpty() { return map.isEmpty(); }
    public Set<String> keySet() { return map.keySet(); }
    public void clear() { map.clear(); }
}

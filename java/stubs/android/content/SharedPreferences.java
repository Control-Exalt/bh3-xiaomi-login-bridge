package android.content;
import java.util.Map;
public interface SharedPreferences {
    Map<String, ?> getAll();
    String getString(String key, String defValue);
    java.util.Set<String> getStringSet(String key, java.util.Set<String> defValues);
    int getInt(String key, int defValue);
    long getLong(String key, long defValue);
    boolean getBoolean(String key, boolean defValue);
    float getFloat(String key, float defValue);
    boolean contains(String key);
    Editor edit();
    default void registerOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l) {}
    default void unregisterOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l) {}
    interface OnSharedPreferenceChangeListener { void onSharedPreferenceChanged(SharedPreferences sharedPreferences, String key); }
    interface Editor {
        Editor putString(String key, String value);
        Editor putStringSet(String key, java.util.Set<String> values);
        Editor putInt(String key, int value);
        Editor putLong(String key, long value);
        Editor putBoolean(String key, boolean value);
        Editor putFloat(String key, float value);
        Editor remove(String key);
        Editor clear();
        boolean commit();
        void apply();
    }
}

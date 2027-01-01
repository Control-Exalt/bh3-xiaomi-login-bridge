package android.content;
import android.content.pm.*;
import android.content.res.*;
import android.os.Bundle;
import android.os.PowerManager;
import java.io.*;
import java.util.*;

public class Context {
    public static String appPackageName = "com.miHoYo.bh3.mi";
    public static String dataRoot = System.getProperty("mio.dataDir", "./mio_data");
    public static final int MODE_PRIVATE = 0, MODE_WORLD_READABLE = 1, MODE_WORLD_WRITEABLE = 2;
    public static final int CONTEXT_IGNORE_SECURITY = 4;
    public static final String CONNECTIVITY_SERVICE = "connectivity", WIFI_SERVICE = "wifi", PHONE_SERVICE = "phone",
        NOTIFICATION_SERVICE = "notification", ALARM_SERVICE = "alarm", POWER_SERVICE = "power", WINDOW_SERVICE = "window",
        ACTIVITY_SERVICE = "activity", INPUT_METHOD_SERVICE = "input_method", STORAGE_SERVICE = "storage", KEYGUARD_SERVICE = "keyguard";
    private final PackageManager pm = new PackageManager();
    private final Map<String, SharedPreferences> prefsCache = new HashMap<>();

    public String getPackageName() { return appPackageName; }
    public String getPackageCodePath() { return dataRoot; }
    public Context getApplicationContext() { return this; }
    public android.os.Looper getMainLooper() { return android.os.Looper.getMainLooper(); }
    public Context getApplicationContextOrNull() { return this; }
    public PackageManager getPackageManager() { return pm; }
    public ApplicationInfo getApplicationInfo() {
        ApplicationInfo ai = new ApplicationInfo();
        ai.packageName = appPackageName;
        ai.dataDir = new File(dataRoot, "app").getAbsolutePath();
        new File(ai.dataDir).mkdirs();
        return ai;
    }
    public String getPackageResourcePath() { return dataRoot; }
    public File getFilesDir() { File f = new File(dataRoot, "files"); f.mkdirs(); return f; }
    public File getCacheDir() { File f = new File(dataRoot, "cache"); f.mkdirs(); return f; }
    public File getDir(String name, int mode) { File f = new File(dataRoot, name); f.mkdirs(); return f; }
    public File getExternalFilesDir(String type) { File f = new File(dataRoot, "external"); f.mkdirs(); return f; }
    public File getExternalCacheDir() { File f = new File(dataRoot, "extcache"); f.mkdirs(); return f; }
    public File getNoBackupFilesDir() { return getFilesDir(); }

    public synchronized SharedPreferences getSharedPreferences(String name, int mode) {
        if (prefsCache.containsKey(name)) return prefsCache.get(name);
        PrefsImpl p = new PrefsImpl(new File(new File(dataRoot, "shared_prefs"), name + ".properties"));
        prefsCache.put(name, p);
        return p;
    }

    public Object getSystemService(String name) {
        if (CONNECTIVITY_SERVICE.equals(name)) return new android.net.ConnectivityManager();
        if (WIFI_SERVICE.equals(name)) return new android.net.wifi.WifiManager();
        if (PHONE_SERVICE.equals(name)) return new android.telephony.TelephonyManager();
        if (POWER_SERVICE.equals(name)) return new PowerManager();
        if (ACTIVITY_SERVICE.equals(name)) return new android.app.ActivityManager();
        if (WINDOW_SERVICE.equals(name)) return (android.view.WindowManager) () -> new android.view.Display();
        return null;
    }
    public <T> T getSystemService(Class<T> clazz) { return null; }
    public ContentResolver getContentResolver() { return new ContentResolver(); }
    public AssetManager getAssets() { return new AssetManager(); }
    public Resources getResources() { return new Resources(); }
    public ClassLoader getClassLoader() { return getClass().getClassLoader(); }

    public FileInputStream openFileInput(String name) throws FileNotFoundException { return new FileInputStream(new File(getFilesDir(), name)); }
    public FileOutputStream openFileOutput(String name, int mode) throws FileNotFoundException { return new FileOutputStream(new File(getFilesDir(), name)); }
    public boolean deleteFile(String name) { return new File(getFilesDir(), name).delete(); }
    public String[] fileList() { String[] l = getFilesDir().list(); return l == null ? new String[0] : l; }

    public int checkPermission(String permission, int pid, int uid) { return 0; }
    public int checkSelfPermission(String permission) { return 0; }
    public int checkCallingOrSelfPermission(String permission) { return 0; }

    public String getString(int resId) { return ""; }
    public CharSequence getText(int resId) { return ""; }

    public Intent registerReceiver(BroadcastReceiver receiver, IntentFilter filter) { return null; }
    public Intent registerReceiver(BroadcastReceiver receiver, IntentFilter filter, String broadcastPermission, android.os.Handler scheduler) { return null; }
    public void unregisterReceiver(BroadcastReceiver receiver) {}
    public void sendBroadcast(Intent intent) {}
    public void sendBroadcast(Intent intent, String receiverPermission) {}
    public void sendOrderedBroadcast(Intent intent, String receiverPermission) {}
    public boolean bindService(Intent service, ServiceConnection conn, int flags) { return false; }
    public void unbindService(ServiceConnection conn) {}
    public void startService(Intent service) {}
    public void startActivity(Intent intent) {}
    public void startActivityForResult(Intent intent, int requestCode) {}

    public static class PrefsImpl implements SharedPreferences {
        private final File file;
        private final Properties props = new Properties();
        PrefsImpl(File file) {
            this.file = file;
            file.getParentFile().mkdirs();
            synchronized (this) {
                if (file.exists()) {
                    try (InputStream in = new FileInputStream(file)) { props.load(in); } catch (Exception ignored) {}
                }
            }
        }
        private synchronized void save() {
            try (OutputStream out = new FileOutputStream(file)) { props.store(out, "mio-prefs"); } catch (Exception ignored) {}
        }
        public Map<String, ?> getAll() {
            Map<String, Object> m = new HashMap<>();
            for (String k : props.stringPropertyNames()) m.put(k, props.getProperty(k));
            return m;
        }
        public String getString(String key, String def) { return props.getProperty(key, def); }
        public java.util.Set<String> getStringSet(String key, java.util.Set<String> def) { String v = props.getProperty(key); if (v == null) return def; java.util.Set<String> out = new java.util.HashSet<>(); for (String x : v.split("\u0001")) out.add(x); return out; }
        public int getInt(String key, int def) { try { return Integer.parseInt(props.getProperty(key)); } catch (Exception e) { return def; } }
        public long getLong(String key, long def) { try { return Long.parseLong(props.getProperty(key)); } catch (Exception e) { return def; } }
        public boolean getBoolean(String key, boolean def) { String v = props.getProperty(key); return v == null ? def : Boolean.parseBoolean(v); }
        public float getFloat(String key, float def) { try { return Float.parseFloat(props.getProperty(key)); } catch (Exception e) { return def; } }
        public boolean contains(String key) { return props.containsKey(key); }
        public Editor edit() {
            return new Editor() {
                Map<String, String> puts = new HashMap<>();
                List<String> removes = new ArrayList<>();
                boolean clear = false;
                public Editor putString(String k, String v) { puts.put(k, v); return this; }
                public Editor putStringSet(String k, java.util.Set<String> vals) { if (vals == null) { puts.put(k, null); } else { StringBuilder sb = new StringBuilder(); for (String x : vals) { if (sb.length() > 0) sb.append("\u0001"); sb.append(x); } puts.put(k, sb.toString()); } return this; }
                public Editor putInt(String k, int v) { puts.put(k, String.valueOf(v)); return this; }
                public Editor putLong(String k, long v) { puts.put(k, String.valueOf(v)); return this; }
                public Editor putBoolean(String k, boolean v) { puts.put(k, String.valueOf(v)); return this; }
                public Editor putFloat(String k, float v) { puts.put(k, String.valueOf(v)); return this; }
                public Editor remove(String k) { removes.add(k); return this; }
                public Editor clear() { clear = true; return this; }
                public boolean commit() {
                    synchronized (PrefsImpl.this) {
                        if (clear) props.clear();
                        for (String k : removes) props.remove(k);
                        for (Map.Entry<String, String> e : puts.entrySet()) { if (e.getValue() == null) props.remove(e.getKey()); else props.setProperty(e.getKey(), e.getValue()); }
                        save();
                    }
                    return true;
                }
                public void apply() { commit(); }
            };
        }
    }
}

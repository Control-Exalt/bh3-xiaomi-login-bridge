package android.provider;
import android.content.ContentResolver;
import java.io.*;
public class Settings {
    private static String androidId() {
        try {
            File f = new File(android.content.Context.dataRoot + "/android_id.txt");
            if (f.exists()) { byte[] b = new byte[32]; try (FileInputStream in = new FileInputStream(f)) { int n = in.read(b); return new String(b, 0, Math.max(0, n)).trim(); } }
            String id = Long.toHexString(java.lang.System.nanoTime()) + Long.toHexString(0x12345678L);
            f.getParentFile().mkdirs();
            try (FileOutputStream out = new FileOutputStream(f)) { out.write(id.getBytes()); }
            return id;
        } catch (Exception e) { return "a1b2c3d4e5f60718"; }
    }
    public static class Secure {
        public static String getString(ContentResolver cr, String name) { return "android_id".equals(name) ? androidId() : "1"; }
        public static boolean putString(ContentResolver cr, String name, String value) { return true; }
        public static int getInt(ContentResolver cr, String name, int def) { return def; }
    }
    public static class System {
        public static String getString(ContentResolver cr, String name) { return ""; }
        public static int getInt(ContentResolver cr, String name, int def) { return def; }
    }
    public static class Global {
        public static String getString(ContentResolver cr, String name) { return "0"; }
        public static int getInt(ContentResolver cr, String name, int def) { return def; }
    }
}

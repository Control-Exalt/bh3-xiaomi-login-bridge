package android.util;
public class Log {
    public static int v(String t, String m) { return 0; }
    public static int v(String t, String m, Throwable tr) { return println("V", t, m, tr); }
    public static int d(String t, String m) { return 0; }
    public static int d(String t, String m, Throwable tr) { return println("D", t, m, tr); }
    public static int i(String t, String m) { return println("I", t, m, null); }
    public static int i(String t, String m, Throwable tr) { return println("I", t, m, tr); }
    public static int w(String t, String m) { return println("W", t, m, null); }
    public static int w(String t, Throwable tr) { return println("W", t, "", tr); }
    public static int w(String t, String m, Throwable tr) { return println("W", t, m, tr); }
    public static int e(String t, String m) { return println("E", t, m, null); }
    public static int e(String t, String m, Throwable tr) { return println("E", t, m, tr); }
    public static boolean isLoggable(String tag, int level) { return false; }
    private static int println(String lv, String t, String m, Throwable tr) {
        String s = "[" + lv + "/" + t + "] " + (m == null ? "null" : m);
        if (lv.equals("W") || lv.equals("E") || lv.equals("I") || Boolean.getBoolean("mio.verboseLog")) System.err.println(s);
        if (tr != null && (lv.equals("E") || Boolean.getBoolean("mio.verboseLog"))) {
            tr.printStackTrace(System.err);
        }
        return 0;
    }
}

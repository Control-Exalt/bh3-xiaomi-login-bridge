package android.os;
public class Process {
    public static final int THREAD_PRIORITY_DEFAULT = 0;
    public static final int THREAD_PRIORITY_LOWEST = 19;
    public static final int THREAD_PRIORITY_BACKGROUND = 10;
    public static final int THREAD_PRIORITY_URGENT_DISPLAY = -8;
    public static final int MY_PID = 12345;
    public static int myPid() { return 12345; }
    public static int myTid() { return (int)(Thread.currentThread().getId() % 30000); }
    public static int myUid() { return 10100; }
    public static void setThreadPriority(int tid, int priority) {}
    public static void setThreadPriority(int priority) {}
    public static void killProcess(int pid) {}
    public static String getPackageNameByPid(Object ctx, int pid) { return ContextHolder.pkg(); }
    private static class ContextHolder { static String pkg() { return android.content.Context.appPackageName; } }
}

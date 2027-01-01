package android.os;
public class Debug {
    public static long getNativeHeapAllocatedSize() { return 0L; }
    public static long getNativeHeapSize() { return 0L; }
    public static long getNativeHeapFreeSize() { return 0L; }
    public static boolean isDebuggerConnected() { return false; }
    public static class MemoryInfo { public int getTotalPss() { return 0; } }
    public static MemoryInfo getMemoryInfo(Object info) { return new MemoryInfo(); }
}

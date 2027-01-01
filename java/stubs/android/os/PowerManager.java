package android.os;
public class PowerManager {
    public boolean isInteractive() { return true; }
    public boolean isScreenOn() { return true; }
    public static final int PARTIAL_WAKE_LOCK = 1, SCREEN_BRIGHT_WAKE_LOCK = 2, FULL_WAKE_LOCK = 26, ON_AFTER_RELEASE = 536870912;
    public WakeLock newWakeLock(int levelAndFlags, String tag) { return new WakeLock(); }
    public static class WakeLock {
        public void acquire() {}
        public void acquire(long timeout) {}
        public void release() {}
        public void release(int flags) {}
        public void setReferenceCounted(boolean value) {}
        public boolean isHeld() { return false; }
    }
}

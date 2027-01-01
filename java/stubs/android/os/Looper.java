package android.os;
import java.util.concurrent.*;
public class Looper {
    private static final ThreadLocal<Looper> sThreadLocal = new ThreadLocal<>();
    private static Looper sMainLooper = new Looper();
    static { sThreadLocal.set(sMainLooper); }
    public final ScheduledThreadPoolExecutor executor;
    private final MessageQueue queue = new MessageQueue();
    public Looper() {
        executor = new ScheduledThreadPoolExecutor(1, r -> {
            Thread t = new Thread(() -> { sThreadLocal.set(this); r.run(); }, "mio-looper-" + System.identityHashCode(this));
            t.setDaemon(true);
            return t;
        });
        executor.setRemoveOnCancelPolicy(true);
        executor.prestartCoreThread();
    }
    public static Looper getMainLooper() { return sMainLooper; }
    public static Looper myLooper() { Looper l = sThreadLocal.get(); return l != null ? l : sMainLooper; }
    public static Looper getMyLooper() { return myLooper(); }
    public static void prepare() { if (sThreadLocal.get() == null) sThreadLocal.set(new Looper()); }
    public static void loop() {}
    public MessageQueue getQueue() { return queue; }
    public MessageQueue getMessageQueue() { return queue; }
    public Thread getThread() { return Thread.currentThread(); }
    public void quit() {}
    public void quitSafely() {}
}

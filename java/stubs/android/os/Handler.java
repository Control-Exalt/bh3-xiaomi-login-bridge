package android.os;
import java.util.*;
import java.util.concurrent.*;
public class Handler {
    public interface Callback { boolean handleMessage(Message msg); }
    private final Looper looper;
    private final Callback callback;
    private final Set<ScheduledFuture<?>> futures = Collections.synchronizedSet(new HashSet<>());
    private final Map<Runnable, ScheduledFuture<?>> runnableMap = new ConcurrentHashMap<>();

    public Handler() { this(Looper.getMainLooper(), null); }
    public Handler(Looper looper) { this(looper, null); }
    public Handler(Callback callback) { this(Looper.getMainLooper(), callback); }
    public Handler(Looper looper, Callback callback) {
        this.looper = looper != null ? looper : Looper.getMainLooper();
        this.callback = callback;
    }
    public Looper getLooper() { return looper; }
    private void schedule(Runnable r, long delayMs) {
        ScheduledFuture<?> f = looper.executor.schedule(() -> {
            futures.remove(currentFuture());
            try { r.run(); } catch (Throwable t) { t.printStackTrace(); }
        }, Math.max(0, delayMs), TimeUnit.MILLISECONDS);
        futures.add(f);
    }
    private ScheduledFuture<?> currentFuture() { return null; }
    public boolean post(Runnable r) { postDelayed(r, 0); return true; }
    public boolean postDelayed(Runnable r, long delayMillis) {
        final ScheduledFuture<?>[] ref = new ScheduledFuture<?>[1];
        ScheduledFuture<?> f = looper.executor.schedule(() -> {
            runnableMap.remove(r); futures.remove(ref[0]);
            try { r.run(); } catch (Throwable t) { t.printStackTrace(); }
        }, Math.max(0, delayMillis), TimeUnit.MILLISECONDS);
        ref[0] = f; runnableMap.put(r, f); futures.add(f);
        return true;
    }
    public boolean postAtTime(Runnable r, long uptimeMillis) { return postDelayed(r, uptimeMillis - SystemClock.uptimeMillis()); }
    public boolean postAtFrontOfQueue(Runnable r) { return post(r); }
    public void removeMessages(int what) {}
    public void removeMessages(int what, Object object) {}
    public boolean hasMessages(int what) { return false; }
    public void removeCallbacks(Runnable r) {
        ScheduledFuture<?> f = runnableMap.remove(r);
        if (f != null) { f.cancel(false); futures.remove(f); }
    }
    public void removeCallbacksAndMessages(Object token) {
        for (ScheduledFuture<?> f : futures) f.cancel(false);
        futures.clear(); runnableMap.clear();
    }
    public Message obtainMessage() { return Message.obtain(this); }
    public Message obtainMessage(int what) { return Message.obtain(this, what); }
    public Message obtainMessage(int what, Object obj) { return Message.obtain(this, what, obj); }
    public Message obtainMessage(int what, int arg1, int arg2) { return Message.obtain(this, what, arg1, arg2); }
    public Message obtainMessage(int what, int arg1, int arg2, Object obj) { return Message.obtain(this, what, arg1, arg2, obj); }
    public boolean sendMessage(Message msg) { msg.target = this; return post(() -> dispatchMessage(msg)); }
    public boolean sendMessageDelayed(Message msg, long delayMillis) { msg.target = this; return postDelayed(() -> dispatchMessage(msg), delayMillis); }
    public boolean sendMessageAtTime(Message msg, long uptimeMillis) { msg.target = this; return postAtTime(() -> dispatchMessage(msg), uptimeMillis); }
    public boolean sendMessageAtFrontOfQueue(Message msg) { return sendMessage(msg); }
    public boolean sendEmptyMessage(int what) { return sendMessage(obtainMessage(what)); }
    public boolean sendEmptyMessageDelayed(int what, long delayMillis) { return sendMessageDelayed(obtainMessage(what), delayMillis); }
    public boolean sendEmptyMessageAtTime(int what, long uptimeMillis) { return sendMessageAtTime(obtainMessage(what), uptimeMillis); }
    public void dispatchMessage(Message msg) {
        if (callback != null && callback.handleMessage(msg)) return;
        handleMessage(msg);
    }
    public void handleMessage(Message msg) {}
}

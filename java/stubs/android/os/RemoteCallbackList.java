package android.os;
public class RemoteCallbackList<E extends IInterface> {
    public boolean register(E callback) { return true; }
    public boolean unregister(E callback) { return true; }
    public int beginBroadcast() { return 0; }
    public E getBroadcastItem(int index) { return null; }
    public void finishBroadcast() {}
}

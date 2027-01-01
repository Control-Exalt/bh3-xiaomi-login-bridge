package android.os;
public class Messenger implements IBinder {
    private final Handler handler;
    public Messenger(Handler target) { this.handler = target; }
    public void send(Message message) throws RemoteException { if (handler != null) handler.sendMessage(Message.obtain(message)); }
    public IBinder asBinder() { return this; }
    public IInterface queryLocalInterface(String descriptor) { return null; }
    public boolean transact(int code, Parcel data, Parcel reply, int flags) { return false; }
}

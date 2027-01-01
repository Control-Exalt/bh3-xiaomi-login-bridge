package android.os;
public class Binder implements IBinder {
    private IInterface owner;
    public void attachInterface(IInterface owner, String descriptor) { this.owner = owner; }
    public IInterface queryLocalInterface(String descriptor) { return owner; }
    public boolean transact(int code, Parcel data, Parcel reply, int flags) { return onTransact(code, data, reply, flags); }
    protected boolean onTransact(int code, Parcel data, Parcel reply, int flags) { return false; }
    public static final int FLAG_ONEWAY = 1;
}

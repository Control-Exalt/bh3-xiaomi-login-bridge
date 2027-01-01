package android.os;
public interface IBinder {
    IInterface queryLocalInterface(String descriptor);
    boolean transact(int code, Parcel data, Parcel reply, int flags);
    default void linkToDeath(DeathRecipient recipient, int flags) {}
    default boolean unlinkToDeath(DeathRecipient recipient, int flags) { return true; }
    interface DeathRecipient { void binderDied(); }
}

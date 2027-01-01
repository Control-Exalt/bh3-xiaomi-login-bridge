package android.os;
import java.util.*;
public class Parcel {
    private final List<Object> list = new ArrayList<>();
    private int pos = 0;
    public static Parcel obtain() { return new Parcel(); }
    public void recycle() {}
    public int dataPosition() { return pos; }
    public void setDataPosition(int position) { this.pos = position; }
    public int dataSize() { return list.size(); }
    public void writeInt(int val) { list.add(val); }
    public int readInt() { return (Integer) list.get(pos++); }
    public void writeLong(long val) { list.add(val); }
    public long readLong() { return (Long) list.get(pos++); }
    public void writeString(String val) { list.add(val); }
    public String readString() { return (String) list.get(pos++); }
    public void writeByte(byte val) { list.add(val); }
    public byte readByte() { return (Byte) list.get(pos++); }
    public void writeBoolean(boolean val) { list.add(val); }
    public boolean readBoolean() { return (Boolean) list.get(pos++); }
    public void writeDouble(double val) { list.add(val); }
    public double readDouble() { return (Double) list.get(pos++); }
    public void writeFloat(float val) { list.add(val); }
    public float readFloat() { return (Float) list.get(pos++); }
    public void writeValue(Object v) { list.add(v); }
    public Object readValue(ClassLoader cl) { return list.get(pos++); }
    public void writeByteArray(byte[] b) { list.add(b); }
    public byte[] createByteArray() { return (byte[]) list.get(pos++); }
    public void writeParcelable(Parcelable p, int flags) { list.add(p); }
    public <T extends Parcelable> T readParcelable(ClassLoader loader) { return (T) list.get(pos++); }
    public void writeStrongInterface(IInterface val) { list.add(val); }
    public <T extends IInterface> T readStrongInterface() { return (T) list.get(pos++); }
    public void writeBundle(Bundle val) { list.add(val); }
    public Bundle readBundle() { return (Bundle) list.get(pos++); }
}

package android.util;
import java.util.*;
public class LongSparseArray<E> {
    private final TreeMap<Long, E> map = new TreeMap<>();
    public LongSparseArray() {}
    public LongSparseArray(int capacity) {}
    public E get(long key) { return map.get(key); }
    public void put(long key, E value) { map.put(key, value); }
    public void remove(long key) { map.remove(key); }
    public int size() { return map.size(); }
    public long keyAt(int index) { return new ArrayList<>(map.keySet()).get(index); }
    public E valueAt(int index) { return new ArrayList<>(map.values()).get(index); }
    public void clear() { map.clear(); }
}

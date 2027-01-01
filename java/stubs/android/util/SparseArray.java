package android.util;
import java.util.*;
public class SparseArray<E> {
    private TreeMap<Integer, E> map = new TreeMap<>();
    public E get(int key) { return map.get(key); }
    public E get(int key, E def) { return map.containsKey(key) ? map.get(key) : def; }
    public void put(int key, E value) { map.put(key, value); }
    public void remove(int key) { map.remove(key); }
    public void delete(int key) { map.remove(key); }
    public int size() { return map.size(); }
    public int keyAt(int idx) { return new ArrayList<>(map.keySet()).get(idx); }
    public E valueAt(int idx) { return new ArrayList<>(map.values()).get(idx); }
    public void clear() { map.clear(); }
}

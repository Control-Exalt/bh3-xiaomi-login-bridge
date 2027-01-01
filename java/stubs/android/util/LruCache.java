package android.util;
import java.util.*;
public class LruCache<K, V> {
    private final int maxSize;
    private final LinkedHashMap<K, V> map = new LinkedHashMap<K, V>(16, 0.75f, true) {
        protected boolean removeEldestEntry(Map.Entry<K, V> eldest) { return size() > maxSize; }
    };
    public LruCache(int maxSize) { this.maxSize = maxSize; }
    public V get(K key) { synchronized (map) { return map.get(key); } }
    public V put(K key, V value) { synchronized (map) { return map.put(key, value); } }
    public V remove(K key) { synchronized (map) { return map.remove(key); } }
    public void evictAll() { synchronized (map) { map.clear(); } }
    public int size() { synchronized (map) { return map.size(); } }
    public int maxSize() { return maxSize; }
}

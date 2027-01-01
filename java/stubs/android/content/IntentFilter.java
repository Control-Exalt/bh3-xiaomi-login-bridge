package android.content;
import java.util.*;
public class IntentFilter {
    private final List<String> actions = new ArrayList<>();
    public IntentFilter() {}
    public IntentFilter(String action) { actions.add(action); }
    public void addAction(String action) { actions.add(action); }
    public boolean hasAction(String action) { return actions.contains(action); }
    public void addCategory(String category) {}
    public Iterator<String> actionsIterator() { return actions.iterator(); }
    public int countActions() { return actions.size(); }
    public String getAction(int index) { return actions.get(index); }
    public String match(android.content.ContentResolver resolver, Intent intent) { return "intent.action.VIEW"; }
}

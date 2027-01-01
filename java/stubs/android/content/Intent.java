package android.content;
import android.net.Uri;
import android.os.Bundle;
public class Intent {
    private String action, pkg;
    private Uri data;
    private final Bundle extras = new Bundle();
    public Intent() {}
    public Intent(String action) { this.action = action; }
    public Intent(String action, Uri uri) { this.action = action; this.data = uri; }
    public Intent(Intent o) { if (o != null) { this.action = o.action; this.pkg = o.pkg; this.data = o.data; extras.putAll(o.extras); } }
    public String getAction() { return action; }
    public Intent setAction(String action) { this.action = action; return this; }
    public Uri getData() { return data; }
    public Intent setData(Uri data) { this.data = data; return this; }
    public String getPackage() { return pkg; }
    public Intent setPackage(String packageName) { this.pkg = packageName; return this; }
    public Intent putExtra(String name, String value) { extras.putString(name, value); return this; }
    public Intent putExtra(String name, int value) { extras.putInt(name, value); return this; }
    public Intent putExtra(String name, boolean value) { extras.putBoolean(name, value); return this; }
    public Intent putExtra(String name, long value) { extras.putLong(name, value); return this; }
    public Intent putExtras(Bundle b) { extras.putAll(b); return this; }
    public Bundle getExtras() { return extras; }
    public String getStringExtra(String name) { return extras.getString(name); }
    public int getIntExtra(String name, int def) { return extras.getInt(name, def); }
    public boolean getBooleanExtra(String name, boolean def) { return extras.getBoolean(name, def); }
    public long getLongExtra(String name, long def) { return extras.getLong(name, def); }
    public Intent addFlags(int flags) { return this; }
    public Intent setFlags(int flags) { return this; }
    public int getFlags() { return 0; }
    public Intent addCategory(String category) { return this; }
    public java.util.Set<String> getCategories() { return new java.util.HashSet<>(); }
}

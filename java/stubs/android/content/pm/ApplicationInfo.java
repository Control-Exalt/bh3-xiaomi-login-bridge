package android.content.pm;
import android.os.Bundle;
public class ApplicationInfo {
    public String packageName, dataDir, sourceDir, publicSourceDir;
    public Bundle metaData = new Bundle();
    public int uid = 10100, targetSdkVersion = 28, flags = 0;
    public boolean enabled = true;
    public CharSequence loadLabel(PackageManager pm) { return "BH3"; }
}

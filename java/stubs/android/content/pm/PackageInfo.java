package android.content.pm;
public class PackageInfo {
    public String packageName;
    public int versionCode;
    public String versionName;
    public ApplicationInfo applicationInfo;
    public Signature[] signatures;
    public String[] requestedPermissions;
    public long firstInstallTime, lastUpdateTime;
}

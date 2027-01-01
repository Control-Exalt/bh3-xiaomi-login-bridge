package android.content.pm;
import java.util.*;
public class PackageManager {
    public static class NameNotFoundException extends Exception {
        public NameNotFoundException() {}
        public NameNotFoundException(String s) { super(s); }
    }
    public static final int GET_SIGNATURES = 64;
    public PackageInfo getPackageInfo(String packageName, int flags) {
        PackageInfo pi = new PackageInfo();
        pi.packageName = packageName;
        pi.versionCode = 80000;
        pi.versionName = "8.0.0";
        pi.applicationInfo = new ApplicationInfo();
        pi.applicationInfo.packageName = packageName;
        pi.signatures = new Signature[0];
        return pi;
    }
    public ApplicationInfo getApplicationInfo(String packageName, int flags) throws NameNotFoundException {
        ApplicationInfo ai = new ApplicationInfo(); ai.packageName = packageName; return ai;
    }
    public List<PackageInfo> getInstalledPackages(int flags) { return new ArrayList<>(); }
    public List<ApplicationInfo> getInstalledApplications(int flags) { return new ArrayList<>(); }
    public android.content.Intent getLaunchIntentForPackage(String packageName) { return new android.content.Intent(); }
    public ResolveInfo resolveActivity(android.content.Intent intent, int flags) { return null; }
    public List<ResolveInfo> queryIntentActivities(android.content.Intent intent, int flags) { return new ArrayList<>(); }
    public int checkPermission(String permName, String pkgName) { return 0; }
}

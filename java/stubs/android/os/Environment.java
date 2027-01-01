package android.os;
import java.io.File;
import android.content.Context;
public class Environment {
    public static final String MEDIA_MOUNTED = "mounted", DIRECTORY_DOWNLOADS = "Download", DIRECTORY_PICTURES = "Pictures", DIRECTORY_DCIM = "DCIM";
    public static File getExternalStorageDirectory() { File f = new File(Context.dataRoot, "external"); f.mkdirs(); return f; }
    public static File getDataDirectory() { return new File(Context.dataRoot); }
    public static String getExternalStorageState() { return MEDIA_MOUNTED; }
    public static File getExternalStoragePublicDirectory(String type) { return getExternalStorageDirectory(); }
}

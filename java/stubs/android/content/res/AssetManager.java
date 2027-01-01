package android.content.res;
import java.io.*;
public class AssetManager {
    public InputStream open(String fileName) throws IOException { return new ByteArrayInputStream(new byte[0]); }
    public InputStream open(String fileName, int accessMode) throws IOException { return open(fileName); }
}

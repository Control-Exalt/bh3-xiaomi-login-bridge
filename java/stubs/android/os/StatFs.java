package android.os;
import java.io.File;
public class StatFs {
    private final File dir;
    public StatFs(String path) { this.dir = new File(path); }
    public long getAvailableBytes() { return dir.getUsableSpace(); }
    public long getFreeBytes() { return dir.getFreeSpace(); }
    public long getTotalBytes() { return dir.getTotalSpace(); }
    public long getAvailableBlocksLong() { return dir.getUsableSpace() / 4096; }
    public long getBlockSizeLong() { return 4096; }
    public long getBlockSize() { return 4096; }
    public long getAvailableBlocks() { return dir.getUsableSpace() / 4096; }
    public long getFreeBlocks() { return dir.getFreeSpace() / 4096; }
    public long getBlockCount() { return dir.getTotalSpace() / 4096; }
}

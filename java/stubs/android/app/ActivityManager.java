package android.app;
import java.util.*;
import android.os.Process;
public class ActivityManager {
    public static class RunningAppProcessInfo {
        public String processName = android.content.Context.appPackageName;
        public int pid = Process.myPid(), uid = 10100, importance = 100;
    }
    public static class MemoryInfo { public long availMem = 1024L*1024*1024, totalMem = 4096L*1024*1024, threshold = 128L*1024*1024; public boolean lowMemory = false; }
    public List<RunningAppProcessInfo> getRunningAppProcesses() {
        RunningAppProcessInfo info = new RunningAppProcessInfo();
        List<RunningAppProcessInfo> l = new ArrayList<>(); l.add(info); return l;
    }
    public void getMemoryInfo(MemoryInfo outInfo) {}
    public List<Object> getRunningServices(int maxNum) { return new ArrayList<>(); }
}

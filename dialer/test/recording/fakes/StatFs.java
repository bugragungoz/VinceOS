package android.os;
public class StatFs {
    public static long free = 1L << 30;
    public StatFs(String path) {}
    public long getAvailableBytes() { return free; }
}

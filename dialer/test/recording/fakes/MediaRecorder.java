package android.media;
public class MediaRecorder {
    public boolean failStop, released;
    public void stop() { if (failStop) throw new RuntimeException("stop failed"); }
    public void release() { released = true; }
    public static final int MEDIA_RECORDER_INFO_MAX_FILESIZE_REACHED = 801;
    public interface OnInfoListener { void onInfo(MediaRecorder recorder, int what, int extra); }
    public OnInfoListener listener;
    public long limit;
    public void setMaxFileSize(long bytes) { limit = bytes; }
    public void setOnInfoListener(OnInfoListener l) { listener = l; }
    public void setAudioSamplingRate(int rate) {}
    public void setAudioEncodingBitRate(int rate) {}
}

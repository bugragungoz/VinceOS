package android.media;
public class MediaRecorder {
    public boolean failStop, released;
    public void stop() { if (failStop) throw new RuntimeException("stop failed"); }
    public void release() { released = true; }
    public void setAudioSamplingRate(int rate) {}
    public void setAudioEncodingBitRate(int rate) {}
}

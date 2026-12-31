package android.content;
public class Context {
    public static final int MODE_MULTI_PROCESS = 4;
    public final SharedPreferences prefs = new SharedPreferences();
    public final ContentResolver resolver = new ContentResolver();
    public boolean microphoneAllowed = true;
    public Context createDeviceProtectedStorageContext() { return this; }
    public SharedPreferences getSharedPreferences(String name, int mode) { return prefs; }
    public String getPackageName() { return "com.android.dialer"; }
    public int checkSelfPermission(String permission) { return microphoneAllowed ? 0 : -1; }
    public ContentResolver getContentResolver() { return resolver; }
}

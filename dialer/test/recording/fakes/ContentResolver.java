package android.content;
import android.net.Uri;
public class ContentResolver {
    public boolean full;
    public int update(Uri uri, ContentValues values, String where, String[] args) {
        if (full) throw new IllegalStateException("disk full");
        return 1;
    }
}

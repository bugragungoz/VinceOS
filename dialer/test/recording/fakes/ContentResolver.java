package android.content;
import android.net.Uri;
public class ContentResolver {
    public boolean full;
    public int completed, deleted;
    public int update(Uri uri, ContentValues values, String where, String[] args) {
        if (full) throw new IllegalStateException("disk full");
        completed++;
        return 1;
    }
    public int delete(Uri uri, String where, String[] args) { deleted++; return 1; }
}

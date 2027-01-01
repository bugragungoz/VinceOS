package android.content;
import android.database.Cursor;
import android.net.Uri;
public class ContentResolver {
    public boolean full;
    public int completed, deleted;
    public ContentValues inserted;
    public Cursor found;
    public Cursor query(Uri uri, String[] columns, String where, String[] args, String order) {
        if (full) throw new SecurityException("not allowed");
        return found;
    }
    public Uri insert(Uri uri, ContentValues values) {
        inserted = values;
        if (full) throw new IllegalStateException("Failed to build unique file");
        return null;
    }
    public int update(Uri uri, ContentValues values, String where, String[] args) {
        if (full) throw new IllegalStateException("disk full");
        completed++;
        return 1;
    }
    public int delete(Uri uri, String where, String[] args) { deleted++; return 1; }
}

package vince.hub;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.Binder;
import android.os.Process;

/**
 * content://vince.hub.calls/check?number=... for the ROM's dialer: one row with level (0 none, 1 suspect, 2 spam),
 * label and source. Read-only and answered from local data.
 */
public class CallCheckProvider extends ContentProvider {
    private static final String[] COLUMNS = {"level", "label", "source"};

    @Override public boolean onCreate() { return true; }

    @Override public Cursor query(Uri uri, String[] projection, String selection, String[] args, String order) {
        int uid = Binder.getCallingUid();
        if (uid != Process.myUid() && !DialerCaller.matches(getContext(), getCallingPackage(), uid)) throw new SecurityException("uid " + uid);
        if (!"/check".equals(uri.getPath())) throw new IllegalArgumentException("unknown path");
        String raw = uri.getQueryParameter("number");
        // An unencoded + arrives as a space.
        if (raw != null && raw.startsWith(" ")) raw = "+" + raw.substring(1);
        NumberCheck.Result r = NumberCheck.Result.UNKNOWN;
        // The calls below must run as this app, not as the dialer.
        long identity = Binder.clearCallingIdentity();
        try {
            String number = PhoneNumber.parse(raw, CallStore.country(getContext()));
            if (number != null) r = NumberCheck.check(getContext(), number);
        } finally { Binder.restoreCallingIdentity(identity); }
        MatrixCursor c = new MatrixCursor(COLUMNS, 1);
        c.addRow(new Object[]{r.level(), r.label(), r.source()});
        return c;
    }

    @Override public String getType(Uri uri) { return "vnd.android.cursor.item/vnd.vince.hub.check"; }
    @Override public Uri insert(Uri uri, ContentValues v) { throw new UnsupportedOperationException(); }
    @Override public int update(Uri uri, ContentValues v, String where, String[] args) { throw new UnsupportedOperationException(); }
    @Override public int delete(Uri uri, String where, String[] args) { throw new UnsupportedOperationException(); }
}

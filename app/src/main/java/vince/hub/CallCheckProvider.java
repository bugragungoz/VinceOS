package vince.hub;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.Binder;
import android.os.Process;

import java.util.Set;

/**
 * content://vince.hub.calls/check?number=... for the ROM's dialer: one row with level (0 none, 1 suspect, 2 spam),
 * label and source. Read-only and answered from local data.
 *
 * content://vince.hub.calls/ask?number=... looks the number up on the user's complaint site: one row with ready
 * (0 no address entered, 1 can be asked) and text. With wait=1, sent when the user taps, it waits up to three seconds
 * for the text, which is empty if the site could not be read. Without it the text is always empty, and the lookup
 * starts only if the user turned on automatic lookup.
 */
public class CallCheckProvider extends ContentProvider {
    private static final String[] COLUMNS = {"level", "label", "source"}, ASK_COLUMNS = {"ready", "text"};

    @Override public boolean onCreate() { return true; }

    @Override public Cursor query(Uri uri, String[] projection, String selection, String[] args, String order) {
        int uid = Binder.getCallingUid();
        if (uid != Process.myUid() && !DialerCaller.matches(getContext(), getCallingPackage(), uid)) throw new SecurityException("uid " + uid);
        boolean ask = "/ask".equals(uri.getPath());
        if (!ask && !"/check".equals(uri.getPath())) throw new IllegalArgumentException("unknown path");
        String raw = uri.getQueryParameter("number");
        // An unencoded + arrives as a space.
        if (raw != null && raw.matches(" [1-9].*")) raw = "+" + raw.substring(1);
        NumberCheck.Result r = NumberCheck.Result.UNKNOWN;
        // The calls below must run as this app, not as the dialer.
        long identity = Binder.clearCallingIdentity();
        try {
            String number = PhoneNumber.parse(raw, CallStore.country(getContext()));
            if (ask) return ask(number, "1".equals(uri.getQueryParameter("wait")));
            if (number != null) r = NumberCheck.check(getContext(), number);
        } finally { Binder.restoreCallingIdentity(identity); }
        MatrixCursor c = new MatrixCursor(COLUMNS, 1);
        c.addRow(new Object[]{r.level(), r.label(), r.source()});
        return c;
    }

    /** Numbers the user allows and short service numbers are not sent to the site without a tap. */
    static boolean worthAsking(String number, Set<String> allowed) {
        return number.replace("+", "").length() >= 7 && !allowed.contains(number);
    }

    private Cursor ask(String number, boolean wait) {
        Context c = getContext();
        String site = Reputation.site(c), text = "";
        boolean ready = number != null && !site.isEmpty() && !CallRules.isEmergency(number);
        if (ready && wait) {
            ComplaintLookup.Result r = CallerLookup.get(c, site, number);
            if (r.status() != ComplaintLookup.Status.OPEN_IN_BROWSER) text = CallerLookup.describe(c, r, "\n", 1, 80);
        }
        else if (ready && CallerLookup.isAutomatic(c) && worthAsking(number, CallStore.allowed(c))) CallerLookup.start(c, site, number);
        MatrixCursor row = new MatrixCursor(ASK_COLUMNS, 1);
        row.addRow(new Object[]{ready ? 1 : 0, text});
        return row;
    }

    @Override public String getType(Uri uri) { return "vnd.android.cursor.item/vnd.vince.hub.check"; }
    @Override public Uri insert(Uri uri, ContentValues v) { throw new UnsupportedOperationException(); }
    @Override public int update(Uri uri, ContentValues v, String where, String[] args) { throw new UnsupportedOperationException(); }
    @Override public int delete(Uri uri, String where, String[] args) { throw new UnsupportedOperationException(); }
}

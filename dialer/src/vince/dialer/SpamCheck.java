package vince.dialer;

import android.content.ContentProviderClient;
import android.content.Context;
import android.content.pm.ProviderInfo;
import android.database.Cursor;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.RemoteException;
import android.os.SystemClock;
import android.provider.ContactsContract.PhoneLookup;
import android.telecom.Call;
import android.telecom.TelecomManager;
import android.text.TextUtils;
import android.util.Log;
import android.util.LruCache;

import com.android.dialer.app.calllog.CallLogListItemViewHolder;
import com.android.dialer.calllogutils.PhoneCallDetails;
import com.android.dialer.phonenumberutil.PhoneNumberHelper;
import com.android.incallui.call.CallList;
import com.android.incallui.call.DialerCall;
import com.android.incallui.call.DialerCallListener;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/** Feeds the Dialer's built-in spam warning from Vince's list. */
public final class SpamCheck {
    private static final String TAG = "VinceSpamCheck";
    static final String AUTHORITY = "vince.hub.calls";
    private static final int CALL_TIMEOUT_MS = 1500;
    private static final int LOG_TIMEOUT_MS = 300;
    private static final long CACHE_MS = 10 * 60_000;

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final ExecutorService CALLS = Executors.newCachedThreadPool();
    private static final ExecutorService LOG = Executors.newFixedThreadPool(2);
    private static final LruCache<String, Verdict> cache = new LruCache<>(500);
    private static final Map<DialerCall, String> flaggedCalls = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<PhoneCallDetails, String> flaggedEntries = Collections.synchronizedMap(new WeakHashMap<>());

    /** A null label means no warning; an empty one means the Dialer's own text. */
    private record Verdict(String label, long time) {}

    private SpamCheck() {}

    public static void onIncomingCall(Context context, DialerCall call) {
        WhoIs.onIncomingCall(context, call);
        String number = call.getNumber();
        if (TextUtils.isEmpty(number) || call.getNumberPresentation() != TelecomManager.PRESENTATION_ALLOWED
                || call.isEmergencyCall() || call.isVoiceMailNumber()
                || call.hasProperty(Call.Details.PROPERTY_EMERGENCY_CALLBACK_MODE)) return;
        Future<String> check = CALLS.submit(() -> check(context, number, false));
        CALLS.execute(() -> {
            String label = await(check, CALL_TIMEOUT_MS);
            if (label != null) MAIN.post(() -> flag(call, label));
        });
    }

    private static void flag(DialerCall call, String label) {
        if (!isRinging(call)) return;
        flaggedCalls.put(call, label);
        try {
            // The call card only rebuilds its caller info on this event; everything else follows the call list.
            for (Object listener : call.listeners) ((DialerCallListener) listener).onDialerCallChildNumberChange();
            CallList.getInstance().notifyGenericListeners();
        } catch (RuntimeException e) {
            Log.e(TAG, "could not refresh call screen", e);
        }
    }

    static boolean isRinging(DialerCall call) {
        int state = call.getState();
        return state == 4 || state == 5; // INCOMING, CALL_WAITING
    }

    public static boolean isSpam(DialerCall call) {
        return flaggedCalls.containsKey(call);
    }

    /** Warning text for the ringing call, or the Dialer's own string. */
    public static String label(Context context, int fallback) {
        String label = flaggedCalls.get(CallList.getInstance().getIncomingCall());
        return TextUtils.isEmpty(label) ? context.getString(fallback) : label;
    }

    /** Runs on the call log's worker thread, before the row is rendered. */
    public static void markCallLogEntry(CallLogListItemViewHolder row, PhoneCallDetails details) {
        long id = row.rowId;
        String label = null;
        if (!TextUtils.isEmpty(details.number) && !Lookup.isContact(row.info)
                && details.numberPresentation == TelecomManager.PRESENTATION_ALLOWED) {
            Context context = row.context.getApplicationContext();
            String number = details.number.toString();
            label = await(LOG.submit(() -> check(context, number, true)), LOG_TIMEOUT_MS);
        }
        if (label != null) flaggedEntries.put(details, label);
        details.isSpam = label != null;
        if (row.rowId == id) row.isSpam = label != null;
    }

    public static String callLogLabel(PhoneCallDetails details) {
        String label = flaggedEntries.get(details);
        return TextUtils.isEmpty(label) ? null : label;
    }

    private static String await(Future<String> check, int timeoutMs) {
        try {
            return check.get(timeoutMs, TimeUnit.MILLISECONDS);
        } catch (Exception e) {
            check.cancel(false);
            Log.w(TAG, "no answer: " + e);
            return null;
        }
    }

    private static String check(Context context, String number, boolean useCache) throws RemoteException {
        ProviderInfo provider = context.getPackageManager().resolveContentProvider(AUTHORITY, 0);
        if (provider == null || !Hub.PACKAGE.equals(provider.packageName) || !Hub.isTrusted(context)
                || PhoneNumberHelper.isEmergencyNumber(context, number) || isInContacts(context, number)) return null;
        Verdict cached = useCache ? cache.get(number) : null;
        if (cached != null && SystemClock.elapsedRealtime() - cached.time < CACHE_MS) return cached.label;

        Uri uri = new Uri.Builder().scheme("content").authority(AUTHORITY).path("check")
                .appendQueryParameter("number", number).build();
        String label = null;
        // Unstable client: a crash in Vince must not take the Dialer down.
        try (ContentProviderClient client = context.getContentResolver().acquireUnstableContentProviderClient(AUTHORITY)) {
            if (client == null) return null;
            try (Cursor cursor = client.query(uri, null, null, null, null)) {
                if (cursor == null) return null;
                if (cursor.moveToFirst() && cursor.getInt(cursor.getColumnIndexOrThrow("level")) >= 1) {
                    label = cursor.getString(cursor.getColumnIndexOrThrow("label"));
                    if (label == null) label = "";
                }
            }
        }
        cache.put(number, new Verdict(label, SystemClock.elapsedRealtime()));
        return label;
    }

    /** Throws if contacts cannot be read, which counts as no warning. */
    static boolean isInContacts(Context context, String number) {
        Uri uri = Uri.withAppendedPath(PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number));
        try (Cursor cursor = context.getContentResolver().query(uri, new String[] {PhoneLookup._ID}, null, null, null)) {
            if (cursor == null) throw new IllegalStateException("contacts unavailable");
            return cursor.getCount() > 0;
        }
    }
}

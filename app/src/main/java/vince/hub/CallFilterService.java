package vince.hub;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.ContactsContract.PhoneLookup;
import android.telecom.Call;
import android.telecom.CallScreeningService;
import android.telecom.Connection;
import android.telecom.TelecomManager;
import android.telephony.TelephonyManager;
import android.util.Log;

import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/** Filters incoming calls on the phone, without network. On any error or delay the call goes through. */
public class CallFilterService extends CallScreeningService {
    private static final String TAG = "CallFilter";
    private static final long TIMEOUT_MS = 3000; // The system waits 5 seconds.
    private static final ExecutorService WORKER = Executors.newCachedThreadPool();
    private final Handler main = new Handler(Looper.getMainLooper());

    /** Loads the number list when a call comes in, so the dialer's question a moment later gets a quick answer. */
    @Override public void onCreate() {
        super.onCreate();
        new Thread(() -> {
            try { Reputation.get(this); } catch (IOException e) { /* NumberCheck retries */ }
        }, "reputation").start();
    }

    @Override public void onScreenCall(Call.Details d) {
        if (d.getCallDirection() == Call.Details.DIRECTION_OUTGOING) { outgoing(d); return; }
        AtomicBoolean answered = new AtomicBoolean();
        Runnable allow = () -> respond(d, CallRules.Action.ALLOW, answered);
        main.postDelayed(allow, TIMEOUT_MS);
        try {
            WORKER.execute(() -> {
                try {
                    long now = System.currentTimeMillis();
                    String number = CallRules.normalize(rawNumber(d), CallStore.country(this));
                    CallRules.Verdict v = decide(d, number, now);
                    if (respond(d, v.action(), answered))
                        CallStore.log(this, new CallStore.Entry(now, number, v.action(), v.reason()));
                } catch (Throwable t) {
                    Log.w(TAG, "No decision, call allowed: " + t.getClass().getSimpleName());
                    allow.run();
                } finally { main.removeCallbacks(allow); }
            });
        } catch (RuntimeException e) { allow.run(); }
    }

    private CallRules.Verdict decide(Call.Details d, String number, long now) {
        boolean emergency = CallStore.inEmergencyWindow(this, now) || isEmergency(rawNumber(d));
        return CallRules.decide(new CallRules.Incoming(number,
                        d.getHandlePresentation() != TelecomManager.PRESENTATION_ALLOWED, inContacts(this, rawNumber(d)), emergency,
                        d.getCallerNumberVerificationStatus() == Connection.VERIFICATION_STATUS_FAILED,
                        now, number.isEmpty() ? 0 : CallStore.lastCall(this, number)),
                CallStore.rules(this), CallStore.blocked(this), CallStore.allowed(this), CallStore.country(this));
    }

    private boolean respond(Call.Details d, CallRules.Action a, AtomicBoolean answered) {
        if (!answered.compareAndSet(false, true)) return false;
        CallResponse.Builder r = new CallResponse.Builder();
        if (a == CallRules.Action.SILENCE) r.setSilenceCall(true);
        // A rejected call shows as "blocked" in the call log, without a notification.
        if (a == CallRules.Action.REJECT) r.setDisallowCall(true).setRejectCall(true).setSkipNotification(true);
        respondToCall(d, r.build());
        return true;
    }

    /** After a call to 112 the callback can come from any number, so nothing is blocked for a while. */
    private void outgoing(Call.Details d) {
        try {
            if (isEmergency(rawNumber(d))) CallStore.emergencyCalled(this, System.currentTimeMillis());
        } catch (RuntimeException e) { Log.w(TAG, "Outgoing call not read"); }
    }

    private static String rawNumber(Call.Details d) {
        Uri u = d.getHandle();
        String s = u == null ? null : u.getSchemeSpecificPart();
        return s == null ? "" : s;
    }

    private boolean isEmergency(String number) {
        if (number.isEmpty()) return false;
        if (CallRules.isEmergency(number)) return true;
        try { return getSystemService(TelephonyManager.class).isEmergencyNumber(number); }
        catch (RuntimeException e) { return false; }
    }

    static boolean canReadContacts(Context c) {
        return c.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED;
    }

    /**
     * Without READ_CONTACTS, Telecom never asks this service about contacts (CallScreeningServiceFilter.startFilterLookup),
     * so every number seen here is unknown and the permission is not needed. If it was granted, contacts arrive too and
     * are checked here.
     */
    static boolean inContacts(Context context, String number) {
        if (number.isEmpty() || !canReadContacts(context)) return false;
        try (Cursor c = context.getContentResolver().query(Uri.withAppendedPath(PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number)),
                new String[]{PhoneLookup._ID}, null, null, null)) {
            if (c == null) throw new IllegalStateException("contacts not readable");
            return c.moveToFirst();
        }
    }
}

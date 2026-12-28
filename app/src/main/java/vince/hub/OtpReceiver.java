package vince.hub;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.ClipData;
import android.content.ClipDescription;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.PersistableBundle;
import android.os.SystemClock;
import android.provider.Telephony;
import android.telephony.SmsMessage;

import java.security.SecureRandom;

/**
 * Copies one-time codes from SMS. Disabled in the manifest and guarded by BROADCAST_SMS, so only the phone process can
 * call it. The code is never logged, saved or shown in a notification; it stays in memory and on the clipboard.
 */
public class OtpReceiver extends BroadcastReceiver {
    static final int CLIPBOARD_SECONDS = 60;
    static final int NOTIFICATION = 41;
    private static final int PENDING_MS = 180_000;
    private static final String CHANNEL = "sms_code";

    /** The last code waiting for a tap. */
    private static String pendingCode, pendingSender;
    private static long pendingSince;

    @Override public void onReceive(Context c, Intent i) {
        if (!Telephony.Sms.Intents.SMS_RECEIVED_ACTION.equals(i.getAction())) return;
        SmsMessage[] parts = Telephony.Sms.Intents.getMessagesFromIntent(i);
        if (parts == null || parts.length == 0 || parts[0] == null) return;
        StringBuilder text = new StringBuilder();
        for (SmsMessage p : parts) if (p != null && p.getDisplayMessageBody() != null) text.append(p.getDisplayMessageBody());
        handle(c, parts[0].getDisplayOriginatingAddress(), text.toString(), goAsync());
    }

    /** result: set when called from a broadcast, held so the process lives until the clipboard watch is running. */
    static void handle(Context c, String sender, String text, PendingResult result) {
        OtpParser otp = OtpParser.parse(text);
        if (otp == null) { if (result != null) result.finish(); return; }
        String from = clean(c, sender);
        // Companies send from a name; a "code" from a personal mobile number must not be copied automatically.
        boolean personal = from.replaceAll("[ ()-]", "").matches("(?:\\+?90|0)?5\\d{9}");
        String purpose = c.getString(otp.purpose.label);
        if (otp.purpose.risky || personal) {
            synchronized (OtpReceiver.class) {
                pendingCode = otp.code; pendingSender = from; pendingSince = SystemClock.elapsedRealtime();
            }
            String what = otp.amount == null ? purpose : c.getString(R.string.otp_with_amount, purpose, clean(c, otp.amount));
            notify(c, c.getString(R.string.otp_arrived, from), what, what + (personal ? "\n" + c.getString(R.string.otp_personal) : "")
                    + "\n" + c.getString(R.string.otp_not_you) + " " + c.getString(R.string.otp_scam),
                    c.getString(R.string.otp_copy), OtpActionReceiver.COPY, PENDING_MS);
            if (result != null) result.finish();
        } else copy(c, otp.code, from, purpose, result);
    }

    /** Called by the notification button; false if the process restarted or the time is up. */
    static boolean copyPending(Context c, PendingResult result) {
        String code, from;
        synchronized (OtpReceiver.class) {
            code = pendingCode; from = pendingSender;
            pendingCode = null;
            if (code == null || SystemClock.elapsedRealtime() - pendingSince > PENDING_MS) return false;
        }
        copy(c, code, from, null, result);
        return true;
    }

    private static void copy(Context c, String code, String from, String purpose, PendingResult result) {
        String label = "code-" + Long.toHexString(new SecureRandom().nextLong());
        ClipDescription d = new ClipDescription(label, new String[]{ClipDescription.MIMETYPE_TEXT_PLAIN});
        PersistableBundle sensitive = new PersistableBundle();
        sensitive.putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true);
        d.setExtras(sensitive);
        c.getSystemService(ClipboardManager.class).setPrimaryClip(new ClipData(d, new ClipData.Item(code)));
        String title = c.getString(R.string.otp_copied, from), prefix = purpose == null ? "" : purpose + " · ";
        String warning = "\n" + c.getString(R.string.otp_scam);
        notify(c, title, prefix + c.getString(R.string.otp_clears), prefix + c.getString(R.string.otp_clears) + "." + warning,
                null, null, CLIPBOARD_SECONDS * 1000);
        Context app = c.getApplicationContext();
        Thread watch = new Thread(() -> {
            // Without the shell we cannot tell whether the clip is still ours; offer a button instead of clearing someone else's.
            if (!Shell.watchClipboard(label, CLIPBOARD_SECONDS)) notify(app, title, prefix + app.getString(R.string.otp_clear_manually),
                    prefix + app.getString(R.string.otp_no_auto_clear) + warning, app.getString(R.string.otp_clear), OtpActionReceiver.CLEAR, 0);
        });
        watch.start();
        if (result != null) new Thread(() -> {
            // Do not hold up the next SMS apps.
            try { watch.join(6000); } catch (InterruptedException ignored) { }
            result.finish();
        }).start();
    }

    private static void notify(Context c, String title, String text, String longText, String button, String action, long timeout) {
        NotificationManager m = c.getSystemService(NotificationManager.class);
        NotificationChannel channel = new NotificationChannel(CHANNEL, c.getString(R.string.otp_channel), NotificationManager.IMPORTANCE_HIGH);
        channel.setSound(null, null);
        channel.setLockscreenVisibility(Notification.VISIBILITY_PRIVATE);
        m.createNotificationChannel(channel);
        Notification.Builder b = new Notification.Builder(c, CHANNEL).setSmallIcon(R.drawable.ic_code).setContentTitle(title)
                .setContentText(text).setStyle(new Notification.BigTextStyle().bigText(longText)).setAutoCancel(true)
                .setLocalOnly(true).setCategory(Notification.CATEGORY_STATUS).setVisibility(Notification.VISIBILITY_PRIVATE)
                .setPublicVersion(new Notification.Builder(c, CHANNEL).setSmallIcon(R.drawable.ic_code)
                        .setContentTitle(c.getString(R.string.otp_public)).build());
        if (timeout > 0) b.setTimeoutAfter(timeout);
        if (button != null) b.addAction(new Notification.Action.Builder(null, button, PendingIntent.getBroadcast(c, 0,
                new Intent(c, OtpActionReceiver.class).setAction(action), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT))
                .setAuthenticationRequired(true).build());
        m.notify(NOTIFICATION, b.build());
    }

    /** The sender controls this text: drops invisible and direction-changing characters and caps the length. */
    private static String clean(Context c, String s) {
        String t = s == null ? "" : s.replaceAll("[^\\p{L}\\p{N}\\p{Sc} .,+()&_-]", "").trim();
        return t.isEmpty() ? c.getString(R.string.otp_unknown_sender) : t.length() > 24 ? t.substring(0, 24) : t;
    }

    static boolean permitted(Context c) {
        return c.checkSelfPermission(Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED;
    }

    static boolean enabled(Context c) {
        return permitted(c) && c.getPackageManager().getComponentEnabledSetting(new ComponentName(c, OtpReceiver.class))
                == PackageManager.COMPONENT_ENABLED_STATE_ENABLED;
    }

    static void setEnabled(Context c, boolean on) {
        c.getPackageManager().setComponentEnabledSetting(new ComponentName(c, OtpReceiver.class),
                on ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED : PackageManager.COMPONENT_ENABLED_STATE_DEFAULT,
                PackageManager.DONT_KILL_APP);
        if (on) return;
        synchronized (OtpReceiver.class) { pendingCode = null; }
        c.getSystemService(NotificationManager.class).cancel(NOTIFICATION);
    }
}

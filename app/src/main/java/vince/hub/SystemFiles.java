package vince.hub;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.os.Handler;
import android.os.Looper;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.cert.CertificateFactory;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/**
 * Checks the system files once a week. The list is signed with the key of Vince itself, so a ROM with another key needs no
 * change here. It reports and cannot prevent: whoever controls the whole system can also change what this check sees.
 */
final class SystemFiles {
    private static final String LIST = "files_list", TIME = "files_time", FOUND = "files_found", GOOGLE = "files_google", TOLD = "files_told";
    private static final AtomicBoolean RUNNING = new AtomicBoolean();

    private SystemFiles() {}

    /** count: entries in the list. time: last check with this list, 0 for none. google: files of Google apps, which are not in found. found: differences as text, empty for none. */
    record State(boolean listed, boolean signed, int count, String id, long time, int google, String found) {
        boolean bad() { return !signed || !found.isEmpty(); }
        /** Names one finding. Empty for a missing or unsigned list: that is told every week. */
        String key() { return signed && !found.isEmpty() ? id + "\n" + found : ""; }
        boolean toTell(String told) { return bad() && (key().isEmpty() || !key().equals(told)); }
    }

    static boolean running() { return RUNNING.get(); }

    /** Null if this ROM never had a list. Call from a background thread. */
    static State state(Context c) {
        SharedPreferences p = SecurityJob.prefs(c);
        byte[] list, signature;
        try {
            list = Files.readAllBytes(Path.of(FileCheck.LIST));
            signature = Files.readAllBytes(Path.of(FileCheck.SIGNATURE));
        } catch (IOException e) {
            return p.contains(LIST) ? new State(false, false, 0, "", 0, 0, "") : null;
        }
        try {
            Signature own = c.getPackageManager().getPackageInfo(c.getPackageName(), PackageManager.GET_SIGNING_CERTIFICATES)
                    .signingInfo.getApkContentsSigners()[0];
            boolean signed = FileCheck.signed(list, signature, CertificateFactory.getInstance("X.509")
                    .generateCertificate(new ByteArrayInputStream(own.toByteArray())).getPublicKey());
            String id = new java.math.BigInteger(1, MessageDigest.getInstance("SHA-256").digest(list)).toString(16);
            // After a ROM update the old result says nothing about the new files.
            boolean same = id.equals(p.getString(LIST, null));
            return new State(true, signed, entries(list), id, same ? p.getLong(TIME, 0) : 0, same ? p.getInt(GOOGLE, 0) : 0, same ? p.getString(FOUND, "") : "");
        } catch (PackageManager.NameNotFoundException | GeneralSecurityException e) { throw new IllegalStateException(e); }
    }

    /**
     * 12 to 30 seconds, on a thread of its own: the pages wait for the one of Shell. The result comes on the main thread; null if
     * the files could not be compared. False if a check runs already.
     */
    static boolean check(Context c, Consumer<State> result) {
        if (!RUNNING.compareAndSet(false, true)) return false;
        new Thread(() -> {
            State s = compare(c);
            RUNNING.set(false);
            new Handler(Looper.getMainLooper()).post(() -> result.accept(s));
        }, "system-files").start();
        return true;
    }

    private static State compare(Context c) {
        try {
            State s = state(c);
            if (s == null || !s.signed) return s;
            String output = Shell.runNow(FileCheck.command());
            Map<String, FileCheck.Kind> m = FileCheck.parse(output, s.count);
            if (m == null) return null;
            Set<String> google = GoogleFiles.of(m, FileCheck.plain(output), x -> signedByGoogle(c, x), x -> withoutCode(c, x));
            m.keySet().removeAll(google);
            SecurityJob.prefs(c).edit().putString(LIST, s.id).putLong(TIME, System.currentTimeMillis()).putInt(GOOGLE, google.size()).putString(FOUND, text(c, m)).apply();
            return state(c);
        } catch (RuntimeException e) {
            android.util.Log.w("Vince", "system files", e);
            return null;
        }
    }

    /** Android checks the signature against the whole file here. */
    private static boolean signedByGoogle(Context c, String apk) {
        PackageInfo p = c.getPackageManager().getPackageArchiveInfo(apk, PackageManager.GET_SIGNING_CERTIFICATES);
        if (p == null || p.signingInfo == null) return false;
        // An app with a newer key also carries the older ones, with a proof.
        Signature[] all = p.signingInfo.hasMultipleSigners() ? p.signingInfo.getApkContentsSigners() : p.signingInfo.getSigningCertificateHistory();
        if (all != null) for (Signature s : all) if (GoogleFiles.CERTIFICATES.contains(BackupStore.sha256(s.toByteArray()))) return true;
        return false;
    }

    private static boolean withoutCode(Context c, String apk) {
        PackageInfo p = c.getPackageManager().getPackageArchiveInfo(apk, PackageManager.GET_PERMISSIONS);
        return p != null && p.applicationInfo != null && (p.applicationInfo.flags & ApplicationInfo.FLAG_HAS_CODE) == 0 && p.requestedPermissions == null;
    }

    /** For the weekly job. done gets true if the files could not be compared and it should try again. */
    static void checkAndNotify(Context c, Consumer<Boolean> done) {
        if (!check(c, now -> {
            if (now != null) tell(c, now);
            // Without this a phone that was too slow or without Shizuku once would wait another week.
            done.accept(now == null && Files.exists(Path.of(FileCheck.LIST)));
        })) done.accept(false);
    }

    /** The same finding with the same list is told once, by a page or a notification. A check alone does not count as told. */
    static void tell(Context c, State now) {
        if (!now.toTell(SecurityJob.prefs(c).getString(TOLD, ""))) return;
        SecurityJob.notify(c, "files", c.getString(R.string.sf_bad), summary(c, now), SecurityActivity.class);
        seen(c, now);
    }

    static void seen(Context c, State now) { SecurityJob.prefs(c).edit().putString(TOLD, now.key()).apply(); }

    static String summary(Context c, State s) {
        if (!s.listed) return c.getString(R.string.sf_no_list);
        if (!s.signed) return c.getString(R.string.sf_not_signed);
        int n = differences(s.found);
        return c.getResources().getQuantityString(R.plurals.sf_found, n, n);
    }

    static int entries(byte[] list) {
        int n = 0;
        for (byte b : list) if (b == '\n') n++;
        return n;
    }

    /** The text has a title, the paths below it, and an empty line before the next title. */
    static int differences(String found) { return (int) found.lines().filter(x -> x.startsWith("/")).count(); }

    private static String text(Context c, Map<String, FileCheck.Kind> m) {
        StringBuilder s = new StringBuilder();
        int[] titles = {R.string.sf_changed, R.string.sf_missing, R.string.sf_added};
        for (FileCheck.Kind k : FileCheck.Kind.values()) {
            List<String> l = FileCheck.paths(m, k);
            if (l.isEmpty()) continue;
            s.append(s.length() == 0 ? "" : "\n\n").append(c.getString(titles[k.ordinal()]));
            for (String p : l) s.append('\n').append(p);
        }
        return s.toString();
    }
}

package vince.hub;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;

import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;

/** Reads the settings of Vince for a backup and puts them back. Logs, scan results and the PhoneBlock key stay out. */
final class BackupStore {
    private static final int AT_ONCE = 40;

    private BackupStore() {}

    /**
     * missing: packages with rules that are not installed. changed: installed with another signature.
     * refused: allowed by the guard in the backup, but not on this phone, where the guard is on already.
     */
    static final class Result {
        int apps;
        boolean lockSkipped, failed;
        final List<String> missing = new ArrayList<>(), changed = new ArrayList<>(), refused = new ArrayList<>();
    }

    /** Null without shell access. Call from a background thread. */
    static Map<String, Object> read(Context c) {
        int[] blocked = Shell.blockedUids();
        SecurityRules.Table security = SecurityRules.parse(Shell.runNow(SecurityRules.READ));
        String features = Shell.runNow(HiddenFeature.readAll());
        boolean[] quick = QuickSetting.parse(Shell.runNow(QuickSetting.readAll()));
        if (blocked == null || security == null || features == null || quick == null) return null;

        Map<String, Object> m = new TreeMap<>();
        PackageManager packages = c.getPackageManager();
        m.put("power/mode", PowerMode.saved(c).name());
        m.put("power/vibration", Vibration.saved(c).name());
        m.put("swipe/on", WatcherClient.swipe(c));
        m.put("lock/on", WatcherClient.lock(c));
        m.put("lock/relock", WatcherClient.relockMs(c));
        m.put("guard/on", WatcherClient.guard(c));
        m.put("scan/automatic", MalwareScan.automatic(c));
        m.put("scan/days", (long) AntivirusJob.days(c));
        m.put("scan/minute", (long) AntivirusJob.minute(c));
        m.put("calls/blocked", CallStore.blocked(c));
        m.put("calls/allowed", CallStore.allowed(c));
        m.put("lookup/site", Reputation.site(c));
        m.put("lookup/automatic", CallerLookup.isAutomatic(c));
        SharedPreferences charge = c.getSharedPreferences("charge", Context.MODE_PRIVATE);
        m.put("charge/target", (long) charge.getInt("target", 80));
        m.put("charge/heat", (long) charge.getInt("heat", 45));
        for (String k : new String[]{SecurityJob.WIFI, SecurityJob.BLUETOOTH}) m.put("radio/" + k, SecurityJob.prefs(c).getBoolean(k, false));
        for (CallRules.Rule r : CallRules.Rule.values()) {
            m.put("rule/" + r, CallStore.isOn(c, r));
            m.put("reject/" + r, CallStore.action(c, r) == CallRules.Action.REJECT);
        }
        for (SecurityRules.Toggle t : SecurityRules.Toggle.values()) m.put("secure/" + t, security.on.contains(t));
        for (SystemPart p : SystemPart.values()) if (p.installed(packages)) m.put("part/" + p, p.isOn(packages));
        for (HiddenFeature f : HiddenFeature.values()) if (f.setting != null && f.parse(features) != null) m.put("feature/" + f, f.parse(features));
        for (QuickSetting q : QuickSetting.values()) m.put("quick/" + q, quick[q.ordinal()]);
        m.entrySet().removeIf(e -> !Backup.accepts(e.getKey(), e.getValue()));

        Map<String, Backup.AppRules> apps = apps(c, blocked);
        if (apps == null) return null;
        apps.forEach((pkg, a) -> { if (!a.isEmpty()) m.put(Backup.APP + pkg, a.encode()); });
        return m;
    }

    private static Map<String, Backup.AppRules> apps(Context c, int[] blocked) {
        PackageManager m = c.getPackageManager();
        Set<Integer> offline = new HashSet<>();
        for (int u : blocked) offline.add(u);
        Map<String, Backup.AppRules> apps = new TreeMap<>();
        Map<String, PackageInfo> own = new HashMap<>();
        for (PackageInfo p : m.getInstalledPackages(PackageManager.GET_PERMISSIONS | PackageManager.GET_SIGNING_CERTIFICATES)) {
            if (p.applicationInfo == null || !BatteryRules.valid(p.packageName)) continue;
            Backup.AppRules a = new Backup.AppRules();
            a.offline = offline.contains(p.applicationInfo.uid);
            if (!isSystem(p.applicationInfo)) { a.certificate = certificate(p); own.put(p.packageName, p); }
            apps.put(p.packageName, a);
        }
        BatteryGuard.savedApps(c).forEach((pkg, s) -> { if (apps.containsKey(pkg)) apps.get(pkg).battery = s.level; });
        for (String pkg : WatcherClient.packages(c)) if (apps.containsKey(pkg)) apps.get(pkg).locked = true;
        for (Guard g : Guard.values()) for (String pkg : WatcherClient.allowed(c, g)) if (apps.containsKey(pkg)) apps.get(pkg).guards.add(g.name());

        if (own.isEmpty()) return apps;
        // Not all at once: one answer from the shell may hold about 500,000 characters and take a minute.
        List<String> names = new ArrayList<>(own.keySet()), parts = new ArrayList<>();
        for (int i = 0; i < names.size(); i += AT_ONCE) {
            String output = Shell.runNow("for p in " + String.join(" ", names.subList(i, Math.min(i + AT_ONCE, names.size())))
                    + "; do echo \"@$p\"; cmd appops get $p; done; echo @end");
            if (output == null || !output.trim().endsWith("@end")) return null;
            parts.addAll(List.of(output.split("(?m)^@")));
        }
        for (String part : parts) {
            int line = part.indexOf('\n');
            PackageInfo p = line < 0 ? null : own.get(part.substring(0, line).trim());
            if (p == null) continue;
            Map<String, AppAccess.Op> ops = AppAccess.parse(part);
            Backup.AppRules a = apps.get(p.packageName);
            for (String o : Backup.REFUSABLE) if (ops.containsKey(o) && ops.get(o).ignored()) a.refused.add(o);
            for (AppAccessDetailActivity.Permission x : AppAccessDetailActivity.permissions(m, p))
                if (x.granted && ops.containsKey(x.op) && ops.get(x.op).ignored()) a.empty.add(x.name + " " + x.op);
        }
        return apps;
    }

    private static boolean isSystem(ApplicationInfo i) { return (i.flags & ApplicationInfo.FLAG_SYSTEM) != 0; }

    private static String certificate(PackageInfo p) {
        Signature[] s = p.signingInfo == null ? null : p.signingInfo.getApkContentsSigners();
        if (s == null || s.length == 0) return "none";
        try { return hex(MessageDigest.getInstance("SHA-256").digest(s[0].toByteArray())); }
        catch (java.security.GeneralSecurityException e) { throw new IllegalStateException(e); }
    }

    private static String hex(byte[] b) {
        StringBuilder s = new StringBuilder();
        for (byte x : b) s.append(String.format("%02x", x));
        return s.toString();
    }

    private static boolean sameApp(PackageManager m, String pkg, ApplicationInfo i, String certificate) {
        // The ROM's own apps can only be replaced by an app with the same key.
        if (isSystem(i)) return true;
        if (!certificate.matches("[0-9a-f]{64}")) return false;
        byte[] b = new byte[32];
        for (int k = 0; k < 32; k++) b[k] = (byte) Integer.parseInt(certificate.substring(2 * k, 2 * k + 2), 16);
        return m.hasSigningCertificate(pkg, b, PackageManager.CERT_INPUT_SHA256);
    }

    private static boolean on(Map<String, Object> s, String key) { return Boolean.TRUE.equals(s.get(key)); }

    /**
     * Adds protection and never takes it away: a guard, lock, scan or block that is on now stays on.
     * Null without shell access; then nothing was changed. Call from a background thread.
     */
    static Result write(Context c, Map<String, Object> s, boolean secureLock) {
        PackageManager m = c.getPackageManager();
        boolean guard = on(s, "guard/on");
        // Before anything is changed: who has each access now keeps it.
        Map<Guard, Set<String>> holders = guard ? GuardActivity.holders(c) : Map.of();
        if (Shell.access() == Shell.NONE || holders == null) return null;
        Result r = new Result();
        Map<Guard, Set<String>> lists = new EnumMap<>(Guard.class);
        // A guard that is on keeps its own lists, also empty ones: an old backup must not allow what the user took back.
        boolean keep = WatcherClient.guard(c);
        if (guard) for (Guard g : Guard.values()) lists.put(g, new HashSet<>(keep ? WatcherClient.allowed(c, g) : holders.getOrDefault(g, Set.of())));
        Set<String> locked = new HashSet<>();
        Map<String, Integer> battery = new HashMap<>();
        List<String> commands = new ArrayList<>();
        for (Map.Entry<String, Object> e : s.entrySet()) {
            if (!e.getKey().startsWith(Backup.APP)) continue;
            String pkg = e.getKey().substring(Backup.APP.length());
            Backup.AppRules a = Backup.AppRules.decode((Set<?>) e.getValue());
            PackageInfo p;
            try { p = m.getPackageInfo(pkg, PackageManager.GET_PERMISSIONS); }
            catch (PackageManager.NameNotFoundException x) { if (!a.certificate.isEmpty()) r.missing.add(pkg); continue; }
            if (p.applicationInfo == null) continue;
            if (!sameApp(m, pkg, p.applicationInfo, a.certificate)) { r.changed.add(p.applicationInfo.loadLabel(m).toString()); continue; }
            r.apps++;
            boolean more = false;
            if (guard) for (String g : a.guards) if (!lists.get(Guard.valueOf(g)).contains(pkg)) {
                if (keep) more = true; else lists.get(Guard.valueOf(g)).add(pkg);
            }
            if (more) r.refused.add(p.applicationInfo.loadLabel(m).toString());
            if (a.locked) locked.add(pkg);
            if (a.battery != 0) battery.put(pkg, a.battery);
            if (a.offline && p.applicationInfo.uid >= android.os.Process.FIRST_APPLICATION_UID && !Shell.setInternet(p.applicationInfo.uid, false)) r.failed = true;
            for (String o : a.refused) commands.add(AppAccess.specialCommand(pkg, o, false));
            for (AppAccessDetailActivity.Permission x : AppAccessDetailActivity.permissions(m, p))
                // This command also grants the permission, so only for one the app has already.
                if (x.granted && a.empty.contains(x.name + " " + x.op)) commands.add(AppAccess.permissionCommand(pkg, x.name, x.op, AppAccess.EMPTY, false));
        }
        for (SystemPart p : SystemPart.values()) if (s.containsKey("part/" + p) && p.installed(m)) {
            // The phone may not have another browser or SMS app yet; Vince looks again at the next start.
            if (!on(s, "part/" + p) && p.needed(c)) continue;
            if (on(s, "part/" + p) != p.isOn(m)) commands.add(p.command(m, on(s, "part/" + p)));
            p.decided(c);
        }
        String features = Shell.runNow(HiddenFeature.readAll());
        for (HiddenFeature f : HiddenFeature.values()) if (s.containsKey("feature/" + f) && f.setting != null) commands.add(f.restoreCommand(features, on(s, "feature/" + f)));
        boolean[] quick = QuickSetting.parse(Shell.runNow(QuickSetting.readAll()));
        if (quick == null) r.failed = true;
        else for (QuickSetting q : QuickSetting.values()) if (s.containsKey("quick/" + q)) commands.add(q.restoreCommand(quick[q.ordinal()], on(s, "quick/" + q)));
        for (SecurityRules.Toggle t : SecurityRules.Toggle.values()) if (on(s, "secure/" + t)) commands.add(t.writeCommand(true));
        for (String part : Backup.parts(commands)) {
            String output = Shell.runNow(part + "echo @done");
            if (output == null || !output.contains("@done")) r.failed = true;
        }
        if (!BatteryGuard.applyAll(c, battery)) r.failed = true;

        for (CallRules.Rule k : CallRules.Rule.values()) {
            if (s.containsKey("rule/" + k)) CallStore.setOn(c, k, on(s, "rule/" + k));
            if (s.containsKey("reject/" + k)) CallStore.action(c, k, on(s, "reject/" + k) ? CallRules.Action.REJECT : CallRules.Action.SILENCE);
        }
        for (String list : new String[]{"calls/blocked", "calls/allowed"})
            if (s.get(list) != null) for (Object n : (Set<?>) s.get(list)) CallStore.add(c, (String) n, list.equals("calls/allowed"));
        if (s.get("lookup/site") != null) Reputation.prefs(c).edit().putString("site", (String) s.get("lookup/site")).apply();
        if (s.containsKey("lookup/automatic")) CallerLookup.setAutomatic(c, on(s, "lookup/automatic"));
        SharedPreferences.Editor charge = c.getSharedPreferences("charge", Context.MODE_PRIVATE).edit();
        for (String k : new String[]{"target", "heat"}) if (s.get("charge/" + k) != null) charge.putInt(k, ((Long) s.get("charge/" + k)).intValue());
        charge.apply();
        SharedPreferences.Editor settings = c.getSharedPreferences("settings", Context.MODE_PRIVATE).edit();
        if (s.get("power/mode") != null) settings.putString("power", PowerMode.valueOf((String) s.get("power/mode")).code);
        if (s.get("power/vibration") != null) settings.putString("vibration", Vibration.valueOf((String) s.get("power/vibration")).code);
        settings.apply();
        for (String k : new String[]{SecurityJob.WIFI, SecurityJob.BLUETOOTH}) if (s.containsKey("radio/" + k)) SecurityJob.set(c, k, on(s, "radio/" + k));
        if (s.get("scan/days") != null && s.get("scan/minute") != null)
            AntivirusJob.plan(c, ((Long) s.get("scan/days")).intValue(), ((Long) s.get("scan/minute")).intValue());
        if (on(s, "scan/automatic")) MalwareScan.setAutomatic(c, true);

        // Without a screen lock nobody could open the locked apps.
        r.lockSkipped = on(s, "lock/on") && !secureLock && !WatcherClient.lock(c);
        WatcherClient.restore(c, on(s, "swipe/on"), on(s, "lock/on") && secureLock, locked, (Long) s.get("lock/relock"), guard ? lists : null);
        return r;
    }

    static String names(List<String> l) { return l.stream().limit(8).collect(Collectors.joining(", ")) + (l.size() > 8 ? " …" : ""); }
}

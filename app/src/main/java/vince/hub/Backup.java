package vince.hub;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import javax.crypto.AEADBadTagException;
import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * The backup file without Android: a flat list of settings, encrypted with the user's password.
 * Header: "VINCEBK1", rounds (4 bytes), salt (16), nonce (12). Then AES-256-GCM, which also covers the header.
 */
final class Backup {
    static final int MIN_PASSWORD = 8, MAX_SIZE = 1 << 20;
    static final String APP = "app/";

    private static final byte[] MAGIC = "VINCEBK1".getBytes(StandardCharsets.US_ASCII);
    private static final int SALT = 16, NONCE = 12, HEADER = 8 + 4 + SALT + NONCE;
    private static final int ROUNDS = 600_000, MIN_ROUNDS = 100_000, MAX_ROUNDS = 3_000_000;

    private Backup() {}

    /** The password is wrong or the file was changed; the two look the same. */
    static final class WrongPassword extends IOException { }

    static byte[] encrypt(Map<String, Object> settings, char[] password) throws IOException {
        byte[] random = new byte[SALT + NONCE];
        new SecureRandom().nextBytes(random);
        byte[] header = ByteBuffer.allocate(HEADER).put(MAGIC).putInt(ROUNDS).put(random).array();
        try {
            byte[] secret = cipher(Cipher.ENCRYPT_MODE, header, password).doFinal(encode(settings));
            return ByteBuffer.allocate(HEADER + secret.length).put(header).put(secret).array();
        } catch (GeneralSecurityException e) { throw new IOException(e); }
    }

    static Map<String, Object> decrypt(byte[] file, char[] password) throws IOException {
        if (!isBackup(file)) throw new IOException("not a backup");
        try {
            return decode(cipher(Cipher.DECRYPT_MODE, Arrays.copyOf(file, HEADER), password).doFinal(file, HEADER, file.length - HEADER));
        } catch (AEADBadTagException e) { throw new WrongPassword(); }
        catch (GeneralSecurityException e) { throw new IOException(e); }
    }

    static boolean isBackup(byte[] file) {
        if (file.length <= HEADER || file.length > MAX_SIZE || !Arrays.equals(Arrays.copyOf(file, MAGIC.length), MAGIC)) return false;
        int rounds = ByteBuffer.wrap(file).getInt(MAGIC.length);
        return rounds >= MIN_ROUNDS && rounds <= MAX_ROUNDS;
    }

    private static Cipher cipher(int mode, byte[] header, char[] password) throws GeneralSecurityException {
        ByteBuffer b = ByteBuffer.wrap(header);
        byte[] salt = Arrays.copyOfRange(header, 12, 12 + SALT), nonce = Arrays.copyOfRange(header, 12 + SALT, HEADER);
        PBEKeySpec spec = new PBEKeySpec(password, salt, b.getInt(MAGIC.length), 256);
        byte[] key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        spec.clearPassword();
        SecretKeySpec secret = new SecretKeySpec(key, "AES");
        Arrays.fill(key, (byte) 0);
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(mode, secret, new GCMParameterSpec(128, nonce));
        c.updateAAD(header);
        return c;
    }

    static byte[] encode(Map<String, Object> settings) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(bytes);
        out.writeInt(settings.size());
        for (Map.Entry<String, Object> e : settings.entrySet()) {
            Object v = e.getValue();
            out.writeUTF(e.getKey());
            if (v instanceof Boolean) { out.writeByte('b'); out.writeBoolean((Boolean) v); }
            else if (v instanceof Long) { out.writeByte('l'); out.writeLong((Long) v); }
            else if (v instanceof String) { out.writeByte('s'); out.writeUTF((String) v); }
            else if (v instanceof Set) {
                out.writeByte('S');
                out.writeInt(((Set<?>) v).size());
                for (Object s : (Set<?>) v) out.writeUTF((String) s);
            } else throw new IOException("type of " + e.getKey());
        }
        return bytes.toByteArray();
    }

    /** Leaves out what this version does not know or would not write itself. */
    static Map<String, Object> decode(byte[] b) throws IOException {
        Map<String, Object> m = new TreeMap<>();
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(b));
        try {
            for (int n = in.readInt(); n > 0; n--) {
                String key = in.readUTF();
                Object v;
                switch (in.readByte()) {
                    case 'b': v = in.readBoolean(); break;
                    case 'l': v = in.readLong(); break;
                    case 's': v = in.readUTF(); break;
                    case 'S': {
                        Set<String> s = new TreeSet<>();
                        for (int k = in.readInt(); k > 0; k--) s.add(in.readUTF());
                        v = s;
                        break;
                    }
                    default: throw new IOException("type");
                }
                if (accepts(key, v)) m.put(key, v);
            }
        } catch (RuntimeException e) { throw new IOException(e); }
        return m;
    }

    static boolean accepts(String key, Object v) {
        if (key.startsWith(APP)) return v instanceof Set && BatteryRules.valid(key.substring(APP.length()));
        String name = key.substring(key.indexOf('/') + 1);
        switch (key) {
            case "calls/blocked": case "calls/allowed":
                return v instanceof Set && ((Set<?>) v).stream().allMatch(s -> ((String) s).matches("\\+?[0-9]{1,20}\\*?"));
            case "lookup/site": return v instanceof String && v.equals(ComplaintLookup.site((String) v));
            case "power/mode": return v instanceof String && isOneOf(PowerMode.values(), (String) v);
            case "power/vibration": return v instanceof String && isOneOf(Vibration.values(), (String) v);
            case "scan/days": return within(v, 1, 30);
            case "scan/minute": return within(v, 0, 24 * 60 - 1);
            case "charge/target": return within(v, 60, 100);
            case "charge/heat": return within(v, 38, 55);
            case "lock/relock": return within(v, 0, 300_000);
            case "lookup/automatic": case "scan/automatic": case "swipe/on": case "lock/on": case "guard/on":
            case "radio/" + SecurityJob.WIFI: case "radio/" + SecurityJob.BLUETOOTH: return v instanceof Boolean;
            default:
        }
        if (!(v instanceof Boolean)) return false;
        switch (key.substring(0, key.length() - name.length())) {
            case "rule/": case "reject/": return isOneOf(CallRules.Rule.values(), name);
            case "part/": return isOneOf(SystemPart.values(), name);
            case "feature/": return isOneOf(HiddenFeature.values(), name);
            case "quick/": return name.equals(QuickSetting.FAST_ANIMATIONS.name()) || name.equals(QuickSetting.AD_BLOCKING_DNS.name());
            // A blocked camera or microphone would surprise later, so those two are not kept.
            case "secure/": return name.equals("USB") || name.equals("LOCK_SCREEN") || name.equals("ADB_EXPIRY");
            default: return false;
        }
    }

    private static boolean within(Object v, long min, long max) { return v instanceof Long && (Long) v >= min && (Long) v <= max; }

    private static boolean isOneOf(Enum<?>[] all, String name) {
        for (Enum<?> e : all) if (e.name().equals(name)) return true;
        return false;
    }

    /**
     * What a backup keeps about one app. Only limits, and the lists of the guard and the app lock: a backup never gives an app
     * a permission.
     */
    static final class AppRules {
        /** SHA-256 of the signing certificate; empty for a part of the ROM, whose key changes with the ROM. */
        String certificate = "";
        int battery;
        boolean offline, locked;
        final Set<String> guards = new TreeSet<>();
        /** App ops that are refused, and permissions that give empty data as "permission OP". */
        final Set<String> refused = new TreeSet<>(), empty = new TreeSet<>();

        /**
         * Adds the app to the lists of the guard it was on. closed: the guard is on and keeps its own lists, so nothing is added.
         * True if the app lost a place that way.
         */
        boolean join(String pkg, Map<Guard, Set<String>> lists, boolean closed) {
            boolean lost = false;
            for (String g : guards) {
                Set<String> list = lists.get(Guard.valueOf(g));
                if (closed) lost |= !list.contains(pkg); else list.add(pkg);
            }
            return lost;
        }

        /** Whether to give empty data for a permission. That command also grants it, so only for one the app has already. */
        boolean empties(String permission, String op, boolean granted) { return granted && empty.contains(permission + " " + op); }

        boolean isEmpty() { return battery == 0 && !offline && !locked && guards.isEmpty() && refused.isEmpty() && empty.isEmpty(); }

        Set<String> encode() {
            Set<String> s = new TreeSet<>();
            s.add("certificate " + certificate);
            if (battery != 0) s.add("battery " + battery);
            if (offline) s.add("offline");
            if (locked) s.add("locked");
            for (String g : guards) s.add("guard " + g);
            for (String o : refused) s.add("refused " + o);
            for (String p : empty) s.add("empty " + p);
            return s;
        }

        static AppRules decode(Set<?> s) {
            AppRules a = new AppRules();
            for (Object o : s) {
                String[] p = ((String) o).split(" ", 2);
                String v = p.length == 2 ? p[1] : "";
                switch (p[0]) {
                    case "certificate": a.certificate = v; break;
                    case "battery": a.battery = v.equals("2") ? BatteryRules.STRICT : BatteryRules.SAVE; break;
                    case "offline": a.offline = true; break;
                    case "locked": a.locked = true; break;
                    case "guard": if (isOneOf(Guard.values(), v)) a.guards.add(v); break;
                    // These two become part of a command.
                    case "refused": if (REFUSABLE.contains(v)) a.refused.add(v); break;
                    case "empty": if (v.matches("android\\.permission\\.[A-Z_]{1,60} [A-Z_]{1,60}")) a.empty.add(v); break;
                    default:
                }
            }
            return a;
        }
    }

    /** What the user sees before a restore. */
    static final class Summary {
        final boolean guard, lock, scan;
        final int apps, blocked;
        int offline, locked;

        Summary(Map<String, Object> s) {
            guard = Boolean.TRUE.equals(s.get("guard/on"));
            lock = Boolean.TRUE.equals(s.get("lock/on"));
            scan = Boolean.TRUE.equals(s.get("scan/automatic"));
            Object numbers = s.get("calls/blocked");
            blocked = numbers == null ? 0 : ((Set<?>) numbers).size();
            int n = 0;
            for (Map.Entry<String, Object> e : s.entrySet()) if (e.getKey().startsWith(APP)) {
                AppRules a = AppRules.decode((Set<?>) e.getValue());
                n++;
                if (a.offline) offline++;
                if (a.locked) locked++;
            }
            apps = n;
        }
    }

    /** Joins commands for the shell. All in one could be longer than Linux allows (128 KB) or take more than the minute it gets. */
    static List<String> parts(List<String> commands) {
        List<String> l = new ArrayList<>();
        StringBuilder s = new StringBuilder();
        for (String x : commands) {
            if (s.length() > 0 && s.length() + x.length() > 8000) { l.add(s.toString()); s.setLength(0); }
            s.append(x);
        }
        if (s.length() > 0) l.add(s.toString());
        return l;
    }

    /** On for every app unless refused; the others are off until the user allows them. */
    static final Set<String> REFUSABLE = Set.of("READ_CLIPBOARD", "WAKE_LOCK");
}

package vince.hub;

import java.security.GeneralSecurityException;
import java.security.PublicKey;
import java.security.Signature;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Compares the system files with the signed list in the ROM, without Android. rom/filelist.sh makes the list. */
final class FileCheck {
    static final String LIST = "/product/etc/vince/system.sum", SIGNATURE = "/product/etc/vince/system.sig";

    /**
     * One sorted line for every file the shell user can read, every link and every program that runs with other rights. Files
     * that are closed to it are listed by name, so a new one cannot hide.
     * In /vendor and /odm most programs are closed to the shell user, but not the settings, overlays and most libraries.
     * rom/filelist.sh reads this text too. One process only: several would mix their lines.
     */
    static final String READ = """
{
find /system /system_ext /product /vendor /odm -xdev -type f ! -path "/product/etc/vince/system.sum" ! -path "/product/etc/vince/system.sig" -print0 2>/dev/null | xargs -0 sha256sum 2>/dev/null
find /system /system_ext /product /vendor /odm -xdev -type l -printf "link  %p -> %l\\n" 2>/dev/null
find /system /system_ext /product /vendor /odm -xdev -type f -perm /6000 -printf "setuid  %p\\n" 2>/dev/null
find /system /system_ext /product /vendor /odm -xdev -type f ! -readable 2>/dev/null | sed "s/^/closed  /"
find /system /system_ext /product /vendor /odm -xdev 2>&1 >/dev/null | grep "Permission denied$" | sed "s/^find: '*//; s/'*: Permission denied$//; s/^/closed  /"
} | LC_ALL=C sort
""";

    /** More differences than this are not printed. */
    static final int MOST = 400;
    private static final Pattern END = Pattern.compile("(?s).*@end (\\d+) (\\d+)\\s*");
    private static final Pattern LINE = Pattern.compile("(\t?)([0-9a-f]{64}|link|setuid|closed)  (/.+)");

    private FileCheck() {}

    enum Kind { CHANGED, MISSING, ADDED }

    /** Prints only the differences, then how many lines of the list were found on the phone and how many were not. */
    static String command() {
        return READ.stripTrailing() + " | LC_ALL=C comm " + LIST + " - | awk '/^\t\t/ { same++; next } /^[^\t]/ { gone++ } shown++ < " + MOST
                + " { print } END { print \"@end\", same + 0, gone + 0 }'";
    }

    static boolean signed(byte[] list, byte[] signature, PublicKey key) {
        try {
            Signature s = Signature.getInstance("SHA256withRSA");
            s.initVerify(key);
            s.update(list);
            return s.verify(signature);
        } catch (GeneralSecurityException e) { return false; }
    }

    /**
     * Path to what happened to it. lines: length of the list. Null unless every line of it was accounted for, so a command
     * that did not work never looks like a phone without changes.
     */
    static Map<String, Kind> parse(String output, int lines) {
        Matcher end = END.matcher(output == null ? "" : output);
        if (lines == 0 || !end.matches() || Long.parseLong(end.group(1)) + Long.parseLong(end.group(2)) != lines) return null;
        Map<String, Kind> m = new TreeMap<>();
        for (String s : output.split("\n")) {
            if (s.isEmpty() || s.startsWith("@end")) continue;
            Matcher l = LINE.matcher(s);
            if (!l.matches()) {
                // Never dropped: a line nobody understands is a difference too. SystemFiles counts what begins with a slash.
                m.put(s.contains("/") ? s.substring(s.indexOf('/')) : "/? " + s.strip(), s.startsWith("\t") ? Kind.ADDED : Kind.MISSING);
                continue;
            }
            String path = l.group(3);
            if (l.group(2).equals("link")) path = path.split(" -> ")[0];
            // Comes last: a known file with a new right has changed, a new one is already in the map.
            if (l.group(2).equals("setuid")) { m.putIfAbsent(path, Kind.CHANGED); continue; }
            Kind k = l.group(1).isEmpty() ? Kind.MISSING : Kind.ADDED;
            m.merge(path, k, (a, b) -> a == b ? a : Kind.CHANGED);
        }
        return m;
    }

    /** Files that are new and nothing else: no special rights, readable, not a link. None if lines may be missing from the output. */
    static Set<String> plain(String output) {
        Set<String> plain = new TreeSet<>(), not = new TreeSet<>();
        int shown = 0;
        for (String s : output.split("\n")) {
            Matcher l = LINE.matcher(s);
            if (!s.isEmpty() && !s.startsWith("@end")) shown++;
            if (!l.matches()) continue;
            (l.group(1).isEmpty() || l.group(2).length() != 64 ? not : plain).add(l.group(3).split(" -> ")[0]);
        }
        plain.removeAll(not);
        return shown < MOST ? plain : Set.of();
    }

    static List<String> paths(Map<String, Kind> m, Kind k) {
        List<String> l = new ArrayList<>();
        m.forEach((p, x) -> { if (x == k) l.add(p); });
        return l;
    }
}

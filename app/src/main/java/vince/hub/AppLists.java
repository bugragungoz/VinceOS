package vince.hub;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Collection;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.BooleanSupplier;

/**
 * Package names, signing certificates and APK hashes of known spyware and banking trojans. A rebuilt app has a new hash but
 * often keeps its name or certificate. From Echap (stalkerware-indicators) and android-sigma-rules, both CC BY 4.0. They are
 * protected by HTTPS only, so a match is a warning and nothing is removed without asking. Call from a background thread.
 */
final class AppLists {
    /** Where a value belongs that has no section of its own. */
    enum Kind { PACKAGE, CERTIFICATE, APK }

    private record Source(String name, String url, Kind kind, int least) {}

    private static final String SIGMA = "https://raw.githubusercontent.com/android-sigma-rules/rules/main/ioc-data/";
    private static final Source[] SOURCES = {
            new Source("stalkerware.yaml", "https://raw.githubusercontent.com/AssoEchap/stalkerware-indicators/master/ioc.yaml", Kind.PACKAGE, 500),
            new Source("packages.yml", SIGMA + "package-names.yml", Kind.PACKAGE, 80),
            new Source("certificates.yml", SIGMA + "cert-hashes.yml", Kind.CERTIFICATE, 10),
            new Source("apks.yml", SIGMA + "malware-hashes.yml", Kind.APK, 600)};
    private static final int MAX_BYTES = 8 << 20;

    private final Path dir;

    AppLists(Path dir) { this.dir = dir; }

    /** Fetches every list; one that cannot be fetched or looks cut off keeps its old copy. */
    void update(BooleanSupplier stop) throws IOException {
        Files.createDirectories(dir);
        IOException first = null;
        for (Source s : SOURCES)
            try (InputStream in = MalwareLists.open(s.url, stop)) { store(s, in.readNBytes(MAX_BYTES)); }
            catch (IOException e) { if (first == null) first = e; else first.addSuppressed(e); }
        if (first != null) throw first;
    }

    private void store(Source s, byte[] list) throws IOException {
        Table t = new Table();
        t.read(new String(list, StandardCharsets.UTF_8), s.kind);
        if (t.size() < s.least) throw new IOException(s.name + ": only " + t.size() + " entries");
        Path part = dir.resolve(s.name + ".part");
        Files.write(part, list);
        Files.move(part, dir.resolve(s.name), StandardCopyOption.REPLACE_EXISTING);
    }

    boolean missing() {
        for (Source s : SOURCES) if (!Files.exists(dir.resolve(s.name))) return true;
        return false;
    }

    /** What is on the phone; empty if nothing was fetched yet. */
    Table table() throws IOException {
        Table t = new Table();
        for (Source s : SOURCES) {
            Path f = dir.resolve(s.name);
            if (Files.exists(f)) t.read(new String(Files.readAllBytes(f), StandardCharsets.UTF_8), s.kind);
        }
        return t;
    }

    static final class Table {
        /** Value to family. */
        private final Map<String, String> packages = new HashMap<>(), certificates = new HashMap<>(), apks = new HashMap<>();

        int size() { return packages.size() + certificates.size() + apks.size(); }

        /** Family of a known bad app, or null. Names are easy to copy, so they do not count for apps of the ROM. */
        String app(String pkg, boolean ofRom, Collection<String> certificateHashes) {
            for (String h : certificateHashes) if (certificates.containsKey(h)) return certificates.get(h);
            return ofRom ? null : packages.get(pkg);
        }

        String file(String sha256) { return apks.get(sha256); }

        /** The part of YAML that these lists use: "- name:" with lists below it, or "- indicator:" with a "family:". */
        void read(String yaml, Kind kind) {
            String family = "", indicator = null;
            Kind section = null;
            for (String line : yaml.split("\n")) {
                int comment = line.startsWith("#") ? 0 : line.indexOf(" #");
                String s = (comment < 0 ? line : line.substring(0, comment)).trim();
                boolean item = s.startsWith("- ");
                if (item) s = s.substring(2).trim();
                // A certificate may be written with colons of its own.
                int colon = item && plain(s).matches("[0-9A-Fa-f]{2}(:[0-9A-Fa-f]{2})+") ? -1 : s.indexOf(':');
                String name = colon < 0 ? "" : s.substring(0, colon), value = plain(s.substring(colon + 1));
                if (colon < 0) {
                    if (item && section != null) add(section, value, family);
                } else if (name.equals("indicator")) {
                    add(kind, indicator = value, "");
                    section = null;
                } else if (name.equals("family") && indicator != null) {
                    add(kind, indicator, value);
                    indicator = null;
                } else {
                    if (item && name.equals("name")) family = value;
                    section = name.equals("packages") ? Kind.PACKAGE : name.equals("certificates") ? Kind.CERTIFICATE : null;
                }
            }
        }

        private void add(Kind k, String value, String family) {
            if (k == Kind.PACKAGE) { if (value.matches("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+")) packages.put(value, family); return; }
            String hex = value.toLowerCase(Locale.ROOT).replace(":", "");
            if (hex.matches("[0-9a-f]{64}") || k == Kind.CERTIFICATE && hex.matches("[0-9a-f]{40}")) (k == Kind.APK ? apks : certificates).put(hex, family);
        }

        private static String plain(String s) {
            s = s.trim();
            return s.length() > 1 && (s.startsWith("\"") && s.endsWith("\"") || s.startsWith("'") && s.endsWith("'")) ? s.substring(1, s.length() - 1) : s;
        }
    }
}

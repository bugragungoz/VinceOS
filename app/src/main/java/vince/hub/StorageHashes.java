package vince.hub;

import java.io.DataOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Walks the phone's shared storage with shell access and sends path and hashes of each file. Ends with an empty path. */
final class StorageHashes {
    private static final long MAX_BYTES = 500L << 20;
    /** Android only plays or shows these; hashing them would take most of the time. */
    private static final Set<String> MEDIA = Set.of("jpg", "jpeg", "png", "gif", "webp", "heic", "heif", "dng", "mp4", "mkv", "mov", "avi", "webm",
            "3gp", "ts", "mp3", "m4a", "aac", "ogg", "opus", "flac", "wav", "amr");

    private StorageHashes() {}

    static boolean skipped(String name, long size) {
        int dot = name.lastIndexOf('.');
        return size == 0 || size > MAX_BYTES || dot >= 0 && MEDIA.contains(name.substring(dot + 1).toLowerCase(Locale.ROOT));
    }

    /** Always in the same order. After is the last file of a scan that was cut off: only what follows it is sent. Null for everything. */
    static void send(List<Path> roots, String after, DataOutputStream out) throws IOException {
        Path last = after == null ? null : new File(after).toPath();
        int first = 0;
        for (int i = 0; last != null && i < roots.size(); i++) if (last.startsWith(roots.get(i))) first = i;
        // Without this an unreadable phone would count as one without files. A card may be gone.
        if (roots.get(0).toFile().listFiles() == null) throw new IOException("cannot read " + roots.get(0));
        for (int i = first; i < roots.size(); i++) {
            Path root = roots.get(i);
            walk(root, last != null && last.startsWith(root) ? root.relativize(last) : null, out);
        }
        out.writeUTF("");
        out.flush();
    }

    /** Skips what comes before the path after inside dir, and that path itself. */
    private static void walk(Path dir, Path after, DataOutputStream out) throws IOException {
        File[] all = dir.toFile().listFiles();
        if (all == null) return; // removed meanwhile or not readable
        Arrays.sort(all, Comparator.comparing(File::getName));
        for (File e : all) {
            int order = after == null ? 1 : e.getName().compareTo(after.getName(0).toString());
            if (order < 0) continue;
            Path f;
            try { f = e.toPath(); }
            catch (InvalidPathException x) { continue; } // Android's file system takes names that Java cannot open
            BasicFileAttributes a;
            try { a = Files.readAttributes(f, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS); }
            catch (IOException x) { continue; }
            if (a.isDirectory()) walk(f, order == 0 && after.getNameCount() > 1 ? after.subpath(1, after.getNameCount()) : null, out);
            else if (order > 0 && a.isRegularFile() && !skipped(e.getName(), a.size())) send(f, out);
        }
    }

    private static void send(Path f, DataOutputStream out) throws IOException {
        FileHash h;
        try (InputStream in = Files.newInputStream(f)) { h = FileHash.of(in, MAX_BYTES); }
        catch (IOException e) { return; }
        out.writeUTF(f.toString());
        out.writeUTF(h.md5);
        out.writeUTF(h.sha1);
        out.writeUTF(h.sha256);
    }
}

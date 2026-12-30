package vince.hub;

import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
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
        return size == 0 || size > MAX_BYTES || MEDIA.contains(name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT));
    }

    static void send(Path[] roots, DataOutputStream out) throws IOException {
        for (Path root : roots) Files.walkFileTree(root, new SimpleFileVisitor<>() {
            @Override public FileVisitResult visitFile(Path f, BasicFileAttributes a) throws IOException {
                if (!a.isRegularFile() || skipped(f.getFileName().toString(), a.size())) return FileVisitResult.CONTINUE;
                FileHash h;
                try (InputStream in = Files.newInputStream(f)) { h = FileHash.of(in); }
                catch (IOException e) { return FileVisitResult.CONTINUE; } // removed meanwhile or not readable
                out.writeUTF(f.toString());
                out.writeUTF(h.md5);
                out.writeUTF(h.sha1);
                out.writeUTF(h.sha256);
                return FileVisitResult.CONTINUE;
            }
            @Override public FileVisitResult visitFileFailed(Path f, IOException e) { return FileVisitResult.CONTINUE; }
            @Override public FileVisitResult postVisitDirectory(Path d, IOException e) { return FileVisitResult.CONTINUE; }
        });
        out.writeUTF("");
        out.flush();
    }
}

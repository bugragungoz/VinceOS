package vince.hub;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** A scan that was cut off must go on without leaving a file out. */
public class StorageHashesTest {
    @Rule public TemporaryFolder folder = new TemporaryFolder();

    private static List<String> send(List<Path> roots, String after) throws IOException {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        StorageHashes.send(roots, after, new DataOutputStream(o));
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(o.toByteArray()));
        List<String> all = new ArrayList<>();
        for (String p; !(p = in.readUTF()).isEmpty(); all.add(p)) for (int i = 0; i < 3; i++) in.readUTF();
        return all;
    }

    private Path file(String name) throws IOException {
        Path p = folder.getRoot().toPath().resolve(name);
        Files.createDirectories(p.getParent());
        return Files.write(p, name.getBytes());
    }

    @Test public void goesOnAfterEveryFile() throws IOException {
        List<String> all = new ArrayList<>();
        // "a-b" sorts before "a.apk", and "a" with its contents before both.
        for (String s : new String[]{"0/a/b/c.apk", "0/a/z.txt", "0/a-b/x.apk", "0/a.apk", "0/z.apk", "card/a.apk"}) all.add(file(s).toString());
        file("0/a/photo.jpg");
        Files.createDirectories(folder.getRoot().toPath().resolve("0/empty"));
        List<Path> roots = List.of(folder.getRoot().toPath().resolve("0"), folder.getRoot().toPath().resolve("card"));
        assertEquals(all, send(roots, null));
        for (int i = 0; i < all.size(); i++) assertEquals(all.subList(i + 1, all.size()), send(roots, all.get(i)));
        // The last file, its folder or its card is gone.
        Files.delete(Path.of(all.get(1)));
        assertEquals(all.subList(2, 6), send(roots, all.get(1)));
        assertEquals(all.subList(2, 6), send(roots, folder.getRoot().toPath().resolve("0/a/zz/y.apk").toString()));
        all.remove(1);
        assertEquals(all, send(roots, "/storage/ABCD-1234/a.apk"));
        assertEquals(all, send(List.of(roots.get(0), folder.getRoot().toPath().resolve("none"), roots.get(1)), null));
    }

    /** A folder whose list holds what f makes of each file. */
    private static Path listing(File dir, java.util.function.UnaryOperator<File> f) {
        File d = new File(dir.getPath()) {
            @Override public File[] listFiles() { return java.util.Arrays.stream(super.listFiles()).map(f).toArray(File[]::new); }
        };
        return (Path) java.lang.reflect.Proxy.newProxyInstance(StorageHashesTest.class.getClassLoader(), new Class<?>[]{Path.class},
                (proxy, m, a) -> { if (m.getName().equals("toFile")) return d; throw new UnsupportedOperationException(m.getName()); });
    }

    /** Android's file system takes names that Java cannot turn back into a path. */
    @Test public void brokenNameDoesNotEndTheScan() throws IOException {
        file("a.apk");
        String last = file("b.apk").toString();
        assertEquals(List.of(last), send(List.of(listing(folder.getRoot(), f -> f.getName().equals("a.apk") ? new File(f.getParentFile(), "a\ud800.apk") : f)), null));
    }

    /** An app can make its file grow as soon as the scan opens it; without a limit the scan would never get past it. */
    @Test public void growingFileIsLeftOut() throws IOException {
        file("a.apk");
        assertEquals(List.of(), send(List.of(listing(folder.getRoot(), f -> new File(f.getPath()) {
            // Asked for after the size was read and before the file is opened.
            @Override public String getName() {
                try (java.io.RandomAccessFile r = new java.io.RandomAccessFile(this, "rw")) { r.setLength(600L << 20); }
                catch (IOException e) { throw new AssertionError(e); }
                return super.getName();
            }
        })), null));
    }

    @Test public void unreadableStorageIsNotAnEmptyOne() throws IOException {
        Path none = folder.getRoot().toPath().resolve("none");
        file("a.apk");
        org.junit.Assert.assertThrows(IOException.class, () -> send(List.of(none, folder.getRoot().toPath()), null));
    }

    @Test public void nameWithoutDotIsNoMedia() {
        assertFalse(StorageHashes.skipped("ts", 10));
        assertTrue(StorageHashes.skipped("a.TS", 10));
    }
}

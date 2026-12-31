package vince.folders;

import java.util.List;
import java.util.Map;
import java.util.Objects;

public class FolderIdTest {
    private static final Map<String, String> VOLUMES = Map.of("/storage/emulated/0", "primary", "/storage/1234-ABCD", "1234-ABCD");

    private static void is(String expected, String answer) { same(expected, FolderId.of(answer, VOLUMES)); }

    private static void wants(String expected, String... path) { same(expected, FolderId.wanted(List.of(path))); }

    private static void same(String expected, String got) {
        if (!Objects.equals(expected, got)) throw new AssertionError(got + " instead of " + expected);
    }

    public static void main(String[] a) {
        is("primary:Notes", "/file:///storage/emulated/0/Notes");
        is("primary:Notes", "/file:///storage/emulated/0/Notes/");
        is("primary:Belgeler/iş notları", "/file:///storage/emulated/0/Belgeler/i%C5%9F%20notlar%C4%B1");
        is("primary:a:b", "/file:///storage/emulated/0/a:b");
        is("primary:a?b#c", "/file:///storage/emulated/0/a%3Fb%23c");
        is(null, "/file:///storage/emulated/0/a?b");
        is(null, "/file:///storage/emulated/0/a#b");
        is("1234-ABCD:Music", "/file:///storage/1234-ABCD/Music");
        is("primary:", "/file:///storage/emulated/0");
        is(null, "/file:///storage/emulated/0/../../../data");
        is(null, "/file:///storage/emulated/0/x/%2E%2E/Download");
        is(null, "/file:///storage/emulated/0/x%2F..%2FDownload");
        is(null, "/file:///storage/emulated/0/./Download");
        is(null, "/file:///storage/emulated/0//Download");
        is(null, "/file:///storage/emulated/0/a%00b");
        is(null, "/file:///storage/emulated/01/Notes");
        is(null, "/file:///storage/emulated/10/Notes");
        is(null, "/file:///data/data/vince.hub");
        is(null, "/file:///");
        is(null, "/file://host/storage/emulated/0/Notes");
        is(null, "/smb://server/share");
        is(null, "/file:storage");
        is(null, "/not an address");
        is(null, "");
        is(null, null);

        wants("primary:Notes", "document", "primary:Notes");
        wants("primary:Notes", "tree", "primary:Notes");
        wants("primary:Notes/2026", "tree", "primary:Notes", "document", "primary:Notes/2026");
        // What StorageVolume.createOpenDocumentTreeIntent asks for.
        wants("1234-ABCD:", "root", "1234-ABCD");
        wants("primary:", "root", "primary");
        wants(null, "root");
        wants(null, "document");
        wants(null);
        same("primary:Notes", FolderId.parent("primary:Notes/a.txt"));
        same("primary:", FolderId.parent("primary:a.txt"));
        same(null, FolderId.parent("primary:"));
    }
}

package vince.folders;

import java.net.URI;
import java.util.List;
import java.util.Map;

/** Turns the answer of Material Files into the name Android's storage provider has for the folder. */
final class FolderId {
    private FolderId() { }

    /**
     * @param answer path of the answer's address: "/" and an encoded file address
     * @param volumes folder of every storage volume and its name for the provider
     * @return name of the folder, or null if it is not on the storage of the phone
     */
    static String of(String answer, Map<String, String> volumes) {
        if (answer == null || !answer.startsWith("/")) return null;
        String path;
        try {
            URI file = URI.create(answer.substring(1));
            if (!"file".equals(file.getScheme()) || file.getAuthority() != null || file.getPath() == null) return null;
            // A "?" or "#" that is not encoded would cut the path and name the folder above.
            if (file.getRawQuery() != null || file.getRawFragment() != null) return null;
            path = file.getPath();
        } catch (IllegalArgumentException e) { return null; }
        if (path.length() > 1 && path.endsWith("/")) path = path.substring(0, path.length() - 1);
        // The provider resolves "..", also to places outside the volume. Material Files never sends it.
        for (String part : path.substring(1).split("/", -1))
            if (part.isEmpty() || part.equals(".") || part.equals("..") || part.indexOf('\0') >= 0) return null;
        for (Map.Entry<String, String> v : volumes.entrySet()) {
            if (path.equals(v.getKey())) return v.getValue() + ":";
            if (path.startsWith(v.getKey() + "/")) return v.getValue() + ":" + path.substring(v.getKey().length() + 1);
        }
        return null;
    }

    /**
     * @param path parts of the address an app wants to begin at: a document, a folder it already has or a whole volume
     * @return name of that place for the provider, or null
     */
    static String wanted(List<String> path) {
        if (path.size() < 2) return null;
        if (path.get(0).equals("root")) return path.get(1) + ":";
        if (path.size() >= 4 && path.get(0).equals("tree") && path.get(2).equals("document")) return path.get(3);
        return path.get(0).equals("tree") || path.get(0).equals("document") ? path.get(1) : null;
    }

    /** The folder above, or null at the top of a volume. */
    static String parent(String id) {
        int top = id.indexOf(':') + 1;
        return id.length() == top ? null : id.substring(0, Math.max(top, id.lastIndexOf('/')));
    }
}

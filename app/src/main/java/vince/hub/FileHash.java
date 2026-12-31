package vince.hub;

import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/** The three hashes malware lists use, in lower case. */
final class FileHash {
    final String md5, sha1, sha256;

    FileHash(String md5, String sha1, String sha256) { this.md5 = md5; this.sha1 = sha1; this.sha256 = sha256; }

    static FileHash of(InputStream in) throws IOException { return of(in, Long.MAX_VALUE); }

    /** Fails if there are more than max bytes: an app can make a file grow while it is read. */
    static FileHash of(InputStream in, long max) throws IOException {
        try {
            MessageDigest a = MessageDigest.getInstance("MD5"), b = MessageDigest.getInstance("SHA-1"), c = MessageDigest.getInstance("SHA-256");
            byte[] t = new byte[131072];
            long size = 0;
            for (int n; (n = in.read(t)) > 0; ) {
                if ((size += n) > max) throw new IOException("too large");
                a.update(t, 0, n); b.update(t, 0, n); c.update(t, 0, n);
            }
            return new FileHash(hex(a.digest()), hex(b.digest()), hex(c.digest()));
        } catch (NoSuchAlgorithmException e) { throw new IOException(e); }
    }

    private static String hex(byte[] b) {
        StringBuilder s = new StringBuilder(2 * b.length);
        for (byte x : b) s.append(Character.forDigit(x >> 4 & 15, 16)).append(Character.forDigit(x & 15, 16));
        return s.toString();
    }
}

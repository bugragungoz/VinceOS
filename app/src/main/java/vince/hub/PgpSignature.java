package vince.hub;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;

/** A detached OpenPGP signature: version 4, binary file, Ed25519 with SHA-256 or SHA-512. Anything else is refused. */
final class PgpSignature {
    private final byte[] hashed, value;
    private final String digest;
    /** When it was made, in milliseconds. Covered by the signature. */
    final long created;

    PgpSignature(byte[] file) throws IOException {
        try {
            ByteBuffer b = ByteBuffer.wrap(file);
            int tag = b.get() & 255, length;
            if (tag == 0x88 || tag == 0xc2) length = b.get() & 255;
            else if (tag == 0x89) length = b.getShort() & 0xffff;
            else throw new IOException("not a signature");
            if (length != b.remaining() || length > (tag == 0xc2 ? 191 : 0xffff)) throw new IOException("signature length");
            int start = b.position(), version = b.get(), type = b.get(), algorithm = b.get(), hash = b.get();
            if (version != 4 || type != 0 || algorithm != 22 || hash != 8 && hash != 10) throw new IOException("signature type");
            digest = hash == 8 ? "SHA-256" : "SHA-512";
            int end = (b.getShort() & 0xffff) + b.position();
            long time = -1;
            while (b.position() < end) {
                int size = b.get() & 255;
                if (size == 0 || size > 191) throw new IOException("signature part");
                int next = b.position() + size;
                if ((b.get() & 127) == 2 && size == 5) time = (b.getInt() & 0xffffffffL) * 1000;
                b.position(next);
            }
            if (b.position() != end || time < 0) throw new IOException("signature parts");
            created = time;
            hashed = java.util.Arrays.copyOfRange(file, start, end);
            // Parts outside the signature say nothing reliable; then two bytes of the digest.
            b.position(end + 2 + (b.getShort(end) & 0xffff) + 2);
            value = new byte[64];
            for (int i = 0; i < 2; i++) {
                int size = ((b.getShort() & 0xffff) + 7) / 8;
                if (size > 32) throw new IOException("signature number");
                b.get(value, 32 * i + 32 - size, size);
            }
            if (b.hasRemaining()) throw new IOException("signature end");
        } catch (RuntimeException e) { throw new IOException("damaged signature", e); }
    }

    /** key: the 32 bytes of the Ed25519 public key. */
    boolean verifies(InputStream in, byte[] key) throws IOException, GeneralSecurityException {
        MessageDigest d = MessageDigest.getInstance(digest);
        byte[] b = new byte[65536];
        for (int n; (n = in.read(b)) > 0; ) d.update(b, 0, n);
        d.update(hashed);
        d.update(ByteBuffer.allocate(6).put((byte) 4).put((byte) 255).putInt(hashed.length).array());
        return Ed25519.verify(key, d.digest(), value);
    }
}

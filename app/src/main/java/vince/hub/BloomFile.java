package vince.hub;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

/**
 * Looks strings up in a Bloom filter file written by Guava (MURMUR128_MITZ_64). Only the few pages a lookup needs are read
 * from the file. A hit can be a false alarm, a miss is certain.
 */
final class BloomFile {
    private static final int HEADER = 6;

    private final ByteBuffer data;
    private final int hashes;
    private final long bits;

    BloomFile(Path file) throws IOException {
        try (FileChannel c = FileChannel.open(file)) { data = c.map(FileChannel.MapMode.READ_ONLY, 0, c.size()); }
        if (data.limit() < HEADER + 8 || data.get(0) != 1) throw new IOException("not a filter");
        hashes = data.get(1) & 255;
        long longs = data.getInt(2);
        if (hashes == 0 || longs <= 0 || longs * 8 != data.limit() - HEADER) throw new IOException("damaged filter");
        bits = longs * 64;
    }

    boolean contains(String s) {
        long[] h = murmur3(s.getBytes(StandardCharsets.US_ASCII));
        long at = h[0];
        for (int i = 0; i < hashes; i++, at += h[1]) {
            long bit = (at & Long.MAX_VALUE) % bits;
            // Each long is stored with its highest byte first.
            if ((data.get(HEADER + (int) (bit >>> 6) * 8 + 7 - (int) (bit >>> 3 & 7)) >> (bit & 7) & 1) == 0) return false;
        }
        return true;
    }

    /** MurmurHash3 x64 128 bit with seed 0. */
    static long[] murmur3(byte[] in) {
        final long c1 = 0x87c37b91114253d5L, c2 = 0x4cf5ad432745937fL;
        ByteBuffer b = ByteBuffer.wrap(in).order(ByteOrder.LITTLE_ENDIAN);
        long h1 = 0, h2 = 0;
        while (b.remaining() >= 16) {
            h1 ^= Long.rotateLeft(b.getLong() * c1, 31) * c2;
            h1 = (Long.rotateLeft(h1, 27) + h2) * 5 + 0x52dce729;
            h2 ^= Long.rotateLeft(b.getLong() * c2, 33) * c1;
            h2 = (Long.rotateLeft(h2, 31) + h1) * 5 + 0x38495ab5;
        }
        long k1 = 0, k2 = 0;
        for (int i = 0; b.hasRemaining(); i++) {
            long v = b.get() & 255L;
            if (i < 8) k1 |= v << 8 * i; else k2 |= v << 8 * (i - 8);
        }
        h1 ^= Long.rotateLeft(k1 * c1, 31) * c2;
        h2 ^= Long.rotateLeft(k2 * c2, 33) * c1;
        h1 ^= in.length;
        h2 ^= in.length;
        h1 += h2;
        h2 += h1;
        h1 = mix(h1);
        h2 = mix(h2);
        h1 += h2;
        return new long[]{h1, h2 + h1};
    }

    private static long mix(long k) {
        k = (k ^ k >>> 33) * 0xff51afd7ed558ccdL;
        k = (k ^ k >>> 33) * 0xc4ceb9fe1a85ec53L;
        return k ^ k >>> 33;
    }
}

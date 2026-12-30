package vince.hub;

import java.math.BigInteger;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Arrays;

/** Checks Ed25519 signatures (RFC 8032); Android offers this only for keys in its own key store. Public data only, so timing does not matter. */
final class Ed25519 {
    private static final BigInteger P = BigInteger.ONE.shiftLeft(255).subtract(BigInteger.valueOf(19)),
            ORDER = BigInteger.ONE.shiftLeft(252).add(new BigInteger("27742317777372353535851937790883648493")),
            D = BigInteger.valueOf(-121665).multiply(BigInteger.valueOf(121666).modInverse(P)).mod(P),
            ROOT = BigInteger.TWO.modPow(P.shiftRight(2), P); // square root of -1
    private static final BigInteger[] BASE = point(bytes32(BigInteger.valueOf(4).multiply(BigInteger.valueOf(5).modInverse(P)).mod(P)));

    private Ed25519() {}

    static boolean verify(byte[] key, byte[] message, byte[] signature) throws GeneralSecurityException {
        if (key.length != 32 || signature.length != 64) return false;
        byte[] r = Arrays.copyOf(signature, 32);
        BigInteger s = number(Arrays.copyOfRange(signature, 32, 64));
        BigInteger[] a = point(key);
        if (a == null || s.compareTo(ORDER) >= 0) return false;
        MessageDigest d = MessageDigest.getInstance("SHA-512");
        d.update(r);
        d.update(key);
        BigInteger h = number(d.digest(message)).mod(ORDER);
        BigInteger[] minusA = {P.subtract(a[0]), a[1], a[2], P.subtract(a[3])};
        BigInteger[] q = add(times(BASE, s), times(minusA, h));
        BigInteger z = q[2].modInverse(P), x = q[0].multiply(z).mod(P);
        byte[] e = bytes32(q[1].multiply(z).mod(P));
        if (x.testBit(0)) e[31] |= (byte) 128;
        return Arrays.equals(e, r);
    }

    /** x, y, z and x*y of an encoded point; null if there is none. */
    private static BigInteger[] point(byte[] b) {
        BigInteger y = number(b).clearBit(255);
        if (y.compareTo(P) >= 0) return null;
        BigInteger y2 = y.multiply(y), x2 = y2.subtract(BigInteger.ONE).multiply(D.multiply(y2).add(BigInteger.ONE).modInverse(P)).mod(P);
        BigInteger x = x2.modPow(P.add(BigInteger.valueOf(3)).shiftRight(3), P);
        if (!x.multiply(x).mod(P).equals(x2)) x = x.multiply(ROOT).mod(P);
        if (!x.multiply(x).mod(P).equals(x2)) return null;
        boolean odd = b[31] < 0;
        if (x.signum() == 0 && odd) return null;
        if (x.testBit(0) != odd) x = P.subtract(x);
        return new BigInteger[]{x, y, BigInteger.ONE, x.multiply(y).mod(P)};
    }

    private static BigInteger[] add(BigInteger[] p, BigInteger[] q) {
        BigInteger a = p[1].subtract(p[0]).multiply(q[1].subtract(q[0])).mod(P), b = p[1].add(p[0]).multiply(q[1].add(q[0])).mod(P),
                c = p[3].multiply(q[3]).mod(P).multiply(D).shiftLeft(1).mod(P), d = p[2].multiply(q[2]).shiftLeft(1).mod(P),
                e = b.subtract(a), f = d.subtract(c), g = d.add(c), h = b.add(a);
        return new BigInteger[]{e.multiply(f).mod(P), g.multiply(h).mod(P), f.multiply(g).mod(P), e.multiply(h).mod(P)};
    }

    private static BigInteger[] times(BigInteger[] p, BigInteger n) {
        BigInteger[] r = {BigInteger.ZERO, BigInteger.ONE, BigInteger.ONE, BigInteger.ZERO};
        for (int i = n.bitLength() - 1; i >= 0; i--) {
            r = add(r, r);
            if (n.testBit(i)) r = add(r, p);
        }
        return r;
    }

    /** Lowest byte first. */
    private static BigInteger number(byte[] b) {
        byte[] r = new byte[b.length];
        for (int i = 0; i < b.length; i++) r[i] = b[b.length - 1 - i];
        return new BigInteger(1, r);
    }

    private static byte[] bytes32(BigInteger n) {
        byte[] r = new byte[32];
        for (int i = 0; i < 32; i++) r[i] = n.shiftRight(8 * i).byteValue();
        return r;
    }
}

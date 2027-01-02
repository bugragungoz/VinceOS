package vince.hub;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.util.List;
import java.util.Map;

public class FileCheckTest {
    private static final String A = "a".repeat(64), B = "b".repeat(64);

    @Test public void readsTheDifferences() {
        Map<String, FileCheck.Kind> m = FileCheck.parse(A + "  /system/app/My App.apk\n\t" + B + "  /system/app/My App.apk\n" + A + "  /product/gone\n\t"
                + B + "  /system/bin/su\nlink  /system/x -> /old\n\tlink  /system/x -> /new\n\tsetuid  /system/bin/sh\n\tsetuid  /system/bin/su\n\tclosed  /product/etc/hidden\n\tclosed  /product/gone2\n" + A + "  /product/gone2\nnot a line\n@end 10 3\n", 13);
        assertEquals(List.of("/product/gone2", "/system/app/My App.apk", "/system/bin/sh", "/system/x"), FileCheck.paths(m, FileCheck.Kind.CHANGED));
        assertEquals(List.of("/? not a line", "/product/gone"), FileCheck.paths(m, FileCheck.Kind.MISSING));
        assertEquals(List.of("/product/etc/hidden", "/system/bin/su"), FileCheck.paths(m, FileCheck.Kind.ADDED));
        assertTrue(FileCheck.parse("@end 13 0\n", 13).isEmpty());
        assertNull(FileCheck.parse(A + "  /system/x\n", 13));
        assertNull(FileCheck.parse(null, 13));
    }

    @Test public void aFailedCommandIsNotAMatch() {
        assertNull(FileCheck.parse("@end 0 0\n", 13));
        assertNull(FileCheck.parse("@end 12 0\n", 13));
        assertNull(FileCheck.parse("@end 0 0\n", 0));
    }

    @Test public void knowsTheSignature() throws Exception {
        KeyPairGenerator g = KeyPairGenerator.getInstance("RSA");
        g.initialize(2048);
        KeyPair own = g.generateKeyPair(), other = g.generateKeyPair();
        byte[] list = (A + "  /system/x\n").getBytes();
        Signature s = Signature.getInstance("SHA256withRSA");
        s.initSign(own.getPrivate());
        s.update(list);
        byte[] signature = s.sign();
        assertTrue(FileCheck.signed(list, signature, own.getPublic()));
        assertFalse(FileCheck.signed(list, signature, other.getPublic()));
        assertFalse(FileCheck.signed((B + "  /system/x\n").getBytes(), signature, own.getPublic()));
        assertFalse(FileCheck.signed(list, new byte[3], own.getPublic()));
    }
}

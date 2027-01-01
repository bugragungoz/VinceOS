package vince.dialer;

import java.util.Objects;

/** The names of recordings, without a phone. */
public class RecordingTest {
    private static void same(Object expected, Object got) {
        if (!Objects.equals(expected, got)) throw new AssertionError(got + " instead of " + expected);
    }

    private static String cut(String base) { return Recording.cutName(base, " cut"); }

    public static void main(String[] a) {
        same("a.b", Recording.base("a.b.m4a"));
        same("a", Recording.base("a"));

        same("5551_261103_141500123 cut", cut("5551_261103_141500123"));
        same("5551_261103_141500123 cut", cut("5551_261103_141500123 cut"));
        same("5551_261103_141500123 cut", cut("5551_261103_141500123 cut (2)"));
        same("x".repeat(80) + " cut", cut("x".repeat(100)));

        same("a b", Recording.clean(" a/b "));
        same("Ayşe'nin araması", Recording.clean("Ayşe'nin araması"));
        same("x", Recording.clean(". . x"));
        same("", Recording.clean(". ."));
        same("", Recording.clean("/:\n"));
        same("", Recording.clean(""));
        same("x".repeat(79), Recording.clean("x".repeat(79) + "\uD83D\uDE00"));
        same("x".repeat(78) + "\uD83D\uDE00", Recording.clean("x".repeat(78) + "\uD83D\uDE00y"));

        long time = java.time.LocalDateTime.of(2026, 11, 3, 14, 15, 0, 123_000_000).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli();
        same(time, Recording.time("5551_261103_141500123", 7));
        same(time, Recording.time("unknown_261103_141500123 cut", 7));
        // No date in the name, or none that exists.
        same(7L, Recording.time("Holiday", 7));
        same(7L, Recording.time("5551_261399_141500123", 7));
        System.out.println("ok");
    }
}

package vince.hub;

import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/**
 * Tells the files of a Google package (NikGapps Core), flashed after the ROM, apart from foreign ones. Without Android, so that
 * it can be tested.
 */
final class GoogleFiles {
    /** SHA-256 of the certificates Google signs Play services, the Play Store and its services framework with. */
    static final Set<String> CERTIFICATES = Set.of("f0fd6c5b410f25cb25c3b53346c8972fae30f8ee7411df910480ad6b2d60db83",
            "7ce83c1b71f3d572fed04c8d40c5cb10ff75e6d87d9df6fbd53f0468c2905053", "5f2391277b1dbd489000467e4c2fa6af802430080457dce2f618992e9dfb5402");

    private static final Pattern APP = Pattern.compile("/(product|system_ext)/(priv-)?app/([^/]+)/\\3\\.apk");
    private static final Pattern OVERLAY = Pattern.compile("/product/overlay/GmsCoreOverlay\\.apk");
    /** Everything else NikGapps Core writes. None of it is a program that Android starts by itself. */
    private static final Pattern OTHER = Pattern.compile(String.join("|",
            "/product/etc/(permissions|default-permissions|sysconfig)/([^/]*(google|nikgapps|NikGapps|com\\.android\\.vending|GoogleCamera)[^/]*"
                    + "|adaptivecharging|contextual_search|d2d_cable_migration_feature|dreamliner|nexus|nga|pixel_experience_\\d+|quick_tap)\\.xml",
            "/product/etc/security/fsverity/(gms|play_store)_[a-z_]+\\.der",
            "/product/framework/com\\.google\\.android\\.[a-z.]+\\.jar",
            "/product/lib(64)?/(libgdx|libjni_latinimegoogle)\\.so",
            "/system_ext/etc/permissions/com\\.google\\.android\\.gsf\\.xml",
            "/system/etc/permissions/(ExtraFiles|GmsCore|Google[A-Za-z]+)\\.prop",
            "/system/etc/nikgapps_logs/Logs-[^/]+\\.tar\\.gz",
            "/system/addon\\.d/\\d\\d-\\d\\d-(ExtraFiles|GmsCore|Google[A-Za-z]+)\\.sh"));

    private GoogleFiles() {}

    /**
     * Added files that belong to Google apps. plain: files that are only new, without special rights. Without one app that Google
     * has signed, nothing counts: a name alone proves nothing.
     */
    static Set<String> of(Map<String, FileCheck.Kind> found, Set<String> plain, Predicate<String> signedByGoogle, Predicate<String> withoutCode) {
        Set<String> apps = new TreeSet<>(), others = new TreeSet<>();
        found.forEach((path, kind) -> {
            if (kind != FileCheck.Kind.ADDED || !plain.contains(path)) return;
            if (APP.matcher(path).matches()) { if (signedByGoogle.test(path)) apps.add(path); }
            else if (OVERLAY.matcher(path).matches()) { if (withoutCode.test(path)) others.add(path); }
            else if (OTHER.matcher(path).matches()) others.add(path);
        });
        if (!apps.isEmpty()) apps.addAll(others);
        return apps;
    }
}

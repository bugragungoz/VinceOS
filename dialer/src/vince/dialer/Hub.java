package vince.dialer;

import android.app.ActivityOptions;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Toast;

import java.util.HexFormat;
import java.util.Locale;

/** The Vince app, which owns the spam list and the number lookup. */
final class Hub {
    static final String PACKAGE = "vince.hub";
    private static final String CERT_SHA256 = "31ba2067aad8bec57f08f5cbb57341c61e0dc4414fa23e5c89d5498db44e6fc7";

    private Hub() {}

    /** Numbers are only handed to the genuine app. */
    static boolean isTrusted(Context context) {
        return context.getPackageManager().hasSigningCertificate(
                PACKAGE, HexFormat.of().parseHex(CERT_SHA256), PackageManager.CERT_INPUT_SHA256);
    }

    static Intent lookupIntent(String number) {
        return new Intent("vince.hub.LOOKUP").setPackage(PACKAGE).setData(Uri.fromParts("tel", number, null))
                .putExtra("run", true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    }

    /** Lets Vince see that the Dialer started it, so it searches without a second tap. */
    static Bundle shareIdentity() {
        return ActivityOptions.makeBasic().setShareIdentityEnabled(true).toBundle();
    }

    static void open(Context context, Intent intent) {
        try {
            if (isTrusted(context)) {
                context.startActivity(intent, shareIdentity());
                return;
            }
        } catch (ActivityNotFoundException e) {
            // Installed version is too old; same message.
        }
        toast(context, text("Vince is not installed or is out of date", "Vince kurulu değil ya da eski sürüm"));
    }

    static void toast(Context context, String message) {
        Toast.makeText(context, message, Toast.LENGTH_LONG).show();
    }

    static String text(String english, String turkish) {
        return "tr".equals(Locale.getDefault().getLanguage()) ? turkish : english;
    }
}

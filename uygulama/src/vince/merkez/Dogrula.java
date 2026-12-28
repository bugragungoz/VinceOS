package vince.merkez;

import android.app.Activity;
import android.app.KeyguardManager;
import android.hardware.biometrics.BiometricManager.Authenticators;
import android.hardware.biometrics.BiometricPrompt;
import android.os.CancellationSignal;

/** Parmak izi ya da telefonun ekran kilidiyle doğrulama. */
final class Dogrula {
    private Dogrula() {}

    static boolean kilitVar(Activity a) { return a.getSystemService(KeyguardManager.class).isDeviceSecure(); }

    /** Vazgeçmek için dönen sinyal iptal edilir. */
    static CancellationSignal sor(Activity a, String baslik, Runnable oldu, Runnable olmadi) {
        CancellationSignal s = new CancellationSignal();
        new BiometricPrompt.Builder(a).setTitle(baslik)
                .setAllowedAuthenticators(Authenticators.BIOMETRIC_WEAK | Authenticators.DEVICE_CREDENTIAL)
                .setConfirmationRequired(false).build()
                .authenticate(s, a.getMainExecutor(), new BiometricPrompt.AuthenticationCallback() {
                    @Override public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult r) { oldu.run(); }
                    @Override public void onAuthenticationError(int kod, CharSequence neden) { olmadi.run(); }
                });
        return s;
    }
}

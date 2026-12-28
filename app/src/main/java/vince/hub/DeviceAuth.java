package vince.hub;

import android.app.Activity;
import android.app.KeyguardManager;
import android.hardware.biometrics.BiometricManager.Authenticators;
import android.hardware.biometrics.BiometricPrompt;
import android.os.CancellationSignal;

/** Verification with a fingerprint or the screen lock. */
final class DeviceAuth {
    private DeviceAuth() {}

    static boolean available(Activity a) { return a.getSystemService(KeyguardManager.class).isDeviceSecure(); }

    /** Cancel the returned signal to dismiss the prompt. */
    static CancellationSignal ask(Activity a, String title, Runnable success, Runnable failure) {
        CancellationSignal s = new CancellationSignal();
        new BiometricPrompt.Builder(a).setTitle(title)
                .setAllowedAuthenticators(Authenticators.BIOMETRIC_WEAK | Authenticators.DEVICE_CREDENTIAL)
                .setConfirmationRequired(false).build()
                .authenticate(s, a.getMainExecutor(), new BiometricPrompt.AuthenticationCallback() {
                    @Override public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult r) { success.run(); }
                    @Override public void onAuthenticationError(int code, CharSequence message) { failure.run(); }
                });
        return s;
    }
}

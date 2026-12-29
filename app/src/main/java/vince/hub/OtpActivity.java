package vince.hub;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

public class OtpActivity extends PageActivity {
    private Switch toggle;
    private TextView status;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout content = page(R.string.otp_title);
        LinearLayout card = Ui.card(content, R.string.otp_copying);
        toggle = Ui.toggle(Ui.row(card, getString(R.string.otp_toggle), getString(R.string.otp_toggle_info)), getString(R.string.otp_toggle), this::change);
        status = Ui.add(card, Ui.muted(this, 0));
        Ui.add(card, Ui.button(this, R.string.otp_try, () -> OtpReceiver.handle(this, getString(R.string.otp_sample_sender), getString(R.string.otp_sample), null)));
        Ui.add(card, Ui.button(this, R.string.otp_try_payment, () -> OtpReceiver.handle(this, getString(R.string.otp_sample_sender), getString(R.string.otp_sample_payment), null)));
        card = Ui.card(content, R.string.otp_how_title);
        Ui.add(card, Ui.muted(this, R.string.otp_how));
    }

    @Override protected void onResume() { super.onResume(); refresh(); }

    private void refresh() {
        boolean on = OtpReceiver.enabled(this);
        toggle.setChecked(on);
        toggle.setEnabled(true);
        status.setText(!on ? R.string.otp_off : !canNotify() ? R.string.otp_on_silent : R.string.on);
        if (on) Shell.run("cmd appops get vince.hub READ_OTP_SMS", output -> {
            if (isDestroyed() || !OtpReceiver.enabled(this)) return;
            if (output == null) status.append("\n" + getString(R.string.otp_status_no_shizuku));
            else if (!output.contains("READ_OTP_SMS: allow")) status.append("\n" + getString(R.string.otp_status_restricted));
        });
    }

    private boolean canNotify() {
        return checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
    }

    private void change(boolean on) {
        if (!on) {
            OtpReceiver.setEnabled(this, false);
            Shell.run("cmd appops set --uid vince.hub READ_OTP_SMS default", output -> { });
            refresh();
        } else if (OtpReceiver.permitted(this) && canNotify()) turnOn();
        else requestPermissions(new String[]{Manifest.permission.RECEIVE_SMS, Manifest.permission.POST_NOTIFICATIONS}, 1);
    }

    @Override public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        if (OtpReceiver.permitted(this)) { turnOn(); return; }
        refresh();
        // An empty result means the dialog closed without an answer.
        if (results.length == 0 || shouldShowRequestPermissionRationale(Manifest.permission.RECEIVE_SMS)) return;
        toast(R.string.otp_permission);
        startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", getPackageName(), null)));
    }

    /** Android 16 QPR2 hides SMS Retriever codes from untrusted apps; READ_OTP_SMS is the user permission for that. */
    private void turnOn() {
        toggle.setEnabled(false);
        Shell.run("cmd appops set --uid vince.hub READ_OTP_SMS allow; cmd appops get vince.hub READ_OTP_SMS", output -> {
            if (output == null) toast(R.string.otp_needs_shizuku);
            else OtpReceiver.setEnabled(this, true);
            if (!isDestroyed()) refresh();
        });
    }
}

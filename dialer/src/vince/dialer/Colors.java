package vince.dialer;

import android.app.AlertDialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;

/** Material You colours of the system, for the light or the dark theme. */
final class Colors {
    final int text, muted, card, dialog, button, onButton, primary, onPrimary;
    private final float density;

    Colors(Context c) {
        boolean dark = (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        text = c.getColor(dark ? android.R.color.system_on_surface_dark : android.R.color.system_on_surface_light);
        muted = c.getColor(dark ? android.R.color.system_on_surface_variant_dark : android.R.color.system_on_surface_variant_light);
        card = c.getColor(dark ? android.R.color.system_surface_container_dark : android.R.color.system_surface_container_light);
        dialog = c.getColor(dark ? android.R.color.system_surface_container_high_dark : android.R.color.system_surface_container_high_light);
        button = c.getColor(dark ? android.R.color.system_secondary_container_dark : android.R.color.system_secondary_container_light);
        onButton = c.getColor(dark ? android.R.color.system_on_secondary_container_dark : android.R.color.system_on_secondary_container_light);
        primary = c.getColor(dark ? android.R.color.system_primary_dark : android.R.color.system_primary_light);
        onPrimary = c.getColor(dark ? android.R.color.system_on_primary_dark : android.R.color.system_on_primary_light);
        density = c.getResources().getDisplayMetrics().density;
    }

    int dp(float v) { return Math.round(v * density); }

    /** The app's own theme is light only, so dialogs take theirs from Android. */
    static AlertDialog.Builder dialog(Context c) {
        boolean dark = c.getResources().getConfiguration().isNightModeActive();
        return new AlertDialog.Builder(c, dark ? android.R.style.Theme_DeviceDefault_Dialog_Alert
                : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert);
    }

    /** Shows a dialog in the Material 3 shape: round, tonal, buttons without capitals. */
    static AlertDialog show(AlertDialog.Builder builder, boolean typing) {
        AlertDialog dialog = builder.create();
        Colors colors = new Colors(dialog.getContext());
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(colors.dialog);
        shape.setCornerRadius(colors.dp(28));
        dialog.getWindow().setBackgroundDrawable(new InsetDrawable(shape, colors.dp(24)));
        dialog.getWindow().getDecorView().setForceDarkAllowed(false);
        if (typing) dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        dialog.show();
        for (int which : new int[] {AlertDialog.BUTTON_NEGATIVE, AlertDialog.BUTTON_POSITIVE}) {
            Button b = dialog.getButton(which);
            b.setAllCaps(false);
            b.setTextColor(colors.primary);
            b.setTypeface(Typeface.create("google-sans-text-medium", Typeface.NORMAL));
        }
        return dialog;
    }

    /** Room around a text field in a dialog. */
    static View padded(EditText field) {
        Colors colors = new Colors(field.getContext());
        FrameLayout box = new FrameLayout(field.getContext());
        box.setPadding(colors.dp(20), colors.dp(8), colors.dp(20), 0);
        field.setBackgroundTintList(ColorStateList.valueOf(colors.primary));
        box.addView(field);
        return box;
    }

    /** Rounded background that shows touches. */
    Drawable round(int color, float radius) {
        GradientDrawable shape = new GradientDrawable(), mask = new GradientDrawable();
        shape.setColor(color);
        mask.setColor(0xffffffff);
        shape.setCornerRadius(dp(radius));
        mask.setCornerRadius(dp(radius));
        return new RippleDrawable(ColorStateList.valueOf(text & 0xffffff | 0x1f000000), shape, mask);
    }
}

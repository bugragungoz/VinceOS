package vince.hub;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.provider.Settings;

/** Apps the ROM carries; see rom/apps.sh. Some have no icon on the home screen and are opened from here. */
enum BundledApp {
    SHIZUKU(R.string.app_shizuku, R.string.app_shizuku_info, "moe.shizuku.privileged.api", "bugragungoz/shizuqu"),
    SD_MAID(R.string.app_sdmaid, R.string.app_sdmaid_info, "eu.darken.sdmse", "d4rken-org/sdmaid-se"),
    MATERIAL_FILES(R.string.app_files, R.string.app_files_info, "me.zhanghai.android.files", "zhanghai/MaterialFiles"),
    CAMERA(R.string.app_camera, R.string.app_camera_info, "app.grapheneos.camera", "GrapheneOS/Camera"),
    HAIL(R.string.app_hail, R.string.app_hail_info, "com.aistra.hail", "aistra0528/Hail"),
    IR_BLASTER(R.string.app_ir, R.string.app_ir_info, "org.nslabs.ir_blaster", "iodn/android-ir-blaster");

    final int label, info;
    final String pkg;
    private final String project;

    BundledApp(int label, int info, String pkg, String project) {
        this.label = label; this.info = info; this.pkg = pkg; this.project = project;
    }

    PackageInfo installed(Context c) {
        try { return c.getPackageManager().getPackageInfo(pkg, 0); }
        catch (PackageManager.NameNotFoundException e) { return null; }
    }

    /** Opens the app; the settings page if it was turned off, the download page if it is missing. */
    boolean open(Context c) {
        Intent i = c.getPackageManager().getLaunchIntentForPackage(pkg);
        if (i == null) i = installed(c) != null ? new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", pkg, null))
                : new Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/" + project + "/releases"));
        return HiddenFeature.open(c, i);
    }
}

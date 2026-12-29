package vince.hub;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/** Original apps carried unmodified inside the APK. */
enum BundledApp {
    SHIZUKU(R.string.app_shizuku, R.string.app_shizuku_info, "moe.shizuku.privileged.api", "shizuku.apk"),
    SD_MAID(R.string.app_sdmaid, R.string.app_sdmaid_info, "eu.darken.sdmse", "sdmaid.apk"),
    MATERIAL_FILES(R.string.app_files, R.string.app_files_info, "me.zhanghai.android.files", "materialfiles.apk"),
    CAMERA(R.string.app_camera, R.string.app_camera_info, "app.grapheneos.camera", "camera.apk"),
    HYPATIA(R.string.app_hypatia, R.string.app_hypatia_info, "org.maintainteam.hypatia", "hypatia.apk"),
    HAIL(R.string.app_hail, R.string.app_hail_info, "com.aistra.hail", "hail.apk"),
    IR_BLASTER(R.string.app_ir, R.string.app_ir_info, "org.nslabs.ir_blaster", "irblaster.apk");

    final int label, info;
    final String pkg, asset;

    BundledApp(int label, int info, String pkg, String asset) {
        this.label = label; this.info = info; this.pkg = pkg; this.asset = asset;
    }

    PackageInfo installed(Context c) {
        try { return c.getPackageManager().getPackageInfo(pkg, 0); }
        catch (PackageManager.NameNotFoundException e) { return null; }
    }

    /** Keeps the original signature; Android asks the user to confirm. */
    void install(Context c) throws IOException {
        PackageInstaller installer = c.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams p =
                new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        p.setAppPackageName(pkg);
        int id = installer.createSession(p);
        try (PackageInstaller.Session s = installer.openSession(id)) {
            try (InputStream in = c.getAssets().open(asset); OutputStream out = s.openWrite(asset, 0, -1)) {
                byte[] b = new byte[65536];
                for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n);
                s.fsync(out);
            }
            Intent i = new Intent(c, InstallReceiver.class).putExtra(InstallReceiver.NAME, c.getString(label));
            s.commit(PendingIntent.getBroadcast(c, id, i,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE).getIntentSender());
        } catch (IOException | RuntimeException e) {
            installer.abandonSession(id);
            throw e;
        }
    }
}

package vince.merkez;

import android.Manifest;
import android.app.AlertDialog;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Hangi uygulamanın APK yükleyebileceğini seçtirir ("Bilinmeyen uygulamaları yükle" izni uygulama başınadır). */
final class Yukleyenler {
    private static final String IZIN = "REQUEST_INSTALL_PACKAGES";

    private Yukleyenler() {}

    static void goster(Context c) {
        PackageManager y = c.getPackageManager();
        List<PackageInfo> l = new ArrayList<>();
        for (PackageInfo p : y.getInstalledPackages(PackageManager.GET_PERMISSIONS)) {
            boolean sistem = (p.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
            if (!sistem && !p.packageName.equals(c.getPackageName()) && p.requestedPermissions != null
                    && Arrays.asList(p.requestedPermissions).contains(Manifest.permission.REQUEST_INSTALL_PACKAGES)) l.add(p);
        }
        l.sort((a, b) -> ad(y, a).compareToIgnoreCase(ad(y, b)));
        StringBuilder k = new StringBuilder();
        for (PackageInfo p : l) k.append(oku(p.packageName));
        Yetki.calistir(k.append("true").toString(), cikti -> {
            if (((android.app.Activity) c).isDestroyed()) return;
            String[] s = cikti == null ? new String[0] : cikti.trim().split("\n");
            if (l.isEmpty() || s.length != l.size()) {
                Toast.makeText(c, l.isEmpty() ? "APK yüklemek isteyen uygulama yok" : "İzinler okunamadı", Toast.LENGTH_LONG).show();
                return;
            }
            boolean[] acik = new boolean[s.length];
            CharSequence[] adlar = new CharSequence[s.length];
            for (int i = 0; i < s.length; i++) { acik[i] = s[i].equals("1"); adlar[i] = ad(y, l.get(i)); }
            new AlertDialog.Builder(c).setTitle("APK yükleyebilenler")
                    .setMultiChoiceItems(adlar, acik, (d, i, ac) -> {
                        String paket = l.get(i).packageName;
                        Yetki.calistir("appops set " + paket + " " + IZIN + (ac ? " allow; " : " deny; ") + oku(paket), sonuc -> {
                            boolean oldu = sonuc != null && sonuc.trim().equals(ac ? "1" : "0");
                            if (oldu) return;
                            acik[i] = !ac;
                            ((AlertDialog) d).getListView().setItemChecked(i, !ac);
                            Toast.makeText(c, "Değiştirilemedi", Toast.LENGTH_LONG).show();
                        });
                    })
                    .setPositiveButton("Tamam", null).show();
        });
    }

    private static String oku(String paket) {
        return "appops get " + paket + " " + IZIN + " | grep -q ': allow' && echo 1 || echo 0; ";
    }

    private static String ad(PackageManager y, PackageInfo p) { return p.applicationInfo.loadLabel(y).toString(); }
}

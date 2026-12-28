package vince.merkez;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Insets;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.text.Collator;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** Kilitlenecek uygulamalar. Kilit açıkken ekranın kendisi de doğrulama ister. */
public class KilitAyari extends Activity {
    private ScrollView kaydir;
    private Switch ana;
    private TextView durum;
    private Button sure;
    private CancellationSignal soru;
    private boolean dogrulandi;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout ic = new LinearLayout(this);
        ic.setOrientation(LinearLayout.VERTICAL);
        kaydir = new ScrollView(this);
        kaydir.addView(ic);
        kaydir.setClipToPadding(false);
        kaydir.setOnApplyWindowInsetsListener((v, w) -> {
            Insets k = w.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            int a = Arayuz.dp(this, 16);
            v.setPadding(k.left + a, k.top + a, k.right + a, k.bottom + a);
            return WindowInsets.CONSUMED;
        });
        ic.addView(Arayuz.yazi(this, "Uygulama kilidi", 28, R.color.yazi, true));

        LinearLayout k = Arayuz.kart(ic, "Kilit");
        ana = Arayuz.anahtar(k, "Uygulamaları kilitle", "Nereden açılırsa açılsın parmak izi ya da ekran kilidi sorar", this::degistir);
        k.addView(durum = Arayuz.yazi(this, "", 15, R.color.soluk, false), Arayuz.aralikli(this));
        k.addView(sure = Arayuz.dugme(this, "", this::sureSec), Arayuz.aralikli(this));

        k = Arayuz.kart(ic, "Bilmen gerekenler");
        k.addView(Arayuz.yazi(this, "Bu bir gizlilik perdesidir, şifreleme değildir. Uygulamanın verisi olduğu gibi durur.\n\n"
                + "Bildirimlerin içeriği görünmeye devam eder. Uygulama, perde gelmeden önce kısa bir an görünebilir. "
                + "Son uygulamalar ekranındaki küçük resim de gizlenmez.\n\n"
                + "Shizuku kapanırsa kilit çalışmaz. Shizuku'yu ya da Vince'i durdurabilen biri kilidi de aşar.\n\n"
                + "Telefon uygulaması kilitlenemez. Kilitli bir uygulama arama yaparken ya da mikrofonu arka planda "
                + "kullanırken kilit sorulmaz; bazı uygulamalar yanıtlamadan önce yine de sorabilir.",
                15, R.color.soluk, false), Arayuz.aralikli(this));

        LinearLayout liste = Arayuz.kart(ic, "Uygulamalar");
        kaydir.setVisibility(View.INVISIBLE);
        setContentView(kaydir);
        Yetki.arkada(this::uygulamalar, u -> {
            Set<String> secili = BekciBag.paketler(this);
            u.forEach((ad, paket) -> {
                Switch[] a = new Switch[1];
                a[0] = Arayuz.anahtar(liste, ad.substring(0, ad.indexOf('\n')), null, () -> {
                    Set<String> s = BekciBag.paketler(this);
                    if (a[0].isChecked()) s.add(paket); else s.remove(paket);
                    BekciBag.paketler(this, s);
                });
                a[0].setChecked(secili.contains(paket));
            });
        });
    }

    /** Başlatılabilen uygulamalar, Türkçe sırayla. Anahtar "ad\npaket": aynı adlılar birbirini ezmez. */
    private Map<String, String> uygulamalar() {
        PackageManager m = getPackageManager();
        Map<String, String> u = new TreeMap<>(Collator.getInstance(new Locale("tr"))::compare);
        Set<String> muaf = Bekci.muaflar(this);
        for (ResolveInfo r : m.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) {
            String p = r.activityInfo.packageName;
            if (!muaf.contains(p)) u.put(String.valueOf(r.activityInfo.applicationInfo.loadLabel(m)).replace('\n', ' ') + "\n" + p, p);
        }
        return u;
    }

    @Override protected void onResume() {
        super.onResume();
        if (dogrulandi || !BekciBag.kilit(this) || !Dogrula.kilitVar(this)) { goster(); return; }
        if (soru == null) soru = Dogrula.sor(this, "Kilit ayarları", () -> { soru = null; goster(); }, this::finish);
    }

    @Override protected void onStop() {
        super.onStop();
        dogrulandi = false;
        if (BekciBag.kilit(this)) kaydir.setVisibility(View.INVISIBLE);
    }

    private void goster() {
        dogrulandi = true;
        kaydir.setVisibility(View.VISIBLE);
        yenile();
    }

    private void yenile() {
        boolean a = BekciBag.kilit(this);
        ana.setChecked(a);
        for (int i = 0; i < BekciBag.SURELER.length; i++)
            if (BekciBag.SURELER[i] == BekciBag.sure(this)) sure.setText("Yeniden kilitle: " + BekciBag.SURE_ADLARI[i]);
        if (!a) { durum.setText("Kapalı"); return; }
        Yetki.arkada(() -> BekciBag.sorun(this), s -> durum.setText(s == null ? "Çalışıyor" : s));
    }

    private void degistir() {
        boolean ac = ana.isChecked();
        ana.setChecked(!ac);
        if (!ac) { BekciBag.kilit(this, false); yenile(); return; }
        if (!Dogrula.kilitVar(this)) { bildir("Önce Ayarlar'dan ekran kilidi (PIN, desen ya da şifre) kurmalısın"); return; }
        if (!Yetki.shizukuIzinli()) { bildir("Shizuku çalışmıyor ya da Vince'e izin verilmemiş"); return; }
        // Doğrulama bu telefonda gerçekten çalışıyorsa açılır; kimse kendi uygulamasının dışında kalmaz.
        Dogrula.sor(this, "Uygulama kilidini aç", () -> {
            BekciBag.kilit(this, true);
            yenile();
            ana.postDelayed(this::yenile, 2500);
        }, () -> bildir("Doğrulanamadı, kilit açılmadı"));
    }

    private void sureSec() {
        int simdi = 0;
        for (int i = 0; i < BekciBag.SURELER.length; i++) if (BekciBag.SURELER[i] == BekciBag.sure(this)) simdi = i;
        new AlertDialog.Builder(this).setTitle("Ne zaman yeniden kilitlensin?")
                .setSingleChoiceItems(BekciBag.SURE_ADLARI, simdi, (d, i) -> {
                    BekciBag.sure(this, BekciBag.SURELER[i]);
                    yenile();
                    d.dismiss();
                }).show();
    }

    private void bildir(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
}

package vince.merkez;

import android.app.Activity;
import android.app.KeyguardManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.RemoteException;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import android.window.OnBackInvokedDispatcher;

/** Kilitli uygulamanın önüne geçen perde. Yalnız bekçi açabilir; bekçinin binder'ı niyetin içinde gelir. */
public class KilitEkrani extends Activity {
    static final String BEKCI = "bekci", PAKET = "paket";

    private ImageView simge;
    private TextView baslik;
    private CancellationSignal soru;
    private boolean soruldu, eve;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        setRecentsScreenshotEnabled(false);
        LinearLayout ic = new LinearLayout(this);
        ic.setOrientation(LinearLayout.VERTICAL);
        ic.setGravity(Gravity.CENTER);
        ic.setBackgroundColor(getColor(R.color.zemin));
        int dp = Math.round(getResources().getDisplayMetrics().density);
        ic.setPadding(24 * dp, 24 * dp, 24 * dp, 24 * dp);
        ic.addView(simge = new ImageView(this), new LinearLayout.LayoutParams(72 * dp, 72 * dp));
        baslik = Arayuz.yazi(this, "", 22, R.color.yazi, true);
        baslik.setGravity(Gravity.CENTER);
        ic.addView(baslik, Arayuz.aralikli(this));
        ic.addView(Arayuz.dugme(this, "Kilidi aç", this::sor), Arayuz.aralikli(this));
        ic.addView(Arayuz.dugme(this, "Ana ekrana dön", this::eveDon), Arayuz.aralikli(this));
        setContentView(ic);
        getOnBackInvokedDispatcher().registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::eveDon);
        goster();
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        // Süren soru önceki uygulama içindir; onun yanıtı yenisini açmamalı.
        birak();
        setIntent(i);
        eve = false;
        goster();
        if (hasWindowFocus()) sor();
    }

    private void goster() {
        String p = getIntent().getStringExtra(PAKET);
        CharSequence ad = p;
        try {
            PackageManager m = getPackageManager();
            ad = m.getApplicationLabel(m.getApplicationInfo(p, 0));
            simge.setImageDrawable(m.getApplicationIcon(p));
        } catch (PackageManager.NameNotFoundException | RuntimeException e) { simge.setImageDrawable(null); }
        baslik.setText(ad + " kilitli");
    }

    @Override public void onWindowFocusChanged(boolean odak) {
        super.onWindowFocusChanged(odak);
        // Perde tuş kilidinin altında hazır bekleyebilir; soru ancak görününce, bir kez kendiliğinden gelir.
        if (odak && !soruldu) sor();
    }

    @Override protected void onStop() {
        super.onStop();
        birak();
        if (eve) finishAndRemoveTask();
    }

    private void birak() {
        soruldu = false;
        if (soru != null) soru.cancel();
        soru = null;
    }

    private void sor() {
        if (soru != null || eve || getSystemService(KeyguardManager.class).isKeyguardLocked()) return;
        soruldu = true;
        String p = getIntent().getStringExtra(PAKET);
        if (!Dogrula.kilitVar(this)) {
            // Ekran kilidini kaldırmak zaten şifre ister. Sorulacak şey kalmadığı için kullanıcı dışarıda bırakılmaz.
            BekciBag.kilit(this, false);
            Toast.makeText(this, "Telefonda ekran kilidi yok. Uygulama kilidi kapatıldı.", Toast.LENGTH_LONG).show();
            ac(p);
            return;
        }
        CancellationSignal[] bu = new CancellationSignal[1];
        soru = bu[0] = Dogrula.sor(this, baslik.getText().toString(), () -> { if (soru == bu[0]) ac(p); },
                () -> { if (soru == bu[0]) soru = null; });
    }

    private void ac(String paket) {
        soru = null;
        try {
            Bundle b = getIntent().getExtras();
            IBekci k = b == null ? null : IBekci.Stub.asInterface(b.getBinder(BEKCI));
            if (k != null) k.acildi(paket);
        } catch (RemoteException | RuntimeException e) { /* Bekçi kapanmış: kilit de yok, uygulama açılır. */ }
        finishAndRemoveTask();
        if (android.os.Build.VERSION.SDK_INT >= 34) overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0);
    }

    private void eveDon() {
        birak();
        soruldu = eve = true;
        startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }
}

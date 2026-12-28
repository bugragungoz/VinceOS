package vince.merkez;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;

/**
 * Fiş takılınca SarjServisi'ni başlatır. ACTION_POWER_CONNECTED manifest alıcısına gelmez (Android 8+),
 * bu yüzden şarj koşullu iş kullanılır; işten ön plan hizmeti açma iznini de Shizuku geçici olarak verir.
 */
public class SarjIsi extends JobService {
    private static final int IS = 72;

    static boolean acik(Context c) { return c.getSharedPreferences("sarj", MODE_PRIVATE).getBoolean("acik", false); }

    static void kur(Context c) {
        JobScheduler z = c.getSystemService(JobScheduler.class);
        z.cancel(IS);
        if (acik(c)) z.schedule(new JobInfo.Builder(IS, new ComponentName(c, SarjIsi.class))
                .setPeriodic(JobInfo.getMinPeriodMillis()).setRequiresCharging(true).setPersisted(true).build());
    }

    /** Uygulama öndeyken çağrılır; o zaman ek izin gerekmez. */
    static void hemen(Context c) {
        if (!acik(c)) return;
        if (c.getSystemService(JobScheduler.class).getPendingJob(IS) == null) kur(c);
        if (!SarjServisi.calisiyor && SarjServisi.fisTakili(c)) baslat(c);
    }

    private static boolean baslat(Context c) {
        try { c.startForegroundService(new Intent(c, SarjServisi.class)); return true; }
        catch (IllegalStateException e) { return false; } // ForegroundServiceStartNotAllowedException
    }

    @Override public boolean onStartJob(JobParameters p) {
        if (!acik(this) || SarjServisi.calisiyor || !SarjServisi.fisTakili(this)) return false;
        PilIsi.shizukuyuBekle(20, () -> Yetki.calistir("cmd deviceidle tempwhitelist -d 20000 " + getPackageName(), c -> {
            if (c != null && acik(this) && !SarjServisi.calisiyor && SarjServisi.fisTakili(this)) baslat(this);
            jobFinished(p, false);
        }));
        return true;
    }

    @Override public boolean onStopJob(JobParameters p) { return false; }
}

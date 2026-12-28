package vince.merkez;

import android.app.job.JobParameters;
import android.app.job.JobService;
import android.os.Handler;
import android.os.Looper;

/** Ekran yaklaşık yarım saat kapalı kalınca çalışır, birkaç saniyede biter. */
public class PilIsi extends JobService {
    @Override public boolean onStartJob(JobParameters p) {
        shizukuyuBekle(20, () -> Pil.onar(this, true, () -> jobFinished(p, false)));
        return true;
    }

    @Override public boolean onStopJob(JobParameters p) { return false; }

    /** Soğuk başlayan süreçte Shizuku bağı birkaç yüz ms sonra gelir. */
    static void shizukuyuBekle(int kalan, Runnable is) {
        if (kalan == 0 || Yetki.shizukuIzinli()) is.run();
        else new Handler(Looper.getMainLooper()).postDelayed(() -> shizukuyuBekle(kalan - 1, is), 500);
    }
}

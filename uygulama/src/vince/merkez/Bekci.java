package vince.merkez;

import android.app.ActivityManager;
import android.app.KeyguardManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.hardware.display.DisplayManager;
import android.os.Binder;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.IInterface;
import android.os.Looper;
import android.os.Parcel;
import android.os.Process;
import android.os.SystemClock;
import android.view.Display;
import android.view.InputDevice;
import android.view.InputEvent;
import android.view.KeyEvent;
import android.view.MotionEvent;

import java.io.FileInputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Shizuku'nun shell yetkisiyle başlattığı, uygulama kapansa da yaşayan süreç. Üç parmak hareketini ve kilitli
 * uygulamaları izler. Yalnız olay gelince çalışır: yoklama ve uyanık tutma yoktur.
 */
public class Bekci extends IBekci.Stub {
    /** Aramadaki uygulamanın ön plan hizmeti: FOREGROUND_SERVICE_TYPE_PHONE_CALL | MICROPHONE. */
    private static final int ARAMA_HIZMETI = 4 | 128;
    private static final Pattern ARAMA_EKRANI = Pattern.compile(
            "voip|webrtc|incall|incomingcall|callactivity|callingactivity|\\.calling\\.", Pattern.CASE_INSENSITIVE);
    private static final int SABITLENMIS = 2; // WINDOWING_MODE_PINNED: resim içinde resim

    private final Context c;
    private final int sahip;
    private final Handler el = new Handler(Looper.getMainLooper());
    private final Display ekran;
    private final KeyguardManager tus;
    private volatile boolean ekranAcik;
    private volatile String parmakHata, kilitHata;

    // Üç parmak. Kilit: parmakKilidi
    private final Object parmakKilidi = new Object();
    private boolean parmakIstenen;
    private Thread okuyan;

    // Uygulama kilidi. Yalnız ana iş parçacığında kullanılır.
    private final KilitDurum durum = new KilitDurum();
    private final Map<Integer, Integer> aramadakiler = new HashMap<>();
    private Set<String> muaf = new HashSet<>();
    private boolean kilitAcik;
    private Object gorevDinleyen, surecDinleyen;
    private final KeyguardManager.KeyguardLockedStateListener tusDinleyen = kilitli -> iste();
    private String sonPaket;
    private long sonAcilis;
    private int deneme;
    private final Runnable kontrol = this::kontrol, dogrula = this::dogrula;

    public Bekci(Context c) {
        this.c = c;
        sahip = c.getApplicationInfo().uid;
        tus = c.getSystemService(KeyguardManager.class);
        DisplayManager d = c.getSystemService(DisplayManager.class);
        ekran = d.getDisplay(Display.DEFAULT_DISPLAY);
        ekranAcik = ekran.getState() == Display.STATE_ON;
        DisplayManager.DisplayListener l = new DisplayManager.DisplayListener() {
            @Override public void onDisplayAdded(int no) { }
            @Override public void onDisplayRemoved(int no) { }
            @Override public void onDisplayChanged(int no) { if (no == Display.DEFAULT_DISPLAY) ekranDegisti(); }
        };
        if (Build.VERSION.SDK_INT >= 36) d.registerDisplayListener(el::post,
                DisplayManager.EVENT_TYPE_DISPLAY_CHANGED | DisplayManager.EVENT_TYPE_DISPLAY_STATE, l);
        else d.registerDisplayListener(l, el);
    }

    // ---- Uygulamadan gelen çağrılar ----

    /** Binder'ı ele geçiren başka bir uygulama kilidi açamasın ya da ayarı değiştiremesin. */
    private void denetle(boolean kabuk) {
        int u = Binder.getCallingUid();
        if (u != sahip && !(kabuk && (u == Process.myUid() || u == 0))) throw new SecurityException("uid " + u);
    }

    @Override public void destroy() { denetle(true); System.exit(0); }

    @Override public void ayarla(boolean ucParmak, boolean kilit, String[] paketler, long sure) {
        denetle(false);
        parmakAyarla(ucParmak);
        Set<String> s = new HashSet<>(Arrays.asList(paketler));
        el.post(() -> kilitAyarla(kilit, s, sure));
    }

    @Override public void acildi(String paket) {
        denetle(false);
        // Kilit ekranı kapanmadan işlenmiş olmalı; sıradaki kontrol bunun arkasından gelir.
        el.postAtFrontOfQueue(() -> { durum.acildi(paket, SystemClock.elapsedRealtime()); deneme = 0; kilitHata = null; });
    }

    @Override public String[] durum() { denetle(false); return new String[]{parmakHata, kilitHata}; }

    private void ekranDegisti() {
        boolean a = ekran.getState() == Display.STATE_ON;
        if (a == ekranAcik) return;
        ekranAcik = a;
        if (!kilitAcik) return;
        if (!a) durum.ekranKapandi(SystemClock.elapsedRealtime());
        // Kapanınca perde, tuş kilidi yerleştikten sonra altına konur: ekran açılınca uygulama görünmez.
        el.removeCallbacks(kontrol);
        el.postDelayed(kontrol, a ? 0 : 400);
    }

    // ---- Üç parmak ----

    private void parmakAyarla(boolean ac) {
        synchronized (parmakKilidi) {
            parmakIstenen = ac;
            if (!ac) parmakHata = null;
            // Kapatılınca okuyan iş parçacığı sıradaki dokunuşta kendisi biter; o zamana dek uykudadır.
            if (!ac || okuyan != null) return;
            okuyan = new Thread(this::parmakOku, "uc-parmak");
            okuyan.start();
        }
    }

    private boolean parmakBitti() {
        synchronized (parmakKilidi) {
            if (parmakIstenen) return false;
            okuyan = null;
            return true;
        }
    }

    private void parmakOku() {
        for (int hata = 0; !parmakBitti(); ) {
            try {
                UcParmak.Panel p = UcParmak.Panel.bul(Yetki.surec("getevent", "-p"));
                if (p == null) throw new Exception("dokunmatik panel bulunamadı");
                Display.Mode m = ekran.getMode();
                UcParmak u = new UcParmak(p, m.getPhysicalWidth(), m.getPhysicalHeight(), ekran::getRotation);
                try (FileInputStream g = new FileInputStream(p.yol)) {
                    // struct input_event: iki long zaman, u16 tür, u16 kod, s32 değer
                    int z = Process.is64Bit() ? 8 : 4, boy = 2 * z + 8;
                    byte[] t = new byte[boy * 64];
                    ByteBuffer b = ByteBuffer.wrap(t).order(ByteOrder.nativeOrder());
                    parmakHata = null;
                    for (int n; (n = g.read(t)) > 0; ) {
                        hata = 0;
                        if (parmakBitti()) return;
                        for (int i = 0; i + boy <= n; i += boy) {
                            long sn = z == 8 ? b.getLong(i) : b.getInt(i), us = z == 8 ? b.getLong(i + 8) : b.getInt(i + 4);
                            if (u.olay(sn * 1000 + us / 1000, b.getShort(i + 2 * z) & 0xffff,
                                    b.getShort(i + 2 * z + 2) & 0xffff, b.getInt(i + 2 * z + 4)) && ekranAcik) cek(u);
                        }
                    }
                }
                throw new Exception("panel okunamıyor");
            } catch (Throwable e) {
                parmakHata = "Üç parmak: " + e.getMessage();
                // Panel yeniden bağlanmış olabilir; birkaç kez denenir, sonra ayar yeniden açılana dek durur.
                if (++hata > 5) { synchronized (parmakKilidi) { okuyan = null; } return; }
                SystemClock.sleep(3000);
            }
        }
    }

    private void cek(UcParmak u) {
        try {
            // Başka aygıttan gelen basış, alttaki pencerede süren dokunuşu iptal ettirir (InputState::
            // shouldCancelPreviousStream). Hemen ardından kendisi de iptal edilir, tıklama oluşmaz.
            long s = SystemClock.uptimeMillis();
            for (int is : new int[]{MotionEvent.ACTION_DOWN, MotionEvent.ACTION_CANCEL}) {
                MotionEvent m = MotionEvent.obtain(s, s, is, u.ekranX, u.ekranY, 0);
                m.setSource(InputDevice.SOURCE_TOUCHSCREEN);
                yolla(m);
                m.recycle();
            }
        } catch (Throwable ignored) { /* Dokunuş uygulamaya da gider; görüntü yine alınır. */ }
        try {
            // `input keyevent 120` ile aynı yol, ayrı süreç başlatmadan.
            long s = SystemClock.uptimeMillis();
            for (int is : new int[]{KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP})
                if (!yolla(new KeyEvent(s, s, is, KeyEvent.KEYCODE_SYSRQ, 0, 0, -1, 0, 0, InputDevice.SOURCE_KEYBOARD)))
                    throw new Exception("tuş yollanamadı");
        } catch (Throwable e) {
            Yetki.surec("input", "keyevent", "120");
        }
    }

    private static boolean yolla(InputEvent e) throws Exception {
        Class<?> k;
        try { k = Class.forName("android.hardware.input.InputManagerGlobal"); }
        catch (ClassNotFoundException eski) { k = Class.forName("android.hardware.input.InputManager"); }
        Object o = k.getMethod("getInstance").invoke(null);
        return (Boolean) k.getMethod("injectInputEvent", InputEvent.class, int.class).invoke(o, e, 0);
    }

    // ---- Uygulama kilidi ----

    private void kilitAyarla(boolean ac, Set<String> paketler, long sure) {
        try {
            muaf = muaflar(c);
            paketler.removeAll(muaf);
            durum.ayarla(ac ? paketler : new HashSet<>(), sure);
            if (ac != kilitAcik) { if (ac) dinle(); else birak(); }
            kilitAcik = ac;
            deneme = 0;
            kilitHata = null;
            if (ac) kontrol();
        } catch (Throwable e) {
            birak();
            kilitAcik = false;
            kilitHata = "Uygulama kilidi başlayamadı: " + neden(e);
        }
    }

    private static Object gorevler() throws Exception {
        return Class.forName("android.app.ActivityTaskManager").getMethod("getService").invoke(null);
    }

    private static Object surecler() throws Exception {
        return ActivityManager.class.getMethod("getService").invoke(null);
    }

    private void dinle() throws Exception {
        // Görev olaylarının içeriğine bakılmaz: hangisi gelirse gelsin ekrandaki görevler yeniden okunur.
        tus.addKeyguardLockedStateListener(el::post, tusDinleyen);
        gorevDinleyen = kaydet(gorevler(), "registerTaskStackListener", "android.app.ITaskStackListener", new Binder() {
            @Override protected boolean onTransact(int kod, Parcel v, Parcel y, int b) throws android.os.RemoteException {
                if (kod < FIRST_CALL_TRANSACTION || kod > LAST_CALL_TRANSACTION) return super.onTransact(kod, v, y, b);
                iste();
                return true;
            }
        });
        String ad = "android.app.IProcessObserver";
        int hizmet = islem(ad, "onForegroundServicesChanged"), etkinlik = islem(ad, "onForegroundActivitiesChanged"),
                oldu = islem(ad, "onProcessDied");
        surecDinleyen = kaydet(surecler(), "registerProcessObserver", ad, new Binder() {
            @Override protected boolean onTransact(int kod, Parcel v, Parcel y, int b) throws android.os.RemoteException {
                if (kod < FIRST_CALL_TRANSACTION || kod > LAST_CALL_TRANSACTION) return super.onTransact(kod, v, y, b);
                if (kod != hizmet && kod != etkinlik && kod != oldu) return true;
                v.enforceInterface(ad);
                int pid = v.readInt(), uid = v.readInt();
                boolean arama = kod == hizmet && (v.readInt() & ARAMA_HIZMETI) != 0;
                if (kod != etkinlik) el.post(() -> { if (arama) aramadakiler.put(pid, uid); else aramadakiler.remove(pid); });
                iste();
                return true;
            }
        });
    }

    private void birak() {
        try { if (gorevDinleyen != null) cagir(gorevler(), "unregisterTaskStackListener", gorevDinleyen); } catch (Throwable ignored) { }
        try { if (surecDinleyen != null) cagir(surecler(), "unregisterProcessObserver", surecDinleyen); } catch (Throwable ignored) { }
        try { tus.removeKeyguardLockedStateListener(tusDinleyen); } catch (Throwable ignored) { }
        gorevDinleyen = surecDinleyen = null;
        aramadakiler.clear();
        el.removeCallbacks(kontrol);
        el.removeCallbacks(dogrula);
    }

    /** Gizli AIDL arayüzünü yalnız asBinder() için taklit eder; çağrılar b'ye ham olarak gelir. */
    private static Object kaydet(Object servis, String yontem, String arayuz, Binder b) throws Exception {
        Class<?> k = Class.forName(arayuz);
        Object o = Proxy.newProxyInstance(Bekci.class.getClassLoader(), new Class<?>[]{k}, (vekil, m, a) -> {
            switch (m.getName()) {
                case "asBinder": return b;
                case "hashCode": return System.identityHashCode(vekil);
                case "equals": return vekil == a[0];
                case "toString": return arayuz;
                default: return null;
            }
        });
        b.attachInterface((IInterface) o, arayuz);
        cagir(servis, yontem, o);
        return o;
    }

    private static Object cagir(Object o, String ad, Object... a) throws Exception {
        for (Method m : o.getClass().getMethods())
            if (m.getName().equals(ad) && m.getParameterCount() == a.length) {
                m.setAccessible(true); // Binder vekil sınıfları herkese açık değildir
                return m.invoke(o, a);
            }
        throw new NoSuchMethodException(ad);
    }

    private static int islem(String arayuz, String ad) throws Exception {
        Field f = Class.forName(arayuz + "$Stub").getDeclaredField("TRANSACTION_" + ad);
        f.setAccessible(true);
        return f.getInt(null);
    }

    private void iste() { el.removeCallbacks(kontrol); el.post(kontrol); }

    private void kontrol() {
        if (!kilitAcik) return;
        try {
            String p = sorulacak();
            if (p == null) { deneme = 0; return; }
            long s = SystemClock.elapsedRealtime();
            if (deneme > 2) return;
            // Perde açılırken gelen olaylar onu yeniden başlatmasın; süre bitince bir kez daha bakılır.
            if (p.equals(sonPaket) && s - sonAcilis < 600) {
                el.removeCallbacks(kontrol);
                el.postDelayed(kontrol, 600);
                return;
            }
            sonPaket = p; sonAcilis = s;
            perde(p);
            el.removeCallbacks(dogrula);
            if (ekranAcik) el.postDelayed(dogrula, 2000);
        } catch (Throwable e) { kilitHata = "Uygulama kilidi: " + neden(e); }
    }

    /** Perde gerçekten geldi mi? Gelmediyse iki kez daha dener, sonra durumu ayar ekranında söyler. */
    private void dogrula() {
        if (!kilitAcik || !ekranAcik) return;
        try {
            String p = sorulacak();
            if (p == null) { deneme = 0; kilitHata = null; return; }
            kilitHata = "Kilit ekranı açılamadı, uygulama korumasız kaldı: " + p;
            if (++deneme <= 2) { sonPaket = null; kontrol(); }
        } catch (Throwable e) { kilitHata = "Uygulama kilidi: " + neden(e); }
    }

    /** Ekranda kilidi sorulması gereken uygulama; yoksa ya da perde zaten öndeyse null. */
    private String sorulacak() throws Exception {
        boolean tusKilidi = tus.isKeyguardLocked(), ilk = true, perdeOnde = false;
        Set<String> onde = new HashSet<>(), adaylar = new LinkedHashSet<>();
        for (Object o : (List<?>) cagir(gorevler(), "getTasks", 12, false, false, Display.INVALID_DISPLAY)) {
            ActivityManager.RunningTaskInfo g = (ActivityManager.RunningTaskInfo) o;
            if (g.topActivity == null || (Integer) cagir(g, "getWindowingMode") == SABITLENMIS) continue;
            // İlk görev en öndekidir; ekran kapalıyken ya da açılış sürerken görünür sayılmayabilir.
            boolean gorunur = (Boolean) g.getClass().getField("isVisible").get(g);
            if (!gorunur && !ilk) continue;
            ilk = false;
            if (g.topActivity.getClassName().equals(KilitEkrani.class.getName())) { perdeOnde = true; continue; }
            // Tuş kilidinin üstünde görünen uygulama arama ya da alarm ekranıdır; önüne geçilmez.
            boolean serbest = tusKilidi && gorunur || aramada(g.topActivity);
            // Görevi başlatan uygulama, üstünde başka uygulamanın küçük penceresi varken arkada görünür.
            for (ComponentName a : new ComponentName[]{g.topActivity, g.baseActivity}) {
                if (a == null) continue;
                onde.add(a.getPackageName());
                if (!serbest) adaylar.add(a.getPackageName());
            }
        }
        long simdi = SystemClock.elapsedRealtime();
        durum.suresiDolan(simdi);
        if (perdeOnde) onde.clear();
        if (ekranAcik && !tusKilidi) durum.onde(onde, simdi);
        if (!perdeOnde) for (String p : adaylar) if (!muaf.contains(p) && durum.sorulmali(p)) return p;
        return null;
    }

    private boolean aramada(ComponentName a) {
        if (ARAMA_EKRANI.matcher(a.getClassName()).find()) return true;
        if (aramadakiler.isEmpty()) return false;
        try { return aramadakiler.containsValue(c.getPackageManager().getPackageUid(a.getPackageName(), 0)); }
        catch (Exception e) { return false; }
    }

    private void perde(String paket) throws Exception {
        Bundle b = new Bundle();
        b.putBinder(KilitEkrani.BEKCI, this);
        Intent i = new Intent().setClassName(c.getPackageName(), KilitEkrani.class.getName())
                .putExtras(b).putExtra(KilitEkrani.PAKET, paket)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION | Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS);
        int s = (Integer) cagir(gorevler(), "startActivityAsUser", null, "com.android.shell", null, i, null, null, null, 0, 0, null, null, 0);
        if (s < 0) kilitHata = "Kilit ekranı açılamadı (" + s + ")";
    }

    /** Hiç kilitlenmeyenler: Vince, ana ekran, telefon, sistem arayüzü ve klavyeler. */
    static Set<String> muaflar(Context c) {
        Set<String> s = new HashSet<>(Arrays.asList(c.getPackageName(), "com.android.systemui", "com.android.phone",
                "com.android.server.telecom", "com.android.incallui", "com.android.dialer", "com.google.android.dialer",
                "com.android.emergency", "com.android.permissioncontroller", "com.google.android.permissioncontroller"));
        try {
            Intent ev = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
            for (android.content.pm.ResolveInfo r : c.getPackageManager().queryIntentActivities(ev, 0))
                if (!r.activityInfo.packageName.equals("com.android.settings")) s.add(r.activityInfo.packageName);
        } catch (RuntimeException ignored) { }
        try {
            android.telecom.TelecomManager t = c.getSystemService(android.telecom.TelecomManager.class);
            s.add(t.getDefaultDialerPackage());
            s.add(t.getSystemDialerPackage());
        } catch (RuntimeException ignored) { }
        try {
            for (android.view.inputmethod.InputMethodInfo m : c.getSystemService(android.view.inputmethod.InputMethodManager.class)
                    .getEnabledInputMethodList()) s.add(m.getPackageName());
        } catch (RuntimeException ignored) { }
        return s;
    }

    private static String neden(Throwable e) {
        while (e.getCause() != null) e = e.getCause();
        return e.getClass().getSimpleName() + ": " + e.getMessage();
    }
}

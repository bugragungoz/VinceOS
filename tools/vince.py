#!/usr/bin/env python3
"""Redmi 5 Plus (vince) için root'suz bakım aracı.

  kontrol   güvenlik koşullarını denetler (salt okur)
  olc       hız ayarlarının o anki değerini gösterir (salt okur)
  debloat   listelerdeki uygulamaları kapatır ya da geri açar
  ayar      animasyon, bulanıklık ve profilli derleme
  guc       işlemci sınırını seçer: tasarruf, dengeli, performans

Yalnız adb kullanır; root, fastboot ve bölüm yazma komutu içermez.
debloat ve ayar, --uygula verilmedikçe yalnız ne yapacağını yazar.
"""
import argparse
import datetime
import os
import re
import subprocess
import sys
import time

KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
LISTELER = os.path.join(KOK, "lists")

ROOT_PAKETLERI = {
    "com.topjohnwu.magisk", "me.weishu.kernelsu", "com.rifsxd.ksunext",
    "com.sukisu.ultra", "me.bmax.apatch",
}

# (ad, yol, kaynağa göre beklenen)
OLCUMLER = [
    ("swappiness", "/proc/sys/vm/swappiness", "100"),
    ("page-cluster", "/proc/sys/vm/page-cluster", "3; kendi kernelimizde 0"),
    ("watermark_scale_factor", "/proc/sys/vm/watermark_scale_factor", "1; kendi kernelimizde 20"),
    ("dirty_ratio", "/proc/sys/vm/dirty_ratio", "99; kendi kernelimizde 20"),
    ("dirty_background_ratio", "/proc/sys/vm/dirty_background_ratio", "50; kendi kernelimizde en çok 20"),
    ("dirty_expire_centisecs", "/proc/sys/vm/dirty_expire_centisecs", "60000; kendi kernelimizde en çok 3000"),
    ("zram algoritması", "/sys/block/zram0/comp_algorithm", "[lz4]"),
    ("zram boyutu", "/sys/block/zram0/disksize", "RAM'in %100'ü"),
    ("I/O zamanlayıcı", "/sys/block/mmcblk0/queue/scheduler", "[bfq]"),
    ("read_ahead_kb", "/sys/block/mmcblk0/queue/read_ahead_kb", "3 GB: 128, 4 GB: 512"),
    ("CPU governor", "/sys/devices/system/cpu/cpufreq/policy0/scaling_governor", "schedutil"),
    ("takas alanı", "/proc/swaps", "yalnız zram0"),
]

ANIMASYON = ("window_animation_scale", "transition_animation_scale", "animator_duration_scale")


class Hata(Exception):
    pass


class Adb:
    def __init__(self, seri=None):
        self.temel = [os.environ.get("ADB", "adb")] + (["-s", seri] if seri else [])

    def _calistir(self, ek, sure):
        try:
            s = subprocess.run(self.temel + ek, stdin=subprocess.DEVNULL, stdout=subprocess.PIPE,
                               stderr=subprocess.STDOUT, timeout=sure)
        except FileNotFoundError:
            raise Hata("adb bulunamadı; Android platform-tools kurulu ve PATH'te olmalı.")
        except subprocess.TimeoutExpired:
            raise Hata("adb zaman aşımına uğradı: " + " ".join(ek))
        return s.returncode, s.stdout.decode("utf-8", "replace").replace("\r", "").strip()

    def shell(self, komut, sure=60):
        return self._calistir(["shell", komut], sure)

    def prop(self, ad):
        return self.shell("getprop " + ad)[1]

    def baglan(self, beklenen):
        kod, durum = self._calistir(["get-state"], 30)
        if kod or durum.splitlines()[-1:] != ["device"]:
            raise Hata("Telefon hazır değil: " + (durum or "yanıt yok"))
        cihaz = {self.prop("ro.product.device"), self.prop("ro.product.vendor.device")} - {""}
        if beklenen not in cihaz:
            raise Hata("Bağlı telefon %s, beklenen %s. İşlem yapılmadı."
                       % (", ".join(sorted(cihaz)) or "bilinmiyor", beklenen))

    def paketler(self, secenek=""):
        kod, cikti = self.shell(("pm list packages --user 0 " + secenek).strip())
        sonuc = {s[8:].strip() for s in cikti.splitlines() if s.startswith("package:")}
        if kod:
            raise Hata("Paket listesi alınamadı: " + cikti)
        return sonuc


# init.vince.guc.rc ile aynı sınırlar (kHz): en düşük, en yüksek
GUC_MODLARI = {
    "tasarruf": ("652800", "1401600"),
    "dengeli": ("652800", "2016000"),
    "performans": ("1401600", "2016000"),
}


def liste_oku(ad):
    """[(paket, gerekli paketler, açıklama)]"""
    sonuc = []
    with open(os.path.join(LISTELER, ad), encoding="utf-8") as f:
        for no, satir in enumerate(f, 1):
            govde, _, aciklama = satir.partition("#")
            if not govde.strip():
                continue
            paket, _, kosul = govde.partition("|")
            kosul = kosul.strip()
            if kosul and not kosul.startswith("gerekli:"):
                raise Hata("%s:%d anlaşılamadı" % (ad, no))
            gerekli = [p.strip() for p in kosul[len("gerekli:"):].split(",")] if kosul else []
            paket = paket.strip()
            for p in [paket] + gerekli:
                if not re.fullmatch(r"[A-Za-z][\w]*(\.[A-Za-z_][\w]*)*", p):
                    raise Hata("%s:%d geçersiz paket adı: %r" % (ad, no, p))
            sonuc.append((paket, gerekli, aciklama.strip()))
    return sonuc


def debloat_listesi(istege_bagli):
    korunan = {p for p, _, _ in liste_oku("korunan.txt")}
    liste = liste_oku("debloat-guvenli.txt")
    if istege_bagli:
        liste += liste_oku("debloat-istege-bagli.txt")
    cakisan = sorted(korunan & {p for p, _, _ in liste})
    if cakisan:
        raise Hata("Korunan paket debloat listesinde: " + ", ".join(cakisan))
    return liste


def debloat(adb, a):
    liste = debloat_listesi(a.istege_bagli or a.geri_al)
    kurulu, kapali = adb.paketler(), adb.paketler("-d")
    acik = kurulu - kapali
    hatali = 0
    for paket, gerekli, aciklama in liste:
        if a.geri_al:
            if paket not in kapali:
                continue
            komut, beklenen = "pm enable --user 0 " + paket, "new state: enabled"
        else:
            if paket not in acik:
                continue
            if gerekli and not acik & set(gerekli):
                print("atlandı   %s: önce şunlardan biri kurulmalı: %s" % (paket, ", ".join(gerekli)))
                continue
            komut, beklenen = "pm disable-user --user 0 " + paket, "new state: disabled-user"
        if not a.uygula:
            print("yapılacak %s  (%s)" % (komut, aciklama))
            continue
        _, cikti = adb.shell(komut)
        if beklenen in cikti:
            print("tamam     " + paket)
        else:
            hatali += 1
            print("HATA      %s: %s" % (paket, cikti))
    if not a.uygula:
        print("\nDeneme çalışması; telefonda bir şey değişmedi. Uygulamak için --uygula ekle.")
    return 1 if hatali else 0


def ayar(adb, a):
    if a.geri_al:
        komutlar = ["settings delete global " + ad for ad in ANIMASYON + ("disable_window_blurs",)]
        komutlar.append("cmd package compile --reset -a")
    else:
        komutlar = ["settings put global %s 0.5" % ad for ad in ANIMASYON]
        komutlar.append("settings put global disable_window_blurs 1")
        komutlar.append("cmd package compile -m speed-profile -a")
    hatali = 0
    for komut in komutlar:
        if not a.uygula:
            print("yapılacak " + komut)
            continue
        print("çalışıyor " + komut, flush=True)
        kod, cikti = adb.shell(komut, 3600)
        if kod or re.search(r"exception|failure", cikti, re.I):
            hatali += 1
            print("HATA      " + cikti[-500:])
    if not a.uygula:
        print("\nDeneme çalışması; telefonda bir şey değişmedi. Uygulamak için --uygula ekle.")
    return 1 if hatali else 0


def yama_yasi(yama, bugun):
    try:
        return (bugun - datetime.date.fromisoformat(yama)).days
    except ValueError:
        return None


def kontrol(adb, a, bugun=None):
    sonuc = []

    def ekle(durum, ad, deger):
        sonuc.append(durum)
        print("%-6s %-24s %s" % (durum, ad, deger))

    se = adb.shell("getenforce")[1]
    ekle("GEÇTİ" if se == "Enforcing" else "KALDI", "SELinux", se)

    sifre = adb.prop("ro.crypto.state")
    # Özellik root modülüyle değiştirilebilir; bağlama tablosu da şifreleme istemeli.
    tablo = [s for s in adb.shell("cat /vendor/etc/fstab.qcom")[1].splitlines()
             if s.split()[1:2] == ["/data"] and not s.startswith("#")]
    tabloda = bool(tablo) and all("fileencryption=" in s for s in tablo)
    ekle("GEÇTİ" if sifre == "encrypted" and tabloda else "KALDI", "veri şifreleme",
         (sifre or "boş") + ("" if tabloda else "; bağlama tablosunda şifreleme görünmüyor"))

    donanim = "@3.0::IKeymasterDevice/default" in adb.shell("cat /vendor/etc/vintf/manifest.xml")[1]
    ekle("GEÇTİ" if donanim else "KALDI", "donanım anahtarı",
         "keymaster 3.0 kayıtlı" if donanim else "kayıt yok; docs/anahtar-deposu.md")

    izler = sorted(ROOT_PAKETLERI & adb.paketler())
    # Bulunamazsa sabit bir sözcük yazdırılır; boş çıktı "temiz" sayılmaz.
    su = adb.shell("command -v su || echo YOK")[1]
    kimlik = adb.shell("id -u")[1]
    if su != "YOK":
        izler.append("su: " + (su or "yanıt yok"))
    if kimlik != "2000":
        izler.append("adb kimliği: " + (kimlik or "yanıt yok"))
    ekle("KALDI" if izler else "GEÇTİ", "root izi", ", ".join(izler) or "görünmüyor")

    hata = adb.prop("ro.debuggable")
    ekle("GEÇTİ" if hata == "0" else "UYARI", "ro.debuggable", hata or "boş")

    yama = adb.prop("ro.build.version.security_patch")
    yas = yama_yasi(yama, bugun or datetime.date.today())
    ekle("GEÇTİ" if yas is not None and yas <= 90 else "UYARI", "güvenlik yaması",
         "%s (%s gün)" % (yama, "?" if yas is None else yas))

    iz = adb.prop("ro.build.fingerprint")
    ekle("BİLGİ" if "vince" in iz.lower() else "UYARI", "yapı parmak izi", iz)
    ekle("BİLGİ", "önyükleme durumu", adb.prop("ro.boot.verifiedbootstate") or "bildirilmiyor")
    ekle("BİLGİ", "kernel", adb.shell("uname -r")[1])

    print("\nroot izi satırı yalnız bilinen uygulamalara ve su komutuna bakar; gizlenmiş root'u bulamaz.")
    return 1 if "KALDI" in sonuc else 0


def olc(adb, a):
    print("%-24s %-34s %s" % ("ayar", "telefonda", "kaynağa göre beklenen"))
    for ad, yol, beklenen in OLCUMLER:
        kod, deger = adb.shell("cat " + yol)
        if kod or "Permission denied" in deger:
            deger = "okunamadı (root'suz izin yok)"
        print("%-24s %-34s %s" % (ad, " / ".join(" ".join(s.split()) for s in deger.splitlines()), beklenen))
    if not a.uygulama:
        return 0
    if not re.fullmatch(r"[\w.]+", a.uygulama):
        raise Hata("Geçersiz paket adı")
    adb.shell("dumpsys gfxinfo %s reset" % a.uygulama)
    input("\n%s içinde 30 saniye kaydır, sonra Enter'a bas. " % a.uygulama)
    cikti = adb.shell("dumpsys gfxinfo " + a.uygulama)[1]
    satirlar = [s.strip() for s in cikti.splitlines()
                if re.match(r"\s*(Total frames rendered|Janky frames|(50|90|95|99)th percentile):", s)]
    if not satirlar:
        raise Hata("Kare verisi yok; uygulama açık mı?")
    print("\n".join(satirlar))
    return 0


def guc(adb, a):
    sinir = "/sys/devices/system/cpu/cpufreq/policy0/scaling_%s_freq"
    oku = lambda: tuple(adb.shell("cat " + sinir % u)[1].strip() for u in ("min", "max"))
    if a.mod:
        adb.shell("setprop debug.vince.guc " + a.mod)
        time.sleep(1)
        if oku() != GUC_MODLARI[a.mod]:
            print("HATA      %s modu geçmedi; vendor'da init.vince.guc.rc yok olabilir (docs/hiz.md)" % a.mod)
            return 1
    dusuk, yuksek = oku()
    ad = next((m for m, v in GUC_MODLARI.items() if v == (dusuk, yuksek)), "tanınmayan")
    print("güç modu: %s (işlemci %s - %s kHz)" % (ad, dusuk, yuksek))
    return 0


def main(argv=None):
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument("--seri", help="birden çok telefon bağlıysa adb seri numarası")
    p.add_argument("--cihaz", default="vince", help="beklenen cihaz adı (varsayılan: vince)")
    alt = p.add_subparsers(dest="komut", required=True)
    alt.add_parser("kontrol").set_defaults(is_=kontrol)
    o = alt.add_parser("olc")
    o.add_argument("--uygulama", help="kaydırma akıcılığı ölçülecek paket")
    o.set_defaults(is_=olc)
    for ad, is_ in (("debloat", debloat), ("ayar", ayar)):
        s = alt.add_parser(ad)
        s.add_argument("--uygula", action="store_true", help="gerçekten uygula")
        s.add_argument("--geri-al", action="store_true", help="önceki hâle döndür")
        if ad == "debloat":
            s.add_argument("--istege-bagli", action="store_true", help="isteğe bağlı listeyi de kapat")
        s.set_defaults(is_=is_)
    g = alt.add_parser("guc")
    g.add_argument("mod", nargs="?", choices=sorted(GUC_MODLARI), help="yazılmazsa o anki mod gösterilir")
    g.set_defaults(is_=guc)
    a = p.parse_args(argv)
    if hasattr(sys.stdout, "reconfigure"):
        sys.stdout.reconfigure(encoding="utf-8")
    adb = Adb(a.seri)
    try:
        adb.baglan(a.cihaz)
        return a.is_(adb, a)
    except Hata as e:
        print("HATA: %s" % e, file=sys.stderr)
        return 2


if __name__ == "__main__":
    sys.exit(main())

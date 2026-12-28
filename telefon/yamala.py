#!/usr/bin/env python3
"""ROM'un Dialer.apk dosyasına otomatik görüşme kaydı ekler.

python telefon/yamala.py Dialer-asil.apk ARACLAR CIKTI
ARACLAR: smali.jar ve baksmali.jar (github.com/baksmali/smali 3.0.10, *-fat-release.jar)

Özgün imza bloğu korunur, içerik değiştiği için imza artık doğrulanmaz. Android, sistem
bölümündeki uygulamaların içeriğini doğrulamaz; APK yalnız /product içinde çalışır, elle kurulmaz.
"""
import glob
import os
import re
import shutil
import struct
import subprocess
import sys
import zipfile

BU = os.path.dirname(os.path.abspath(__file__))
DENE = "    invoke-static {%s}, Lvince/OtoKayit;->dene(Lcom/android/incallui/call/CallRecorder;)V\n\n"


def calis(*a):
    r = subprocess.run([str(x) for x in a], capture_output=True, text=True, encoding="utf-8", errors="replace")
    if r.returncode:
        sys.exit(f"Hata: {' '.join(map(str, a))[:200]}\n{r.stdout[-1500:]}{r.stderr[-1500:]}")


def degistir(yol, metot, eski, yeni):
    """Yalnız adı verilen metotta, tam bir kez geçen parçayı değiştirir."""
    s = open(yol, encoding="utf-8").read()
    m = re.search(r"\.method [^\n]*" + re.escape(metot) + r".*?\.end method", s, re.S)
    if not m or m[0].count(eski) != 1:
        sys.exit(f"Beklenen kod yok, ROM sürümü değişmiş olabilir: {os.path.basename(yol)} {metot}")
    open(yol, "w", encoding="utf-8", newline="\n").write(s[:m.start()] + m[0].replace(eski, yeni) + s[m.end():])


def yamala(smali):
    kayit = os.path.join(smali, "com/android/incallui/call/CallRecorder")
    degistir(kayit + ".smali", " onCallListChange(", "    :cond_21\n", "    :cond_21\n" + DENE % "p0")
    degistir(kayit + ".smali", " onDisconnect(", "    invoke-virtual {p0}, Lcom/android/incallui/call/CallRecorder;->uninitialize()V\n",
             "    invoke-static {p0}, Lvince/OtoKayit;->bitti(Lcom/android/incallui/call/CallRecorder;)V\n\n"
             "    invoke-virtual {p0}, Lcom/android/incallui/call/CallRecorder;->uninitialize()V\n")
    degistir(kayit + "$1.smali", " onServiceConnected(", "    return-void\n", DENE % "p0" + "    return-void\n")
    ses = "    invoke-virtual {v0, v4}, Landroid/media/MediaRecorder;->setAudioEncoder(I)V\n"
    degistir(os.path.join(smali, "com/android/dialer/callrecord/impl/CallRecorderService.smali"), " startRecordingInternal(", ses,
             ses + "\n    invoke-static {v0, v3}, Lvince/OtoKayit;->kalite(Landroid/media/MediaRecorder;I)V\n")
    # stop() kayıt boşken ya da disk doluyken düz RuntimeException atar; yakalanmazsa kaydedici "kaydediyor" durumunda kalır.
    degistir(os.path.join(smali, "com/android/dialer/callrecord/impl/CallRecorderService.smali"), " stopRecordingInternal(",
             ".catch Ljava/lang/IllegalStateException;", ".catch Ljava/lang/RuntimeException;")
    dur = "    invoke-virtual {v0}, Lcom/android/incallui/call/CallRecorder;->finishRecording()V\n"
    degistir(os.path.join(smali, "com/android/incallui/CallButtonPresenter.smali"), " callRecordClicked(", dur,
             "    invoke-static {}, Lvince/OtoKayit;->elleDurdu()V\n\n" + dur)
    hazir = "    iput-boolean v1, p0, Lcom/android/incallui/CallButtonPresenter;->isInCallButtonUiReady:Z\n"
    dinleyen = "Lcom/android/incallui/call/CallRecorder$RecordingProgressListener;"
    degistir(os.path.join(smali, "com/android/incallui/CallButtonPresenter.smali"), " onInCallButtonUiReady(", hazir, hazir
             + "\n    iget-object p1, p0, Lcom/android/incallui/CallButtonPresenter;->recordingProgressListener:" + dinleyen
             + "\n\n    invoke-static {p1}, Lvince/OtoKayit;->ekranHazir(" + dinleyen + ")V\n")
    ayar = os.path.join(smali, "com/android/dialer/app/settings/DialerSettingsActivity$PrefsFragment.smali")
    s = open(ayar, encoding="utf-8").read()
    ekran = re.findall(r"    invoke-virtual \{p0, \w+\}, [^\n]*;->setPreferenceScreen\([^\n]*\n", s)
    if len(ekran) != 1:
        sys.exit("Ayar ekranı beklenen yerde değil")
    degistir(ayar, " onCreatePreferences(", ekran[0], ekran[0]
             + "\n    invoke-static {p0}, Lvince/OtoKayit;->ayarEkle(Landroidx/preference/PreferenceFragmentCompat;)V\n")


def imza_blogu(veri):
    son = veri.rfind(b"PK\x05\x06")
    dizin = struct.unpack_from("<I", veri, son + 16)[0]
    if veri[dizin - 16:dizin] != b"APK Sig Block 42":
        sys.exit("Özgün APK'da imza bloğu yok")
    boy = struct.unpack_from("<Q", veri, dizin - 24)[0] + 8
    return veri[dizin - boy:dizin]


def main():
    if len(sys.argv) != 4:
        sys.exit(__doc__)
    asil, araclar, cikti = map(os.path.abspath, sys.argv[1:])
    sdk = os.environ.get("ANDROID_HOME") or os.path.join(os.environ.get("LOCALAPPDATA", ""), "Android", "Sdk")
    derleyici = sorted(glob.glob(os.path.join(sdk, "build-tools", "3[5-9]*")))[-1]
    android = sorted(glob.glob(os.path.join(sdk, "platforms", "android-3[6-9]*", "android.jar")))[0]
    is_ = cikti + ".is"
    shutil.rmtree(is_, ignore_errors=True)
    os.makedirs(os.path.join(is_, "sinif"))
    with zipfile.ZipFile(asil) as z:
        if "classes2.dex" in z.namelist():
            sys.exit("Bu APK zaten yamalı ya da birden çok dex içeriyor")
        z.extract("classes.dex", is_)
    calis("java", "-jar", os.path.join(araclar, "baksmali.jar"), "d", os.path.join(is_, "classes.dex"), "-a", "36", "-o", os.path.join(is_, "smali"))
    yamala(os.path.join(is_, "smali"))
    calis("java", "-jar", os.path.join(araclar, "smali.jar"), "a", os.path.join(is_, "smali"), "-a", "29", "-o", os.path.join(is_, "yeni.dex"))
    kaynak = [p for d in ("src", "taslak") for p in glob.glob(os.path.join(BU, d, "**", "*.java"), recursive=True)]
    calis("javac", "-nowarn", "-encoding", "UTF-8", "--release", "17", "-cp", android, "-d", os.path.join(is_, "sinif"), *kaynak)
    calis("java", "-cp", os.path.join(derleyici, "lib", "d8.jar"), "com.android.tools.r8.D8", "--release", "--min-api", "36", "--lib", android,
          "--classpath", os.path.join(is_, "sinif"), "--output", is_ + "/ek.zip", *glob.glob(os.path.join(is_, "sinif", "vince", "*.class")))
    ham = os.path.join(is_, "ham.apk")
    with zipfile.ZipFile(asil) as g, zipfile.ZipFile(ham, "w") as c, zipfile.ZipFile(is_ + "/ek.zip") as ek:
        for i in g.infolist():
            y = zipfile.ZipInfo(i.filename, i.date_time)
            y.compress_type, y.external_attr = i.compress_type, i.external_attr
            c.writestr(y, open(os.path.join(is_, "yeni.dex"), "rb").read() if i.filename == "classes.dex" else g.read(i))
        c.writestr(zipfile.ZipInfo("classes2.dex", (2009, 1, 1, 0, 0, 0)), ek.read("classes.dex"))
    hizali = os.path.join(is_, "hizali.apk")
    calis(os.path.join(derleyici, "zipalign" + (".exe" if os.name == "nt" else "")), "-f", "-P", "16", "4", ham, hizali)
    veri, blok = open(hizali, "rb").read(), imza_blogu(open(asil, "rb").read())
    son = veri.rfind(b"PK\x05\x06")
    dizin = struct.unpack_from("<I", veri, son + 16)[0]
    veri = veri[:dizin] + blok + veri[dizin:son + 16] + struct.pack("<I", dizin + len(blok)) + veri[son + 20:]
    open(cikti, "wb").write(veri)
    if zipfile.ZipFile(cikti).testzip():
        sys.exit("Çıktı bozuk")
    shutil.rmtree(is_)
    print(cikti, len(veri))


if __name__ == "__main__":
    main()

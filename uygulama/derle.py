#!/usr/bin/env python3
"""Vince APK'sını Gradle'sız derler.

Kullanım: python uygulama/derle.py CALISMA_KLASORU ANAHTAR_KLASORU
Çalışma klasörüne resmi APK'ları indirir ve özetlerini denetler. Anahtar klasörü yoksa
yeni imza anahtarı üretir; klasör repoya konmaz ve kaybolursa uygulama güncellenemez.
"""
import glob
import hashlib
import os
import secrets
import shutil
import subprocess
import sys
import urllib.request
import zipfile

BURASI = os.path.dirname(os.path.abspath(__file__))
GH = "https://github.com/"
MAVEN = "https://repo1.maven.org/maven2/dev/rikka/shizuku/"
GOMULU = {
    "shizuku.apk": (GH + "RikkaApps/Shizuku/releases/download/v13.6.0/shizuku-v13.6.0.r1086.2650830c-release.apk",
                    "6e273ab0e991c4e79bc8b1bbb9b9dd739ccac1a8712a541a214078886b7b790f"),
    "sdmaid.apk": (GH + "d4rken-org/sdmaid-se/releases/download/v2.3.0-rc0/eu.darken.sdmse-v2.3.0-rc0-20300000-FOSS-RELEASE.apk",
                   "547dc9a0d4c03c83a7d2e62eaa8e537338858c9e76cbf69715b3ad811ddaaf39"),
    "materialfiles.apk": (GH + "zhanghai/MaterialFiles/releases/download/v1.7.5/app-release-fdroid.apk",
                          "2fe900bf43d725b655008d438f5ca46d0da0f301e3784403b5b96c3fc2df6e8a"),
    "kamera.apk": (GH + "GrapheneOS/Camera/releases/download/95/Camera-95.apk",
                   "7fe4c474a1ce162f0d508191d359e77ec7d18fa435fd6976f65363343e3611ef"),
    "hypatia.apk": (GH + "MaintainTeam/Hypatia/releases/download/v3.18/hypatia_v3.18.apk",
                    "d0e31c8dbb338e61220373be61ee524c8476f39aa2d59517984fe45c5e7576c3"),
    "kumanda.apk": (GH + "iodn/android-ir-blaster/releases/download/v3.5.0/irblaster-arm64-v8a-release.apk",
                    "4485db6f8f9aa7b38463336afd0291880efdcfb1be592807d4f3e27d0a7e38dd"),
}
KIT = {ad + ".aar": (MAVEN + "%s/13.1.5/%s-13.1.5.aar" % (ad, ad), ozet) for ad, ozet in (
    ("api", "4def9bde498ef8626614c2fc5db9af4749c86f16f6c33e3f5658d35e70bab59b"), ("provider", "b0f18cd9812464ec171c53cac93a819fe411718a3965c311f01eb4de265381b3"), ("aidl", "33fe7191cdd69fcb66d649264f3b0c47acb2f3d6343afc05b98dbbff6f221963"), ("shared", "4659642c9339be0a26e9c65bb8648f7ad6d8f4a465f557993ccbc78802381635"))}


def indir(klasor, liste):
    os.makedirs(klasor, exist_ok=True)
    for ad, (adres, ozet) in liste.items():
        yol = os.path.join(klasor, ad)
        if not os.path.exists(yol):
            urllib.request.urlretrieve(adres, yol)
        with open(yol, "rb") as f:
            if hashlib.sha256(f.read()).hexdigest() != ozet:
                sys.exit("HATA: %s özeti tutmuyor; dosyayı silip yeniden dene." % yol)


def main():
    if len(sys.argv) != 3:
        sys.exit(__doc__)
    is_, anahtar = map(os.path.abspath, sys.argv[1:])
    sdk = os.environ.get("ANDROID_HOME") or os.path.expandvars(r"%LOCALAPPDATA%\Android\Sdk")
    kit = sorted(glob.glob(os.path.join(sdk, "build-tools", "*")))[-1]
    android = os.path.join(sdk, "platforms", "android-36", "android.jar")
    exe = ".exe" if os.name == "nt" else ""
    arac = lambda ad: os.path.join(kit, ad + exe)
    jar = lambda ad: os.path.join(kit, "lib", ad + ".jar")

    def calis(*k, **s):
        subprocess.run([str(x) for x in k], check=True, **s)

    indir(os.path.join(is_, "gomulu"), GOMULU)
    fazla = set(os.listdir(os.path.join(is_, "gomulu"))) - set(GOMULU)
    if fazla:
        sys.exit(f"gomulu klasöründe listede olmayan dosya var: {sorted(fazla)}")
    indir(os.path.join(is_, "kit"), KIT)
    ara = os.path.join(is_, "ara")
    shutil.rmtree(ara, ignore_errors=True)
    for k in ("gen", "sinif", "dex", "jar"):
        os.makedirs(os.path.join(ara, k))
    jarlar = []
    for ad in KIT:
        with zipfile.ZipFile(os.path.join(is_, "kit", ad)) as z:
            yol = os.path.join(ara, "jar", ad[:-4] + ".jar")
            with open(yol, "wb") as f:
                f.write(z.read("classes.jar"))
            jarlar.append(yol)

    src = os.path.join(BURASI, "src")
    calis(arac("aapt2"), "compile", "--dir", os.path.join(BURASI, "res"), "-o", os.path.join(ara, "res.zip"))
    ham = os.path.join(ara, "ham.apk")
    calis(arac("aapt2"), "link", "-o", ham, "-I", android, "--manifest", os.path.join(BURASI, "AndroidManifest.xml"),
          "--java", os.path.join(ara, "gen"), "-A", os.path.join(is_, "gomulu"), "-0", "apk", os.path.join(ara, "res.zip"))
    for f in glob.glob(os.path.join(src, "**", "*.aidl"), recursive=True):  # tek tek: aidl ikinci dosyayı çıktı sanıp ezer
        calis(arac("aidl"), "-I" + src, "-o" + os.path.join(ara, "gen"), f)
    java = glob.glob(os.path.join(src, "**", "*.java"), recursive=True) + glob.glob(os.path.join(ara, "gen", "**", "*.java"), recursive=True)
    calis("javac", "-nowarn", "-encoding", "UTF-8", "--release", "17", "-cp", os.pathsep.join([android] + jarlar),
          "-d", os.path.join(ara, "sinif"), *java)
    siniflar = glob.glob(os.path.join(ara, "sinif", "**", "*.class"), recursive=True)
    calis("java", "-Xmx1g", "-cp", jar("d8"), "com.android.tools.r8.D8", "--release", "--min-api", "33", "--lib", android,
          "--output", os.path.join(ara, "dex"), *(siniflar + jarlar))
    with zipfile.ZipFile(ham, "a", zipfile.ZIP_DEFLATED) as z:
        for d in sorted(glob.glob(os.path.join(ara, "dex", "*.dex"))):
            z.write(d, os.path.basename(d))
    hizali = os.path.join(ara, "hizali.apk")
    calis(arac("zipalign"), "-f", "-P", "16", "4", ham, hizali)

    depo, parola = os.path.join(anahtar, "merkez.p12"), os.path.join(anahtar, "parola.txt")
    if not os.path.exists(depo):
        os.makedirs(anahtar, exist_ok=True)
        with open(parola, "w") as f:
            f.write(secrets.token_urlsafe(24))
        ortam = dict(os.environ)
        with open(parola) as f:
            ortam["MERKEZ_PAROLA"] = f.read()
        ev = [x.split("=", 1)[1].strip() for x in subprocess.run(["java", "-XshowSettings:properties", "-version"],
              capture_output=True, text=True).stderr.splitlines() if "java.home" in x][0]
        calis(os.path.join(ev, "bin", "keytool" + exe), "-genkeypair", "-keystore", depo, "-storetype", "PKCS12", "-alias", "merkez", "-keyalg", "RSA",
              "-keysize", "4096", "-validity", "10950", "-dname", "CN=Vince Merkez", "-storepass:env", "MERKEZ_PAROLA", env=ortam)
    sonuc = os.path.join(is_, "vince.apk")
    calis("java", "-jar", jar("apksigner"), "sign", "--ks", depo, "--ks-key-alias", "merkez", "--ks-pass", "file:" + parola,
          "--v4-signing-enabled", "false", "--out", sonuc, hizali, stderr=subprocess.DEVNULL)
    calis("java", "-jar", jar("apksigner"), "verify", "--min-sdk-version", "33", sonuc, stderr=subprocess.DEVNULL)
    with open(sonuc, "rb") as f:
        print("%s  %s  %.1f MB" % (hashlib.sha256(f.read()).hexdigest(), sonuc, os.path.getsize(sonuc) / 1048576))


if __name__ == "__main__":
    main()

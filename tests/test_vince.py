"""Telefon gerekmez: python3 -m unittest discover -s tests"""
import contextlib
import datetime
import io
import os
import sys
import unittest
from unittest import mock

sys.path.insert(0, os.path.join(os.path.dirname(__file__), "..", "tools"))
import anahtar_blogu  # noqa: E402
import sifre_blogu  # noqa: E402
import vince  # noqa: E402

FSTAB = "/dev/block/by-name/userdata\t/data\t%s\tnoatime\tlatemount,wait,check,%squota,formattable\n"
FBE = "fileencryption=aes-256-xts:aes-256-cts:v2,"

TEMIZ = {
    "getenforce": "Enforcing", "id -u": "2000", "uname -r": "4.19.325-perf",
    "command -v su || echo YOK": "YOK",
    "getprop ro.crypto.state": "encrypted", "getprop ro.debuggable": "0",
    "cat /vendor/etc/fstab.qcom": FSTAB % ("f2fs", FBE) + FSTAB % ("ext4", FBE),
    "cat /vendor/etc/vintf/manifest.xml": "<fqname>@3.0::IKeymasterDevice/default</fqname>",
    "getprop ro.build.version.security_patch": "2026-08-01",
    "getprop ro.build.fingerprint": "Xiaomi/vince/vince:16/x",
}


class SahteAdb(vince.Adb):
    def __init__(self, yanit=None, kurulu=(), kapali=(), cihaz="vince"):
        super().__init__()
        self.yanit = dict(yanit or {})
        self.kurulu, self.kapali = set(kurulu), set(kapali)
        self.cihaz, self.yazan = cihaz, []

    def _calistir(self, ek, sure):
        if ek == ["get-state"]:
            return 0, "device"
        k = ek[1]
        if k in self.yanit:
            return 0, self.yanit[k]
        if k == "getprop ro.product.device":
            return 0, self.cihaz
        if k.startswith("getprop"):
            return 0, ""
        if k.startswith("pm list packages"):
            return 0, "\n".join("package:" + p for p in (self.kapali if k.endswith("-d") else self.kurulu))
        self.yazan.append(k)
        if k.startswith("pm disable-user"):
            self.kapali.add(k.split()[-1])
            return 0, "Package x new state: disabled-user"
        if k.startswith("pm enable"):
            self.kapali.discard(k.split()[-1])
            return 0, "Package x new state: enabled"
        return 0, ""


def calistir(adb, *arg):
    cikti = io.StringIO()
    with mock.patch.object(vince, "Adb", lambda seri: adb), \
            contextlib.redirect_stdout(cikti), contextlib.redirect_stderr(cikti):
        kod = vince.main(list(arg))
    return kod, cikti.getvalue()


class Listeler(unittest.TestCase):
    def test_listeler_okunur_ve_korunanla_cakismaz(self):
        adlar = [p for p, _, _ in vince.debloat_listesi(True)]
        self.assertEqual(len(adlar), len(set(adlar)))

    def test_korunan_paket_listeye_girerse_durur(self):
        gercek = vince.liste_oku

        def bozuk(ad):
            ek = [("com.google.android.gms", [], "")] if ad == "debloat-guvenli.txt" else []
            return gercek(ad) + ek
        with mock.patch.object(vince, "liste_oku", bozuk), self.assertRaises(vince.Hata):
            vince.debloat_listesi(False)


class Debloat(unittest.TestCase):
    def test_varsayilan_hicbir_sey_degistirmez(self):
        for komut in ("debloat", "ayar"):
            adb = SahteAdb(kurulu=["com.android.egg"])
            self.assertEqual(calistir(adb, komut)[0], 0)
            self.assertEqual(adb.yazan, [])

    def test_uygula_ve_geri_al(self):
        adb = SahteAdb(kurulu=["com.android.egg", "com.android.dialer", "org.lineageos.recorder"])
        self.assertEqual(calistir(adb, "debloat", "--uygula")[0], 0)
        self.assertEqual(adb.kapali, {"com.android.egg"})
        calistir(adb, "debloat", "--uygula", "--istege-bagli")
        self.assertEqual(adb.kapali, {"com.android.egg", "org.lineageos.recorder"})
        self.assertEqual(calistir(adb, "debloat", "--uygula", "--geri-al")[0], 0)
        self.assertEqual(adb.kapali, set())

    def test_yerine_gecen_uygulama_yoksa_kapatilmaz(self):
        adb = SahteAdb(kurulu=["org.lineageos.jelly", "com.android.chrome"], kapali=["com.android.chrome"])
        self.assertIn("atlandı", calistir(adb, "debloat", "--uygula", "--istege-bagli")[1])
        self.assertEqual(adb.yazan, [])
        adb.kapali.clear()
        calistir(adb, "debloat", "--uygula", "--istege-bagli")
        self.assertEqual(adb.kapali, {"org.lineageos.jelly"})

    def test_reddedilen_komut_hata_sayilir(self):
        adb = SahteAdb({"pm disable-user --user 0 com.android.egg": "SecurityException"}, ["com.android.egg"])
        self.assertEqual(calistir(adb, "debloat", "--uygula")[0], 1)

    def test_baska_telefona_dokunmaz(self):
        adb = SahteAdb(kurulu=["com.android.egg"], cihaz="mido")
        self.assertEqual(calistir(adb, "debloat", "--uygula")[0], 2)
        self.assertEqual(adb.yazan, [])


class Kontrol(unittest.TestCase):
    def sonuc(self, kurulu=(), **degisen):
        yanit = dict(TEMIZ)
        yanit.update(degisen.get("yanit", {}))
        return calistir(SahteAdb(yanit, kurulu), "kontrol")

    def test_temiz_telefon_gecer(self):
        self.assertEqual(self.sonuc()[0], 0)

    def test_her_kosul_tek_basina_birakir(self):
        for yanit in ({"getenforce": "Permissive"}, {"getprop ro.crypto.state": "unencrypted"},
                      {"getprop ro.crypto.state": ""}, {"id -u": "0"},
                      {"cat /vendor/etc/fstab.qcom": FSTAB % ("f2fs", FBE) + FSTAB % ("ext4", "")},
                      {"cat /vendor/etc/fstab.qcom": "Permission denied"},
                      {"cat /vendor/etc/vintf/manifest.xml": "<fqname>@4.0::IKeymasterDevice/default</fqname>"},
                      {"command -v su || echo YOK": "/system/bin/su"},
                      {"command -v su || echo YOK": ""}):
            with self.subTest(yanit):
                self.assertEqual(self.sonuc(yanit=yanit)[0], 1)
        self.assertEqual(self.sonuc(kurulu=["me.weishu.kernelsu"])[0], 1)

    def test_yama_yasi(self):
        self.assertEqual(vince.yama_yasi("2026-08-01", datetime.date(2026, 8, 31)), 30)
        self.assertIsNone(vince.yama_yasi("", datetime.date(2026, 8, 31)))


class SifreBlogu(unittest.TestCase):
    ASIL = ("".join(FSTAB % (t, "") for t in ("f2fs", "ext4"))
            + "".join("# FBE " + FSTAB % (t, "fileencryption=aes-256-xts,") for t in ("f2fs", "ext4"))).encode()

    def goruntu(self, konum, tablo):
        return (b"x" * (konum - 1) + b"\n" + tablo).ljust(4 * 4096, b"\n")

    def test_yalniz_data_satirlari_degisir(self):
        no, ozgun, yeni = sifre_blogu.yamala(self.goruntu(4096 + 500, self.ASIL + b"/dev/son\n"))
        self.assertEqual((no, len(yeni)), (1, 4096))
        self.assertEqual(yeni[:500], ozgun[:500])
        self.assertEqual(yeni[500 + len(self.ASIL):], ozgun[500 + len(self.ASIL):])
        etkin = [s for s in yeni[500:].decode().splitlines() if "/data" in s and not s.startswith("#")]
        self.assertEqual(len(etkin), 2)
        self.assertTrue(all(FBE in s for s in etkin))

    def test_beklenmeyen_goruntu_reddedilir(self):
        for g in (self.goruntu(500, b""), self.goruntu(4096 - 50, self.ASIL),
                  self.goruntu(500, self.ASIL.replace(b"check,quota", b"quota")),
                  self.goruntu(500, self.ASIL + self.ASIL),
                  self.goruntu(500, (FSTAB % ("ext4", FBE)).encode())):
            with self.assertRaises(sifre_blogu.Hata):
                sifre_blogu.yamala(g)


class AnahtarBlogu(unittest.TestCase):
    A, B = (eski for eski, _ in anahtar_blogu.DEGISIM)

    def test_iki_blok_degisir(self):
        g = (b"x" * 100 + self.A).ljust(4096, b"y") + (b"x" * 7 + self.B).ljust(4096, b"y")
        sonuc = anahtar_blogu.yamala(g)
        self.assertEqual([no for no, _, _ in sonuc], [0, 1])
        for (_, ozgun, yeni), (eski, yerine) in zip(sonuc, anahtar_blogu.DEGISIM):
            self.assertEqual(len(yeni), 4096)
            self.assertEqual(yeni.replace(yerine, eski), ozgun)

    def test_beklenmeyen_goruntu_reddedilir(self):
        iki = self.B.rjust(4096, b"x")
        for g in (b"x" * 8192, self.A.ljust(4096), self.A.ljust(4096) * 2 + iki,
                  b"x" * 4090 + self.A.ljust(4096) + iki, self.A + self.B):
            with self.assertRaises(anahtar_blogu.Hata):
                anahtar_blogu.yamala(g)


class Guc(unittest.TestCase):
    YOL = "cat /sys/devices/system/cpu/cpufreq/policy0/scaling_%s_freq"

    def calis(self, dusuk, yuksek, mod):
        adb = SahteAdb({self.YOL % "min": dusuk, self.YOL % "max": yuksek})
        with mock.patch.object(vince.time, "sleep"), contextlib.redirect_stdout(io.StringIO()) as c:
            return vince.guc(adb, mock.Mock(mod=mod)), c.getvalue()

    def test_mod_gecince_basarili(self):
        self.assertEqual(self.calis("652800", "1401600", "tasarruf")[0], 0)

    def test_mod_gecmezse_hata(self):
        self.assertEqual(self.calis("652800", "2016000", "performans")[0], 1)

    def test_yalniz_gosterir(self):
        self.assertIn("dengeli", self.calis("652800", "2016000", None)[1])


if __name__ == "__main__":
    unittest.main()

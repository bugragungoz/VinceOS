"""Telefon gerekmez: python3 -m unittest discover -s tests"""
import contextlib
import datetime
import io
import os
import sys
import unittest
from unittest import mock

sys.path.insert(0, os.path.join(os.path.dirname(__file__), "..", "tools"))
import vince  # noqa: E402

TEMIZ = {
    "getenforce": "Enforcing", "id -u": "2000", "uname -r": "4.19.325-perf",
    "command -v su || echo YOK": "YOK",
    "getprop ro.crypto.state": "encrypted", "getprop ro.debuggable": "0",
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
                      {"command -v su || echo YOK": "/system/bin/su"},
                      {"command -v su || echo YOK": ""}):
            with self.subTest(yanit):
                self.assertEqual(self.sonuc(yanit=yanit)[0], 1)
        self.assertEqual(self.sonuc(kurulu=["me.weishu.kernelsu"])[0], 1)

    def test_yama_yasi(self):
        self.assertEqual(vince.yama_yasi("2026-08-01", datetime.date(2026, 8, 31)), 30)
        self.assertIsNone(vince.yama_yasi("", datetime.date(2026, 8, 31)))


if __name__ == "__main__":
    unittest.main()

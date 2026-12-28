#!/usr/bin/env python3
"""ROM'un vendor görüntüsünden, /data şifrelemesini açan tek bloğu üretir.

Kullanım: python tools/sifre_blogu.py vendor.img CIKTI_KLASORU
Telefona yazmaz. Adımlar: docs/sifreleme.md
"""
import hashlib
import os
import sys

BLOK = 4096
SATIR = b"/dev/block/by-name/userdata\t"
KAPALI = b"# FBE /dev/block"
ESKI = "latemount,wait,check,quota,formattable"
YENI = "latemount,wait,check,fileencryption=aes-256-xts:aes-256-cts:v2,quota,formattable"


class Hata(Exception):
    pass


def yamala(veri):
    """(blok no, özgün blok, şifreli blok). Tablo beklenenden farklıysa Hata verir."""
    if YENI.encode() in veri:
        raise Hata("Bu görüntüde şifreleme zaten açık.")
    bas = veri.find(SATIR)
    ilk = veri.find(KAPALI, bas)
    ikinci = veri.find(KAPALI, ilk + 1)
    son = veri.find(b"\n", ikinci) + 1
    if min(bas, ilk, ikinci) < 0 or not son or son - bas > 900 or veri.find(SATIR, son) >= 0:
        raise Hata("Bağlama tablosu beklenen biçimde değil; elle incele.")
    satirlar = veri[bas:son].decode("ascii").splitlines()
    if len(satirlar) != 4 or any(ESKI not in s for s in satirlar[:2]):
        raise Hata("/data satırları beklenen biçimde değil; elle incele.")
    if bas // BLOK != (son - 1) // BLOK:
        raise Hata("Tablo iki bloğa yayılmış; bu araç yalnız tek blok yazar.")
    # Kapatılmış iki satırın yeri kullanılır; dosya boyutu değişmez.
    govde = "".join(s.replace(ESKI, YENI) + "\n" for s in satirlar[:2]).encode()
    dolgu = son - bas - len(govde)
    if dolgu < 1:
        raise Hata("Yeni satırlar sığmıyor.")
    govde += b"#" * (dolgu - 1) + b"\n"
    no = bas // BLOK
    ozgun = bytes(veri[no * BLOK:(no + 1) * BLOK])
    k = bas - no * BLOK
    return no, ozgun, ozgun[:k] + govde + ozgun[k + len(govde):]


def main(arg=None):
    arg = sys.argv[1:] if arg is None else arg
    if len(arg) != 2:
        print(__doc__)
        return 2
    try:
        with open(arg[0], "rb") as f:
            no, ozgun, sifreli = yamala(f.read())
        os.makedirs(arg[1], exist_ok=True)
        print("blok numarası: %d" % no)
        for ad, blok in (("blok-asil.bin", ozgun), ("blok-fbe.bin", sifreli)):
            with open(os.path.join(arg[1], ad), "wb") as f:
                f.write(blok)
            print("%s  %s" % (hashlib.sha256(blok).hexdigest(), ad))
    except (Hata, OSError) as h:
        print("HATA: %s" % h, file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())

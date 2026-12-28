#!/usr/bin/env python3
"""ROM'un vendor görüntüsünden, donanım anahtar deposunu açan iki bloğu üretir.

Kullanım: python tools/anahtar_blogu.py vendor.img CIKTI_KLASORU
Telefona yazmaz. Neden ve adımlar: docs/anahtar-deposu.md
"""
import hashlib
import os
import sys

BLOK = 4096
# (dosyada tek kez geçen metin, yenisi); uzunluklar eşit olmalı
DEGISIM = (
    (b"        <fqname>@4.0::IKeymasterDevice/default</fqname>\n",
     b"        <fqname>@3.0::IKeymasterDevice/default</fqname>\n"),
    (b"    interface android.hardware.keymaster@4.0::IKeymasterDevice default\n    class early_hal\n",
     b"    interface android.hardware.keymaster@4.0::IKeymasterDevice default\n    disabled       \n"),
)


class Hata(Exception):
    pass


def yamala(veri):
    """[(blok no, özgün blok, yeni blok)]. Görüntü beklenenden farklıysa Hata verir."""
    sonuc = []
    for eski, yeni in DEGISIM:
        yer = veri.find(eski)
        if yer < 0 or veri.find(eski, yer + 1) >= 0:
            raise Hata("Beklenen satır görüntüde tam bir kez geçmiyor: %s" % eski.split(b"\n")[0].decode().strip())
        no = yer // BLOK
        if no != (yer + len(eski) - 1) // BLOK:
            raise Hata("Satır iki bloğa yayılmış; elle incele.")
        ozgun = bytes(veri[no * BLOK:(no + 1) * BLOK])
        sonuc.append((no, ozgun, ozgun.replace(eski, yeni)))
    if sonuc[0][0] == sonuc[1][0]:
        raise Hata("İki değişiklik aynı blokta; elle incele.")
    return sonuc


def main(arg=None):
    arg = sys.argv[1:] if arg is None else arg
    if len(arg) != 2:
        print(__doc__)
        return 2
    try:
        with open(arg[0], "rb") as f:
            bloklar = yamala(f.read())
        os.makedirs(arg[1], exist_ok=True)
        for no, ozgun, yeni in bloklar:
            print("blok numarası: %d" % no)
            for ad, blok in (("km-%d-asil.bin" % no, ozgun), ("km-%d-yeni.bin" % no, yeni)):
                with open(os.path.join(arg[1], ad), "wb") as f:
                    f.write(blok)
                print("%s  %s" % (hashlib.sha256(blok).hexdigest(), ad))
    except (Hata, OSError) as h:
        print("HATA: %s" % h, file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())

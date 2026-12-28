# Veri şifreleme

ROM'un kaynağında `/data` şifrelenmeden bağlanıyor. Şifreli satırlar yazılmış ama `# FBE` ile kapatılmış (`rootdir/etc/fstab.qcom`, hem `a16/master` hem `lineage-22.2` dalında). Tek fark bir seçenek:

```
latemount,wait,check,quota,formattable                              # bugün
latemount,wait,check,fileencryption=aes-256-xts,quota,formattable   # kapatılmış satır
```

Sonucu: telefon çalınırsa recovery'den dosyalara ekran kilidi bilinmeden ulaşılabilir. Banka kullanılan telefonda kabul edilmemeli.

## Neden kernelle ya da ayarla çözülmüyor

Bu tablo ROM'un `vendor` bölümünde. Bölüm salt okunur EROFS; değiştirmek için `vendor`'ı yeniden üretmek ve veriyi tamamen silmek gerekir. Kernelde dosya şifreleme desteği açık, eski LineageOS 20 ve 21 ağaçlarında şifreleme de açıktı.

## Yol

1. Geliştiriciye neden kapattığını sor. Bilinen bir hata varsa boşuna uğraşılmaz; düzeltilmiş yapı en temiz çözüm.
2. Olmazsa yalnız `vendor` yeniden üretilir ve boştaki vince'te denenir. Bu repoda henüz yapılmadı.

Başarı ölçütü `vince.py kontrol` çıktısında `veri şifreleme` satırının GEÇTİ olması ve telefonun birkaç yeniden başlatmada ekran kilidiyle sorunsuz açılması.

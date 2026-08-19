# FMNA+ Warehouse Mobile

`warehouse.fmnaplus.com` operasyonları için WebView kullanmayan yerel Android uygulaması.

## Özellikler

- FMNA API ile kullanıcı girişi ve kalıcı oturum
- Rol bazlı depo modülleri
- Dashboard, San Antonio, Laredo, müşteri envanteri, Monterrey, iadeler ve görevler
- Barkod okuyucunun klavye girdisiyle arama (tarama sonrası Enter)
- Yerel kayıt kartları, detay görünümü ve API sayfalama
- Zebra QLN420 ile Bluetooth Classic/SPP bağlantısı
- Depo kaydından veya yazıcı ekranından ZPL etiket yazdırma
- Son kullanılan yazıcı adresini saklama

## Zebra kurulumu

1. Android Bluetooth ayarlarında QLN420 ile eşleştirme yapın.
2. Uygulamada **Zebra Yazıcı** ekranını açıp Bluetooth iznini verin.
3. Yazıcıyı seçip **Bağlan** düğmesine basın.
4. Bir depo kaydına dokunup **Etiket Yazdır** seçeneğini kullanın.

Yazıcı ZPL modunda olmalıdır. Bağlantı Bluetooth Serial Port Profile UUID'sini kullanır.

## Derleme

Android Studio ile projeyi açın veya Windows'ta:

```powershell
$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'
.\gradlew.bat assembleDebug
```

Debug APK: `app/build/outputs/apk/debug/app-debug.apk`

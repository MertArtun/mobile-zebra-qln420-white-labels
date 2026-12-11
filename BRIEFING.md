# Zebra QLn420 ve beyaz etiket rulosu: brifing

Tarih: 2026-12-11. Dal: `fix/printer-calibration-status`, taban `feat/mobile-single-add-package` (`4fc60ef`, sürüm 4.27).

Durum: inceleme bitti, kod yazıldı, deneme APK'sı çıktı. **Hiçbir şey gerçek bir yazıcıda ya da telefonda denenmedi.** İlk gerçek deneme depodaki arkadaşın yapacağı denemedir.

## 1. Kısa özet

- Depo, arkası siyah işaretli etiket rulolarından tamamen beyaz, kalıp kesimli rulolara geçti. Bundan sonra QLn420'ler etiketleri kaydırarak, aralara boş etiket atarak ya da deneme etiketini yarım basarak çalışmaya başladı.
- Tetikleyici kâğıt değişimi. QLn420 fabrika ayarında etiketin başını arkadaki siyah işaretten bulur. Beyaz ruloda işaret yok; yazıcının etiketler arasındaki boşluğa göre çalışması için **her yazıcıda** ayrı kurulum gerekir.
- Asıl neden henüz ayrılmadı. Dört aday var (bölüm 3). Fotoğraflar bunları birbirinden ayırmaya yetmiyor; ancak yazıcının başında yapılacak bir deneme ayırır.
- Bu yüzden önce **ölçmeye** karar verdik. Uygulamaya bir "Diagnostics / Diagnóstico" bölümü ekledik. Yazıcının ayarlarını okuyor, iki kısa deneme yaptırıyor, sonuçları tek metinde topluyor; arkadaş "Copy all" ile WhatsApp'tan gönderiyor.
- Ayrıca uygulamanın "Calibrate labels / Calibrar etiquetas" düğmesini güvenli hâle getirdik. Artık ölçtüğü boyu kontrol ediyor, saçma bir değeri kaydetmiyor.
- Kod, gerçek uygulamanın yanına ayrı kurulan bir deneme APK'sı olarak çıktı ("FMNA+ Zebra TEST"). Gerçek uygulamaya ve güncelleme sistemine dokunmuyor.

## 2. Ana problem

### 2.1 Ne oldu

Sahadan 6 fotoğraf geldi. Öne çıkanlar:

- **Fotoğraf 1:** basılı kargo etiketi, ardından 3 boş etiket, sonra yine basılı kargo etiketi; son baskıdan sonra yaklaşık bir etiket fazla sürülmüş. Baskılar etikete oturuyor, sorun aradaki fazladan ilerleme.
- **Fotoğraf 3–4:** bir yazıcının ayar raporu. Kâğıt tipi `Gap/Notch` (boşluk), etiket boyu `1218` nokta, baskı modu `Tear Off`. Sensör eşikleri fabrika değerinde (50 ve 70).
- **Fotoğraf 6:** üç ince şerit. Bunlar uygulamanın "0000" deneme etiketinin yalnızca üst 26,5 mm'si (QR kodu yeniden üretilerek doğrulandı; görünen 15 hücrenin 15'i tutuyor). Yani yazıcı 1218 satırlık etiketin yalnızca ≈212 satırını basmış ve her denemede kâğıdı ≈52 mm ilerletmiş. Etiketler arasındaki boşluğa görünür bir tepki yok.

### 2.2 Kâğıt değişimi neden bu kadar önemli

| | Eski rulo (siyah işaretli) | Yeni rulo (beyaz, kalıp kesimli) |
|---|---|---|
| Yazıcı etiket başını nasıl bulur | Arkadaki siyah işareti yansımalı sensörle görür | Etiketler arası ≈3,3–3,6 mm boşluğu geçirgen sensörle görür |
| QLn420 fabrika ayarı | Hazır (varsayılan MARK) | Kurulum şart: boşluk modu, doğru sensör, doğru etiket boyu |
| Ayar nerede tutulur | Yazıcıda | Yazıcıda **ve** her telefonda (uygulama her baskıda kendi profilindeki kâğıt tipini yazıcıya yeniden gönderir) |

Sonuç: aynı yazıcıya iki telefon farklı profille basıyorsa, yazıcı her baskıda mod değiştirebilir. Bir yazıcıyı düzeltmek, o yazıcıya basan bütün telefonları düzeltmek demek değil.

### 2.3 Neden "sensör bu kâğıdı göremiyor" demedik

İncelemenin başında bu varsayımı öne koymuştuk. Eleştiri turu kanıtla desteklenmediğini gösterdi:

- Rapor anında sensör etiketi 140 okuyor, eşik 50; eşikten uzak. Bilinmeyen tek şey boşluğun okuması.
- Sensör hiçbir şey görmeseydi kalibrasyon 212 gibi kısa bir boy değil, "sürekli kâğıt" sonucu verirdi.
- İnce beyaz etiketin QLn'de çalışmadığını söyleyen bir kaynak bulunamadı. Zebra forumundaki benzer şikâyetlerin hepsi ayar ya da etiket boyu çıktı.

Bu yüzden dört aday sırasız duruyor.

## 3. Olası nedenler

| # | Aday | Lehine | Nasıl ayrılır |
|---|---|---|---|
| K1 | Yazıcı ya da telefon ayarı yanlış: yazıcı hâlâ siyah işaret modunda, sensör yansımalı kalmış, saklı etiket boyu yanlış (212), baskı modu `CORTADOR` (kesici), ya da telefonun o yazıcı için sakladığı kâğıt tipi "Marca negra" | Kurulum yolu gerçek yazıcıda hiç sınanmadı; forum vakalarının hepsi ayar | "Read Zebra settings" çıktısı + gerçek uygulamanın ayar ekranının görüntüsü |
| K2 | Basılan görüntü etiketle aynı boyda, kenar payı yok (1218 satır; 152,4 mm etiket 1219 nokta, 150 mm etiket 1199 nokta) | QLn kılavuzu "etiket atlıyor" için "baskı alanı etiketi aşmasın" diyor; fotoğraf 1'e uyuyor | 10 etiket denemesinde aralarda boş etiket çıkıyorsa, `Alto de etiqueta`'yı 4 mm kısaltıp yinelemek |
| K3 | Boşluk sensörü bu kâğıdın boşluğunu seçemiyor | Kâğıt ince ve ışık geçiriyor; eşik fabrika değerinde | FEED denemesinde boşluk sayacının artmaması (ayarlar doğruyken) |
| K4 | Uygulamanın eski "Calibrar etiquetas" düğmesi yanlış değer bırakıyor: sonucu okumadan kaydediyor, ölü bağlantıyı kullanabiliyor, siyah işaretli ruloda bile boşluk moduna zorluyor | 212'nin kaynağı olabilir; V68 yazılımı, mobil yazıcılarda kalibrasyon değerlerinin kapat/aç sonrası saklanmasını düzelten Zebra güncellemesini almadı | Okunan `zpl.label_length` değeri; yeni kalibrasyon akışının sonucu |

Diğer olasılıklar: kâğıt yazıcının sınırları dışında (kalınlığı bilinmiyor; QLn420 0,061–0,190 mm kabul ediyor) ya da sensör penceresi kirli.

## 4. Neden bu yolu seçtik

Karar zinciri:

1. **Araştırma.** Yedi kişilik bir ajan ekibi çalıştı: fotoğraf ölçümü, sensör belgeleri, kâğıt ve arıza araştırması, ZPL anlamı, uygulama kodu incelemesi, kaynak doğrulama ve eleştiri. Eleştiri turu ilk varsayımı düzeltti (bölüm 2.3). Ayrıntı: [`docs/white-label-rolls/investigation/00-rapor.md`](docs/white-label-rolls/investigation/00-rapor.md).
2. **İlk plan: sahada elle deneme.** Arkadaşa yazıcı menülerini okutmak, ayar raporlarını fotoğraflatmak, bilgisayarla ham komut göndermek. Sorunları:
   - Uzun ve hataya açık. Arkadaş teknisyen değil; menüler İspanyolca olabilir.
   - Ham komut için Windows bilgisayar gerekiyor. Zebra'nın Android kurulum uygulaması QLn'i desteklemiyor.
   - Sonuçlar fotoğrafla gelir, yorumlaması zor.
3. **İkinci adım: düzeltmeleri kendi uygulamamızda denetmek.** Yazıcı gerektirmeden yazılabilecek düzeltmeleri yazdık. Gerçek uygulamanın güncellemesi şu an mümkün değil:
   - Güncelleyici yalnızca imzalı sürüm kabul ediyor; imza anahtarı bu makinede yok.
   - Canlı sürüm 4.28 (versionCode 40), ama 4.28 GitHub'da yok; en yeni dal 4.27.
   Bu yüzden düzeltmeleri, gerçek uygulamanın yanına ayrıca kurulan bir deneme APK'sına koyduk.
4. **Üçüncü adım: veriyi uygulama toplasın.** Arkadaşa uzun bir tarif yazmak yerine, ölçümü uygulamanın içine koyduk. Faydası:
   - Yazıcı ayarları metin olarak, olduğu gibi gelir; menü okumaya ve fotoğrafa gerek kalmaz.
   - Denemeler nesnel: yazıcının kendi boşluk sayacı (`odometer.media_marker_count`) denemeden önce ve sonra okunuyor.
   - Arkadaş yalnızca düğmelere basıyor, iki soruya Evet/Hayır diyor, birkaç not yazıyor; sonunda tek tuşla hepsini kopyalıyor.
5. **İlk tur yalnızca bilgi topluyor.** "Apply to Zebra" ve "Calibrate labels" ilk turda kullanılmıyor. Kalibrasyonu, gelen sonuca göre ikinci turda isteyeceğiz. Böylece yazıcının bugünkü hâli bozulmadan kayda geçer.

## 5. Kodda ne değişti

| Değişiklik | Neden | Dosyalar |
|---|---|---|
| **Kalibrasyon güvenli hâle geldi.** Yeni bağlantı açar; önce saklı etiket boyunu okur; seçili kâğıt tipini (boşluk ya da siyah işaret) ve `~JC` gönderir; boy değişene kadar 6 kez, 2,5 sn arayla yoklar; ölçülen boy profildeki boydan en çok %8 farklıysa `^JUS` ile kaydeder, değilse **kaydetmez** ve kullanıcıya söyler. "Yazıcı ayarını kullan" ve "Sürekli" seçiliyken çalışmaz. | K4: eski düğme sonucu okumadan kaydediyordu, ölü bağlantıyı kullanabiliyordu, siyah işaretli ruloda bile boşluk moduna zorluyordu | `PrinterCalibration.kt` (yeni), `PrinterConnectionSession.kt`, `BluetoothPrinterManager.kt`, `PrinterSettings.kt`, `PrinterLabelLength.kt` |
| Kalibrasyon mesajı sonucu gösterir (eski ve yeni boy ya da "kaydedilmedi") ve sonraki adımı söyler: yazıcıyı kapat/aç, Disconnect/Connect, FEED. Yardım metni: "rulo tipi değiştikten sonra bir kez kullan". | Eski yardım metni düğmeyi her kaymada kullanmaya çağırıyordu | `PrinterSettingsPanel.kt` |
| **Diagnostics bölümü.** "1. Read Zebra settings" (18 yazıcı değişkenini salt okunur okur), "2. FEED test", "3. Print 10 test labels" (onay sorar), not alanı, kayıt, "Copy all", "Share", "Clear". Kayıt telefonda kalıcı; başında tarih, telefon modeli, Android sürümü, deneme uygulamasının ve gerçek uygulamanın sürümü var. | Ayar raporu fotoğrafları ve elle tarif yerine; nesnel sayaç ölçümü | `PrinterSettingsPanel.kt`, `PrinterDiagnostics.kt` (yeni), `PrinterCalibration.kt` (`PrinterReadback`) |
| "Apply to Zebra" ve "Calibrate labels" sonuçları da kayda yazılır. | İkinci turda ne yapıldığı kayıtta görünsün | `PrinterSettingsPanel.kt` |
| QR ve kargo etiketi baskı pencerelerinde, yazıcı seçiminin altında etkin profil görünür: "102 × 152 mm · Separación entre etiquetas · Normal". | K1: hangi telefonun hangi profille bastığı görünmüyordu | `MainActivity.kt`, `PrinterSettings.kt` (`describe`) |
| Manifest'e gerçek uygulama paketi için `<queries>` eklendi. | Deneme uygulaması gerçek uygulamanın sürümünü kayda yazabilsin | `AndroidManifest.xml` |
| **Deneme derlemesi.** `-PautoFsTest=true` ile: paket adı `com.fmna.zebraqln420.autofstest`, uygulama adı "FMNA+ Zebra TEST", sürüm adı `4.27-test`, versionCode +9000 (9039). | Gerçek uygulamanın yanına kurulsun, güncelleyici üzerine yazmasın | `app/build.gradle.kts`, `app/src/debug/res/values/strings.xml` (yeni) |

Bilerek **değiştirilmeyenler:**

- Uygulama hâlâ her baskıda kâğıt tipini (`media.type`, `media.sense_mode`, `^MN`) ve etiket boyunu (`zpl.label_length`) yazıcıya gönderiyor. Kâğıt tipini her baskıda göndermeyi kaldırmak telefonların yazıcıyı birbirinin elinden almasını bitirir, ama yazıcıyla sınanmadan yapılmamalı. Etiket boyu yazımı kalıyor: Zebra'nın V68 sürüm notu bunu `~JC` kalibrasyonunun alternatifi olarak tanımlıyor.
- Görüntüye kenar payı eklenmedi (K2). Önce sahada `Alto de etiqueta` −4 mm ile denenecek.
- CPCL eşik kalibrasyonu (`AUTOCAL`) uygulamaya eklenmedi. ZPL baskısının bu eşiği kullanıp kullanmadığı belgelenmemiş.

## 6. Doğrulama

| Ne | Sonuç |
|---|---|
| Birim testleri | 184 test, 0 hata. Yeni testler: kalibrasyon başarı, 212 reddi, değişmeyen boy, yanıtsız yazıcı, yanlış kâğıt tipi reddi, okuma ilk yanıtsızda durur, tam okuma bağlantıyı açık tutar, profil satırı, kayıt sınırı ve sayaç farkı |
| Android lint | Geçti |
| Deneme APK'sı | `FMNA-Zebra-TEST-4.27-test.apk`, 4.945.146 bayt, SHA-256 `061938e9b7502f9e66df752edde51739fa4d22e152a64525b38510b469221c8a`, debug imzalı, `apksigner verify` geçti |
| Normal derleme | Etkilenmedi (versionCode 39, 4.27) |
| Telefonda çalıştırma | **Yapılmadı.** Ekran hiçbir cihazda ya da emülatörde açılmadı |
| Yazıcıyla deneme | **Yapılmadı.** Bilinmeyen: `~JC` sürerken yazıcının `getvar` sorusuna yanıt verip vermediği (kalibrasyon yoklaması buna bağlı), okumaların gerçek yazıcıdaki süresi |

Okuma yarıda kalırsa kayıtta "no reply" yazar; o durumda yazıcının ayar raporu fotoğrafı yeter.

## 7. Saha denemesi

### 7.1 Gönderilen mesaj

```
Merhaba, beyaz rulolarla Zebra sorunu için TEK bir yazıcıda deneme yapmanı istiyorum. Ekteki deneme uygulamasını (FMNA-Zebra-TEST-4.27-test.apk) kullanacaksın. 20-30 dakika sürer, 15 kadar etiket gider.

Kurulum
1. Dosyaya dokun. Android izin isterse "bu kaynaktan yüklemeye izin ver" de, sonra "Yükle". "Bilinmeyen uygulama" uyarısı çıkarsa "Yine de yükle".
2. Ana ekranda "FMNA+ Zebra TEST" adlı yeni bir uygulama çıkacak. Gerçek uygulama olduğu gibi kalıyor. Deneme uygulamasında paket ekleme yapma, gerçek sisteme kaydeder.

Başlamadan önce, GERÇEK uygulamada (hiçbir düğmeye basmadan)
- "Zebra Printer / Impresora Zebra" ekranında o yazıcı seçiliyken ekran görüntüsü al, bana gönder.
- Sonra aynı ekranda "Disconnect / Desconectar" yap. Yazıcı aynı anda tek uygulamaya bağlanabiliyor.

DENEME uygulamasında
"Zebra Printer / Impresora Zebra" ekranında yazıcıyı seç ve "Connect / Conectar"a bas. Sayfada "Diagnostics / Diagnóstico" bölümü var; her adımın sonucu altındaki kayda kendiliğinden yazılıyor.
1. Kapağı açıp kâğıdın geçtiği yoldaki küçük sensör camlarını fırçayla ya da hava ile temizle.
2. "1. Read Zebra settings / Leer ajustes de Zebra" düğmesine bas.
3. "2. FEED test / Prueba de FEED" düğmesine bas. Ekranda yazanı yap (kâğıdı 3 cm çek, kapağı kapat, FEED'e 2 kez bas), sonra çıkan iki cevaptan birine bas.
4. "3. Print 10 test labels / Imprimir 10 etiquetas de prueba" düğmesine bas. Hepsi çıkana kadar FEED'e ve kapağa dokunma, sonra çıkan iki cevaptan birine bas. 1. ve 10. etikette perforasyondan ilk yazıya kadar olan mesafeyi cetvelle ölç.
5. Not alanına şunları yaz ve "Add note / Agregar nota"ya bas:
   - etiketin boyu ve iki etiket arasındaki boşluk (cetvelle, mm)
   - 1. ve 10. etiketteki ölçü
   - rulo kutusundaki ürün kodu
   - arkası siyah çizgili eski rulodan kalıp kalmadığı
   - herhangi bir yazıcının ekranında "CORTADOR" yazısını görüp görmediğin
6. "Copy all / Copiar todo"ya bas ve kopyalanan yazıyı bana WhatsApp'tan yapıştır.

Önemli
- Ben söyleyene kadar "Apply to Zebra" ve "Calibrate labels" düğmelerine basma.
- İşin bitince deneme uygulamasında "Disconnect" yap, gerçek uygulamada "Connect" ile işine devam et.
```

### 7.2 Gelen metin nasıl okunur

Yazıcı ayarları (beyaz, boşluklu rulo için):

| Değişken | Beklenen | Değilse |
|---|---|---|
| `ezpl.media_type` | `gap/notch` | `mark`: yazıcı hâlâ siyah işaret modunda (K1) |
| `media.sense_mode` | `gap` | `bar`: yansımalı sensör seçili (K1) |
| `zpl.label_length` | ölçülen etiket boyuna yakın (152 mm ≈ 1218 nokta) | 212 gibi kısa: saklı boy yanlış (K1/K4) |
| `ezpl.label_length_max` | 39 | küçükse kalibrasyon kısa ölçer |
| `ezpl.print_mode`, `media.printmode` | tear off | cutter: `CORTADOR` sorunu |
| `sensor.gap.cur` / `sensor.gap.thold` | etiket altındayken cur eşiğin üstünde | tek okuma; boşluktaki değer okunmadan K3 ayrılmaz |
| `device.command_override.list` | boş | doluysa ekrandan yapılan ayar tutmayabilir |

Denemeler (boşluk sayacının farkı):

| Deneme | Sonuç | Anlamı |
|---|---|---|
| FEED ×2 | +2 ve perforasyon yırtma dişinde | Yazıcı boşlukları görüyor, kayma düzeliyor |
| FEED ×2 | +0 | Yazıcı boşluk saymıyor: mod yanlış (K1) ya da sensör görmüyor (K3) |
| 10 etiket | +10, boş etiket yok, 1. ve 10. ölçü farkı < 5 mm | Temiz |
| 10 etiket | ≈+20 ya da boş etiket var | Her baskıdan sonra bir etiket atlanıyor (K2 ya da yanlış boy) |
| 10 etiket | ölçü farkı ≥ 5 mm | Yazıcı etiket aralığını izlemiyor |

Gerçek uygulamanın ayar ekranı görüntüsü, o telefonun bu yazıcı için sakladığı profili gösterir (K1'in telefon tarafı). Deneme uygulaması bunu okuyamaz; Android başka uygulamanın verisine izin vermez.

## 8. Sonraki adımlar

1. **Saha sonucu gelince:** kopyalanan metni ve ekran görüntüsünü bölüm 7.2'ye göre yorumla, ikinci tur talimatını yaz. Muhtemel ikinci tur seçenekleri:
   - Ayar yanlışsa: doğru profil + "Apply to Zebra", kapat/aç, Disconnect/Connect, denemeleri yinele.
   - Ayar doğru, boşluk sayılmıyorsa: yeni "Calibrate labels" akışı; sonuç kayda düşer.
   - Boş etiket çıkıyorsa: `Alto de etiqueta` −4 mm, "Apply to Zebra", 10 etiket denemesini yinele.
2. **Kalıcı sürüm için (geliştirici):**
   - Bu dalı, GitHub'da olmayan 4.28'in üzerine taşı. Kod değişikliği tek commit (brifing ayrı commit); cherry-pick ile taşınabilir.
   - Release anahtarıyla imzala, güncelleyici manifestiyle yayınla.
   - Diagnostics bölümü kalıcı sürümde kalabilir; 10 etiket düğmesi onay soruyor. İstenirse gizlenir.
   - Yazıcıyla sınandıktan sonra: her baskıda kâğıt tipi göndermeyi kaldır; K2 doğrulanırsa görüntüye kenar payı ekle.
3. **Kâğıt:** siyah işaretli ruloya dönmek en az belirsiz yoldur, ama kendiliğinden eski hâle dönüş değildir. Her yazıcının kalıcı ayarı değişmiş olabilir; o yazıcıya basan her telefonda "Marca negra" + "Apply to Zebra" gerekir; siyah işaretli ruloda "Calibrate labels" kullanılmaz. Yeni boşluklu kâğıt alınacaksa ölçü tarifi yetmez; numune ruloyla FEED ve 20 etiket denemesi kabul ölçütü olmalı.

## 9. Depo düzeni ve derleme

- `fix/printer-calibration-status`: düzeltmeler + bu brifing. Varsayılan dal.
- `feat/mobile-single-add-package`: taban (4.27). Karşılaştırma için.
- Deneme APK'sı: GitHub Releases, `v4.27-test-diagnostics` (`FMNA-Zebra-TEST-4.27-test.apk`).
- `docs/white-label-rolls/investigation/`: inceleme raporu (`00-rapor.md`) ve 7 ek. Yazıcıların tam Bluetooth/Wi-Fi adresleri ve kayıtlı ağ adları maskelendi. Saha fotoğrafları (kargo etiketlerinde alıcı bilgisi var) ve Zebra PDF'leri depoya konmadı; yerelde duruyor.

Deneme APK'sını derlemek (macOS, JDK 17 ve Android SDK 34):

```sh
export JAVA_HOME=/opt/homebrew/opt/openjdk@17
export ANDROID_HOME=/opt/homebrew/share/android-commandlinetools
cp local.properties /tmp/local.properties.bak
printf 'sdk.dir=%s\n' "$ANDROID_HOME" > local.properties
sh ./gradlew --no-daemon -PautoFsTest=true testDebugUnitTest assembleDebug
cp /tmp/local.properties.bak local.properties
git restore -- app/build .gradle
```

Notlar:

- `local.properties` depoda izleniyor ve içinde Windows SDK yolu var; derleme için geçici olarak değiştirilip geri alınır.
- Depo `app/build/**` ve `.gradle/**` çıktılarını izliyor; her derlemeden sonra `git restore` gerekir.
- `./gradlew` çalıştırılabilir değil; `sh ./gradlew` ile çalışır.
- Çıktı: `app/build/outputs/apk/debug/app-debug.apk`.

## 10. Kaynaklar

Zebra belgeleri (inceleme sırasında okundu, sayfa numaraları rapordadır):

- QLn Series User Guide (EN ve ES): menüler, teknik ölçüler, "Skips labels" arızası, FEED, temizlik, DUMP modu.
- QLn420 teknik föyü: kâğıt kalınlığı ve rulo sınırları.
- V68.20.10Z QLn sürüm notları: `zpl.label_length` yazımının `~JC` alternatifi olması, QLn'in ZPL'i alttan başlayarak basması.
- ZPL II / ZBI 2 Programming Guide: `^LL`, `^MN`, `~JC`, `^JUS`, `odometer.*`, `device.command_override.*`, `media.printmode`.
- CPCL Programming Guide: `AUTOCAL`, `GAP-SENSE`, eşik varsayılanları 50/70.
- Link-OS 5.2, 5.3, 6.2 sürüm notları: mobil yazıcılarda kalibrasyon değerlerinin kapat/aç sonrası saklanması düzeltmesi (V68'e gelmedi).
- Zebra bilgi bankası: boşluklu kâğıt kurulumu (setvar + `~jc^xa^jus^xz`, kapat/aç, FEED bir etiket sürmeli).

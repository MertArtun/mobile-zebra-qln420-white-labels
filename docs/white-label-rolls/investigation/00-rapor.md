# Zebra QLn420: beyaz etikete geçişten sonraki saha arızası (2026-12-10)

Durum: masa başı inceleme, eleştiri ve kaynak doğrulama turundan geçti. **Hiçbir adım gerçek yazıcıda denenmedi.**

Kapsam: sahadan gelen 6 fotoğraf, uygulamanın 4.27 kodu (`feat/mobile-single-add-package`, `4fc60ef`), Zebra belgeleri.

Ekler: [01 fotoğraf ölçümü](ekler/01-foto-adli-inceleme.md), [02 sensör raporu](ekler/02-sensor-ve-rapor-arastirmasi.md), [03 kâğıt ve arıza](ekler/03-kagit-ve-ariza-arastirmasi.md), [04 ZPL anlamı](ekler/04-zpl-anlam-arastirmasi.md), [05 uygulama kodu](ekler/05-uygulama-kod-incelemesi.md), [06 kaynak doğrulama](ekler/06-kaynak-dogrulama.md), [07 eleştiri](ekler/07-elestiri.md).

## 1. Sonuç

1. **Tetikleyici kâğıt değişimi.** Eski ruloların arkasında siyah işaret vardı. QLn420 fabrika ayarında etiket başını bu işaretten bulur (Zebra'nın kendi yönergesi: varsayılan sensör siyah işaret sensörüdür). Beyaz ruloda işaret yok. Yazıcının etiket aralığındaki boşluğa göre çalışması için her yazıcıda ayrı bir kurulum gerekir: boşluk modu, doğru sensör, doğru etiket boyu.
2. **Bu kurulum en az bir yazıcıda tutmamış.** Fotoğraf 6'daki üç ince şerit, uygulamanın "0000" deneme etiketinin yalnızca üst 26,5 mm'sidir (1218 satırlık etiketin ilk ≈212 satırı). Her denemede kâğıt ≈52 mm ilerlemiş ve yazıcı iki etiket arasındaki boşluğa görünür bir tepki vermemiş.
3. **Asıl neden henüz ayrılmadı.** Dört aday var (bölüm 3): yazıcı ya da telefon ayarı yanlış, basılan görüntü etiketle aynı boyda (pay yok), sensör bu kâğıdın boşluğunu seçemiyor, uygulamanın kalibrasyon düğmesi yanlış değer bırakıyor. Fotoğraflarda sensörün bu kâğıdı göremediğini gösteren bir şey yok; bunu ancak sahadaki deneme ayırır.
4. **Çözüm sırası:** bölüm 4.1'deki saha denemesi (ucuzdan pahalıya), sonucuna göre uygulama değişiklikleri (4.3). Siyah işaretli ruloya dönüş en az belirsiz yoldur, ama o da her telefon ve yazıcıda ayarın geri alınmasını ister (4.4).

Düzeltme: incelemenin başında "sensör bu ince kâğıtta boşluğu ayırt edemiyor" çalışma varsayımını öne koymuştum. Eleştiri turu bunun kanıtla desteklenmediğini gösterdi; artık dört adaydan biri.

## 2. Fotoğrafların gösterdikleri

| # | Bulgu | Nasıl doğrulandı | Güven |
|---|---|---|---|
| B1 | Yeni kâğıt: beyaz, kalıp kesimli, yaklaşık 4×6 inç, etiketler arası ≈3,3–3,6 mm boşluk, boşlukta perforasyon. Arka yüzde siyah işaret yok. | Fotoğraf 2, 5, 6 (ek 01 §3.4–3.5) | Yüksek (yapı). Boy için orta: ölçüm 1220 nokta, −50/+90. 150 mm'lik etiket (1199 nokta) dışlanmıyor |
| B2 | Yazıcı A (Bluetooth adresi …8B:E9) ayar raporu: Print Mode `Tear Off`, Media Type `Gap/Notch`, Label Length `1218`, Media Head Closed `Feed`. Sensör satırları: `Gap [DAC:140,Thr:50,Cur:140]`, `Back Bar [DAC:132,Thr:70,Cur:11]`. | Fotoğraf 3–4, iki bağımsız okuma | Yüksek |
| B3 | Rapor anında boşluk sensörünün önünde etiket vardı (140 > 50); arka sensör işaret görmüyor (11 < 70). Eşikler (50 ve 70) fabrika değeri. **Boşluğun kaç okuduğu raporda yok.** Bu eşikler raporun CPCL tarafıdır; ZPL baskısının hangi değerleri kullandığı Zebra belgelerinde yazmıyor. | CPCL kılavuzu s.209, 216, 249 | Yüksek (okuma), yorum sınırlı |
| B4 | Fotoğraf 6'daki üç şerit, ayar ekranındaki "Aplicar e imprimir prueba" düğmesinin bastığı "0000" QR etiketidir. | QR'ı iki ayrı yolla yeniden ürettim (ajanın kodlayıcısı ve benim çalıştırdığım zxing-cpp): görünen 15 hücrenin 15'i tutuyor. "123456" 7/15, rastgele bir kutu numarası 9/15 | Çok yüksek |
| B5 | Şeritlerde yalnızca tasarımın 148–211. satırları var, basım sırası alttan üste. Yani basılan sayfa ≈212 satırdı. 1218 satırlık bir sayfanın yarıda kesilmesi bu görüntüyü vermez. | Ek 01 §1.3–1.5, ek 07 §0 | Yüksek (pencere). Neden 212 olduğu bilinmiyor |
| B6 | Her deneme baskısında kâğıt 417 ± 10 nokta ilerledi (ayrı ayrı 411 ± 6 ve 426 ± 7). 2. ve 3. baskı, aradan bir etiket boşluğu geçtiği hâlde bir öncekinden yine ≈417 nokta sonra başladı. | Ek 01 §1.4, bölüm 6 | Yüksek (ölçüm) |
| B7 | B6'dan "yazıcı boşluğu algılamıyordu" sonucu ancak üç koşulla çıkar: yazıcı o anda boşluk modunda ve geçirgen sensör seçiliydi; ZPL işi sayfa basılırken görülen boşluğa tepki verir; sayfa sonrası ilerleme bir boşluk aramasıdır. Üçü de bilinmiyor. | Ek 07 M2 | Düşük-orta |
| B8 | Fotoğraf 6'nın hangi yazıcıya, hangi güne, hangi uygulama sürümüne ait olduğu belli değil. Yazıcı B'nin (…FB:E7) ZPL ayar bölümü hiçbir fotoğrafta yok. | Ek 01 §1.6, §3 | — |
| B9 | Fotoğraf 1: basılı kargo etiketi, 3 boş etiket, basılı kargo etiketi, sonra yırtma çubuğuna kadar ≈0,9 etiket boş. İkinci baskı kendi etiketine iyi oturuyor. Son baskıdan sonra yaklaşık bir etiket fazla sürülmüş. | Ek 01 §2, fotoğrafın büyütülmüş kırpımı | Orta |
| B10 | Fotoğraf 2–4'ün arka planında tam basılmış bir "0000" etiketi görünüyor: tasarımın tamamı bu kâğıtta en az bir kez doğru basılmış. | Ek 01 §4.4 | Orta |

Geliştiricinin notu (README 4.21): gerçek bir QLn420 raporunda Media Type `Gap/Notch` iken Label Length 212 görülmüş. Hangi yazıcı olduğu yazmıyor. 4.21 bunun üzerine etiket boyunu "Aplicar" sırasında ve her baskıdan önce yazıcıya yazmaya başladı.

Fotoğraf 6 için iki dal (hangi sürümle basıldığı bilinmediği için):

- **4.14–4.20 ile basıldıysa:** yazıcıda saklı boy 212 idi, uygulama yalnızca `^LL` gönderiyordu, `^LL` boşluklu kâğıtta geçerli değil. Belgelerle tam açıklanır.
- **4.21 ya da sonrası ile basıldıysa:** deneme etiketi ancak yazıcı boyu 1218 diye geri bildirdikten sonra basılır. O zaman sayfa boyu `zpl.label_length` değerinden gelmiyor demektir ve mekanizma bilinmiyor.

Git geçmişi saha sürümlerini tarihleyemez: `be43580` (2026-12-01) 4.2–4.21'i tek commit'te getiriyor.

## 3. Olası hatalar

Sırasız. Her biri için en ucuz sınama 4.1'de.

### K1. Baskı anında yazıcı ya da telefon ayarı yanlış

- Yazıcı hâlâ siyah işaret modunda ya da telefonun o yazıcı için sakladığı kâğıt tipi "Marca negra". Uygulama her baskıda kendi sakladığı kâğıt tipini yazıcıya yeniden gönderir (ek 05 §2.8). Profil telefonda tutulur: iki telefon aynı yazıcıyı farklı modla sürebilir.
- Yazıcı ekranında `MEDIA TYPE` ile `SENSOR TYPE` ayrı ayarlardır. Boşluk modu seçili, sensör yansımalı kalmış olabilir.
- Saklı etiket boyu yanlış (212). `LABEL LENGTH MAX` küçükse yazıcı kalibre olamaz (QLn kılavuzu s.78; varsayılan 39).
- Baskı modu `CORTADOR` (kesici). En az bir yazıcıda görülmüş (README 4.24). Kesicisiz QLn'de nasıl davrandığı belgelenmemiş. Ekrandan değişmemesinin belgeli olası nedenleri: menü parolası (varsayılan 1234) ve `device.command_override` listesi.
- Lehine: uygulamanın kurulum yolu gerçek yazıcıda hiç sınanmadı (README'de fiziksel test sonucu yok). Zebra forumundaki benzer şikâyetlerin hepsi sensör değil ayar ya da etiket boyu çıktı.

### K2. Basılan görüntü etiketle aynı boyda, pay yok

- Uygulama 1218 satırlık görüntüyü sıfır kenar payıyla basar. Etiket 152,4 mm ise 1219 nokta, 150 mm ise 1199 nokta: görüntü etikete ya kıl payı sığıyor ya da 19 satır taşıyor.
- QLn kılavuzu "etiket atlıyor" arızası için şunu söyler: "Check that the maximum print field has not been exceeded on label" (s.58).
- Fotoğraf 1'e uyar: baskı etikete oturuyor, sonra bir etiket boş geçiliyor.
- Sınama bedava: "Alto de etiqueta" değerini ölçülen etiketten 4 mm kısa yap.

### K3. Boşluk sensörü bu kâğıdın boşluğunu seçemiyor

- Lehine: kâğıt ince ve ışığı geçiriyor; CPCL eşiği fabrika değerinde; Zebra, alışılmadık kâğıtta eşik kalibrasyonu (`AUTOCAL`) önerir (CPCL kılavuzu s.209); B6'da boşluğa tepki yok (B7'deki koşullarla).
- Aleyhine: etiket 140 okuyor, eşikten uzak, bilinmeyen yalnızca boşluğun okuması. Sensör hiçbir şey görmeseydi kalibrasyonun 212 gibi kısa bir değer kaydetmesi beklenmez, "sürekli kâğıt" sayması beklenir. İnce beyaz etiketin QLn'de çalışmadığını söyleyen bir kaynak bulunamadı. Fotoğraf 1'de baskılar etikete oturuyor.

### K4. Uygulamanın "Calibrar etiquetas" düğmesi yanlış değer bırakıyor

- Düğme tek pakette mod değiştirir, `~JC` gönderir, hemen `^JUS` ile kaydeder ve sonucu okumaz. Bu Zebra'nın yönergesindeki komut dizisinin aynısıdır, ama uygulama sonucu denetlemez.
- Var olan bağlantıyı kullanır: yazıcı kapatılıp açıldıysa bağlantı ölüdür, komut kaybolabilir.
- Her kâğıtta boşluk moduna zorlar; siyah işaretli ruloda basılırsa yazıcıyı bozar.
- Zebra'nın sonraki Link-OS sürüm notunda "mobil yazıcılarda sensör kalibrasyon değerleri kapat/aç sonrası düzgün saklanacak" düzeltmesi var. QLn'in V68 hattı bu düzeltmeyi almadı; V68 artık güncellenmiyor. 212'nin kaynağı bu olabilir (çıkarım, düşük güven).

### Diğer

- Kâğıt sınır dışı olabilir: QLn420 toplam kalınlık 0,061–0,190 mm (teknik föyde alt sınır 0,081), rulo dış çapı en çok 66,8 mm, göbek 19 ya da 35 mm, dışa sarım. Yeni kâğıdın kalınlığı bilinmiyor.
- Sensör penceresi kirli olabilir (kılavuz s.53: sensör pencereleri tozsuz olmalı).

## 4. Çözüm yolları

### 4.1 Sahada, yeni sürüm beklemeden

Her yazıcı için ayrı. Yazıcı başına 20–25 etiket gider. Her adımın sonucu yazıcının Bluetooth adresinin son 4 hanesiyle not edilir. Uygulamadaki adlar ekranda göründüğü gibidir.

Önce kayıt, kâğıt harcamadan:

1. Telefon: yan menüdeki "Versión x (n)" satırı. "Impresora Zebra" ekranında o yazıcı seçiliyken `Tipo de papel`, `Alto de etiqueta`, `Orientación` değerleri.
2. Cetvel: etiket boyu, boşluk, 10 etiketlik toplam adım. Rulo kutusundaki ürün kodu ve kalınlık.
3. Yazıcı ekranı: `ACERCA DE` (yazılım sürümü); `MEDIA TYPE`, `PRINT MODE`, `LABEL LENGTH MAX`, `SENSOR TYPE`, `HEAD CLOSE ACTION` değerleri. Menü İspanyolcaysa adlar farklı görünür; Zebra'nın İspanyolca menü metinleri için güvenilir kaynak yok, gerekirse dil geçici olarak İngilizce yapılır.
4. Sensör pencerelerini fırça ya da hava ile temizle.
5. Ayar raporu (FEED basılı açılır): ZPL Configuration bölümünün fotoğrafı, **hiçbir şey değiştirmeden önce**. Baskı başlayınca FEED bırakılır ve "Dump mode not entered" yazısı çıkana kadar FEED'e dokunulmaz; yoksa yazıcı DUMP moduna girer.

Sonra deneme:

6. **Kaydırma denemesi.** Kapağı aç, kâğıdı elle ≈3 cm dışarı çek, kapağı kapat, FEED'e iki kez bas.
   - Geçti: perforasyon her seferinde yırtma çubuğuna geri geliyor.
   - Kaldı: kâğıt çekildiği kadar kaymış kalıyor ya da her basışta başka yerde duruyor. Kâğıt 30 cm'den fazla sürerse kapağı aç; bu da "kaldı" demektir.
7. **10 etiket denemesi.** 10 etiketi arka arkaya bas, FEED'e ve kapağa dokunma. Aralarda boş etiket var mı? 1. ve 10. etikette baskının perforasyona uzaklığını cetvelle ölç; fark 5 mm'den büyükse yazıcı etiket aralığını izlemiyor.

Sonuca göre:

- **6 ve 7 geçti:** yazıcı sağlam. Aynı ayar o yazıcıya basan her telefonda yapılmalı.
- **6 geçti, 7'de her baskıdan sonra boş etiket var (K2):** `Alto de etiqueta` değerini ölçülen etiket boyundan 4 mm kısa gir, `Aplicar a Zebra`, 7'yi yinele.
- **6 kaldı (K1):** uygulamada `Medida 4 × 6 pulgadas` (ya da ölçülen boy eksi 4 mm), `Orientación: Normal`, kaydırmalar 0, `Intensidad` ve `Posición de corte manual` boş, `Tipo de papel: Separación entre etiquetas`, sonra `Aplicar a Zebra`. Yazıcıyı kapat/aç. `Desconectar`, `Conectar`. Yazıcı ekranında `SENSOR TYPE` geçirgen (transmissive), `LABEL LENGTH MAX` 39 olmalı. 6'yı yinele.
- **Hâlâ kaldı (K4/K3):** `Conectar` sonrası `Calibrar etiquetas`, kâğıt durana kadar bekle, kapat/aç, `Desconectar`/`Conectar`, yeniden `Aplicar a Zebra` (boyu geri yazar), 6'yı yinele.
- **Yine kaldı (K3):** ekrandan sensör profili yazdır (`SENSORS → PRINT INFORMATION → SENSOR PROFILE`), fotoğrafla; 4.2'ye geç.

Uyarılar:

- `Aplicar a Zebra` formdaki her şeyi yazıcıya kalıcı kaydeder. Basmadan önce form değerlerine bak.
- `Calibrar etiquetas` yazıcıyı her zaman boşluk moduna alır ve kaydeder. Siyah işaretli rulo takılıyken basılmaz.
- Yazıcı her kapatılıp açıldığında uygulamada `Desconectar` ve `Conectar` gerekir.
- `Tipo de papel` seçimi tek başına bir şey değiştirmez; `Aplicar a Zebra` ile kaydedilir.

### 4.2 Bilgisayarla, ham komutla

Zebra'nın yönergesi bu kurulum için bilgisayar bağlantısını şart koşar. Araç: Windows'ta Zebra Setup Utilities, "Open Communication With Printer" penceresi (QLn420 desteklenen listede). Zebra'nın Android kurulum uygulaması QLn'i desteklemiyor. Bluetooth seri terminal kullanılacaksa önce uygulamada `Desconectar` (yazıcı tek bağlantı alır).

Salt okunur, yazıcıyı değiştirmez:

```
! U1 getvar "appl.name"
! U1 getvar "ezpl.media_type"
! U1 getvar "media.sense_mode"
! U1 getvar "zpl.label_length"
! U1 getvar "ezpl.label_length_max"
! U1 getvar "media.printmode"
! U1 getvar "sensor.gap.cur"
! U1 getvar "sensor.gap.thold"
! U1 getvar "odometer.media_marker_count"
! U1 getvar "device.command_override.list"
```

- `odometer.media_marker_count` FEED'e 3 kez basınca 3 artıyorsa boşluklar sayılıyor demektir.
- `sensor.gap.cur` sensörün önünde etiket varken ve boşluk varken ayrı ayrı okunur. Boşluktaki değer eşiğin altına inmiyorsa K3 doğrulanır.

Eşik kalibrasyonu (iki etiket harcar, sonucu kalıcı kaydeder):

```
! U1 setvar "media.type" "label"
! U1 setvar "media.sense_mode" "gap"
! U1 AUTOCAL
```

- Yanıt `Gap sense set to xx`: sensör boşluğu ayırt ediyor. Sonra 4.1 madde 6 ve 7.
- Yanıt `Gap not detectable: xx`: o yazıcı bu kâğıdın boşluğunu ayırt edemiyor. Sensörü temizleyip ikinci bir yazıcıda yinelemeden kâğıt hakkında karar verme.
- Geri alma: `! U1 GAP-SENSE 50`, ardından `! U1 setvar "zpl.save" ""`.
- `AUTOCAL` CPCL eşiğini ayarlar. ZPL baskısının bu eşiği kullanıp kullanmadığı belgelenmemiş. Ölçüt yanıt metni değil, sonraki kaydırma ve 10 etiket denemesidir.

### 4.3 Uygulamada yapılacaklar (geliştirici)

Ayrıntı ve dosya adları ek 05 §8 ve ek 07 M8'de.

Ön koşul: geliştiricinin masasında bir QLn420 ve bir beyaz rulo. Onsuz yazıcıya dokunan her değişiklik yine denenmeden sahaya gider.

Yazıcı gerekmeden çıkabilecekler:

1. **Salt okunur "Zebra'yı oku" ekranı.** 4.2'deki değişkenleri okur, ham yanıtları gösterir, paylaşılabilir metin üretir. Fotoğraf yerine bu metin gelir.
2. **Baskı penceresinde etkin profil** (ölçü, kâğıt tipi, yön).
3. **"Calibrar etiquetas" düzeltmeleri:** yeni bağlantı açsın; seçili kâğıt tipini izlesin, "Usar ajuste de impresora" ve "Continuo" için reddetsin; yardım metnindeki "boyut değişince ya da ilerlemeyi düzeltmek için kullan" çağrısı kalksın.

Yazıcıyla sınanarak:

4. **Kalibrasyonu adımlara böl:** mod yaz, geri oku, `zpl.label_length` değerini oku, `~JC`, bekle, yeniden oku. Değer hem değişmiş hem makul ise `^JUS`. Değilse kaydetme ve kullanıcıya söyle.
5. **Her baskıda `media.type`, `media.sense_mode` ve `^MN` gönderme.** Bunlar yalnız "Aplicar" ve "Calibrar" ile yazılsın. Telefonların yazıcıyı birbirinin elinden almasını bitirir.
6. **Etiket boyu yazımı kalsın.** Zebra'nın V68 sürüm notu `zpl.label_length` yazmayı `~JC` kalibrasyonunun alternatifi olarak tanımlar. Sınanacak olan değerdir: etiket boyu mu, etiket + boşluk mu.
7. **Görüntüyü etiketten birkaç milimetre kısa bas** (K2). Önce sahada `Alto de etiqueta` ile denenir.
8. "Activar CORTE MANUAL" sonundaki `^JUS` o an bellekte ne varsa kaydeder; uyarı ya da ön okuma eklenmeli.

### 4.4 Kâğıt

- **Siyah işaretli ruloya dönüş** belirsizliği en az olan yoldur, ama eski hâle kendiliğinden dönüş değildir:
  - Yazıcıların kalıcı ayarı artık değişmiş olabilir (boşluk modu, 1218 ya da 212, kesici modu).
  - O yazıcıya basan her telefonda `Tipo de papel: Marca negra` + `Aplicar a Zebra` gerekir.
  - Siyah işaretli ruloda `Calibrar etiquetas` basılmaz.
  - Sipariş için en güvenli tarif eski tedarikçinin ürün kodudur.
- **Boşluklu kâğıt için ölçü tarifi yetmez.** Bugün sorun çıkaran rulo da "3 mm boşluklu, kalıp kesimli" tarifine uyuyor. Ayırt eden tek şey yazıcıdaki kabul denemesidir: numune ruloyla 4.1 madde 6, 20 etiketlik madde 7.
- QLn420'nin fiziksel sınırları (bölüm 3 "Diğer") her iki kâğıt türü için geçerli.

### 4.5 Sürekli kâğıt modu (önerilmez)

"Continuo" modu sensöre bakmadan sabit boy basar. Bu uygulamayla kullanışlı değil: tek bir yükseklik değeri hem sayfa boyunu hem görüntüyü belirler, kayma her etikette birikir, FEED bir etiket sürmez, kapak kapanınca kâğıt yeniden oynar. Uygulama sayfa boyunu görüntü boyundan ayırmadan başvurulmamalı.

## 5. Doğrulama durumu

| Ne | Durum |
|---|---|
| QLn fabrika ayarında siyah işaret sensörünü kullanır; boşluklu kâğıt için komutla kurulum, ardından kapat/aç; ölçüt "FEED her basışta bir etiket" | Zebra yönergesi, bağımsız ajan yeniden okudu (ek 06 A1–A5) |
| `^LL` varsayılan olarak yalnızca sürekli kâğıtta geçerli; `~JC` `zpl.label_length` değerini günceller; `zpl.label_length` yazmak `~JC` yerine kullanılabilir; QLn açılışta kalibre olmaz | ZPL kılavuzu `^LL`; V68 sürüm notu s.31; tarafımdan okundu |
| QLn ZPL'i alttan başlayarak basar | V68 sürüm notu s.30 (tek cümle; B5 buna bağlı değil) |
| CPCL eşik varsayılanları 50/70, okuma yönü, `AUTOCAL` yanıtları | CPCL kılavuzu s.209, 216, 249; ek 06 C2 |
| "Etiket atlıyor: baskı alanı etiketi aşmasın"; FEED boşluğa kadar sürer; sensör pencereleri temiz olmalı | QLn kılavuzu s.58, 31, 53; tarafımdan okundu |
| QLn420 ekran menüleri ve ölçüleri | QLn kılavuzu (2012, Rev. B) ek D ve s.64–65; güncel yazılımdaki menü ve İspanyolca adlar doğrulanmadı |
| Şeritler "0000" deneme etiketi, basılan sayfa ≈212 satır | İki bağımsız QR üretimi, 15/15 hücre |
| Uygulamanın gönderdiği baytlar, düğme adları, kalibrasyonun var olan bağlantıyı kullanması | Kod, iki bağımsız okuma |
| Forum örnekleri | Alıntılar doğru (ek 06 B1–B4). Hepsinde neden etiket boyu ya da ayar; biri siyah işaretli kâğıtla. Yanıtlayanların Zebra çalışanı olduğu sayfada görünmüyor |
| Zebra'nın Android kurulum uygulaması QLn'i destekler | **Yanlış çıktı** (ek 06 E1) |
| ZPL baskısı CPCL eşiğini mi kullanıyor | Belgelerde yok (ek 06 C1) |
| Sensör bu kâğıdın boşluğunu görüyor mu; 212 nereden geldi; görüntü kısalınca boş etiket kesiliyor mu; kesici modunun davranışı; `AUTOCAL`'ın ZPL baskısına etkisi | **Yalnızca gerçek yazıcıda sınanabilir** |

## 6. Fotoğraf 6 geometrisi

Konumlar nokta cinsinden, 2. ve 3. etiket arasındaki boşluğun ön kenarına (G) göre: 1. işin sayfası G−519'da, 2. iş G−108'de, 3. iş ≈G+310'da başlıyor. Her iş: ≈212 satırlık sayfa + ≈205 nokta ek ilerleme.

| Sensörün baskı çizgisine uzaklığı (nokta) | Boşluk sensörden ne zaman geçti | Sağlam sensörle fotoğraf aynı görünür müydü |
|---|---|---|
| 0–108 | 2. işin sayfası basılırken | Evet, ZPL sayfa basarken boşluğu yok sayıyorsa |
| 108–307 | 1. işin sayfa sonrası ilerlemesinde | Yalnızca o ilerleme boşluk araması değil sabit bir hareketse |
| 307–519 | 1. işin sayfası basılırken | Evet, aynı koşulla |

Sensörün konumu belgelenmemiş. Belgeli tek uzaklık siyah işaret sensörününki: 15,9 mm (≈127 nokta), tam sınırda. Bu yüzden fotoğraf 6 tek başına sensör hakkında hüküm verdirmez.

Yırtma çubuğu: son şeridin alt kenarından 323 ± 25 nokta. Baskı çizgisi ile yırtma kenarı arası 0,16 inç (≈32 nokta, QLn kılavuzu s.64). 3. işin toplam ilerlemesi ≈418 nokta çıkar, öncekilerle aynı.

## 7. Sahaya sorulacaklar

1. Fotoğraf 6'yı basan telefonun yan menüsündeki sürüm satırı ve o yazıcı için `Tipo de papel` değeri. Fotoğraflar hangi gün çekildi?
2. Fotoğraf 1'deki boş etiketler kendiliğinden mi çıktı, FEED'e ya da kapağa dokunuldu mu? Baskılar "bir dolu, bir boş" diye mi çıkıyor? Hangi yazıcı?
3. Fotoğraf 6 hangi yazıcı? O raporun ZPL Configuration bölümü fotoğraflandı mı?
4. `CORTADOR` hangi yazıcıda göründü, "Activar CORTE MANUAL" ve kapat/aç sonrası geri geldi mi?
5. Etiketin cetvelle boyu (150 mm mi, 152 mm mi), boşluk, kutudaki ürün kodu. Eski siyah işaretli rulonun ürün kodu; elde kaldı mı?

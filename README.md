# FMNA Warehouse Mobile — 4.27 Native

Uygulama MainActivity ile açılır. Giriş, paket kabulü, Laredo listesi, etiket önizlemesi ve yazıcı seçimi Kotlin Android görünümleridir. WebView ekranı kullanılmaz ve warehouse web dosyaları APK'ya dahil edilmez. Eski WebView kaynakları geçmiş çalışma olarak klasörde tutulur; manifestte kayıtlı değildir.

## 4.27 depo seçimini hatırlama ve FS kutusunu sadeleştirme

A/L/R/W seçimi cihazda saklanır; form sıfırlandığında, kayıt sonucu kapandığında ve uygulama yeniden açıldığında aynı depo seçili gelir. Kullanıcı başka depoya dokununca kayıtlı seçim güncellenir. İlk kullanımda otomatik depo atanmaz. W hatırlandığında ana formdaki A/L/R Kaydet düğmesi gizli kalır; W'ye dokunarak ayrı Warehouse formu açılır.

Paket detaylarındaki “Customer FS code.” açıklaması kaldırılmıştır. Mavi FS kutusunda yalnız “Read photo again / Volver a leer la foto” düğmesi vardır; başlık, açıklama ve okuma durum metinleri gösterilmez. Otomatik FS okuma, müşteri doğrulaması, alan doldurma ve yeniden okuma düğmesinin işlem kilidi korunur. Sürüm 4.27 / versionCode 39'dur.

## 4.26 sadeleştirilmiş Add Package

Paket ekleme formundan üst açıklama, fotoğraf/depo açıklaması, opsiyonel hasar fotoğrafı alanı, Inbound Tracking alanı, ölçü açıklaması ve Volumetric Weight/DESI göstergesi kaldırılmıştır. Boş açıklama satırları oluşturulmaz. Paket detaylarında yalnız FS alanı vardır. Etiket/paket fotoğrafı, otomatik FS okuma, birim dönüşümü, ölçü ve ağırlık doğrulaması, kayıt ve etiket akışı korunur. Gönderim sözleşmesindeki `image4` ve `inboundTracking` boş gönderilir; ayrı W depo formu değişmez. Eski form taslakları, kaldırılan takip alanı atlanarak yeni alan sırasına taşınır; yeniden oluşturulan ekranda FS/ölçü/not değerleri kaymaz. Dağıtım sürümü 4.26 / versionCode 38'dir.

## 4.25 tek Add Package ekranı

Normal paket ekleme sayfası menüden gizlenmiştir. Oto FS ekranı menüde, üst çubukta ve form başlığında “Add Package / Agregar paquete” adıyla görünür; girişten sonra ve uygulama yeniden açıldığında bu ekran açılır. Etiket fotoğrafından FS okuma, müşteri doğrulaması, A/L/R/W depo seçimi ve kayıt sonrası etiket/Box ID QR akışı korunur. Menüde yalnızca Add Package, Inventory ve Zebra Printer bulunur. 4.24 yazıcı ayarları bu sürümde de vardır. Dağıtım sürümü 4.25 / versionCode 37'dir.

## Yazdırma

1. Gerçek Android telefonda uygulamayı açıp FMNA hesabıyla giriş yapın. WebView oturumu native oturumdan ayrıdır; yeniden giriş gerekebilir.
2. Üstteki Yazıcı düğmesine basın. Bluetooth iznini verin.
3. Bluetooth Ayarları / Eşleştir ile Zebra QLn420'yi eşleştirin; uygulamaya dönüp Yazıcı Listesini Yenile'ye basın.
4. Yazıcıyı seçip Bağlan'a basın. Test Etiketi fiziksel etiket gönderir.
5. Laredo etiket önizlemesinde kayıtlı yazıcı otomatik seçilir. Kopya sayısını belirleyip Zebra ile Yazdır'a basın.

Yazıcı bağlantısı Bluetooth Classic/SPP'dir; yazıcı IP'si veya PC yazdırma sunucusu gerekmez. Depo verileri için mevcut API ve internet kullanılır. Yazıcı ZPL kabul etmelidir. Aktarımın tamamlanması fiziksel baskı teyidi değildir. Kesintide otomatik baskı tekrarı yapılmaz.

## Derleme

Android Studio JBR ile proje kökünde `gradlew.bat testDebugUnitTest assembleRelease lintDebug` çalıştırın. Web derlemesi gerekmez.

Native ekranlar mevcut Kotlin uygulamasından gelir; web arayüzünün tüm ekranlarıyla birebir tasarım ve işlev eşitliği doğrulanmış değildir. Gerçek Zebra üzerinde bağlantı ve tek etiket baskısı ayrıca doğrulanmalıdır.

## Paket kaydı sırasında bekleme

A/L/R paket girişinde Save ilk geçerli basışta kilitlenir; yanıt gelene kadar butonun içinde dönen gösterge ve “Saving… / Guardando…” yazısı görünür. Sıfırla da bu sırada kapalıdır. İstek ViewModel'de tutulur; ekran yeniden oluşturulması veya hızlı tekrar basış aynı isteği yeniden göndermez. Hata sonrası kullanıcı tekrar deneyebilir; otomatik kayıt tekrarı yapılmaz. Başarılı yanıtta Box ID eksik olsa bile form temizlenir, yeniden kayıt yerine QR bilgisinin eksik olduğu bildirilir. W depo formu mevcut istek kilidini korur ve aynı dönen göstergeyi kullanır.

`SingleSubmissionTest` bekleyen istekte 100 tekrar basışı, ekranın yanıtı tüketmeden yeni kayıt başlatamamasını, hata sonrası açık yeniden denemeyi ve eski cevabın yeni isteği etkilememesini kapsar.

## Paket, envanter ve Zebra güncellemesi

- Paket girişinde A/L/R/W depo kartları, seçilen fotoğrafın önizlemesi, değiştirme ve silme.
- Ölçü birimi değişince cm/in ve kg/lb dönüşümü; pozitif sonlu sayı kontrolü.
- Mükerrer paket cevabında kullanıcı onayıyla forceAdd; kendiliğinden tekrar kayıt yok.
- W deposunda stok/durum/marka/konum ve cm/kg gönderimi.
- Envanterde açılır gelişmiş filtreler ve kayıt başına etiket açma/Zebra düğmesi.
- Menüde Paket Ekle, Envanter, Zebra Yazıcı.

Gerçek paket oluşturma, mükerrer kayıt ve Bluetooth baskı canlı sistemde bu değişiklik sırasında denenmedi. Web ile tüm uç durumlarda işlev ve piksel eşitliği iddiası yoktur.

## 4.2 dağıtım güncellemeleri

Açılışta https://desktop.fmnaship.com/desktopapp/mobile-update.json kontrol edilir.
Yeni versionCode varsa kullanıcıya indirme seçeneği sunulur. APK tarayıcıdan indirilir ve Android'in
kurulum ekranında onaylanır. Uygulama APK'yı kendisi arka planda kurmaz. İnternet/manifest hatası
normal açılışı engellemez; manuel kontrol hatayı bildirir. Debug kurulumlarda yayın güncellemesi
önerilmez, ilk defa release kurulumuna geçilmelidir.

`prepare_signing.py` kalıcı anahtarı yalnızca ilk seferde üretir. `signing-private` klasörü özel tutulmalı,
yedeklenmeli ve hiçbir zaman web sunucusuna yüklenmemelidir. `gradlew.bat assembleRelease` ardından
`python package_update.py` çalıştırın. Dağıtılacak dosyalar ../output/fmna-mobile-update klasöründedir.
Sunucuya önce APK'yı, ardından JSON'u koyun. Sonraki sürümlerde versionCode değerini artırın.

## 4.3 yazıcı ve etiket düzeltmeleri

- Zebra ayarlarında seçilen Bluetooth adresi uygulama yeniden açıldığında da saklanır; paket QR, tekli etiket ve toplu baskı ekranları aynı seçimi kullanır. Önceki sürümde son bağlanılan yazıcı da korunur.
- Kayıtlı cihaz eşleştirilmiş listede yoksa başka yazıcıya kendiliğinden geçilmez; kullanıcı yeni cihazı seçer. Toplu baskı başladığı yazıcıyla devam eder.
- Kargo ve iade PDF/görselleri, 203 dpi'de 4 × 6 inç (812 × 1218 nokta) etiket alanına oranı korunarak ortalanır. Üste eklenen Box ID bandı kaldırılmıştır; paket ekleme QR etiketinin Box ID'si korunur.
- Her ZPL işi başlangıç ve yatay/dikey kaydırma değerlerini sıfırlar. Kâğıt sensörü ve yazıcı kalibrasyonu değiştirilmez.

Doğrulama: yazıcı seçim önceliği, cihaz sırası değişimi, eksik eşleştirme, etiket boyutlandırma ve QR içeriği için birim testleri bulunur. Gerçek cihazda iki Zebra arasından seçim yapıp uygulamayı yeniden açın; paket QR, tekli ve arka arkaya birkaç kargo etiketiyle seçimi ve fiziksel hizayı kontrol edin.

## 4.4 menüde sürüm ve güncelleme durumu

Sol menüde kurulu uygulamanın sürüm adı ve sürüm kodu gösterilir (ör. `Version 4.4 (16)`). Menü açıldığında güncelleme bilgisi sunucudan kontrol edilir ve sonuç menü açıkken yenilenir. Güncel, yeni sürüm var, kontrol ediliyor ve kontrol edilemedi durumları ayrı gösterilir; ağ hatası güncel olarak yorumlanmaz. `Check for updates / Buscar actualizaciones` düğmesiyle tekrar kontrol edip bulunan güncellemeyi indirme iletişim kutusunu açabilirsiniz. Geliştirme APK'larında sürüm bilgisi yanında geliştirme sürümü olduğu belirtilir.

## 4.5 uygulama içinden güncelleme

`Update now / Actualizar ahora` seçildiğinde yeni APK uygulamanın özel önbelleğine indirilir; tarayıcı veya İndirilenler klasöründeki dosyayı elle açmak gerekmez. İlerleme gösterilir ve indirme iptal edilebilir. Android kurulum ekranında `Update / Actualizar` onayı gerekir; uygulama silinmez, oturum ve yazıcı seçimi korunur.

Android ilk seferinde FMNA uygulamasına bu kaynaktan kurulum izni verilmesini ister. İzin ekranından dönüşte kurulum devam eder; izin verilmezse kullanıcı daha sonra tekrar deneyebilir. Tamamlanmış ve doğrulanmış aynı güncelleme önbellekteyse tekrar indirilmeden kullanılır. Dosyanın SHA-256 özeti, uygulama kimliği, sürüm kodu ve imzası kontrol edilir; hatalı veya farklı bir uygulamaya ait APK kuruluma gönderilmez. Sunucuya yine önce `mobileapp.apk`, sonra buna ait `mobile-update.json` yüklenir.

4.4 ve daha eski kurulumlar 4.5'e bir kez eski tarayıcılı akışla geçer. Uygulama içinden indirme, 4.5 kurulduktan sonraki güncellemelerde kullanılabilir. Tamamen sessiz kurulum yapılmaz; Android'in kurulum onayı korunur. Gerçek telefonda indirme, kaynak izni ve sistem kurulum ekranı ayrıca denenmelidir.

## 4.7 yazdırma başlangıcını hızlandırma

Aynı Zebra ile mevcut Bluetooth bağlantısı her baskıda yeniden kurulmaz. Farklı yazıcı seçildiğinde veya soket kapandığında yeni bağlantı açılır; ayarlardaki Bağlan düğmesi gerektiğinde bağlantıyı yeniler. Gönderim kesilirse mükerrer etiket riskini önlemek için otomatik baskı tekrarı yapılmaz.

Etiketin pikselleri toplu okunur ve byte başına String.format yerine Zebra'nın kayıpsız ASCII-hex tekrar kodları kullanılır. Yazıcıya gönderilen noktalar, siyah-beyaz eşiği, 203 dpi ve 4×6 ölçüsü korunur. Grafik alanları ZPL kılavuzundaki 99.999 byte sınırına göre satırlardan bölünür; tam etiket aynı konumda birleştirilir. Kaynak: [Zebra ZPL Programming Guide, ^GF / Alternative Data Compression](https://cpws.zebra.com/cpws/docs/zpl/zpl-zbi2-pm-en.pdf).

Tek etiket önizlemesi açılırken ZPL de hazırlanır; Yazdır düğmesi hazır veriyi gönderir. Kopya sayısı düğmeye basıldığında uygulanır. Bağlantı tekrar kullanımı, yazıcı değişimi, kısmi gönderimde tekrar yapılmaması ve sıkıştırılmış etiketin açıldığında eski çıktıyla aynı olması birim testleriyle doğrulanır. Gerçek baskının başlama süresi telefonda/yazıcıda ayrıca ölçülmelidir; ilk bağlantı ve yazıcının uykudan uyanması süre ekleyebilir.

## 4.8 paket fotoğraflarında kamera

Etiket, paket ve hasar fotoğrafı düğmeleri doğrudan kamerayı açar; galeriden seçim ayrıca kullanılabilir. Kamera izni verildiğinde çekime devam edilir. Çekim iptal edilirse önceki fotoğraf korunur. Kamera çıktısı yalnızca çekim klasörünü paylaşan ayrı bir FileProvider URI'sine yazılır; sonuç alındıktan sonra geçici dosya ve paylaşım izni temizlenir.

Android kamera açıkken uygulamayı yeniden oluşturursa hedef fotoğraf alanı, çekim dosyası ve girilmiş paket bilgileri geri yüklenir. Fotoğraflar büyük Bundle verisi yerine özel önbellekte saklanır. Fotoğraf yönü EXIF bilgisine göre düzeltilir; API'ye gönderilen 1280 piksel/JPEG75 veri biçimi korunur. Gerçek telefonda kamera, izin dönüşü, çekim iptali ve galeriden seçim ayrıca doğrulanmalıdır.

## 4.9 büyük paket QR etiketi

Paket ekleme QR etiketi 4×6 (812×1218 nokta) alanını kullanır. QR, dört modüllük beyaz kenarı korunarak 784×784 noktalık alana yerleştirilir. Altı haneli paket numaralarında siyah QR alanı 567×567 nokta, yaklaşık 71×71 mm olur; eski 10 nokta/modül baskının yaklaşık 2,7 katıdır. Box ID altta büyük ve ortalı kalır. Kargo etiketlerinin yerleşimi değiştirilmez.

QR, yazıcıdaki yerel barkod büyütme ayarına bağlı kalmadan tam noktalı sıkıştırılmış grafik olarak gönderilir. Önizleme açılırken baskı verisi hazırlanır. Sistem Yazdır da varsayılan 4×6 kâğıt ve aynı yerleşimi kullanır. QR içeriği düz Box ID olarak kalır; baştaki sıfırlar korunur. Testler gerçek ZPL grafik alanını açıp QR kodunu tekrar okur. Fiziksel baskı boyutu ve okunabilirliği gerçek Zebra üzerinde ayrıca doğrulanmalıdır.

## 4.10 Zebra etiket ve baskı ayarları

Zebra Yazıcı ekranında genişlik/yükseklik (inch, mm, cm), 4×6 hazır ölçüsü, normal/180° yön, koyuluk (0–30), gap/web, black mark ve continuous kâğıt türleri, yırtma konumu ve yatay/dikey kaydırma bulunur. Ayarlar Bluetooth adresine göre ayrı saklanır. Boş koyuluk/yırtma alanı ve “Use printer setting” medya seçimi mevcut yazıcı değerini korur; ekran yazıcıdan okunmuş değerleri gösterdiğini iddia etmez.

“Apply to Zebra” gerçek Bluetooth bağlantısına yapılandırma komutlarını gönderir; gönderim başarılıysa profili uygulamada kaydeder. “Apply & print test” aynı ayarlarla 123456 QR etiketi basar. Sonraki QR, kargo, toplu ve test baskıları seçili yazıcının ayarlarını her işte tekrar gönderir; yeniden açılan yazıcı için de uygulanır. Toplu baskı başladığı cihaz/profil ile devam eder. Kâğıt ölçüsü değişince PDF/görsel ve QR kesilmeden yeniden boyutlanır. Kaydırma bilinçli olarak içeriği kâğıt dışına taşıyabilir; başlangıç için sıfır kullanın.

QLn420 203 dpi baskı alanı için uygulama genişliği 203–832, yüksekliği 203–2436 nokta ile sınırlar. Kaydırmalar ±120 noktadır. `~SD` mutlak koyuluk ve `^MD0`, `^PO`, `^PW`, `^LL`, `^LT`, `^LS` ve üç haneli `~TA` komutları kullanılır. QLn sensörü için `media.type` / `media.sense_mode` SGD komutları ZPL'den önce CRLF ile gönderilir. Gap/mark etiket uzunluğunu yazıcının fiziksel sensörü belirleyebilir; continuous kâğıtta uzunluğu `^LL` belirler. Otomatik kalibrasyon veya her baskıda flash kaydı yapılmaz.

Kaynaklar: [Zebra ZPL/SGD Programming Guide](https://www.zebra.com/content/dam/support-dam/en/documentation/unrestricted/guide/software/zpl-zbi2-pg-en.pdf), [QLn kâğıt sensörü ayarları](https://support.zebra.com/article/Calibrating-Zebra-QLn-Series-Mobile-Printers?language=es_MX). Bluetooth yazımının tamamlanması yazıcının ayarı okuyup kabul ettiğine ilişkin cihaz yanıtı değildir; gerçek QLn420 üzerinde koyuluk, sensör ve hizalama ayrıca doğrulanmalıdır.

## 4.11 güncelleme önbelleği

APK indirme adresine beklenen sürüm kodu ve SHA-256 eklenir; önceki sürümün aynı adla önbelleğe alınmış dosyasıyla aynı URL kullanılmaz. İndirilen dosyanın özeti yine uyuşmazsa aynı iş içinde yalnızca bir kez benzersiz sorguyla tekrar indirilir. Her deneme geçici dosyayı sıfırdan yazar; tekrar da uyuşmazsa kurulum açılmaz. Ağ, imza ve sürüm hatalarında kendiliğinden tekrar yapılmaz. İptal ikinci indirmeyi de durdurur.

Sürüm bilgisi kontrolü her istekte benzersiz sorgu kullanır. JSON içindeki `apkUrl` eski uygulamalarla uyumluluk için sabit kalır. SHA-256, APK kimliği, beklenen sürüm ve imza kontrolleri korunur. Hata mesajı indirme, dosya doğrulama, yerel depolama, kurulum izni veya Android yükleyicisinin açılamaması durumlarını ayırır; teknik istisna `FmnaAppUpdate` etiketiyle logcat'e kaydedilir. Yeni sayfa veya bağlantı kontrol kartı eklenmez.

Sunucuda yeni JSON ile eski APK'nın birlikte dönmesi önceki sürümlerde genel hazırlama hatasına yol açar. Sunucuya önce APK, sonra eşleşen JSON yüklenmeli; Cloudflare'da iki dosyanın da önbelleği temizlenmeli ve tercihen bu adresler önbellek dışında tutulmalıdır. Sorgu parametrelerini yok sayan sunucu kuralları uygulamadaki cache ayrımını etkisiz bırakabilir. 4.11 henüz kurulu olmayan telefonda gerekirse bir kez `mobileapp.apk?v=23` ile elle güncelleyin. Birim testleri önbellek uyuşmazlığı, sınırlı tekrar ve iptali doğrular; fiziksel telefonda Android kurulum ekranı ayrıca doğrulanmalıdır.

## 4.12 yatay DHL etiketlerini dikey kâğıda sığdırma

Kargo/iade PDF veya görselinin eni boyundan büyük, seçili kâğıdın boyu eninden büyükse kaynak önce 90° saat yönünde çevrilir; sonra tamamı oranı korunarak kâğıda ortalanır. Böylece yan dönük DHL etiketleri 4×6 alanını dikey kullanır. Kırpma veya esnetme yapılmaz; kaynaktaki beyaz kenarlar korunur. Dönüş doğrudan PDF/görsel çizim matrisine uygulanır, küçük bir çıktı tekrar büyütülmez.

Bu kural taşıyıcı adına bağlı değildir: tekli normal gönderi yanıtında taşıyıcı alanı bulunmayabilir. İlk önizleme, yazıcı/kâğıt ölçüsü değiştiğinde yeniden çizim ve toplu baskı aynı rasterizer'ı kullanır. Zaten dikey veya kare kaynaklar, yatay/kare hedefler, paket QR/depo/test etiketleri mevcut davranışını korur. Yazıcının kullanıcı tarafından seçilmiş normal/180° ayarı ayrıca uygulanmaya devam eder. Dikey bir A4 sayfasının içinde küçük ve yan dönük bir etiket varsa içerik otomatik bulunup kırpılmaz.

Testler 621×399 kaynak geometrisini, gerçek çizim matrisinin köşe yönlerini, kâğıt içinde kalmayı ve ölçeğin her iki eksende aynı olmasını doğrular. Örnek DHL PDF'siyle görsel dönüş ayrıca kontrol edilir; gerçek Zebra üzerindeki fiziksel baskı bu çalışma sırasında denenmemiştir.

## 4.13 yazıcı ekranını sadeleştirme

Zebra Yazıcı sayfasındaki “Label Details / Datos de etiqueta” bölümü, Box/FMNA kodu, tracking, müşteri ve kopya alanları ile bu forma ait “Print Label” düğmesi kaldırıldı. Sayfa Bluetooth bağlantısı, kayıtlı yazıcı ayarları ve test baskısını içerir. Paket ekleme QR'ı, envanterden etiket yazdırma ve tekli/toplu kargo etiketi akışları korunur.

## 4.14 test QR'ında 0000

“Apply & print test / Aplicar e imprimir prueba” çıktısında hem QR verisi hem alttaki Box ID `0000` olur. Dört sıfır metin olarak korunur. Gerçek paket QR'ları kendi Box ID değerlerini kullanmaya devam eder.

## 4.15 etiket isteklerini arka plan kayıtlarından ayırma

Tekli/toplu etiket sorguları ve dosya indirmeleri ayrı iki ağ çalışanını kullanır. Önceki baskıların “yazdırıldı” kayıtları veya envanter istekleri normal üç çalışanı meşgul etse bile etiket işleri bu kuyruğun arkasında beklemez. Havuzlar süreç boyunca paylaşılır; ekran yeniden oluşturulduğunda yeni havuzlar açılmaz. Ekran kapanınca API'nin UI callback'leri bırakılır, devam eden veya geç tamamlanan Bluetooth gönderimine ait sayaç kayıtları kabul edilmeye devam eder. Sayaç veya baskı işlemi kendiliğinden tekrarlanmaz.

HTTP bağlantıları yanıt okuma/yazma veya durum kodu hatasında da `finally` içinde kapatılır. Mevcut etiket hazırlama iletişim kutusu indirme ve önizleme hazırlama aşamalarını ayrı metinlerle gösterir. Yeni sayfa kontrol kartı eklenmez; ağ zaman aşımı değerleri ve etiket içeriği korunur. Testler normal kuyruk tamamen doluyken etiket işinin başlayabildiğini ve havuz kapanma yarışlarında kabul edilen işlerin kaybolmadığını doğrular.

Bu değişiklik kodda bulunan bir kuyruk beklemesi olasılığını giderir. Telefonda bildirilen yaklaşık bir dakikalık gecikme canlı ölçülmemiştir; etiket sunucusunun yanıtı, dosya indirme süresi veya büyük PDF/görselin hazırlanması ayrıca gecikebilir. Sunucuya bu sürümün APK ve JSON dosyaları birlikte yüklenmelidir.

## 4.16 kargo etiketinde sağ altta Box ID

Kargo/iade etiketlerinin sağ altına gerçek paket numarasıyla `Box ID: 113803` biçiminde metin doğrudan çizilir. Etiketin mevcut ölçeği ve konumu aynen korunur; ek boşluk, alt bant veya beyaz zemin eklenmez. Metin sağ kenardan 16 ve alt kenardan 10 nokta içeride kalır; kalın 26 noktalık yazı uzun ID veya dar kâğıtta tamamı sığacak şekilde küçülür. Box ID yoksa hiçbir ek çizim yapılmaz. Baştaki sıfırlar korunur.

İlk önizleme, yazıcı/kâğıt değişikliğinde yeniden çizim ve toplu Zebra baskısı aynı Box ID yerleşimini kullanır. Paket QR etiketi ve `0000` test QR'ı kendi düzenini korur. Bu istek, 4.3'teki kargo etiketinden Box ID kaldırma kararını doğrudan sağ alta yazı ekleyerek günceller; Zebra ayarlarındaki eski Label Details formu geri gelmez.

Mevcut etiket geometri testleri korunur; ek testler Box ID'nin tamamını ve baştaki sıfırları korumasını, boş ID'yi atlamasını ve farklı kâğıt boyutlarında metin sınırlarını doğrular. Gerçek QLn420 üzerinde baskı ve barkod okuma ayrıca denenmelidir.

## 4.17 W paket formunu Warehouse web ile eşleştirme

W seçildiğinde ayrı Warehouse paket formu açılır. Web'deki `AddPackageItemsModal` gibi dört fotoğrafın tamamı zorunludur; inbound tracking, ağırlık, uzunluk, genişlik, yükseklik, stok, durum, marka, depo konumu ve mesaj isteğe bağlıdır. Stok boş başlar, otomatik 1 olmaz. Ölçüler cm/kg girilir; ağırlık için açık `lbs→kg` dönüştürme düğmesi bulunur. W formunda FS alanı yoktur. Verilen sayısal değerler sonlu olmalı, stok backend sözleşmesine göre tam sayı olmalıdır; boş değerler sıfır veya 1'e çevrilmeden JSON null olarak gönderilir.

Kayıt aynı `/MonterreyWareHouse/addwithemail` endpoint'ine `image1`–`image4` ve web ile aynı alan adlarıyla gider. Sunucunun döndürdüğü Warehouse ID ile mevcut Zebra QR ekranı açılır. Eski API yanıtında ID yoksa ve takip numarası varsa web'deki arama endpoint'inden bir kez okunur; sonuç aynı takip numarasıyla eşleşmezse farklı bir paketin QR'ı gösterilmez. Kayıt POST'u kendiliğinden tekrar edilmez. Kaydetme hatasında girilmiş bilgiler ve fotoğraflar korunur.

Devam eden W kayıt isteği ve sonucu Activity yerine ViewModel'de tutulur. Normal ekran dönüşünde yeni form aynı isteği bekler; ikinci kayıt göndermez. Tamamlanan sonuç yeni ekranın yaşam döngüsü hazır olduğunda işlenir. Bu koruma uygulama süreci sonlandırıldıktan sonraki belirsiz sunucu sonucunu veya sunucu tarafı idempotency ihtiyacını kapsamaz.

W fotoğrafları A/L/R fotoğraflarından ayrı anahtarlarla tutulur. W kapatma ve başarılı kayıt, alttaki A/L/R formunun taslağını silmez. Kamera izin/çekim dönüşlerinde W alanları ayrı Bundle ile, dört fotoğraf da özel dosyada saklanarak geri yüklenir; fotoğraf verisi Bundle'a konmaz. W seçiliyken ana formun Kaydet düğmesi gizlidir; W'ye tekrar basarak Warehouse formu yeniden açılabilir. A/L/R kayıt endpoint'i ve kuralları korunur.

Testler dört fotoğrafın doğru alanlara gitmesini, boş sayısal alanları, stok tam sayı sınırlarını, cm/kg ve lbs→kg dönüşümünü ve fotoğraf taslaklarının geri yüklenmesini kapsar. Canlı paket kaydı ve gerçek telefonda kamera/ekran dönüşü bu çalışma sırasında doğrulanmamıştır.

## 4.18 etiket önizlemesinde FS ve Box ID

Tekli kargo/iade etiketi önizlemesinde, görselin üstünde yeşil FS ve mavi Box ID bilgileri gösterilir. FS, mevcut etiket yanıtının Warehouse `orderId` alanından alınır; ek API isteği yapılmaz. FS yoksa `FS: —` gösterilir. Bu bilgiler yalnızca Android arayüzündedir; baskı görseli ve ZPL değişmez. Basılan etiketin sağ altındaki mevcut Box ID korunur, FS baskıya eklenmez ve etiket için yeni boşluk ayrılmaz.

## 4.19 Start Label Process sayaçları

Start Label Process ve envanterin tekli etiket açma akışı, dosya indirilip önizleme gösterildikten sonra `increment-label-opened` çağırır. Aynı önizlemenin yazıcı/kâğıt ayarı değişirken tekrar çizilmesi ikinci açılma sayılmaz. Bildirim doğru Warehouse satır ID'siyle gönderilir; Box ID yerine kullanılmaz. `id` ve `Id` yanıtları desteklenir.

Gönderi etiketi Zebra'ya başarıyla gönderildiğinde `increment-label-printed`, aynı kaydın FS kodu ve değiştirilmemiş kaynak etiket URL'siyle çağrılır. Başarısız veya iptal edilen baskı sayılmaz; çoklu kopya seçimi bir yazdırma işlemi sayılır. Sunucudaki mevcut kurala göre müşteri iade etiketleri gönderi yazdırma sayacına eklenmez. Toplu etiket alma zaten sunucuda açılmayı saydığı için ikinci bildirim gönderilmez; eski toplu yanıtların eksik baskı doğrulama bilgisi bu değişikliğin kapsamı dışındadır.

Sayaç isteği etiketi açmayı veya Bluetooth gönderimini bekletmez. Hata artık log ve Box ID içeren uyarıyla görünür; zaman aşımı sunucudaki artıştan sonra olabileceği için otomatik tekrar yapılmaz. Fiziksel baskı tekrarlanmaz. Mevcut sunucu endpoint'leri kullanılır; backend yayını gerekmez. Birim testleri tek açılma, başarısız baskı, doğru doğrulama verisi, iade ayrımı ve bekleyen/hatalı sayaç isteklerini kapsar; gerçek telefon/Zebra üzerinde canlı deneme yapılmamıştır.

## 4.20 boşluklu etiket kalibrasyonu

Zebra Yazıcı ekranındaki “Calibrate labels / Calibrar etiquetas” düğmesi seçili Bluetooth yazıcıda boşluklu etiket algılamasını seçer ve bir kez kalibrasyon komutu gönderir. Birkaç boş etiket ilerleyebilir. Kâğıt hareketi bitince Zebra kapatılıp açılmalı; FEED düğmesi her basışta bir etiket ilerletmelidir. Test baskısından önce uygulamadaki en/boy gerçek etiketle eşleştirilmelidir. Bu düğme siyah işaretli veya kesintisiz kâğıt için değildir.

Kalibrasyon, normal baskı ve ayar uygulamadan ayrı bir kullanıcı işlemidir. Mevcut sıralı Bluetooth bağlantısıyla `media.type=label`, `media.sense_mode=gap`, `~JC` ve `^XA^JUS^XZ` gönderilir; sonrasında ölçülen uzunluğu değiştiren bir `^LL` veya test etiketi gönderilmez. Gönderim başarılıysa yalnızca seçili yazıcının kayıtlı kâğıt tipi GAP yapılır; diğer profil değerleri ve formdaki ölçüler korunur. Gönderim hatası kendiliğinden tekrar edilmez. Ekrandaki sonuç komutun gönderildiğini belirtir; yazıcıdan fiziksel tamamlanma yanıtı okunmaz.

Kaynak: [Zebra QLn kalibrasyon yönergesi](https://support.zebra.com/article/Calibrating-Zebra-QLn-Series-Mobile-Printers?language=es_MX). Komut sırası ve normal baskıların kalibrasyon içermemesi birim testleriyle kontrol edilir; gerçek QLn420 üzerinde fiziksel sonuç ayrıca doğrulanmalıdır.

## 4.21 QLn etiket uzunluğunu uygulama ve doğrulama

Gerçek QLn420 ayar raporunda Gap/Notch seçiliyken ZPL Label Length 212 nokta görülmüştür; kullanılan 4×6 etiketin boyu uygulamanın 203 dpi ölçeğinde 1218 noktadır. Önceki sürüm yalnızca `^LL` gönderiyordu; bu komutun varsayılan uzunluk uygulama modu boşluklu/siyah işaretli kâğıdı kapsamaz. QLn'nin `zpl.label_length` SGD komutu artık seçilen yüksekliği ayar uygulamasında ve her baskıdan önce doğrudan yazar. Kalibrasyon normal baskıya eklenmez, etiket görseli/kopya sayısı değiştirilmez.

Zebra ekranında gerçek ölçüyü seçin (4×6 rulo için “Medida 4 × 6 pulgadas”), kâğıt tipini “Separación entre etiquetas” yapın ve “Aplicar a Zebra” düğmesine basın. Uygula, seçilen yazıcıya yeni bir bağlantıyla ayarları gönderir ve `zpl.label_length` değerini geri okur. Değer tam eşleşirse `^JUS` gönderilir ve uygulama profili kaydedilir. Uyumsuz değer, geçersiz yanıt veya sekiz saniyede yanıt gelmemesi hata olarak gösterilir; test etiketi gönderilmez ve otomatik tekrar yapılmaz. Normal baskı geri okuma veya flash kaydı yapmaz.

Doğrulanan uzunluk, sensörün fiziksel boşluğu gördüğünün kanıtı değildir. Uygula sonrasında FEED bir etiket ilerletmelidir; sonra tek test baskısı alınmalıdır. FEED hâlâ yanlış ilerlerse rulo yolu ve sensör ayrıca incelenmelidir. Kalibrasyon sensörün yeniden ölçtüğü uzunluğu kaydeder; tekrar 212 gibi yanlış değer oluşursa gerçek ölçüyü Uygula ile yeniden yazın. Rapordaki CPCL “Height 65535” alanı bu ZPL uzunluğuyla aynı alan olarak yorumlanmamalıdır.

Kaynaklar: [QLn firmware notları, zpl.label_length](https://www.zebra.com/content/dam/support-dam/en/documentation/unrestricted/release-notes/Link-OS-v6.2-ReleaseNotes.pdf), [^LL davranışı](https://docs.zebra.com/us/en/printers/software/zpl-pg/c-zpl-zpl-commands/r-zpl-ll.html). Testler 212/1218 uyumsuzluğunu, doğru yanıtı, kopuk/eksik yanıtı, doğru yazıcıya gönderimi, doğrulamadan önce kaydetmemeyi ve komut/baskı tekrarının yapılmamasını kapsar. Fiziksel yazıcı sonucu ayrıca doğrulanmalıdır.

## 4.22 Add Package (Oto FS)

Menüde mevcut Add Package altında ayrı bir Oto FS sayfası vardır. Eski sayfa aynı kayıt/QR akışını kullanır. Yeni sayfada etiket fotoğrafı çekilince veya galeriden seçilince mevcut uzaktaki `fs-photo-check/jobs` API'sine gönderilir; bilgisayardaki AutoFsPhotoReader/Ollama okur. Telefonun Ollama'ya doğrudan bağlantısı veya worker anahtarı yoktur. Yalnız FS okunur; müşteri adı ve sipariş sistemde doğrulanmadan alan otomatik doldurulmaz. SYN kullanılmaz. Okunamaması “etikette FS yok” olarak sunulmaz.

Ölçü ve diğer fotoğraflar okuma sırasında girilebilir. Yeni etiket fotoğrafı önceki okumayı iptal eder; eski sonuç, elle girilen veya silinen FS'yi değiştiremez. Oto FS etiket fotoğrafı en çok 2400 piksel/JPEG94 hazırlanır; eski sayfa ve diğer fotoğrafların 1280/JPEG75 biçimi korunur. Okuma en çok dört dakika sürer; durum iki saniyede bir sorgulanır. FS boşken okuma devam ediyorsa kayıt bekler; elle FS girilirse kayıt yapılabilir.

Kayıt sonrası sunucunun döndürdüğü gerçek satır ID, Box ID ve Order ID ile `POST /LaredoWarehouse/{id}/intake-auto-label` çağrılır. Bu endpoint aynı Start Auto Label kurallarını yalnız yeni kayda uygular. Uygun pakette kargo etiketi mevcut Zebra önizlemesinde açılır ve gerçek Box ID sağ altına çizilir. Diğer sonuçlarda Box ID QR ve açıklama gösterilir. Kayıt başarılı olup etiket kararı/indirme başarısızsa QR gösterilir; kayıt POST'u tekrarlanmaz. Mükerrer kayıt yalnız açık kullanıcı onayıyla forceAdd olarak gönderilir.

Kayıt ve etiket kararı ViewModel'de ekran dönüşü boyunca korunur; sonuç önizlemesi kapatılana kadar receipt tutulur. Yeniden oluşturulan ekranda eski kaydedilmiş form tekrar kayıt için açılmaz. Etiket önizlemesi Bluetooth izni olmadan görülebilir; yazdırma kullanıcı eylemi ve Bluetooth izni gerektirir. Etiket açıldı/yazdırıldı sayaçları mevcut API üzerinden doğru Warehouse satırına gider; baskı kendiliğinden tekrarlanmaz. Sürecin Android tarafından tamamen öldürülmesi ağdaki kayıt sonucunu belirsiz bırakabilir; böyle bir durumda yeniden kayıt öncesi envanter kontrol edilmelidir.

W depo seçeneği mevcut ayrı Warehouse formunu ve QR davranışını korur; Laredo Auto Label kararı W kaydına uygulanmaz. Fiziksel telefon/kamera ve Zebra baskısı ayrıca sahada denenmelidir. Testler gerçek paket veya taşıyıcı etiketi satın almaz.

Dağıtım sürümü 4.22 / versionCode 34'tür. Mevcut kalıcı release anahtarıyla imzalanır. `python package_update.py --output <klasör>` yalnız APK, SHA-256 içeren güncelleme JSON'u, yükleme yönergesi ve ZIP üretir. Sunucuya önce APK, sonra JSON yüklenmelidir; signing-private dağıtılmaz. `-PautoFsTest=true` debug derlemesi ayrı `.autofstest` uygulama kimliği kullanarak mevcut telefon kurulumuna dokunmadan emülatör testine izin verir.

## 4.23 iki kayıt ekranında Save kilidi ve yükleme göstergesi

Normal Add Package ve Add Package (Oto FS) aynı LoadingButton bileşenini kullanır. İlk geçerli kayıtta Save ve Sıfırla pasifleştirilir; istek sürerken Save içinde gösterge döner. Auto FS paket oluşturulduktan sonra etiket kontrolü bitene kadar “Checking label… / Verificando…” gösterir. Mükerrer onayı veya kayıt sonucu açıldığında gösterge durur, sonuç tüketilene kadar ikinci gönderim kapalı kalır. Hata sonrası açık yeniden deneme mümkündür. Bekleyen kayıt sırasında sayfa değiştirme, dil değiştirme ve çıkış engellenir; Android ekranı yeniden oluşturursa kilit ve gösterge geri yüklenir. W formundaki mevcut gönderim kilidine de gösterge eklenmiştir.

Sürüm 4.23 / versionCode 35 iki sayfayı da içerir. Android instrumentation testleri iki gerçek ekranda 100 hızlı basışı, yükleme göstergesini, reset kilidini ve ekran yeniden oluşturmayı sahte sonuçlarla doğrular; canlı paket oluşturmaz. Ayrı test uygulaması için `gradlew.bat -PautoFsTest=true connectedDebugAndroidTest` kullanılır. APK ve güncelleme dosyalarının hazırlanması sunucuya yayınlama anlamına gelmez.

Aynı sürümde kargo etiketi önizlemesi başarılı yazıcı gönderiminden sonra otomatik kapanmaz. QR önizlemesi de açık kalır; her gönderim bittikten sonra Yazdır yeniden kullanılabilir. Pencereyi kullanıcı Kapat/geri ile kapatır. Yeniden yazdırma aynı hazırlanmış etiket/QR'ı kullanır, yeni paket veya taşıyıcı etiketi oluşturmaz. Bluetooth gönderimi fiziksel kâğıt çıkışını doğrulamaz; kâğıt bittiyse kullanıcı kâğıdı tamamlayıp tekrar Yazdır'a basabilir. Gönderim sırasında ek basışlar engellenir, kendiliğinden tekrar baskı yapılmaz.

## 4.24 - Telefonda CORTE MANUAL / TEAR OFF

Zebra Printer ayarlarında, kâğıt tipinin altında “Activar CORTE MANUAL / Activate TEAR OFF” düğmesi bulunur. Ekrandan CORTADOR modu değiştirilemeyen QLn420'ye bilgisayar gerekmeden seçili Bluetooth adresi üzerinden `^XA^MMT^XZ` gönderir. Bu ayrı işlem formdaki etiket ölçülerini, koyuluğu veya sensör ayarını uygulamaz; normal baskılara eklenmez.

İşlem sıralı yazıcı kuyruğunda yeni bağlantı açar, `! U1 getvar "ezpl.print_mode"` yanıtını okur ve yalnızca `tear off` doğrulanırsa `^XA^JUS^XZ` ile kaydetme komutunu gönderir. CORTADOR veya başka bir mod, desteklenmeyen/bozuk yanıt, zaman aşımı, bağlantı kesilmesi veya kaydetme gönderim hatası başarı olarak gösterilmez. Otomatik tekrar, kalibrasyon veya test etiketi gönderilmez. İşlem sürerken ayar/kalibrasyon düğmeleri kilitlenir; seçili yazıcı değişirse eski cihazın sonucu yeni cihazda gösterilmez.

Doğrulama yazıcının bildirdiği etkin modu kapsar; fiziksel FEED hizalamasını veya yeniden başlatma sonrası kalıcılığı ölçmez. Başarı mesajı Zebra'yı kapatıp açarak FEED kontrolünü ister. Sensör veya mekanik sorunun bu değişiklikle çözüldüğü iddia edilmez. 4.23 paket ekleme ve yeniden yazdırma özellikleri korunur.

Kaynaklar: [Zebra ^MM / Print Mode](https://www.zebra.com/content/dam/support-dam/en/documentation/unrestricted/guide/software/zpl-zbi2-pg-en.pdf#page=305), [QLn SGD ayar karşılıkları](https://www.zebra.com/content/dam/support-dam/en/documentation/unrestricted/guide/software/cpcl-link-os-pg-en.pdf#page=248).

"""After assembleRelease, create only public distribution files (never signing keys)."""
from pathlib import Path
import argparse, hashlib, json, re, shutil, zipfile

project = Path(__file__).resolve().parent
gradle = (project / 'app/build.gradle.kts').read_text(encoding='utf-8')
code = int(re.search(r'versionCode = (\d+)', gradle)[1])
name = re.search(r'versionName = "([^"]+)"', gradle)[1]
apk = project / 'app/build/outputs/apk/release/app-release.apk'
if not apk.is_file(): raise SystemExit('Build signed release first: gradlew.bat assembleRelease')
parser = argparse.ArgumentParser()
parser.add_argument('--output', type=Path, default=project.parent / 'output/fmna-mobile-update')
out = parser.parse_args().output.resolve()
out.mkdir(parents=True, exist_ok=True)
shutil.copy2(apk, out/'mobileapp.apk')
manifest = {
    'versionCode': code, 'versionName': name,
    'apkUrl': 'https://desktop.fmnaship.com/desktopapp/mobileapp.apk',
    'notes': 'Add Package remembers the selected depot until you change it, including after saving a package or reopening the app. The FS reading panel now contains only Read photo again, and the Customer FS code description has been removed. Automatic FS reading and label flow are preserved.',
    'notesEs': 'Agregar paquete recuerda el depósito seleccionado hasta que lo cambies, incluso después de guardar o reabrir la app. El panel de lectura FS solo muestra Volver a leer la foto; se elimina la descripción del código FS. Se mantienen la lectura automática y el flujo de etiquetas.',
    'sha256': hashlib.sha256(apk.read_bytes()).hexdigest()
}
(out/'mobile-update.json').write_text(json.dumps(manifest, ensure_ascii=False, indent=2), encoding='utf-8')
instructions = f'''FMNA MOBILE — SUNUCUYA YÜKLEME

Bu paketteki yalnızca iki dosyayı mevcut desktopapp klasörüne yükleyin:
  mobileapp.apk
  mobile-update.json

Son adresler:
https://desktop.fmnaship.com/desktopapp/mobileapp.apk
https://desktop.fmnaship.com/desktopapp/mobile-update.json

Önce APK'yı, sonra JSON'u yayınlayın. Mümkünse geçici adla yükleyip atomik olarak yeniden adlandırın.
JSON önbelleği: Cache-Control: no-cache. APK: application/vnd.android.package-archive.
JSON: application/json. Adresler giriş sayfasına veya HTML sayfasına yönlenmemeli.
Cloudflare kullanılıyorsa bu iki adresi önbellek dışında tutun; eski sürümler için yüklemeden sonra
mobileapp.apk ve mobile-update.json önbelleğini temizleyin. Yeni APK ile JSON aynı sürümün dosyaları olmalıdır.
JSON içindeki apkUrl sabit kalmalıdır; eski uygulamalar başka adresi kabul etmez.
4.11 ve sonrası APK isteğine sürüm ve SHA-256 ekler; uyumsuz önbellek cevabında bir kez yeni istekle dener.
JSON kontrolü de her istekte yeni sorgu kullanır. Sunucunun sorguları yok sayan cache kuralı olmamalıdır.
IIS kullanıyorsanız gerekirse .apk MIME türünü ekleyin; mevcut web.config dosyasını değiştirmeden önce kontrol edin.

İlk kurulum: Çalışanlara mobileapp.apk bağlantısını gönderin.
Yeni sürüm: app/build.gradle.kts versionCode değerini artırın; versionName değerini güncelleyin.
Android Studio JBR ile gradlew.bat assembleRelease çalıştırın; ardından python package_update.py.
Yeni APK ve JSON'u yukarıdaki sırayla yükleyin. Aynı signing-private klasörü her sürümde kullanılmalıdır.

Uygulama açılışta kontrol eder. Menüde Check for updates / Buscar actualizaciones de bulunur.
4.5 ve sonrasında güncelleme uygulama içinde indirilir; kullanıcı Android'de Update/Actualizar'ı onaylar.
İlk seferinde FMNA uygulaması için bu kaynaktan kurulum izni gerekebilir. Sessiz veya zorunlu yükleme yapılmaz.
4.4 ve daha eski sürümler 4.5'e bir kez mevcut tarayıcılı indirme yoluyla geçer.
Eski uygulamada güncelleme hazırlanamazsa ilk geçişte mobileapp.apk?v={code} adresinden elle indirin;
Android'de mevcut uygulamayı güncelleyin. 4.11 kurulduktan sonraki güncellemeler yeni akışı kullanır.
Çalışanlar yayın sürümünü silmeden güncelleyebilir; veriler korunur.

ÖNEMLİ: signing-private dağıtım anahtarı ve parolasını güvenli bir yerde yedekleyin.
Bu klasörü sunucuya, herkese açık bir yere veya bu dağıtım ZIP'ine koymayın.
Şu anki Android Studio debug sürümünün imzası farklıdır; release'e geçerken bir defalık kaldırıp kurmak
gerekebilir ve yerel oturum/ayarlar silinir. Çalışanlara ilk günden bu release APK'yı gönderin.

Bu dosyalar yerelde hazırlanmıştır; sunucuya yükleme yapılmamıştır.
'''
(out/'KURULUM.txt').write_text(instructions, encoding='utf-8')
with zipfile.ZipFile(out.parent / (out.name + '.zip'),'w',zipfile.ZIP_DEFLATED) as archive:
    for filename in ('mobileapp.apk','mobile-update.json','KURULUM.txt'):
        archive.write(out/filename, filename)
print('Public update package:', out)

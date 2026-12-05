# GitHub ile güncelleme (tam / APK sürümü)

Tam (APK) sürüm, **Ayarlar → Hakkında → Güncelleme** bölümünden GitHub'daki en son yayını denetler,
APK'yı indirir, doğrular ve Android'in kurulum ekranını açar. Play / Pro sürümlerinde bu özellik yoktur
(Google Play politikası gereği güncellemeyi Play yapar).

## Bir kerelik kurulum

1. **Depo oluşturun.** github.com → New repository (ör. `SMSplayers`). Güncelleme denetimi anahtarsız çalıştığı için
   depo **public** olmalı. (Kaynak kodu gizli kalsın istiyorsanız yalnızca yayınlar için ayrı bir public depo açıp
   `UPDATE_REPO` olarak onu yazın; derleme ardından APK'yı o depoya yüklemeniz gerekir.)
2. **Güncelleme deposunu yazın.** `gradle.properties` içinde:
   `UPDATE_REPO=kullaniciadi/SMSplayers`
3. **İmza anahtarı** (yoksa bir kez oluşturun ve YEDEKLEYİN — kaybolursa kullanıcılar güncelleyemez):
   ```
   keytool -genkey -v -keystore smsplayers-release.jks -alias smsplayers -keyalg RSA -keysize 2048 -validity 10000
   ```
4. **GitHub Secrets** (depo → Settings → Secrets and variables → Actions → New repository secret):
   | Ad | Değer |
   |---|---|
   | `KEYSTORE_BASE64` | PowerShell: `[Convert]::ToBase64String([IO.File]::ReadAllBytes("smsplayers-release.jks")) \| Set-Clipboard` |
   | `KEYSTORE_PASSWORD` | keystore parolası |
   | `KEY_ALIAS` | `smsplayers` |
   | `KEY_PASSWORD` | anahtar parolası |
5. **Kodu gönderin** (klasörde, Git kuruluyken):
   ```
   git init
   git add .
   git commit -m "SMSplayers 2.11"
   git branch -M main
   git remote add origin https://github.com/kullaniciadi/SMSplayers.git
   git push -u origin main
   ```
   `.gitignore` keystore dosyalarını ve `keystore.properties`'i zaten dışarıda bırakır; yine de `git status` ile kontrol edin.

## Her yeni sürümde

1. `app/build.gradle.kts` içinde `versionCode`'u artırın, `versionName`'i güncelleyin (ör. `2.12`).
2. Commit edip etiket gönderin — etiket `v` + versionName olmalı:
   ```
   git commit -am "SMSplayers 2.12"
   git tag v2.12
   git push origin main --tags
   ```
3. GitHub Actions (`.github/workflows/release.yml`) tam APK'yı derler, imzalar ve **Releases** sayfasına
   `SMSplayers-v2.12-full.apk` + `SHA256SUMS.txt` olarak yükler. Etiket ile `versionName` uyuşmazsa derleme durur
   (kullanıcıda sonsuz "güncelleme var" döngüsünü önler).
4. Kullanıcıların uygulaması en geç 12 saat içinde (ya da Hakkında'dan elle) yeni sürümü görür.

## Güvenlik notları
- APK yalnızca HTTPS ile indirilir; GitHub'ın verdiği SHA-256 özeti, paket adı, sürüm kodu ve imza anahtarı
  kurulumdan önce uygulama içinde doğrulanır. Android de farklı anahtarla imzalı güncellemeyi zaten reddeder.
- **Aynı imza anahtarını** her zaman kullanın. Debug ile imzalı APK, release kurulumunun üstüne yüklenemez.
- `play` ve `full` derlemelerinin paket adı aynıdır (`com.smsplayers.app`): Play'den kurulu uygulamanın üstüne
  GitHub APK'sı yüklenemez (imza farklı), tersi de geçerli. Aynı cihazda ikisini birden isterseniz `full` için
  `applicationIdSuffix` eklemeyi düşünün (mevcut APK kullanıcıları için bir kerelik yeniden kurulum gerekir).
- Gizlilik metnine güncelleme denetimi (api.github.com) eklendi; kullanıcı Hakkında'dan kapatabilir.

# SMSplayers

[![Son sürüm](https://img.shields.io/github/v/release/ersim5835/SMSplayers?label=son%20s%C3%BCr%C3%BCm)](https://github.com/ersim5835/SMSplayers/releases/latest)
![Android](https://img.shields.io/badge/Android-7.0%2B-3DDC84?logo=android&logoColor=white)
![Android TV](https://img.shields.io/badge/Android%20TV-uyumlu-1A73E8)
![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?logo=kotlin&logoColor=white)

**Kendi M3U / M3U8 listenizi ve Xtream Codes hesabınızı oynatan medya oynatıcı.** Android telefon, tablet ve Android TV için; Jetpack Compose ve Media3 ExoPlayer ile yazıldı.

> ⚠️ **Uygulama hiçbir kanal, film, dizi veya liste sunmaz, satmaz, barındırmaz.** Yalnızca sizin eklediğiniz listeyi oynatır. Aşağıdaki [yasal uyarıyı](#️-yasal-uyarı) okuyun.

---

## İndirme ve kurulum

1. [**Releases**](https://github.com/ersim5835/SMSplayers/releases/latest) sayfasından en son `SMSplayers-vX.Y-full.apk` dosyasını indirin.
2. Telefonda açıp kurun. Android "bilinmeyen kaynaklardan yükleme" izni isterse verin.
3. Android TV için APK'yı USB ile ya da `adb install SMSplayers-vX.Y-full.apk` komutuyla kurabilirsiniz.
4. Uygulamayı açın, kullanım koşullarını kabul edin, **Kullanıcı ekle** ile listenizi tanıtın.

**Güncelleme:** APK sürümü, **Ayarlar → Hakkında → Güncelleme** bölümünden GitHub'daki yeni sürümü denetler (açılışta günde en fazla bir kez, kapatılabilir). İndirilen dosya kurulmadan önce SHA-256, paket adı, sürüm kodu ve imza anahtarı açısından doğrulanır.

## Özellikler

**Giriş ve listeler**
- Birden fazla kullanıcı profili (her birinin kendi listesi, rengi ve ayarları)
- Giriş yöntemleri: M3U adresi, cihazdan `.m3u` dosyası, **Xtream Codes** (sunucu, kullanıcı adı, şifre)
- Hızlı açılış: ayrıştırılmış liste ve rehber önbelleği, ağı beklemeden otomatik giriş (eskiyse arka planda yenilenir)
- Kanallar / Filmler / Diziler kategorileri, arama, favoriler
- **Alt kategoriler** seçilebilir: kanallarda ülke › tür / listedeki gruplar / A–Z, filmlerde yıla göre / türe göre / A–Z, dizilerde A–Z / listedeki gruplar (APK sürümünde ayrıca platforma göre)
- Filmlerde **Yeni vizyon** ve **Son eklenenler** grupları; dizilerde sezon / bölüm listesi
- EPG (program rehberi, XMLTV), şimdi / sonra gösterimi

**Oynatıcı**
- Media3 ExoPlayer: HLS, DASH, TS ve yaygın video biçimleri
- Kalite, ses ve altyazı seçimi, oynatma hızı
- **1–6 ekran** birden izleme (çoklu ekran), kare seçimi, ses seçili karede
- Film / dizi kaldığı yerden devam, hızlı kanal geçişi
- Resim içinde resim (PiP), **Chromecast**, kulaklık çıkınca durma
- Android TV: Leanback, uzaktan kumanda (D-pad) uyumlu gezinme

**Gizlilik ve ağ**
- Ebeveyn denetimi: PIN, kilitlenebilen gruplar, yetişkin içerik kilidi
- Liste adresleri, PIN ve parolalar Android Keystore (AES-256-GCM) ile şifreli saklanır
- DNS-over-HTTPS, proxy, özel User-Agent; **APK sürümünde** ek olarak WireGuard VPN
- Hesap, analitik veya izleme yok; veriler yalnızca cihazda kalır
- Arayüz Türkçe ve İngilizce

## Sürümler (flavor)

| Sürüm | Reklam | VPN | Dağıtım |
|---|---|---|---|
| **full** (APK) | yok | WireGuard + ek User-Agent seçenekleri | GitHub Releases |
| **play** | AdMob banner (yalnızca telefon) | yok | Google Play, ücretsiz |
| **pro** | yok | yok | Google Play, reklamsız (`.pro`) |

Uygulama içi güncelleme yalnızca **full** sürümdedir. Play sürümlerini Google Play günceller (Play politikası gereği uygulama kendini güncelleyemez). Ayrıntılar: [`PLAY_STORE_NOTES.md`](PLAY_STORE_NOTES.md)

## Kaynaktan derleme

Gereksinimler: Android Studio (güncel sürüm) ve JDK 17.

```bash
git clone https://github.com/ersim5835/SMSplayers.git
```

1. Android Studio'da klasörü **Open** ile açın (yolunda Türkçe karakter olmasın), Gradle senkronizasyonunu bekleyin.
2. Cihaz seçip **Run** deyin ya da komut satırından:

```bash
gradle assembleFullDebug        # APK (VPN'li), hata ayıklama
gradle assembleFullRelease      # imzalı APK (keystore gerekir)
gradle bundlePlayRelease        # Google Play AAB (reklamlı)
gradle bundleProRelease         # Google Play AAB (reklamsız)
```

`gradle-wrapper.jar` depoda yoktur; Android Studio Gradle'ı kendisi indirir ya da `gradle wrapper --gradle-version 8.11.1` çalıştırın.

**İmzalı derleme için** `keystore.properties.example` dosyasını `keystore.properties` olarak kopyalayıp doldurun. Anahtar ve parolalar **asla depoya eklenmez** (`.gitignore` dışarıda bırakır).

## Yeni sürüm yayınlama (GitHub Actions)

`v*` etiketi gönderilince `.github/workflows/release.yml` tam APK'yı derler, imzalar ve **Releases** sayfasına yükler.

```bash
# app/build.gradle.kts içinde versionCode / versionName güncellendikten sonra
git commit -am "SMSplayers 2.15"
git tag v2.15
git push origin master --tags
```

Etiket (`v2.15`) ile `versionName` (`2.15`) aynı olmalıdır, değilse derleme durur. Kurulum adımları (GitHub Secrets, imza anahtarı, `UPDATE_REPO`): [`GITHUB_GUNCELLEME.md`](GITHUB_GUNCELLEME.md)

## Proje yapısı

```
app/src/main/    ortak kod (arayüz, oynatıcı, liste ayrıştırma, ayarlar)
app/src/full/    APK sürümü: WireGuard VPN, GitHub güncelleyici
app/src/play/    Play sürümleri için VPN / güncelleyici boş karşılıkları
app/src/ads/     reklamlı (play) sürüm: AdMob
app/src/noads/   reklamsız sürümler
legal/           sorumluluk reddi, kullanım koşulları, gizlilik politikası (HTML)
store/           mağaza görselleri
.github/         sürüm yayınlama iş akışı
```

Sürüm geçmişi: [`CHANGELOG.md`](CHANGELOG.md)

---

## ⚠️ Yasal uyarı

**Bu uygulama hiçbir kanal listesi, canlı yayın, film veya dizi içeriği sunmaz, satmaz veya barındırmaz.**

- Tüm M3U / M3U8 listeleri ve Xtream hesapları **yalnızca kullanıcı** tarafından eklenir.
- Listelerin ve içeriklerin yasallığı **tamamen kullanıcının sorumluluğundadır**. Telif hakkıyla korunan yayınları izleme hakkınız yoksa uygulamayı o amaçla kullanmayın.
- Geliştirici, kullanıcı listeleri veya üçüncü taraf sunucular nedeniyle oluşacak hukuki / mali sonuçlardan **sorumlu değildir**.
- Uygulama üzerinden telifli içerik satışı veya vaadi (ör. "premium paket", "spor paketi") yapılamaz.
- Uygulamada adı geçen platform ve kanal isimleri yalnızca kullanıcının kendi listesini gruplamaya yarar; ilgili markalarla bağlantı veya ortaklık yoktur.

İlk açılışta **Sorumluluk Reddi**, **Kullanım Koşulları** ve **Gizlilik Politikası** (TR + EN) kabul edilir; metinler **Ayarlar → Yasal** bölümünde ve [`legal/`](legal/) klasöründe bulunur.

### Gizlilik özeti
- Hesap, analitik veya reklam izleme yok (Play'in ücretsiz sürümündeki AdMob reklamları hariç)
- Listeler, PIN ve ayarlar yalnızca cihazda; geliştirici sunucusuna veri gönderilmez
- Üçüncü taraf bağlantıları: kullanıcının eklediği liste sunucuları, seçilen DNS sağlayıcısı, isteğe bağlı bağlantı testi (ipinfo.io), Chromecast kullanılırsa Google Play Hizmetleri, APK sürümünde güncelleme denetimi için GitHub (`api.github.com`)

---

## English summary

**SMSplayers** is a media player for Android, Android TV and tablets that plays **your own** M3U / M3U8 playlists and Xtream Codes accounts. It ships **no channels or content**; you are responsible for the playlists you add.

- Multiple user profiles, sign-in by M3U URL, local file or Xtream Codes
- Live / Movies / Series with selectable sub-categories, "New releases" and "Recently added" lists, favourites, search, EPG
- ExoPlayer-based player: quality / audio / subtitle selection, up to 6 simultaneous screens, PiP, Chromecast, resume playback
- Parental PIN, encrypted local storage (Android Keystore), DNS-over-HTTPS, proxy; WireGuard VPN in the APK build
- Android TV remote-friendly UI; Turkish and English interface
- The APK build can update itself from GitHub Releases (verified by SHA-256, package name, version code and signing key)

Download the latest APK from [Releases](https://github.com/ersim5835/SMSplayers/releases/latest).

## Lisans

Henüz bir açık kaynak lisansı eklenmedi; bu durumda varsayılan olarak tüm hakları saklıdır. Kodu paylaşmak istediğiniz koşulları belirtmek için depoya bir `LICENSE` dosyası ekleyin.

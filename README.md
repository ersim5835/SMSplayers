# SMSplayers 2.0 (Android + Android TV / Kotlin)

Jetpack Compose + Media3 ExoPlayer ile **kullanıcı tarafından sağlanan** M3U/M3U8 listelerini oynatan bir medya oynatıcısı.

---

## ⚠️ Yasal Uyarı / Sorumluluk Reddi

**Bu uygulama hiçbir kanal listesi, canlı yayın, film veya dizi içeriği sunmaz, satmaz veya barındırmaz.**

- Tüm M3U / M3U8 listeleri **yalnızca kullanıcı** tarafından eklenir.
- Listelerin ve içeriklerin yasallığı **tamamen kullanıcının sorumluluğundadır**.
- Telif hakkıyla korunan yayınları izleme hakkınız yoksa bu uygulamayı o amaçla kullanmayın.
- Geliştirici, kullanıcı listeleri veya üçüncü taraf sunucular nedeniyle oluşacak hukuki / mali sonuçlardan **sorumlu değildir**.
- Uygulama üzerinden “premium üyelik”, “spor paketi”, “sinema paketi” vb. adlarla telifli içerik satışı veya vaadi **yasaktır** ve Google Play / yasal yaptırımlara yol açabilir.

İlk açılışta kullanıcı **Sorumluluk Reddi**, **Kullanım Koşulları** ve **Gizlilik Politikası**nı (TR + EN) kabul etmek zorundadır. Metinler **Ayarlar → Yasal / Legal** bölümünde her zaman okunabilir.

### Gizlilik (özet)
- Hesap / analitik / reklam izleme yok
- Listeler, PIN, ayarlar yalnızca cihazda
- Geliştirici sunucusuna veri gönderilmez
- Cast kullanılıyorsa Google Play Hizmetleri’nin kendi politikası geçerli

Google Play’e yüklerken:
- Açıklamada Netflix, HBO, Sky, DAZN vb. marka isimlerini **anahtar kelime olarak kullanmayın**.
- “Hazır kanallar”, “binlerce kanal ücretsiz” gibi ifadelerden kaçının.
- Yalnızca “kendi M3U listenizi oynatın” mesajını verin.

---

## Düzeltmeler (v2.0)

- ✅ Gradle Wrapper, buildTypes (debug/release), R8 + ProGuard
- ✅ Android 14+ VPN / Foreground Service izinleri
- ✅ Network Security Config, Cast dependency, NDK ABI filtreleri
- ✅ **Yasal koruma:** İlk açılış onayı, Sorumluluk Reddi, ToS, Gizlilik Politikası (TR+EN), Ayarlar → Yasal
- ✅ Platform isimlerinin tanıtım dilinden arındırılması (yalnızca kullanıcı listesi gruplama yardımcısı)

---

## Çalıştırma

1. Android Studio’da klasörü **Open** ile açın.
2. Gradle senkronizasyonunu bekleyin.
3. Run.

### Release APK

**Build → Generate Signed Bundle / APK** → release.

```bash
./gradlew assembleRelease
```

---

## Özellikler (özet)

- Kullanıcı profilleri (her biri kendi M3U adresi)
- Kanallar / Filmler / Diziler kategorileri
- EPG (isteğe bağlı)
- WireGuard VPN, DNS-over-HTTPS, Proxy, özel User-Agent
- Ebeveyn denetimi (PIN)
- Chromecast
- Android TV (Leanback)

---

## Notlar

- Uygulama kendi VPN sunucusu veya hazır liste sağlamaz.
- Yalnızca izleme hakkınız olan listeleri kullanın.
- Paket adı şu an `com.smsplayers.app` – mağaza yayını öncesi değiştirin.


## v2.1 değişiklikleri (kod incelemesi düzeltmeleri)
- Çoklu ekran telefonda tekrar çalışıyor ("tek ekran" ayarı yalnızca Android TV'de).
- Orijinal group-title korunuyor: platform gruplaması (Netflix, Disney…) ve yetişkin içerik kilidi çalışıyor.
- Türkçe büyük/küçük harf (İ/ı) eşleşme hatası giderildi; ülke tespiti sıkılaştırıldı.
- PIN: rastgele tuzlu PBKDF2 + 5 yanlışta 60 sn bekleme. Yedekleme kapatıldı, kullanıcı CA'sı yalnızca debug'da.
- Ses odağı, kulaklık çıkınca durma, arka planda duraklatma, PiP, tam ekranda sistem çubuklarını gizleme.
- Film/dizi kaldığı yerden devam, "Tekrar dene" düğmesi, 5xx/429 otomatik yeniden deneme.
- Çevrimdışı liste önbelleği ve cihazdan .m3u dosyası seçme.
- targetSdk 36 (Play gereği) ve güncel araç sürümleri.

## Derleme
gradle-wrapper.jar pakette yok. Android Studio'da projeyi açın (Gradle'ı kendisi indirir) ya da
`gradle wrapper --gradle-version 8.11.1` çalıştırın. JDK 17 gerekir.

## v2.2 değişiklikleri
- WireGuard anahtarı, proxy parolası ve kullanıcı listesi (adresler dahil) Android Keystore AES-256-GCM ile şifreleniyor; eski düz kayıtlar otomatik taşınıyor.
- EPG: tvg-id yoksa kanal adı (XMLTV display-name) ile eşleşme, 24 saatlik akış ve oynatıcıda "Program rehberi" penceresi.
- Chromecast: özel başlık / VPN varken yayın açılmayabileceğine dair uyarı (alıcı cihaz yayını doğrudan çeker; bu Cast'in kısıtıdır).
- Platform rozetleri marka rengi yerine nötr renkle çiziliyor; yasal metne marka bağlantısızlık notu eklendi.
- Arayüz Türkçe + İngilizce: cihaz dili Türkçe değilse `I18nDict.kt` sözlüğündeki İngilizce metinler gösterilir.
- `./gradlew`, wrapper jar yoksa sistemdeki `gradle`'a düşer.

## v2.3: Play / Tam sürüm ayrımı
- `play` flavor: uygulama içi VPN yok, WireGuard bağımlılığı yok, `VpnService` hiç kullanılmıyor.
- `full` flavor: WireGuard VPN + VLC/Tarayıcı User-Agent seçenekleri (APK dağıtımı).
- Varsayılanlar: DNS = Sistem, User-Agent = uygulamanın kendi kimliği.
- DNS metni "engel aşma" yerine gizlilik olarak yeniden yazıldı.
- Derleme: `./gradlew bundlePlayRelease` (Play) · `./gradlew assembleFullRelease` (APK). Ayrıntı: PLAY_STORE_NOTES.md

## v2.6
- Ana ekran yeniden tasarlandı (küçük kartlar) + izleyicinin seçtiği 5 hızlı erişim kanalı; seçili öğe her yerde kırmızı.
- Canlı yayında tüm ülkelerde alt gruplar (Spor, Haber, Müzik…); diziler yalnızca alfabetik; platform gruplaması kaldırıldı.
- TV oynatıcı: çoklu ekranda yön tuşlarıyla kare seçimi, "Ekran" ve "Süreye git" (sayısal giriş), ilerleme çubuğu seçimi, panelle birlikte kaybolan geri düğmesi.
- Hızlı kanal açılışı (DNS önbelleği, 1 sn tamponla başlama, TS hızlı başlangıç). Açılışta otomatik giriş + kaldığı yerden devam.
- Ayar menüleri daha küçük ve yumuşak. Yeni simge: "SMS" + şimşek.
- Flavor: `play` (reklamlı), `pro` (reklamsız Play), `full` (APK, VPN). Ayrıntı: PLAY_STORE_NOTES.md

## v2.11 (kod incelemesi + GitHub güncelleme)
- **Tam (APK) sürüm:** Ayarlar → Hakkında'da GitHub Releases üzerinden uygulama içi güncelleme (SHA-256, paket adı,
  sürüm kodu ve imza doğrulamalı). Play / Pro sürümlerinde yoktur. Kurulum: `GITHUB_GUNCELLEME.md`.
- `.github/workflows/release.yml`: `v*` etiketi gönderilince tam APK'yı derleyip imzalar ve Release olarak yayınlar.
- Düzeltme: "Tüm verileri sil"den sonra diziler yeniden platform (marka) gruplarına düşüyordu; artık alfabetik kalır.
- Düzeltme: kullanıcı değiştirirken eski kullanıcının EPG'si yeni listenin üstüne yazılabiliyordu.
- Düzeltme: gizlilik metninin İngilizce kısmında DNS-over-HTTPS, bağlantı testi (ipinfo.io) ve reklam maddeleri eksikti.

## v2.12
- TV: menülerde ve kanal listelerinde ilk OK basışının yalnızca odağı kurması (çift tıklama gerekmesi) düzeltildi:
  alt grup satırlarında `focusRequester` yanlış sırada ve çift `focusable` vardı; ana sayfada başlangıç odağı yoktu;
  odak istekleri ekran hazır olana kadar yeniden denenir (`FocusUtil.kt`).
- Güncelleme deposu (`UPDATE_REPO`) ve GitHub Actions SDK-lisans adımı ayarlandı.

## v2.13
- Liste satırlarında seçili öğe artık görünür: `ListItem` kendi dolgu rengini arka plan modifier'ının üstüne çizdiği için
  vurgu görünmüyordu; renk `ListItemDefaults.colors(containerColor = ...)` ile veriliyor.
- Seçim/odak rengi kırmızıdan maviye alındı (`Brand.Select`, Theme.kt).
- Telefonda ilk satır, henüz bir şey seçilmeden "seçili" görünmez; TV'de kumanda imleci eskisi gibi vurgulanır.

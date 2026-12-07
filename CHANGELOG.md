# Değişiklik günlüğü

En yeni sürüm en üstte. Güncel sürümler: [Releases](https://github.com/ersim5835/SMSplayers/releases).

## v2.15

- **Hızlı açılış ve kullanıcı geçişi:** Ayrıştırılmış liste ikili önbellekte (`PlaylistBin.kt`) saklanıyor; her girişte
  onbinlerce satırı yeniden ayrıştırmak yerine doğrudan okunuyor ("Gruplar hazırlanıyor…" ekranı çok kısa sürer).
- **Ağı beklemeden açılış:** Önbellek varsa (eski olsa bile) liste hemen açılır; 6 saatten eskiyse arka planda yenilenir ve
  ekran kesilmeden yeni içerikle değişir. "Listeyi yenile" eskisi gibi her zaman indirir.
- **Program rehberi (EPG):** Diske önbelleğe alınır (6 saat), açılışta birkaç saniye gecikmeyle yüklenir; kanal açılışıyla yarışmaz.
- Önbellek bozuksa liste otomatik yeniden indirilir; kullanıcı silinince ikili ve EPG önbelleği de silinir.

## v2.14

- **Giriş yöntemleri:** Kullanıcı eklerken M3U adresi / cihazdan dosya yanında **Xtream Codes** (sunucu, kullanıcı adı, şifre;
  M3U ve EPG adresleri otomatik üretilir) ve panodan yapıştır eklendi. Kayıtlı Xtream kullanıcısı düzenlenirken alanlar geri dolar.
- **Alt kategoriler (Ayarlar → Alt kategoriler):** Kanallar: ülke › tür / listedeki gruplar / A–Z.
  Filmler: yıla göre / listedeki türler / A–Z / platforma göre (yalnızca tam APK sürümü).
  Diziler: A–Z / listedeki gruplar / platforma göre (yalnızca tam APK sürümü). Değişiklik listeyi yeniden indirmeden uygulanır.
- **Filmler ve dizilerde özel gruplar:** "Yeni vizyon" (bu yılın filmleri) ve "Son eklenenler" (adresteki içerik numarasına,
  yoksa listedeki sıraya göre en yeniler üstte). Ayarlardan ayrı ayrı kapatılabilir.

## v2.13

- Liste satırlarında seçili öğe artık görünür: `ListItem` kendi dolgu rengini arka plan modifier'ının üstüne çizdiği için
  vurgu görünmüyordu; renk `ListItemDefaults.colors(containerColor = ...)` ile veriliyor.
- Seçim/odak rengi kırmızıdan maviye alındı (`Brand.Select`, Theme.kt).
- Telefonda ilk satır, henüz bir şey seçilmeden "seçili" görünmez; TV'de kumanda imleci eskisi gibi vurgulanır.

## v2.12

- TV: menülerde ve kanal listelerinde ilk OK basışının yalnızca odağı kurması (çift tıklama gerekmesi) düzeltildi:
  alt grup satırlarında `focusRequester` yanlış sırada ve çift `focusable` vardı; ana sayfada başlangıç odağı yoktu;
  odak istekleri ekran hazır olana kadar yeniden denenir (`FocusUtil.kt`).
- Güncelleme deposu (`UPDATE_REPO`) ve GitHub Actions SDK-lisans adımı ayarlandı.

## v2.11

- **Tam (APK) sürüm:** Ayarlar → Hakkında'da GitHub Releases üzerinden uygulama içi güncelleme (SHA-256, paket adı,
  sürüm kodu ve imza doğrulamalı). Play / Pro sürümlerinde yoktur. Kurulum: `GITHUB_GUNCELLEME.md`.
- `.github/workflows/release.yml`: `v*` etiketi gönderilince tam APK'yı derleyip imzalar ve Release olarak yayınlar.
- Düzeltme: "Tüm verileri sil"den sonra diziler yeniden platform (marka) gruplarına düşüyordu; artık alfabetik kalır.
- Düzeltme: kullanıcı değiştirirken eski kullanıcının EPG'si yeni listenin üstüne yazılabiliyordu.
- Düzeltme: gizlilik metninin İngilizce kısmında DNS-over-HTTPS, bağlantı testi (ipinfo.io) ve reklam maddeleri eksikti.

## v2.6

- Ana ekran yeniden tasarlandı (küçük kartlar) + izleyicinin seçtiği 5 hızlı erişim kanalı; seçili öğe her yerde kırmızı.
- Canlı yayında tüm ülkelerde alt gruplar (Spor, Haber, Müzik…); diziler yalnızca alfabetik; platform gruplaması kaldırıldı.
- TV oynatıcı: çoklu ekranda yön tuşlarıyla kare seçimi, "Ekran" ve "Süreye git" (sayısal giriş), ilerleme çubuğu seçimi, panelle birlikte kaybolan geri düğmesi.
- Hızlı kanal açılışı (DNS önbelleği, 1 sn tamponla başlama, TS hızlı başlangıç). Açılışta otomatik giriş + kaldığı yerden devam.
- Ayar menüleri daha küçük ve yumuşak. Yeni simge: "SMS" + şimşek.
- Flavor: `play` (reklamlı), `pro` (reklamsız Play), `full` (APK, VPN). Ayrıntı: PLAY_STORE_NOTES.md

## v2.3 – Play / Tam sürüm ayrımı

- `play` flavor: uygulama içi VPN yok, WireGuard bağımlılığı yok, `VpnService` hiç kullanılmıyor.
- `full` flavor: WireGuard VPN + VLC/Tarayıcı User-Agent seçenekleri (APK dağıtımı).
- Varsayılanlar: DNS = Sistem, User-Agent = uygulamanın kendi kimliği.
- DNS metni "engel aşma" yerine gizlilik olarak yeniden yazıldı.
- Derleme: `./gradlew bundlePlayRelease` (Play) · `./gradlew assembleFullRelease` (APK). Ayrıntı: PLAY_STORE_NOTES.md

## v2.2

- WireGuard anahtarı, proxy parolası ve kullanıcı listesi (adresler dahil) Android Keystore AES-256-GCM ile şifreleniyor; eski düz kayıtlar otomatik taşınıyor.
- EPG: tvg-id yoksa kanal adı (XMLTV display-name) ile eşleşme, 24 saatlik akış ve oynatıcıda "Program rehberi" penceresi.
- Chromecast: özel başlık / VPN varken yayın açılmayabileceğine dair uyarı (alıcı cihaz yayını doğrudan çeker; bu Cast'in kısıtıdır).
- Platform rozetleri marka rengi yerine nötr renkle çiziliyor; yasal metne marka bağlantısızlık notu eklendi.
- Arayüz Türkçe + İngilizce: cihaz dili Türkçe değilse `I18nDict.kt` sözlüğündeki İngilizce metinler gösterilir.
- `./gradlew`, wrapper jar yoksa sistemdeki `gradle`'a düşer.

## v2.1

- Çoklu ekran telefonda tekrar çalışıyor ("tek ekran" ayarı yalnızca Android TV'de).
- Orijinal group-title korunuyor: platform gruplaması (Netflix, Disney…) ve yetişkin içerik kilidi çalışıyor.
- Türkçe büyük/küçük harf (İ/ı) eşleşme hatası giderildi; ülke tespiti sıkılaştırıldı.
- PIN: rastgele tuzlu PBKDF2 + 5 yanlışta 60 sn bekleme. Yedekleme kapatıldı, kullanıcı CA'sı yalnızca debug'da.
- Ses odağı, kulaklık çıkınca durma, arka planda duraklatma, PiP, tam ekranda sistem çubuklarını gizleme.
- Film/dizi kaldığı yerden devam, "Tekrar dene" düğmesi, 5xx/429 otomatik yeniden deneme.
- Çevrimdışı liste önbelleği ve cihazdan .m3u dosyası seçme.
- targetSdk 36 (Play gereği) ve güncel araç sürümleri.

## v2.0

- ✅ Gradle Wrapper, buildTypes (debug/release), R8 + ProGuard
- ✅ Android 14+ VPN / Foreground Service izinleri
- ✅ Network Security Config, Cast dependency, NDK ABI filtreleri
- ✅ **Yasal koruma:** İlk açılış onayı, Sorumluluk Reddi, ToS, Gizlilik Politikası (TR+EN), Ayarlar → Yasal
- ✅ Platform isimlerinin tanıtım dilinden arındırılması (yalnızca kullanıcı listesi gruplama yardımcısı)

---

# Yayın notları (SMSplayers)

## Üç derleme (flavor)
| Flavor | Reklam | VPN | Dağıtım | Komut |
|---|---|---|---|---|
| **play** | AdMob banner (yalnızca telefon) | yok | Google Play — ücretsiz | `./gradlew bundlePlayRelease` |
| **pro** | yok | yok | Google Play — ayrı uygulama (`.pro`), ücretli / reklamsız | `./gradlew bundleProRelease` |
| **full** | yok | WireGuard + VLC/Tarayıcı kimliği | kendi siteniz (APK) | `./gradlew assembleFullRelease` |

Play'e **full** yüklenmez (VpnService politikası). Android TV'de reklam gösterilmez.

## İmzalama
1. Keystore oluşturun: `keytool -genkey -v -keystore smsplayers-release.jks -alias smsplayers -keyalg RSA -keysize 2048 -validity 10000`
2. `keystore.properties.example` dosyasını `keystore.properties` olarak kopyalayıp doldurun (Git'e eklemeyin).
3. Play App Signing'i açın; yüklediğiniz AAB'yi bu anahtar imzalar.

## Reklam (AdMob) kurulumu
1. AdMob'da uygulamayı ekleyin → **Uygulama kimliği** ve **Banner birim kimliği** alın.
2. `gradle.properties` dosyasına yazın: `ADMOB_APP_ID=ca-app-pub-xxx~yyy` ve `ADMOB_BANNER_ID=ca-app-pub-xxx/zzz` (yazılmazsa Google **test** kimlikleri kullanılır — test kimlikleriyle yayına çıkmayın).
3. AdMob > Gizlilik ve mesajlaşma: **GDPR iletisi** oluşturun (UMP onay formu için gerekli) ve yayınlayın.
4. `app-ads.txt` dosyasını geliştirici web sitenizin kök dizinine koyun, Play'deki geliştirici web sitesi alanına aynı alan adını yazın.
5. Play Console > Uygulama içeriği: **Reklamlar = Evet**; **Reklam kimliği** beyanı = Evet (manifestte `AD_ID` izni var).
6. Veri güvenliği formu (play): "Cihaz veya diğer kimlikler" ve "Uygulama etkileşimi/tanılama" Google AdMob ile paylaşılır — amaç: reklam. Pro sürümünde bu veri toplanmaz.
7. Çocuklara yönelik değil: hedef kitleyi 13+/genel yetişkin seçin; "Aileler" programına girmeyin (AdMob + kullanıcı içeriği).

## Mağaza metni
- Kullanın: "M3U/M3U8 liste oynatıcısı", "kendi listelerinizi ekleyin", "çoklu ekran", "Chromecast", "ebeveyn denetimi", "Android TV".
- Belirtin: "Uygulama içerik, kanal veya liste sağlamaz. Yalnızca izleme hakkınız olan listeleri kullanın."
- Kullanmayın: "IPTV kanalları", "ücretsiz TV/film/dizi", gerçek kanal/platform adı veya logosu, "engel aşma", "VPN" (play/pro için).
- Görseller: `store/ic_launcher_512.png` (Play simgesi 512×512). Özellik grafiği (1024×500) ve ekran görüntülerini örnek/boş bir listeyle hazırlayın.

## Formlar
- **İçerik derecelendirme:** kullanıcı içeriği/harici içerik; ebeveyn denetimi var.
- **Gizlilik politikası:** `legal/privacy-policy.html` yayınlanıp Play Console'a ve uygulamaya (Ayarlar → Yasal) bağlanmalı.
- **Hedef API:** 36. Android TV: banner (`banner.png`), `leanback`, D-pad uyumu.
- Yeni kişisel geliştirici hesaplarında yayın öncesi kapalı test şartı olabilir; Play Console'dan kontrol edin.

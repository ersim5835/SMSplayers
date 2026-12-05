package com.smsplayers.app

/**
 * Legal texts – Disclaimer, Terms of Service, Privacy Policy (TR + EN).
 * SMSplayers only plays user-provided M3U/M3U8 playlists. No content is supplied by the app.
 */
object Legal {

    /** Bump when legal texts change so users re-accept on next launch. */
    const val TOS_VERSION = 2

    // -------------------------------------------------------------------------
    // Turkish – first launch
    // -------------------------------------------------------------------------

    val firstLaunchTitle = "Önemli Yasal Uyarı"
    val firstLaunchTitleEn = "Important Legal Notice"

    val firstLaunchBody = """
Bu uygulama bir medya oynatıcısıdır.

• Hiçbir hazır kanal listesi veya yayın sunulmaz.
• Sadece sizin eklediğiniz M3U / M3U8 listelerini oynatır.
• Listelerin ve içeriklerin yasallığı tamamen size aittir.
• Telif hakkıyla korunan yayınları izleme hakkınız yoksa kullanmayın.

Devam ederek Sorumluluk Reddi, Kullanım Koşulları ve Gizlilik Politikası’nı kabul etmiş olursunuz.
""".trimIndent()

    val firstLaunchBodyEn = """
This app is a media player only.

• No preloaded channel lists or streams are provided.
• It only plays M3U / M3U8 playlists that you add.
• You are solely responsible for the legality of your lists and content.
• Do not use it for copyrighted content you are not entitled to watch.

By continuing you accept the Disclaimer, Terms of Service, and Privacy Policy.
""".trimIndent()

    val acceptButtonTr = "Okudum, Kabul Ediyorum"
    val acceptButtonEn = "I have read and accept"
    val acceptHintTr = "Kabul etmeden uygulamayı kullanamazsınız."
    val acceptHintEn = "You cannot use the app without accepting."

    // -------------------------------------------------------------------------
    // Turkish – Disclaimer
    // -------------------------------------------------------------------------

    val disclaimerTitle = "Sorumluluk Reddi"
    val disclaimerTitleEn = "Disclaimer"

    val disclaimerShort = """
Bu uygulama yalnızca sizin eklediğiniz M3U / M3U8 oynatma listelerini oynatan bir medya oynatıcısıdır.

• Uygulama hiçbir kanal listesi, yayın veya abonelik içeriği sağlamaz.
• Tüm listeler ve içerikler tamamen kullanıcının sorumluluğundadır.
• Telif hakkıyla korunan içerikleri izleme hakkınız yoksa kullanmayın.
• Geliştirici, kullanıcıların eklediği listelerin yasallığından sorumlu değildir.
""".trimIndent()

    val disclaimerShortEn = """
This app is only a media player for M3U / M3U8 playlists that you add yourself.

• The app does not provide any channel lists, streams, or subscription content.
• All lists and content are solely the user’s responsibility.
• The free Play build shows Google AdMob ads; advertising ID and device data may be processed by Google. EEA users are shown a consent form. Pro and APK (Full) builds contain no ads.
• Platform and channel names shown when grouping series only label group names found in the user’s own playlist. There is no affiliation with, or endorsement by, any brand owner; all trademarks belong to their owners.
• Do not use copyrighted content you are not authorized to watch.
• The developer is not responsible for the legality of user-added lists.
""".trimIndent()

    val disclaimerFull = """
SORUMLULUK REDDİ (DISCLAIMER)

1. Uygulamanın niteliği
SMSplayers, yalnızca kullanıcının kendi cihazına girdiği veya URL olarak eklediği M3U / M3U8 formatındaki oynatma listelerini okuyup oynatan bir yazılımdır. Uygulama herhangi bir canlı yayın, film, dizi veya spor içeriği barındırmaz, sunmaz veya satmaz.

2. Kullanıcı sorumluluğu
• Oynatma listelerinin kaynağı, içeriği ve yasallığı tamamen kullanıcıya aittir.
• Kullanıcı, yalnızca yasal olarak izleme hakkına sahip olduğu içerikleri eklemekle yükümlüdür.
• Telif hakkı sahiplerinin izni olmadan korunan yayınları izlemek yasalara aykırı olabilir.

3. Geliştirici sorumluluğu
Geliştirici; kullanıcıların eklediği listeler, bu listeler üzerinden erişilen içerikler, üçüncü taraf sunucular veya kullanıcının eylemlerinden dolayı hiçbir hukuki, cezai veya mali sorumluluk kabul etmez.
Dizi gruplanırken görünen platform ve kanal adları yalnızca kullanıcının kendi listesindeki grup adlarını tanımlar; ilgili marka sahipleriyle bağlantı, ortaklık veya onay yoktur. Tüm markalar sahiplerine aittir.

4. Ticari markalar
Uygulama içinde geçen platform veya kanal isimleri (varsa) yalnızca kullanıcının kendi listesindeki grup adlarını düzenlemek / filtrelemek amacıyla kullanılır. Bu isimler ilgili markaların mülkiyetindedir; uygulama bu markalarla bağlantılı veya onaylı değildir.

5. Gelir modeli yasağı
Bu uygulama üzerinden “premium üyelik”, “spor paketi”, “sinema paketi” vb. adlarla telif hakkıyla korunan içeriklere erişim satılamaz / vaat edilemez. Böyle bir kullanım yasalara aykırıdır ve geliştirici hesabının kapatılmasına yol açabilir.

6. Kabul
Uygulamayı kullanarak yukarıdaki koşulları okuduğunuzu, anladığınızı ve kabul ettiğinizi beyan edersiniz.
""".trimIndent()

    val disclaimerFullEn = """
DISCLAIMER

1. Nature of the application
SMSplayers is software that only reads and plays M3U / M3U8 playlists entered by the user on their device or added as a URL. The app does not host, offer, or sell any live streams, movies, series, or sports content.

2. User responsibility
• The source, content, and legality of playlists are solely the user’s responsibility.
• Users must only add content they are legally entitled to watch.
• Watching copyrighted broadcasts without authorization may be unlawful.

3. Developer liability
The developer accepts no legal, criminal, or financial liability for user-added lists, content accessed through them, third-party servers, or the user’s actions.

4. Trademarks
Any platform or channel names that may appear are used only to organize/filter group names from the user’s own playlist. Those names belong to their respective owners; the app is not affiliated with or endorsed by them.

5. Prohibited monetization
Selling or promising access to copyrighted content under labels such as “premium membership”, “sports pack”, or “movie pack” through this app is forbidden, unlawful, and may result in developer account termination.

6. Acceptance
By using the app you confirm that you have read, understood, and accepted these terms.
""".trimIndent()

    // -------------------------------------------------------------------------
    // Turkish – Terms of Service
    // -------------------------------------------------------------------------

    val tosTitle = "Kullanım Koşulları"
    val tosTitleEn = "Terms of Service"

    val tosFull = """
KULLANIM KOŞULLARI (TERMS OF SERVICE)

Son güncelleme: 2026

1. Kabul
Bu uygulamayı indirerek, kurarak veya kullanarak bu Kullanım Koşulları’nı, Sorumluluk Reddi’ni ve Gizlilik Politikası’nı kabul etmiş sayılırsınız. Kabul etmiyorsanız uygulamayı kullanmayın ve silin.

2. Lisans
Size, yalnızca kişisel ve yasal amaçlarla uygulamayı kullanma hakkı verilir. Uygulamayı tersine mühendislik, yeniden paketleme veya yasadışı içerik dağıtımı için kullanamazsınız.

3. Kullanıcı içeriği
• Tüm M3U / M3U8 listeleri, URL’ler ve ayarlar cihazınızda saklanır; geliştiriciye gönderilmez.
• Listelerinizin yasal olduğundan emin olmak sizin sorumluluğunuzdadır.
• Yasadışı içerik barındıran listeler eklemek yasaktır.

4. Yasaklanan kullanımlar
• Telif hakkını ihlal eden içeriklerin bilinçli olarak oynatılması veya dağıtılması
• “Premium”, “VIP”, “spor paketi” vb. adlarla yasadışı yayın satışı veya vaadi
• Uygulamanın mağaza kurallarını ihlal edecek şekilde tanıtılması

5. Garanti reddi
Uygulama “olduğu gibi” sunulur. Kesintisiz çalışma, hata olmaması veya belirli bir amaca uygunluk garanti edilmez.

6. Sorumluluğun sınırlandırılması
Geliştirici; dolaylı, arızi, özel veya sonuç olarak ortaya çıkan zararlardan (veri kaybı, iş kaybı, yasal yaptırımlar dahil) sorumlu tutulamaz.

7. Değişiklikler
Bu koşullar önceden haber verilmeksizin güncellenebilir. Güncel metin uygulama içinde yayınlanır. Sürüm numarası artarsa yeniden onay istenebilir.

8. İletişim
Sorularınız için uygulama ayarlarındaki “Hakkında” bölümünü kullanın.
""".trimIndent()

    val tosFullEn = """
TERMS OF SERVICE

Last updated: 2026

1. Acceptance
By downloading, installing, or using this app you accept these Terms of Service, the Disclaimer, and the Privacy Policy. If you do not agree, do not use the app and uninstall it.

2. License
You are granted a right to use the app for personal and lawful purposes only. You may not reverse engineer, repackage, or use it to distribute illegal content.

3. User content
• All M3U / M3U8 lists, URLs, and settings are stored on your device and are not sent to the developer.
• You are responsible for ensuring your lists are lawful.
• Adding lists that contain illegal content is prohibited.

4. Prohibited uses
• Knowingly playing or distributing copyright-infringing content
• Selling or promising illegal streams under names such as “Premium”, “VIP”, or “sports pack”
• Promoting the app in ways that violate store policies

5. Disclaimer of warranty
The app is provided “as is”. Continuous operation, freedom from errors, or fitness for a particular purpose are not guaranteed.

6. Limitation of liability
The developer shall not be liable for indirect, incidental, special, or consequential damages (including data loss, loss of business, or legal penalties).

7. Changes
These terms may be updated without prior notice. The current text is shown in the app. If the version number increases, re-acceptance may be required.

8. Contact
For questions, use the About section in the app settings.
""".trimIndent()

    // -------------------------------------------------------------------------
    // Privacy Policy – TR + EN
    // -------------------------------------------------------------------------

    val privacyTitle = "Gizlilik Politikası"
    val privacyTitleEn = "Privacy Policy"

    val privacyFull = """
GİZLİLİK POLİTİKASI (PRIVACY POLICY)

Son güncelleme: 2026

1. Genel
SMSplayers (“uygulama”) kullanıcı gizliliğine saygı gösterir. Bu politika, hangi verilerin işlendiğini ve işlenmediğini açıklar.

2. Toplanmayan veriler
Uygulama aşağıdaki verileri bilerek toplamaz, sunucuya göndermez veya satmaz:
• Kimlik, e-posta, telefon veya hesap bilgisi (hesap sistemi yoktur)
• Reklam kimliği veya izleme (tracking) verisi
• Analitik / çökme raporlama servisleri (entegre edilmemiştir)
• Konum bilgisi
• Rehber, fotoğraf veya dosya galerisi (kullanıcı WireGuard .conf seçerse yalnızca seçilen dosya okunur; yüklenmez)

3. Cihazda saklanan veriler
Yalnızca cihazınızda (SharedPreferences / yerel depolama) tutulur:
• Sizin girdiğiniz profil adları ve M3U / EPG URL’leri
• Favoriler, grup sırası, gizlenen / kilitlenen gruplar
• Oynatma ve ağ ayarları (DNS, User-Agent, proxy)
• Ebeveyn PIN özeti (hash)
• Yasal metin kabul sürümü
• İsteğe bağlı WireGuard yapılandırma metni

Bu veriler geliştirici sunucusuna iletilmez. Uygulamayı silerseniz işletim sistemi ile birlikte silinir.

4. Ağ trafiği
Oynatma ve liste indirme istekleri, sizin girdiğiniz adreslere (M3U / yayın sunucuları) gider. Geliştirici bu trafiğin aracısı değildir ve içeriğini görmez.

Uygulamanın tam (APK) sürümünde isteğe bağlı bir WireGuard VPN özelliği bulunur; Play Store sürümünde bulunmaz. VPN kullanırsanız trafik, sizin sağladığınız WireGuard yapılandırmasına göre yönlendirilir; uygulama kendi VPN sunucusunu işletmez.

5. Üçüncü taraflar
• Google Play Hizmetleri / Chromecast: Cihazda Google hizmetleri varsa Cast özelliği bunları kullanabilir; Google’ın kendi gizlilik politikası geçerlidir.
• Yayın / liste sunucuları: Tamamen sizin seçtiğiniz üçüncü taraf sunuculardır.
• DNS-over-HTTPS sağlayıcısı: Ayarlarda seçtiğiniz DNS (Cloudflare, Google vb.) alan adı sorgularını alır.
• Bağlantı testi: Yalnızca siz "Bağlantıyı test et"e bastığınızda görünen IP adresinizi öğrenmek için ipinfo.io'ya HTTPS isteği gider.
• Play Store'daki ücretsiz (reklamlı) sürümde Google AdMob reklamları gösterilir; reklam kimliği ve cihaz bilgileri Google tarafından işlenebilir. AB/EEA kullanıcılarına onay formu sunulur; Pro ve APK (Full) sürümlerinde reklam yoktur.
• Güncelleme denetimi (yalnızca APK/Full sürüm): Ayarlar → Hakkında'dan kapatılabilir. Açıkken en fazla günde bir kez GitHub'a (api.github.com) HTTPS isteği gider; GitHub IP adresinizi ve uygulama sürümünü görebilir. Play Store sürümlerinde bu özellik yoktur, güncellemeyi Google Play yapar.

6. Çocuklar
Uygulama bilerek 13 yaş altı çocuklardan veri toplamaz. Ebeveyn denetimi yalnızca cihaz üzerinde çalışır.

7. Haklarınız
Verileriniz cihazınızda olduğu için bunları ayarlardan silebilir veya uygulamayı kaldırarak tamamen yok edebilirsiniz. “Tüm verileri sil” seçeneği yerel kayıtları temizler.

8. Değişiklikler
Bu politika güncellenebilir. Önemli değişikliklerde yasal metin sürümü artırılarak yeniden onay istenebilir.

9. İletişim
Gizlilik soruları için uygulama içi “Hakkında” bölümünü kullanın.
""".trimIndent()

    val privacyFullEn = """
PRIVACY POLICY

Last updated: 2026

1. Overview
SMSplayers (“the app”) respects your privacy. This policy explains what data is and is not processed.

2. Data we do not collect
The app does not intentionally collect, upload, or sell:
• Identity, email, phone, or account data (there is no account system)
• Advertising IDs or tracking data
• Analytics / crash-reporting services (none are integrated)
• Location data
• Contacts, photos, or the full file gallery (if you pick a WireGuard .conf, only that file is read locally; it is not uploaded)

3. Data stored on device only
Kept only on your device (SharedPreferences / local storage):
• Profile names and M3U / EPG URLs you enter
• Favorites, group order, hidden / locked groups
• Playback and network settings (DNS, User-Agent, proxy)
• Parental PIN hash
• Accepted legal-text version
• Optional WireGuard configuration text

This data is not sent to any developer server. Uninstalling the app removes it with the app data.

4. Network traffic
Playlist download and playback requests go to the addresses you provide (M3U / stream servers). The developer does not intermediate this traffic and cannot see its content.

The full (APK) build includes an optional WireGuard VPN feature; the Play Store build does not. If you use VPN, traffic is routed according to the WireGuard configuration you supply; the app does not operate its own VPN servers.

5. Third parties
• Google Play Services / Chromecast: If Google services are present on the device, Cast may use them; Google’s own privacy policy applies.
• Stream / playlist servers: Entirely third-party servers you choose.
• DNS-over-HTTPS provider: The DNS you choose in settings (Cloudflare, Google, etc.) receives domain-name lookups.
• Connection test: Only when you press "Test connection", an HTTPS request goes to ipinfo.io to show your visible IP address.
• In the free (ad-supported) Play Store build, Google AdMob ads are shown; advertising ID and device information may be processed by Google. A consent form is shown to EU/EEA users; the Pro and APK (Full) builds have no ads.
• Update check (APK/Full build only): can be turned off in Settings → About. When on, at most once a day an HTTPS request goes to GitHub (api.github.com); GitHub can see your IP address and the app version. The Play Store builds do not have this feature; Google Play handles updates.

6. Children
The app does not knowingly collect data from children under 13. Parental controls run only on-device.

7. Your rights
Because data stays on your device, you can clear it in settings or by uninstalling the app. “Delete all data” wipes local records.

8. Changes
This policy may be updated. Material changes may increase the legal-text version and require re-acceptance.

9. Contact
For privacy questions, use the in-app About section.
""".trimIndent()
}

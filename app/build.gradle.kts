import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Yayın imzası: keystore.properties (storeFile, storePassword, keyAlias, keyPassword) — örnek: keystore.properties.example
val keystoreProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
// AdMob: yayın öncesi gradle.properties'e ADMOB_APP_ID / ADMOB_BANNER_ID yazın (varsayılanlar Google test kimlikleridir)
val admobAppId = (project.findProperty("ADMOB_APP_ID") as String?) ?: "ca-app-pub-3940256099942544~3347511713"
val admobBanner = (project.findProperty("ADMOB_BANNER_ID") as String?) ?: "ca-app-pub-3940256099942544/6300978111"
// Tam (APK) sürümün güncelleme denetimi: gradle.properties'e UPDATE_REPO=kullaniciadi/depoadi yazın (boşsa denetim kapalı)
val updateRepo = ((project.findProperty("UPDATE_REPO") as String?) ?: "").trim()

android {
    signingConfigs {
        create("release") {
            if (keystoreProps.isNotEmpty()) {
                storeFile = rootProject.file(keystoreProps["storeFile"] as String)
                storePassword = keystoreProps["storePassword"] as String
                keyAlias = keystoreProps["keyAlias"] as String
                keyPassword = keystoreProps["keyPassword"] as String
            }
        }
    }
    bundle { language { enableSplit = false } }
    namespace = "com.smsplayers.app"
    compileSdk = 36

    flavorDimensions += "dist"
    productFlavors {
        // Google Play: uygulama içi VPN yok (VpnService kullanılmaz, WireGuard pakete girmez)
        create("play") {
            dimension = "dist"
            buildConfigField("boolean", "FULL_BUILD", "false")
            buildConfigField("boolean", "ADS_ENABLED", "true")
            buildConfigField("String", "ADMOB_BANNER_ID", "\"$admobBanner\"")
            manifestPlaceholders["admobAppId"] = admobAppId
        }
        // Pro (Play'de ücretli / reklamsız): VPN yok, reklam yok; ayrı uygulama kimliğiyle ayrı mağaza kaydı
        create("pro") {
            dimension = "dist"
            applicationIdSuffix = ".pro"
            versionNameSuffix = "-pro"
            buildConfigField("boolean", "FULL_BUILD", "false")
            buildConfigField("boolean", "ADS_ENABLED", "false")
            buildConfigField("String", "ADMOB_BANNER_ID", "\"\"")
        }
        // Kendi sitenizden dağıtılan APK: WireGuard VPN + ek User-Agent seçenekleri
        create("full") {
            dimension = "dist"
            versionNameSuffix = "-full"
            buildConfigField("String", "UPDATE_REPO", "\"$updateRepo\"")
            buildConfigField("boolean", "FULL_BUILD", "true")
            buildConfigField("boolean", "ADS_ENABLED", "false")
            buildConfigField("String", "ADMOB_BANNER_ID", "\"\"")
        }
    }

    // Kaynak setleri: play (reklamlı) ve pro (reklamsız, Play'de ücretli) VPN'siz koddan; full (APK) VPN'li koddan beslenir
    sourceSets {
        getByName("play") { java.srcDir("src/ads/java") }
        getByName("pro") { java.srcDir("src/play/java"); java.srcDir("src/noads/java") }
        getByName("full") { java.srcDir("src/noads/java") }
    }
    defaultConfig {
        applicationId = "com.smsplayers.app"
        minSdk = 24
        targetSdk = 36
        versionCode = 26
        versionName = "2.13"

        // WireGuard native kütüphaneleri için
        ndk {
            abiFilters += listOf("armeabi-v7a", "arm64-v8a", "x86", "x86_64")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        // WireGuard kütüphanesi Java 8+ API'leri kullanır
        isCoreLibraryDesugaringEnabled = true
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    // ---------- Build Types ----------
    buildTypes {
        debug {
            isMinifyEnabled = false
            isDebuggable = true
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            isDebuggable = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (keystoreProps.isNotEmpty()) signingConfig = signingConfigs.getByName("release")
        }
    }

    // ---------- Packaging ----------
    packaging {
        resources {
            excludes += setOf(
                "META-INF/DEPENDENCIES",
                "META-INF/LICENSE",
                "META-INF/LICENSE.txt",
                "META-INF/license.txt",
                "META-INF/NOTICE",
                "META-INF/NOTICE.txt",
                "META-INF/notice.txt",
                "META-INF/*.kotlin_module"
            )
        }
        jniLibs {
            useLegacyPackaging = true
        }
    }

    // Lint ayarları
    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.05.00")
    implementation(composeBom)
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")

    // Media3 / ExoPlayer
    implementation("androidx.media3:media3-exoplayer:1.6.1")
    implementation("androidx.media3:media3-exoplayer-hls:1.6.1")
    implementation("androidx.media3:media3-exoplayer-dash:1.6.1")
    implementation("androidx.media3:media3-datasource-okhttp:1.6.1")
    implementation("androidx.media3:media3-ui:1.6.1")
    implementation("androidx.media3:media3-cast:1.6.1")

    // Chromecast / Google Play Services
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.mediarouter:mediarouter:1.7.0")
    implementation("com.google.android.gms:play-services-cast-framework:21.5.0")

    // Network
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.squareup.okhttp3:okhttp-dnsoverhttps:4.12.0")

    // Image loading
    implementation("io.coil-kt:coil-compose:2.7.0")

    // Uygulama içi VPN (WireGuard)
    "fullImplementation"("com.wireguard.android:tunnel:1.0.20230706")
    // Reklamlı Play sürümü: Google AdMob + kullanıcı onayı (UMP)
    "playImplementation"("com.google.android.gms:play-services-ads:23.6.0")

    // Java 8+ desugaring
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.4")
}

# SMSplayers – R8 kuralları (kütüphaneler kendi consumer kurallarını getirir)
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
-keepattributes SourceFile, LineNumberTable
-renamesourcefileattribute SourceFile

# WireGuard (JNI + yansıma)
-keep class com.wireguard.** { *; }
-dontwarn com.wireguard.**

# Cast seçenek sağlayıcısı manifestten adıyla yüklenir
-keep class androidx.media3.cast.DefaultCastOptionsProvider { *; }

-dontwarn okhttp3.**
-dontwarn okio.**
-keepclasseswithmembernames class * { native <methods>; }

# --- Sağlamlaştırma (v2.8.4): release derlemede açılış çökmelerini önlemek için ---
# Uygulama sınıflarını silme/yeniden adlandırma (çökme kayıtları okunaklı kalsın)
-keep class com.smsplayers.app.** { *; }
-keepclassmembers enum * { public static **[] values(); public static ** valueOf(java.lang.String); }
# Medya, ağ, görsel ve kimlik/şifreleme kütüphaneleri (yansıma kullanır)
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**
-keep class coil.** { *; }
-keep class com.google.android.gms.cast.** { *; }
-dontwarn com.google.android.gms.**
-keep class kotlin.Metadata { *; }
-keepattributes RuntimeVisibleAnnotations, RuntimeInvisibleAnnotations

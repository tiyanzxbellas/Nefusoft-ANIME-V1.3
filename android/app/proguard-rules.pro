-keep class id.nefusoft.anime.NativeBridge { *; }
-keepclasseswithmembernames class * { native <methods>; }
# library opsional yang tidak ada di Android (hindari R8 gagal karena kelas hilang)
-dontwarn org.jspecify.annotations.**
-dontwarn com.google.re2j.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn kotlin.Metadata

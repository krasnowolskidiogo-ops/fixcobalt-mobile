# A ponte JNI procura os métodos pelo nome exato (Java_com_fixcobalt_app_core_RustCore_*).
-keep class com.fixcobalt.app.core.RustCore { *; }

# Coil + OkHttp
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Coroutines
-dontwarn kotlinx.coroutines.**

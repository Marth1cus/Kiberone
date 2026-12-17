# Project-specific R8 rules can be added here for release builds.

# Наши модели API и весь код приложения — не трогать вообще
-keep class com.kiberzapis.app.** { *; }

# Сетевой стек
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn retrofit2.**
-keep class retrofit2.** { *; }
-keepattributes Signature, Exceptions, *Annotation*, EnclosingMethod

# kotlinx.serialization: DTO и сгенерированные сериализаторы
-keepclassmembers class **$$serializer { *; }
-keepclasseswithmembers class ** { @kotlinx.serialization.Serializable <methods>; }
-keepclassmembers @kotlinx.serialization.Serializable class ** {
    <init>(...);
    # instance keeper поля сериализатора
    *** Companion;
    *** INSTANCE;
}

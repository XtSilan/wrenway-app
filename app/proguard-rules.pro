# Tink (pulled in by androidx.security:security-crypto) references error-prone
# annotations that are compile-time only.
-dontwarn com.google.errorprone.annotations.**

# kotlinx.serialization generates serializers via reflection on the companion.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class **$$serializer {
    *** descriptor;
}
-keepclasseswithmembers class * {
    kotlinx.serialization.KSerializer serializer(...);
}

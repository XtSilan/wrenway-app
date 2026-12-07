# Tink (pulled in by androidx.security:security-crypto) references error-prone
# annotations that are compile-time only.
-dontwarn com.google.errorprone.annotations.**

# WorkManager instantiates its generated Room database by reflection in
# WorkManagerInitializer. R8 otherwise removes the no-arg constructor, which
# crashes the process during startup with:
#   NoSuchMethodException: androidx.work.impl.WorkDatabase_Impl.<init> []
-keep class androidx.work.impl.WorkDatabase_Impl { *; }
-keepclassmembers class * extends androidx.room.RoomDatabase {
    <init>();
}

# kotlinx.serialization generates serializers via reflection on the companion.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class **$$serializer {
    *** descriptor;
}
-keepclasseswithmembers class * {
    kotlinx.serialization.KSerializer serializer(...);
}

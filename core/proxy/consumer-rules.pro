# CMFA core JNI bridge: libbridge.so resolves these classes and members by name.
-keep class com.github.kr328.clash.core.Clash { *; }
-keep class com.github.kr328.clash.core.bridge.** { *; }
-keep class com.github.kr328.clash.core.model.** { *; }
-keep class com.github.kr328.clash.core.util.** { *; }

-keep class kotlinx.coroutines.CompletableDeferred {
    *;
}

-keep class kotlin.Unit {
    *;
}

-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

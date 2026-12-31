# GeckoView JNI & public delegates
-keep class org.mozilla.gecko.** { *; }
-keep class org.mozilla.geckoview.** { *; }
-dontwarn org.mozilla.gecko.**
-dontwarn org.mozilla.geckoview.**

# libtorrent4j SWIG JNI & director callbacks
-keep class org.libtorrent4j.** { *; }
-dontwarn org.libtorrent4j.**

# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class org.skink.browser.**$$serializer { *; }
-keepclassmembers class org.skink.browser.** {
    *** Companion;
}

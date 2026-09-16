# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers @kotlinx.serialization.Serializable class ** {
    *** Companion;
    *** INSTANCE;
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers class **$$serializer { *; }
-keep,includedescriptorclasses class nl.silkepilon.windesheim.**$$serializer { *; }
-keepclassmembers class nl.silkepilon.windesheim.** { *** Companion; }

# Ktor / OkHttp / slf4j
-dontwarn okhttp3.**
-dontwarn org.slf4j.**
-dontwarn io.ktor.**

# Navigation 3 route keys are serialized/reflected on
-keep class nl.silkepilon.windesheim.ui.nav.** { *; }

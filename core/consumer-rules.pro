# kotlinx.serialization: keep generated serializers for API models.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class store.taleemerp.core.network.** {
    *** Companion;
}
-keepclasseswithmembers class store.taleemerp.core.network.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class store.taleemerp.core.network.**$$serializer { *; }
# Retrofit interfaces
-keep,allowobfuscation interface store.taleemerp.core.network.TaleemApi
-keepattributes Signature, Exceptions

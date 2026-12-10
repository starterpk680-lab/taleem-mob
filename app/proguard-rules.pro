# App-specific R8 rules. Library rules come from their own consumer files.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
# Navigation routes are @Serializable objects/classes.
-keep @kotlinx.serialization.Serializable class store.taleemerp.app.navigation.** { *; }
-keepclassmembers class store.taleemerp.app.navigation.** { *** Companion; }
-keepclasseswithmembers class store.taleemerp.app.navigation.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class store.taleemerp.app.navigation.**$$serializer { *; }

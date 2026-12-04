# kotlinx.serialization: keep generated serializers for the save file.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class com.compofelice.pupdoku.** { *** Companion; }
-keepclasseswithmembers class com.compofelice.pupdoku.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.compofelice.pupdoku.**$$serializer { *; }

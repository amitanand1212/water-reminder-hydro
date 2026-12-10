# kotlinx.serialization — keep generated serializers for the persisted models.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers @kotlinx.serialization.Serializable class com.wateralarms.waterreminder.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.wateralarms.waterreminder.**$$serializer { *; }

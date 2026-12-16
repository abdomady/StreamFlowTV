# StreamFlowTV ProGuard/R8 rules.
# Keep this file minimal; add rules only when a dependency requires them.

# kotlinx.serialization keeps generated serializers for @Serializable classes.
-keepattributes *Annotation*,InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.streamflow.iptv.**$$serializer { *; }
-keepclassmembers class com.streamflow.iptv.** {
    *** Companion;
}
-keepclasseswithmembers class com.streamflow.iptv.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Room keeps (entities/DAOs/database are referenced by generated *_Impl classes).
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-keep @androidx.room.Dao class *
-keepclassmembers class * extends androidx.room.RoomDatabase {
    ** _impl;
}

# Media3/OkHttp/Retrofit rely on platform/service loading; keep generic signatures.
-keepattributes Signature,Exceptions,RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

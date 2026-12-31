# Keep kotlinx.serialization serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *; }
-keep,includedescriptorclasses class com.cal.solve.**$$serializer { *; }
-keepclassmembers class com.cal.solve.** {
    *** Companion;
}
-keepclasseswithmembers class com.cal.solve.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep LiteRT-LM JNI callbacks and model config types
-keep class com.google.ai.edge.litertlm.** { *; }
-dontwarn com.google.ai.edge.litertlm.**

# Keep Gson reflection fields used internally by LiteRT-LM 0.16.1
-keepattributes Signature
-keepattributes *Annotation*
-keep class com.google.gson.** { *; }
-dontwarn com.google.gson.**

# Keep Jetpack Ink & Room native/generated entry points
-keep class * extends androidx.room.RoomDatabase
-keepclasseswithmembernames class * {
    native <methods>;
}

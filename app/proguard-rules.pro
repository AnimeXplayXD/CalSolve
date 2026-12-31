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

# Keep LiteRT-LM / LiteRT JNI callbacks and model config types
-keep class com.google.ai.edge.litertlm.** { *; }
-dontwarn com.google.ai.edge.litertlm.**
-keep class com.google.ai.edge.litert.** { *; }
-dontwarn com.google.ai.edge.litert.**
-keep class org.tensorflow.lite.** { *; }
-dontwarn org.tensorflow.lite.**

# Keep Gson reflection fields used internally by LiteRT-LM 0.21.0
-keepattributes Signature
-keepattributes *Annotation*
-keep class com.google.gson.** { *; }
-dontwarn com.google.gson.**

# Keep Jetpack Ink & Room native/generated entry points (litertlm-android 0.20+ R8 requires <init>())
-keep class * extends androidx.room.RoomDatabase {
    void <init>();
}
-keepclasseswithmembernames class * {
    native <methods>;
}

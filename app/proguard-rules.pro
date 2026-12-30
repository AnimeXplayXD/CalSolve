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

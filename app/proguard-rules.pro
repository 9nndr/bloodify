# Keep kotlinx.serialization & Media3 models intact during R8 shrinking
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class app.bloodify.android.core.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class androidx.media3.** { *; }

# Keep kotlinx.serialization models for project graph JSON codec
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class com.editor.ui.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.editor.ui.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}

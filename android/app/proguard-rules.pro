# Room entities and any DTO explicitly annotated for reflection/serialization.
-keep @androidx.annotation.Keep class * { *; }
-keepattributes RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations,AnnotationDefault,Signature,InnerClasses,EnclosingMethod

# Retain native entry points and Media3 FFmpeg JNI bindings when that decoder is enabled.
-keepclasseswithmembernames,includedescriptorclasses class * {
    native <methods>;
}
-keep class androidx.media3.decoder.ffmpeg.** { *; }

# Keep Kotlin serialization-generated companions for serializable API models.
-keepclassmembers class **$$serializer { *; }
-keepclassmembers class **$Companion { kotlinx.serialization.KSerializer serializer(...); }

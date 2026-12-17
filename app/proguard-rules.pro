# Savage Builder ProGuard / R8 rules
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Keep metadata and local persistence models intact
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-keep class com.example.model.** { *; }
-keep class com.example.data.** { *; }
-keep class com.example.viewmodel.** { *; }

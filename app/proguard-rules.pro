# Savage Builder ProGuard / R8 rules
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Keep R.string and R.plurals field names used via reflection in LocalizationParser
-keepclassmembers class **.R$string {
    public static int *;
}
-keepclassmembers class **.R$plurals {
    public static int *;
}

# Keep enum values/valueOf used by JSON serializers (ContainerPlacement, GearCategory, etc.)
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Keep domain models, persistence serializers, and localization catalogs intact
-keep class com.savagebuilder.app.model.** { *; }
-keep class com.savagebuilder.app.data.** { *; }
-keep class com.savagebuilder.app.viewmodel.** { *; }

# Keep Android ICU PluralRules lookup safe under R8
-dontwarn android.icu.text.PluralRules

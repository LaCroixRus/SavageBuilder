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

# Keep no-arg constructors for ViewModels instantiated via default ViewModelProvider factory
-keepclassmembers class com.savagebuilder.app.viewmodel.** extends androidx.lifecycle.ViewModel {
    public <init>();
}

# Keep Android ICU PluralRules lookup safe under R8
-dontwarn android.icu.text.PluralRules

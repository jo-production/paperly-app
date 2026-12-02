# Paperly Release R8 / ProGuard Configuration
# Obfuscates app classes while preserving Google Play Billing, AdMob, JSON/Gson models,
# Coroutines, and PDFBox Android dependencies.

# Keep line numbers for crash stack traces while hiding original source file names
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Preserve annotations, generics, and enclosing method metadata needed by libraries
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# ------------------------------------------------------------------------------
# Google Play Billing Library
# ------------------------------------------------------------------------------
-keep class com.android.billingclient.** { *; }
-keep class com.google.android.gms.internal.play_billing.** { *; }
-dontwarn com.android.billingclient.**
-dontwarn com.google.android.gms.internal.play_billing.**

# ------------------------------------------------------------------------------
# Google Mobile Ads (AdMob) SDK
# ------------------------------------------------------------------------------
-keep class com.google.android.gms.ads.** { *; }
-keep class com.google.ads.** { *; }
-keep public class * extends android.view.View {
    public <init>(android.content.Context);
    public <init>(android.content.Context, android.util.AttributeSet);
    public <init>(android.content.Context, android.util.AttributeSet, int);
    public void set*(...);
}
-keepclassmembers class * {
    @com.google.android.gms.common.annotation.KeepName *;
}
-dontwarn com.google.android.gms.ads.**

# ------------------------------------------------------------------------------
# Gson / JSON Serialization Models
# ------------------------------------------------------------------------------
-keepclassmembers,allowobfuscation class * {
    @com.google.gson.annotations.SerializedName <fields>;
}
-keepclassmembers class * {
    @com.google.gson.annotations.Expose <fields>;
}
-dontwarn com.google.gson.**

# Kotlinx Serialization / DataStore / Room generated classes
-keepclassmembers class * {
    @kotlinx.serialization.Serializable *;
}
-dontwarn kotlinx.serialization.**

# ------------------------------------------------------------------------------
# Kotlin Coroutines
# ------------------------------------------------------------------------------
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-dontwarn kotlinx.coroutines.**

# ------------------------------------------------------------------------------
# PDFBox Android & Encryption (keep SecurityHandlers & suppress AWT/XML warnings)
# ------------------------------------------------------------------------------
-keep class com.tom_roush.pdfbox.android.** { *; }
-keep class com.tom_roush.pdfbox.pdmodel.encryption.** { *; }
-keepclassmembers class * extends com.tom_roush.pdfbox.pdmodel.encryption.SecurityHandler { *; }
-keepclassmembers class * extends com.tom_roush.pdfbox.pdmodel.encryption.ProtectionPolicy { *; }
-keep class org.bouncycastle.** { *; }
-dontwarn com.tom_roush.pdfbox.**
-dontwarn com.tom_roush.fontbox.**
-dontwarn org.apache.fontbox.**
-dontwarn org.bouncycastle.**
-dontwarn java.awt.**
-dontwarn javax.imageio.**
-dontwarn javax.xml.**
-dontwarn org.w3c.dom.**

# ------------------------------------------------------------------------------
# Google ML Kit (Document Scanner, Text Recognition OCR, Subject Segmentation)
# ------------------------------------------------------------------------------
-keep class com.google.mlkit.** { *; }
-keepclassmembers class com.google.mlkit.** { *; }
-keep class com.google.android.gms.internal.mlkit_** { *; }
-keepclassmembers class com.google.android.gms.internal.mlkit_** { *; }
-keep class com.google.android.gms.vision.** { *; }
-keepclassmembers class com.google.android.gms.vision.** { *; }
-keep class com.google.android.gms.internal.vision.** { *; }
-keep class * extends com.google.android.gms.internal.mlkit_vision_common.zzaj { *; }
-keep class * extends com.google.android.gms.internal.mlkit_vision_text_common.zzaj { *; }
-keep class * extends com.google.android.gms.internal.mlkit_vision_subject_segmentation.zzaj { *; }
-keep class **zzaj* { *; }
-keep class com.google.android.gms.tasks.** { *; }
-dontwarn com.google.mlkit.**
-dontwarn com.google.android.gms.internal.mlkit_**
-dontwarn com.google.android.gms.vision.**
-dontwarn com.google.android.gms.internal.vision.**

# ------------------------------------------------------------------------------
# Google Play In-App Review
# ------------------------------------------------------------------------------
-keep class com.google.android.play.core.review.** { *; }
-dontwarn com.google.android.play.core.**

# ------------------------------------------------------------------------------
# Strip verbose android.util.Log calls in release builds
# ------------------------------------------------------------------------------
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
    public static int w(...);
    public static int e(...);
}

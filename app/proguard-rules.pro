# ====================================================================
# NivaraOne Nurse ProGuard / R8 Obfuscation & Shrinking Rules
# Google Play Console DEX Code Optimization
# ====================================================================

# Preserve line numbers and source files for crash reports (Crashlytics/Play Console)
-renamesourcefileattribute SourceFile
-keepattributes SourceFile,LineNumberTable,Signature,InnerClasses,EnclosingMethod,Annotation,Exceptions,Deprecated

# Preserve Firebase Data Models (Required for Firestore & Realtime DB deserialization)
-keep class com.nivaraone.nurse.model.** { *; }
-keepclassmembers class com.nivaraone.nurse.model.** {
    public <init>();
    *** get*();
    *** set*(***);
    public <fields>;
}

# Preserve View Binding classes
-keep class com.nivaraone.nurse.databinding.** { *; }
-keepclassmembers class com.nivaraone.nurse.databinding.** { *; }

# Firebase SDKs
-keep class com.google.firebase.** { *; }
-keepclassmembers class com.google.firebase.** { *; }
-dontwarn com.google.firebase.**

# Google Play Services, Maps, Location, reCAPTCHA Enterprise
-keep class com.google.android.gms.** { *; }
-dontwarn com.google.android.gms.**
-keep class com.google.android.recaptcha.** { *; }
-dontwarn com.google.android.recaptcha.**

# Glide Image Loader
-keep public class * implements com.bumptech.glide.module.GlideModule
-keep class * extends com.bumptech.glide.module.AppGlideModule { <init>(...); }
-keep public enum com.bumptech.glide.load.ImageHeaderParser$** {
    **[] $VALUES;
    public *;
}
-dontwarn com.bumptech.glide.**

# Lottie Animations
-keep class com.airbnb.lottie.** { *; }

# OkHttp & Okio
-keep class okhttp3.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**

# uCrop Image Cropper
-keep class com.yalantis.ucrop.** { *; }
-dontwarn com.yalantis.ucrop.**

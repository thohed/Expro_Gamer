# Keep Expo Gamer Firestore / serialization models intact for release builds
-keep @androidx.annotation.Keep class * { *; }
-keep class com.example.model.** { *; }
-keepclassmembers class com.example.model.** {
    public <init>(...);
    public <methods>;
}

# Firebase & Google Play Services
-keepattributes Signature, *Annotation*, EnclosingMethod, InnerClasses
-dontwarn com.google.firebase.**
-dontwarn com.google.android.gms.**
-dontwarn androidx.credentials.**
-dontwarn com.google.android.libraries.identity.googleid.**

# Preserve generic signatures for Firestore/Coroutines reflection
-keep class kotlin.Metadata { *; }
-keepclassmembers class * extends com.google.firebase.firestore.FirebaseFirestore { *; }
-keep class com.google.firebase.firestore.** { *; }
-keep class com.google.firebase.auth.** { *; }

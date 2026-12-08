# GrandSoniq R8 / ProGuard Rules

-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Keep @Keep annotated classes and members
-keep class androidx.annotation.Keep
-keep @androidx.annotation.Keep class * { *; }
-keepclasseswithmembers class * {
    @androidx.annotation.Keep <methods>;
}
-keepclasseswithmembers class * {
    @androidx.annotation.Keep <fields>;
}

# Domain Models & Firestore / Gson Serialization
-keep class ntu.ntth.grandsoniq.core.model.** { *; }
-keep class ntu.ntth.grandsoniq.feature.**.model.** { *; }
-keep class ntu.ntth.grandsoniq.core.database.entity.** { *; }
-keepclassmembers class * {
    @com.google.gson.annotations.SerializedName <fields>;
}
-keep class com.google.gson.reflect.TypeToken { *; }
-keep class * extends com.google.gson.reflect.TypeToken

# Firebase (Auth, Firestore, Messaging)
-keepclassmembers class * {
    @com.google.firebase.firestore.PropertyName <fields>;
    @com.google.firebase.firestore.PropertyName <methods>;
}
-keep class ntu.ntth.grandsoniq.core.notifications.GrandSoniqFirebaseMessagingService { *; }
-dontwarn com.google.firebase.**
-dontwarn com.google.android.gms.**

# Google Credentials & Identity Services
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
-dontwarn androidx.credentials.**

# Hilt & Jetpack ViewModel / Navigation
-keep class * extends androidx.lifecycle.ViewModel {
    <init>(...);
}
-keepclassmembers class * extends androidx.lifecycle.ViewModel {
    <init>(...);
}
-keepnames class dagger.hilt.** { *; }
-dontwarn dagger.hilt.**

# Media3 (ExoPlayer & MediaSession)
-keep class androidx.media3.** { *; }
-keep class ntu.ntth.grandsoniq.feature.player.service.PlaybackService { *; }
-dontwarn androidx.media3.**

# Room Database
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-keep @androidx.room.Dao class * { *; }
-dontwarn androidx.room.**

# Jetpack Glance AppWidgets
-keep class ntu.ntth.grandsoniq.integration.widget.** { *; }
-dontwarn androidx.glance.**

# Networking, Image Loading, Lottie
-dontwarn okhttp3.**
-dontwarn okio.**
-keepnames class okhttp3.internal.publicsuffix.PublicSuffixDatabase
-keep class coil.decode.SvgDecoder** { *; }
-dontwarn coil.**
-keep class com.airbnb.lottie.** { *; }

# Facebook Login SDK
-keep class com.facebook.** { *; }
-dontwarn com.facebook.**

# Kotlin Coroutines
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler
-dontwarn kotlinx.coroutines.flow.**

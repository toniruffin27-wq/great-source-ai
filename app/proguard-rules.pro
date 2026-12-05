# Conservative keep rules for a release build. Prefer a slightly larger APK over breaking
# Accessibility, the foreground service, JNI, or anything named in the manifest.

-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,SourceFile,LineNumberTable

-keep class com.unfiltered.chat.** { *; }
-keepclassmembers class com.unfiltered.chat.** { *; }
-keepclassmembers class com.unfiltered.chat.LocalLlm$Piece { *; }

-keep class * extends android.app.Activity
-keep class * extends android.app.Service
-keep class * extends android.app.Application
-keep class * extends android.content.BroadcastReceiver
-keep class * extends android.content.ContentProvider
-keep class * extends android.accessibilityservice.AccessibilityService
-keep class * extends android.appwidget.AppWidgetProvider

-keepclasseswithmembernames class * {
    native <methods>;
}
-keepclassmembers class * {
    native <methods>;
}

# JSON and prefs used by name; keep enum/interface callbacks.
-keepclassmembers class * {
    public <init>(...);
}

-dontwarn **

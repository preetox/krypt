# Keep rules for KRYPT release builds.
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Mozilla GeckoView uses JNI reflection for engine callbacks and delegates.
-keep class org.mozilla.geckoview.** { *; }
-keep class org.mozilla.gecko.** { *; }
-dontwarn org.mozilla.geckoview.**
-dontwarn org.mozilla.gecko.**
-dontwarn com.google.android.gms.**

# Keep KRYPT engine abstraction clean for reflection/debugging.
-keep class dev.krypt.browser.engine.** { *; }

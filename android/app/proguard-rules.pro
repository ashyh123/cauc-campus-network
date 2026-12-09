-keepattributes *Annotation*
-dontwarn kotlinx.serialization.**
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

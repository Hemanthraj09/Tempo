# Keep WebView @JavascriptInterface bridge methods from R8/ProGuard stripping.
-keepattributes RuntimeVisibleAnnotations
-keepclassmembers class app.tempo.gym.MainActivity$Bridge {
    @android.webkit.JavascriptInterface <methods>;
}

# ProGuard rules for Club Penguin Journey Android app

# Keep WebView JavaScript interfaces
-keepclassmembers class net.cpjourney.play.MainActivity$GameBridge {
    @android.webkit.JavascriptInterface <methods>;
}

# Keep ControlsOverlay and its inner classes
-keep class net.cpjourney.play.ControlsOverlay { *; }
-keep class net.cpjourney.play.ControlsOverlay$* { *; }

# Keep Application class
-keep class net.cpjourney.play.CPJourneyApplication { *; }

# Keep MainActivity
-keep class net.cpjourney.play.MainActivity { *; }

# Keep GameForegroundService
-keep class net.cpjourney.play.GameForegroundService { *; }

# Keep ViewBinding classes
-keep class net.cpjourney.play.databinding.* { *; }

# WebView related
-keep class android.webkit.** { *; }
-keep class androidx.webkit.** { *; }

# Kotlin coroutines
-keep class kotlinx.coroutines.** { *; }

# Material components
-keep class com.google.android.material.** { *; }

# Lifecycle
-keep class androidx.lifecycle.** { *; }

# Suppress warnings
-dontwarn android.webkit.**
-dontwarn androidx.webkit.**
-dontwarn kotlinx.coroutines.**
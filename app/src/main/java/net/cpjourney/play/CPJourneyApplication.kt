package net.cpjourney.play

import android.app.Application
import android.content.Context
import android.webkit.WebView
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner

/**
 * Application class for Club Penguin Journey Android app.
 * Initializes WebView and sets up global configuration.
 */
class CPJourneyApplication : Application() {

    override fun onCreate() {
        super.onCreate()

        // Initialize WebView provider
        WebView.setWebContentsDebuggingEnabled(true)

        // Observe lifecycle for foreground/background handling
        ProcessLifecycleOwner.get().lifecycle.addObserver(AppLifecycleObserver(this))
    }

    companion object {
        /** Base URL for the game */
        const val GAME_URL = "https://play.cpjourney.net"

        /** User agent string for the game */
        const val USER_AGENT = "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36 CPJourney/1.0"
    }
}

/**
 * Lifecycle observer to handle app foreground/background events.
 */
private class AppLifecycleObserver(private val context: Context) : DefaultLifecycleObserver {
    override fun onStart(owner: LifecycleOwner) {
        // App entered foreground
        GameForegroundService.startForegroundService(context)
    }

    override fun onStop(owner: LifecycleOwner) {
        // App entered background
        GameForegroundService.stopForegroundService(context)
    }
}
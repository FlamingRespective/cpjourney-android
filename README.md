# Club Penguin Journey - Android App

Native Android app for playing Club Penguin Journey (https://play.cpjourney.net) on mobile devices.

## Features

- **Fullscreen immersive gameplay** - Hides system bars for maximum screen real estate
- **Mobile-optimized WebView** - Configured for Unity WebGL and HTML5 games
- **Virtual controls overlay** - On-screen joystick and action buttons (A, B, X, Y)
- **Touch gesture support** - Swipe navigation, double-tap fullscreen toggle
- **Wake lock** - Prevents screen sleep during gameplay
- **Foreground service** - Keeps game running in background
- **Hardware acceleration** - Optimized rendering performance
- **Landscape orientation** - Locked to landscape for game compatibility

## Requirements

- Android 7.0 (API 24) or higher
- Internet connection
- ~50MB storage space

## Building

### Prerequisites

- Android SDK (API 34)
- JDK 17 or higher
- Gradle 8.4+ (wrapper included)

### Build Commands

```bash
# Debug build
./gradlew assembleDebug

# Release build
./gradlew assembleRelease

# Install debug build to connected device
./gradlew installDebug
```

### Output

- Debug APK: `app/build/outputs/apk/debug/app-debug.apk`
- Release APK: `app/build/outputs/apk/release/app-release.apk`

## Project Structure

```
android/
├── app/
│   ├── src/main/
│   │   ├── java/net/cpjourney/play/
│   │   │   ├── CPJourneyApplication.kt    # Application class
│   │   │   ├── MainActivity.kt            # Main game activity
│   │   │   ├── ControlsOverlay.kt         # Virtual controls
│   │   │   └── GameForegroundService.kt   # Background service
│   │   ├── res/
│   │   │   ├── layout/activity_main.xml   # Main layout
│   │   │   ├── values/                    # Colors, strings, themes
│   │   │   ├── drawable/                  # Icons and graphics
│   │   │   ├── mipmap-*                   # Launcher icons
│   │   │   ├── menu/                      # Options menu
│   │   │   └── xml/                       # Config files
│   │   └── AndroidManifest.xml
│   ├── build.gradle.kts
│   └── proguard-rules.pro
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── gradlew
└── gradle/wrapper/
```

## Key Components

### MainActivity
- Loads `https://play.cpjourney.net` in a WebView
- Handles navigation, permissions, fullscreen video
- Injects mobile CSS optimizations after page load
- Manages JavaScript bridge for native communication

### ControlsOverlay
- Virtual joystick (bottom-left) for movement
- Four action buttons (bottom-right): A, B, X, Y
- Touch handling with haptic feedback
- Communicates with game via JavaScript bridge

### GameForegroundService
- Acquires wake lock to prevent screen sleep
- Shows persistent notification while game runs
- Starts/stops automatically with app lifecycle

## Mobile Optimizations Injected

The app injects CSS/JavaScript to optimize the game for mobile:

```css
/* Viewport fix */
<meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no, viewport-fit=cover">

/* Hide scrollbars, prevent zoom */
html, body { overflow: hidden; touch-action: none; }
* { -webkit-tap-highlight-color: transparent; }

/* Game container sizing */
#game-container, #unity-container, canvas {
    width: 100% !important;
    height: 100% !important;
    touch-action: none;
}
```

## JavaScript Bridge

The game can communicate with Android via `window.CPJourneyAndroid`:

```javascript
// Show toast
CPJourneyAndroid.showToast("Message");

// Vibrate
CPJourneyAndroid.vibrate();

// Keep screen on
CPJourneyAndroid.keepScreenOn(true);

// Get device info
const info = JSON.parse(CPJourneyAndroid.getDeviceInfo());
```

## Permissions

- `INTERNET` - Load game content
- `ACCESS_NETWORK_STATE` - Check connectivity
- `WAKE_LOCK` - Prevent screen sleep
- `FOREGROUND_SERVICE` - Background game service
- `VIBRATE` - Haptic feedback

## Configuration

### Network Security
Only allows HTTPS connections to `cpjourney.net` and subdomains.

### WebView Settings
- JavaScript enabled
- DOM storage enabled
- Hardware acceleration
- Mixed content compatibility mode
- Custom user agent

## Troubleshooting

### Game doesn't load
1. Check internet connection
2. Clear app data/cache
3. Try "Open in Browser" from menu

### Controls not working
- Ensure game supports keyboard input
- Joystick sends arrow key events via JavaScript
- Buttons send space/enter/escape keys

### Performance issues
- Close other apps
- Reduce screen brightness
- Ensure device isn't overheating

## License

MIT License - Club Penguin Journey Community

## Support

- Website: https://cpjourney.net
- Discord: https://discord.gg/cpjourney
- Issues: https://github.com/cpjourney/android/issues
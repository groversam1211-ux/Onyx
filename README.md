# Onyx

Onyx is a free, ad-free, open-source offline Android video player built with AndroidX Media3, Jetpack Compose, and NextLib (FFmpeg). It focuses on reliable local playback, broad codec support, and customizable controls without trackers or subscriptions.

## Features

- **High-bitrate local playback:** Hardware-accelerated 4K 10-bit HDR and Dolby Vision playback via AndroidX Media3.
- **Broad audio codec support:** Automatic software decoding for DTS, DTS-HD, TrueHD, AC-3, and E-AC-3 powered by NextLib / FFmpeg, with automatic fallback when hardware decoders are unavailable.
- **Customizable interface:** 7 player control themes, 7 glass surface styles, custom accent palettes, and configurable library layouts (Clean List, Compact List, Cinema Grid).
- **Gesture controls:** Single-finger horizontal seek, left/right brightness and volume swipes (with audio boost support), two-finger pinch-to-zoom, and long-press `2.0x` speed hold.
- **Multitasking:** Native Android Picture-in-Picture (PiP), a Custom Resizable Popup window, and Background Audio playback with lockscreen and Quick Settings media controls.
- **Subtitles & OpenSubtitles:** Embedded and sidecar subtitles (`SRT`, `ASS`/`SSA`, `VTT`) with styling controls, plus optional OpenSubtitles REST API v1 search and download.
- **Private Vault:** PIN-protected local folder hiding with Recents screen shielding and isolated playback state.
- **Backup & Restore:** Export and import app settings, themes, and preferences as a local JSON file.

## Screenshots

<!--
![Library View](screenshots/library.png)
![Player Controls](screenshots/player.png)
![Player Themes & Glass Styles](screenshots/themes.png)
![Settings](screenshots/settings.png)
-->

## Download

Download the latest signed APK from [GitHub Releases](https://github.com/groversam1211-ux/Onyx/releases/latest).

## Building from Source

Requirements:
- JDK 21
- Android SDK (compileSdk 36, minSdk 24)

Clone the repository and build with Gradle:

```bash
./gradlew assembleDebug
```

For a release build:

```bash
./gradlew assembleRelease
```

### Optional OpenSubtitles API Key

Onyx builds cleanly with no API keys configured—users can enter a personal OpenSubtitles key at any time under **Settings -> Subtitles**. To bundle a build-time key, set the `OPENSUBTITLES_API_KEY` environment variable (or Gradle property) before building:

```bash
OPENSUBTITLES_API_KEY=your_api_key_here ./gradlew assembleRelease
```

## License

Onyx is licensed under the **GNU General Public License v3.0 (GPL-3.0)**. See [LICENSE](LICENSE) for details.

### Credits

- [AndroidX Media3](https://github.com/androidx/media)
- [NextLib](https://github.com/anilbeesetti/nextlib)
- [FFmpeg](https://ffmpeg.org/)
- [OpenSubtitles REST API](https://opensubtitles.stoplight.io/)

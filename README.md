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

<img width="2160" height="3840" alt="onyx-10-openSource-2160x3840" src="https://github.com/user-attachments/assets/99952029-6d35-4358-8096-5cae67a896c8" />
<img width="2160" height="3840" alt="onyx-09-privateVault-2160x3840" src="https://github.com/user-attachments/assets/14dd155f-6213-41e1-ace4-7de677483f0b" />
<img width="2160" height="3840" alt="onyx-07-subtitles-2160x3840" src="https://github.com/user-attachments/assets/a3de09f0-479d-4886-8569-dd7f7a75f28d" />
<img width="2160" height="3840" alt="onyx-05-gestures-2160x3840" src="https://github.com/user-attachments/assets/2eacf82a-c02b-49ce-b608-521b977f545a" />
<img width="2160" height="3840" alt="onyx-04-customization-2160x3840 (2)" src="https://github.com/user-attachments/assets/32eddb66-fd54-4631-8c39-5f06b374bc0f" />
<img width="2160" height="3840" alt="onyx-02-allFormats-2160x3840 (3)" src="https://github.com/user-attachments/assets/007276e8-28c0-430c-b2d4-c57e27d2c106" />
<img width="2160" height="3840" alt="onyx-banner-4k-2160x3840 (3)" src="https://github.com/user-attachments/assets/8bc52848-482b-4466-a6a3-87e723ce586a" />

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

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

<p align="center">
<img width="2160" height="3840" alt="onyx-v1 2 0-slide1-themes-vertical-4k(1)" src="https://github.com/user-attachments/assets/f86445c4-e4d5-4075-8ded-1e14647f4c55" />
<img width="2160" height="3840" alt="onyx-v1 2 0-slide3-interface-vertical-4k(1)" src="https://github.com/user-attachments/assets/7b1c6108-c325-4d36-b51f-d8314c33ee95" />
<img width="2160" height="3840" alt="onyx-v1 2 0-slide2-formats-vertical-4k(1)" src="https://github.com/user-attachments/assets/cbebb80c-1869-40cf-a401-cc8b62ab13cb" />
</p>

<p align="center">
<img width="2160" height="3840" alt="onyx-v1 2 0-slide4-gestures-vertical-4k(1)" src="https://github.com/user-attachments/assets/6fe09e0e-6e4d-4bec-8e3a-055208bbce14" />
<img width="2160" height="3840" alt="onyx-v1 2 0-slide6-privacy-vertical-4k(1)" src="https://github.com/user-attachments/assets/1bdfa863-8daf-4061-9b4a-b45019a9b074" />
<img width="2160" height="3840" alt="onyx-v1 2 0-slide7-opensource-vertical-4k(1)" src="https://github.com/user-attachments/assets/09d198f6-c162-4900-a90f-1c43717c2a65" />
</p>

## Download

Download the latest signed APK from [GitHub Releases](https://github.com/groversam1211-ux/onyx/releases/latest).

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

## Credits

- [AndroidX Media3](https://github.com/androidx/media)
- [NextLib](https://github.com/anilbeesetti/nextlib)
- [FFmpeg](https://ffmpeg.org/)
- [OpenSubtitles REST API](https://opensubtitles.stoplight.io/)

## License & Brand Policy

Onyx's source code is licensed under the **GNU General Public License v3.0 (GPL-3.0)** — see [LICENSE](LICENSE) for full terms. The Onyx name, icons, wordmark, and promotional artwork are protected separately — please read [TRADEMARKS.md](TRADEMARKS.md) before redistributing modified builds or forks.

Contributions, bug reports, and pull requests are always welcome!


<div align="center">

<img src="assets/icon.png" width="120" alt="CoverPlay icon" />

# CoverPlay

### A video player that looks as good as your videos.

Open source. Zero ads. Zero tracking. Just a beautiful, gesture-first player built for Android.

<br/>

![Version](https://img.shields.io/badge/Version-3.2.1-F0A04B?style=for-the-badge)
![Platform](https://img.shields.io/badge/Platform-Android-4660F0?style=for-the-badge&logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-100%25-A9BCFF?style=for-the-badge&logo=kotlin&logoColor=white)
![Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-00C2D1?style=for-the-badge&logo=jetpackcompose&logoColor=white)
![Ads](https://img.shields.io/badge/Ads-None-success?style=for-the-badge)
![License](https://img.shields.io/badge/License-GPL%20v3-8A6BFF?style=for-the-badge)

<br/>

<img src="assets/shot-home.jpg" width="19%" />
<img src="assets/shot-stats.jpg" width="19%" />
<img src="assets/shot-suggested.jpg" width="19%" />
<img src="assets/shot-folders.jpg" width="19%" />
<br/><br/>
<img src="assets/shot-player.jpg" width="80%" />

</div>

---

## What's new in v3.2.1

CoverPlay gets a major refresh focused on speed, fluidity, customization and a more expressive interface, plus a rebuilt subtitle system and a round of player fixes.

### New features

- **Rebuilt subtitle engine**: CoverPlay now parses and draws subtitles itself, so they load instantly and reliably instead of depending on re-preparing the video. Supported formats: **SRT, WebVTT, ASS/SSA, TTML/DFXP/XML, MicroDVD (.sub), SBV and LRC**. The format is detected from the file contents, not just the extension.
- **Smart file handling**: subtitles in UTF-8, UTF-16 and legacy encodings are decoded correctly, and zip/gzip downloads are unpacked automatically.
- **Subtitle track list**: subtitles you add (local or online) appear in the Subtitles panel next to embedded tracks, and you can switch between them or turn them off at any time.
- **Better online subtitles**: downloads from OpenSubtitles are requested as SRT and report clear error messages (rate limit, daily limit, bad key) instead of a generic failure.
- **Local subtitle picker** also lists `.sub` and `.sbv` files next to your video.
- **Live Picture-in-Picture sizing**: the mini window is portrait for portrait videos and landscape for landscape videos, accounts for non-square pixels and updates as soon as the video size is known.
- **New streaming options** for playing online video.

### Fixes

- **Fixed local subtitles not loading or not appearing in the subtitle tracks list.**
- **Fixed online subtitles showing "imported" but "the player couldn't load the track".**
- **Fixed the player controls disappearing after adding a subtitle.** Opening the file picker could trigger Picture-in-Picture and leave the controls hidden; the picker no longer does that, stuck touch and hold-to-speed-up state is cleared, and a stray tap can no longer hide the controls right after loading.
- **Fixed the stray dot at the end of the seekbar.**
- **Fixed the loading spinner overlapping the play/pause button.**
- Playback resumes automatically after returning from the subtitle file picker.
- Subtitles are cleared when you switch to another video instead of leaking into the next one.

### UI improvements

- **Material 3 Expressive UI**: more expressive shapes, surfaces, motion and visual hierarchy.
- **Loading spinner everywhere**: the Material 3 Expressive morphing spinner now shows while a video first loads, while it buffers, and while a subtitle imports.
- **Play/pause steps aside for the spinner**: the hero button fades and shrinks away while the spinner is on screen and returns when loading finishes, so the two never overlap.
- **Cleaner seekbar** without the end-of-track dot.
- **Much smoother** animations, transitions and interactions across the app.
- **Faster**, more responsive navigation and playback.
- **More customization** options for personalizing the look and feel.

---

## Download

Grab the latest APK from the [Releases](../../releases/latest) page, open it, and install. If Android asks, allow installs from your browser or file manager.

---

## Why CoverPlay?

Most video players make you choose: clean or capable, free or respectful. CoverPlay doesn't.

| | |
|---|---|
| **No ads. Ever.** | No banners, no popups, no "upgrade to remove ads". |
| **Open source** | Every line is here. Read it, fork it, improve it. |
| **Private by design** | Watch history and usage stats stay on your device. |
| **Expressive UI** | A refreshed Material 3 Expressive design with polished surfaces, cinematic controls and fluid motion. |
| **Gesture-first** | Swipe, pinch, long-press. The player gets out of your way. |
| **Made to be themed** | Personalize the experience with expanded customization and theme options. |

---

## Features

### Cinematic player

- **Clean, modern controls**: bare icons with soft shadows, minimal gradients, and a single hero play button. Nothing covers your video.
- **Compact gesture feedback**: short, quiet pills like `Fit`, `Paused`, `2x`, not noisy popups.
- **Aspect modes**: Fit, Fill and Zoom in a tap.
- **Smooth scrubber** with chapter support and a live preview card.
- **Playback speed** control, plus **long-press for 2x** and release to return.
- **Lock mode** to stop accidental touches.
- **Landscape and portrait layouts**, each designed on its own. In portrait the video sits on a softly blurred backdrop pulled from the video itself.
- **Picture-in-Picture** with the correct aspect ratio for each video.
- **Background play** to keep audio going when the app is closed.
- **Shuffle and repeat** (off, one, all).

### Gestures

| Gesture | Action |
|---|---|
| Swipe left side | Brightness |
| Swipe right side | Volume, with boost above 100% |
| Pinch | Zoom and pan the video |
| Long-press | Hold for 2x speed |
| Double-tap | Seek back or forward |
| Tap | Show or hide controls |

### Subtitles and audio

- Switch **audio tracks** and **subtitle tracks** on the fly.
- Add **local subtitles** from the folder next to your video or from the file manager: SRT, VTT, ASS/SSA, TTML/DFXP, SUB, SBV and LRC.
- Online subtitle search through OpenSubtitles.
- Customize subtitle size, color, background and weight.
- Software decoding fallback through FFmpeg-based renderers for files hardware decoders can't handle.

### Library and streaming

- **Folder browsing** with list or grid layouts and multiple sort orders.
- **Continue Watching** with resume prompts ("Resumed at 12:34, Start over").
- **Playlists** and quick folder browsing from inside the player.
- **Stream URL**: paste a link and play. Direct links, **HLS (.m3u8)** and **DASH (.mpd)** are supported.
- **Rename, move and delete** videos using Android's scoped storage, with proper system consent dialogs.

### Themes

Pick a look that feels like yours. The whole app recolours live, and the launcher icon can follow.

| Theme | Vibe |
|---|---|
| **Iris Royal** | Deep, confident blue |
| **Neon Violet** | Electric purple |
| **Cyber Magenta** | Bold rose |
| **Solar Ember** | Warm orange glow |
| **Hyper Cyan** | Cool aurora |

Light and dark modes are both supported, and the launcher icon can **sync with your theme**.

### Stats

A calm weekly chart of the time you spend watching, with daily average and day-over-day change. It is stored **locally only** (30 days, auto-pruned) and never leaves your phone.

### A little personality

CoverPlay has a sense of humour. Expect witty one-liners in dialogs and stats, a joke screen for corrupt videos, and a hidden developer-mode easter egg. You can skip them all and still enjoy a serious player.

---

## Built with

- **Kotlin** and **Jetpack Compose**
- **Material 3** with a custom glass design system
- **Media3 / ExoPlayer** for playback
- **Coil** for thumbnails and video frames
- **Google Sans Flex (Rounded)** typography — one family, 11sp floor, tabular figures for timers
- **MediaStore** and scoped storage for file operations

---

## Privacy

- No ads and no analytics SDKs.
- No account and no sign-in.
- Watch history and stats are stored on-device only.
- Network is used only when **you** stream a link or search subtitles.

---

## Changelog

### v3.2.1
- New subtitle engine: SRT, VTT, ASS/SSA, TTML/DFXP, SUB, SBV and LRC
- Subtitles added locally or online now appear in the subtitle track list
- Fixed local and online subtitles failing to load
- Fixed player controls disappearing after adding a subtitle
- Material 3 Expressive loading spinner for loading and buffering
- Play/pause button hides while the spinner is showing
- Removed the stray dot at the end of the seekbar
- Picture-in-Picture now matches portrait and landscape videos
- License changed to GPL v3.0

### v3.1.5
- Major Material 3 Expressive UI refresh
- Much smoother animations and interactions
- Faster, more responsive navigation and playback experience
- Expanded customization options
- New streaming options
- UI refinements and bug fixes

### v3.0.5
- Cleaner, faster, smoother experience
- Bug fixes and stability improvements

---

## Contributing

Contributions are welcome.

1. Fork the repo
2. Create a branch: `git checkout -b feature/my-idea`
3. Commit your changes
4. Open a pull request

Bug reports and feature ideas are just as valuable. Open an issue and describe what you'd like to see.

---

## Support the project

CoverPlay is free and always will be. If it made your videos feel better, you can:

- Star the repo
- Share it with a friend
- Support the developer via **UPI** from the *About Developer* screen in the app

---

## License

Released under the [GNU General Public License v3.0](LICENSE). You are free to use, study, modify and share CoverPlay, and any distributed derivative work must stay open source under the same license. ExoPlayer/Media3 is used under the Apache 2.0 License.

---

<div align="center">

**Made with care by [raman-codes-6368](https://github.com/raman-codes-6368)**

*No ads. No noise. Just your video.*

</div>

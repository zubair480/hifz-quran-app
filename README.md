# Hifz — Qur'an Memorization Companion

Android-first Qur'an memorization and recitation app for teens/adults memorizing solo.
Native **Kotlin + Jetpack Compose** (Material 3), single module, no backend required.

## 📲 Download & install on your Android phone

**➡️ [Download Hifz-v1.0.0.apk](https://github.com/zubair480/hifz-quran-app/releases/download/v1.0.0/Hifz-v1.0.0.apk)** (about 22 MB) — or open the [Releases page](https://github.com/zubair480/hifz-quran-app/releases/latest) and download the `.apk` under **Assets**.

No account, no Play Store, no computer needed. Just follow these steps **on the phone itself**:

1. **Open the download link above on your Android phone** (tap it, or type it into your phone's browser). The file **Hifz-v1.0.0.apk** starts downloading.
2. When it finishes, **tap the file** — from the download bar, your notifications, or your **Files** app → **Downloads**.
3. The first time, Android will say *"For your security, your phone can't install unknown apps from this source."* Tap **Settings**, turn on **Allow from this source** (also called *Install unknown apps*), then tap **Back** and press **Install**.
4. If a **Play Protect** warning pops up (*"unsafe app"*), tap **More details → Install anyway**. This is normal for apps installed outside the Play Store.
5. Tap **Open** and start memorizing. 🎉

**Requirements:** Android 8.0 or newer. This is an Android app — it does **not** run on iPhone/iPad or on a computer.

> This is a debug build (unsigned), meant for direct installation. Audio streams over the internet by default; you can download reciters in **Settings** for fully offline use.

## Visual identity

Deep green (`#0f2b21` / `#123024`) with gold accents (`#c9a35e` / `#ddb96e`) and warm cream
(`#faf3e4`) in light mode. **Manrope** (variable font) for UI text, **Noto Naskh Arabic**
(variable font) for Qur'an text. Both bundled in `app/src/main/res/font/`.

## What's real vs. simulated

| Feature | Status |
|---|---|
| Full Qur'an text (114 surahs, 6236 ayat, Uthmani-style) | Real, bundled asset (`assets/quran/quran.json`) |
| Juz boundaries / Map progress | Real (`assets/quran/juz.json`, from alquran.cloud meta) |
| Reciter audio (4 reciters, per-ayah) | Real, streamed from cdn.islamic.network; downloadable for offline |
| **Per-word playback timing / word-by-word highlight** | **Real, bundled offline** for Alafasy, Abdul Basit, Al-Shuraim (`assets/timing/`, from `quran-align`); length-weighted estimate for Al Muaiqly / any gap |
| Mic recording + live waveform | Real (`MediaRecorder` + amplitude polling) |
| Spaced repetition (SM-2 style) | Real |
| Streaks, heatmap, charts, stats | Real, computed from persisted activity |
| Daily reminder / streak-at-risk notifications | Real (WorkManager) |
| **Recitation transcription + word alignment + tajweed scoring** | **Simulated** by `MockScoringEngine` |
| Word-level "tap this word" audio | Approximated (proportional seek into the ayah clip) |

`ScoringEngine` is an interface. The production implementation (Qur'an-tuned Arabic ASR +
alignment + tajweed rule engine, per the technical notes) drops in behind it without touching
any UI. The mock is deterministic per ayah/attempt: scores start ~60% and climb with each
repeat, each ayah has stable "hard words" that take longest to clean up, and tajweed
sensitivity (Settings) shifts strictness — so the whole UX (mistake underlines, word playback,
attempt history, target score gating) works end-to-end today.

Recordings are deleted immediately after scoring unless "Keep recordings" is enabled
(privacy default, per the voice-data note in the brief).

## Architecture

```
app/src/main/java/com/hifz/app/
├── HifzApplication.kt        # service container (repo, quran data, audio, scoring)
├── MainActivity.kt           # single activity, Compose root
├── data/
│   ├── QuranData.kt          # asset loading, global ayah numbering, juz index
│   ├── AppState.kt           # serializable state (prefs, memorization, SRS, activity, attempts)
│   ├── StateRepository.kt    # StateFlow + atomic JSON persistence, derived queries
│   ├── Srs.kt                # SM-2 style scheduler (Again/Hard/Good/Easy)
│   └── Reciters.kt           # reciter catalog + CDN URLs
├── audio/
│   ├── AyahAudioPlayer.kt    # streaming + offline cache; sequential/looped playback with
│   │                         #   between-repeat pauses + live position for word highlighting
│   ├── RecitationRecorder.kt # mic capture + rolling amplitude flow for waveform
│   └── timing/WordTiming.kt  # WordTimingProvider: bundled real timings + estimated fallback
├── scoring/ScoringEngine.kt  # interface + MockScoringEngine
├── notifications/Reminders.kt# WorkManager daily reminder / streak-at-risk
└── ui/
    ├── Nav.kt                # bottom nav (Home · Memorize · Revise · Read · Map) + routes
    ├── Components.kt         # reciter chips, waveform, score ring, pills, stat cards,
    │                         #   AyahWordsRow (shared word render + highlight), SessionActionBar
    ├── theme/                # palette + variable-font typography
    └── screens/              # Onboarding, Home, Memorize, Revise, Reading, Map, Stats, Settings
```

Pure timing math (`expandTiming` / `estimateTiming` / `wordIndexAt`) is unit-tested in
`app/src/test/…/WordTimingTest.kt` (`gradlew.bat testDebugUnitTest`).

State is one JSON file (`filesDir/hifz_state.json`) written atomically on every mutation —
exportable from Settings → Backup.

## Screens

- **Onboarding** — daily goal, starting point (Al-Fatihah / Juz 'Amma / pick a juz), default reciter.
- **Home** — streak, goal progress, new-memorization + revision-due cards, quick resume, up-next ayah preview.
- **Memorize** — layered repeat-to-memorize: cumulative ayah text (RTL) with a **word-by-word gold
  highlight that tracks the reciter** and red mistake underlines. Repeat target (3/5/10/15×/Custom)
  now sets **how many times Listen loops** the selection; an optional **Pause (Off/3s/5s/10s)** inserts
  silence between repeats to recite from memory (with a countdown). Ranged playback — pick **This
  ayah / Last 2 / All so far / Custom…** (any contiguous sub-range) to listen or recite-and-score just
  that range. The session **grows freely** ("Add next ayah" any time, **Finish** to save); a
  **"Done listening"** prompt offers *keep listening* vs *add next ayah*. Bottom **session action bar**
  keeps mic / Listen / Add-next in thumb reach.
- **Revise** — SRS queue ("Card 6 of 18"), hidden-until-tapped ayah (word-highlight on reveal), listen
  check, recite-to-score (auto-grades the schedule) or manual Again/Hard/Good/Easy in the bottom action
  bar, end-of-session summary with weak ayat.
- **Read** — quran.com-style read/listen mode (no progress tracking): continuous scrollable surah,
  reciter picker, tap-a-verse-to-play with the word highlight, **Play surah** with auto-scroll and an
  optional between-ayat pause, and a juz/surah jump picker + prev/next.
- **Map** — 30 juz circles (filled gold = memorized, dashed ring = in progress, outline = not started),
  juz detail with per-surah %, jump into Memorize/Revise scoped to that section.
- **Stats** — pages/streak/accuracy cards, month heatmap, 7-day minutes bars, score trend line, overall completion.
- **Settings** — reciter, goals, reminder time, offline audio download, tajweed sensitivity,
  keep-recordings toggle, dark mode, JSON backup export.

## Build & run

Requires JDK 17 and the Android SDK (platform 34).

```
gradlew.bat assembleDebug        # APK at app/build/outputs/apk/debug/app-debug.apk
gradlew.bat installDebug         # install on a connected device/emulator
gradlew.bat testDebugUnitTest    # run unit tests (word-timing math)
```

## Swapping in real scoring later

1. Implement `ScoringEngine` with on-device ASR (e.g. a Qur'an-fine-tuned Whisper/conformer),
   returning per-word scores + `TajweedIssue`s from the rule engine.
2. Register it in `HifzApplication` in place of `MockScoringEngine`.
3. Real per-word timings already back the playback highlight (`WordTimingProvider`); the same data
   can replace `AyahAudioPlayer.playWord`'s proportional seek for tap-a-word audio.

## Attribution

- Per-word audio timing under `app/src/main/assets/timing/` is derived from
  [`cpfair/quran-align`](https://github.com/cpfair/quran-align) — word-accurate timestamps for
  Qur'anic recitations — licensed **CC BY 4.0**. Files are trimmed to `{ "surah:ayah": [[startWord,
  endWord, startMs, endMs], …] }` and cover Mishary Alafasy, Abdul Basit (Murattal), and
  Saud Al-Shuraim; other reciters fall back to on-device estimation.
- Qur'an text and juz metadata are bundled from the al-Quran Cloud / Tanzil Uthmani text; per-ayah
  audio is served by `cdn.islamic.network`.

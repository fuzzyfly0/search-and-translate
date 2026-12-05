# Search & Translate

> [!WARNING]
> **Built with AI/LLM assistance.** Most of the code was written with an AI coding assistant and
> then tested on a real phone. Expect rough edges, and please report what you find in the
> [issues](https://github.com/fuzzyfly0/search-and-translate/issues).

Circle anything on your screen, then search for it or translate it right where it is.

Grab `search-and-translate-<version>.apk` from the [latest release](https://github.com/fuzzyfly0/search-and-translate/releases/latest) (64-bit ARM phones).

<p>
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.png" width="19%" alt="Circle what you want" />
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2.png" width="19%" alt="Search it on the web" />
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3.png" width="19%" alt="Translate it in place" />
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/4.png" width="19%" alt="Select any text" />
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/5.png" width="19%" alt="All settings on one page" />
</p>

Trigger it → the screen freezes → circle an area (or use the whole screen) → **Search** opens the
results of each engine in a sheet, **Translate** draws the translation over the original text.
Any text on the frozen screen can also be selected right away (on-device text recognition): tap a
word and drag the handles. A small bar at the text offers **Copy** and **Select all**; the bottom bar
then acts on the text: **Share**, **Search** (the results sheet searches the text) and **Translate**
(in place). **Close** or Back clears the selection.
A circled area gets the same small bar: **Copy** the area as an image, or **Save** it
(Pictures/SearchAndTranslate, named by date and time).
Text recognition and translation run on the phone; language packs are downloaded once.

## Triggering it

- **Default assistant**: long-press the home button or swipe up from a bottom corner. The overlay
  then runs in the assistant window, so the Home gesture doesn't send it away; only Back or Close
  end it.
- **Status-bar double-tap** (accessibility service).
- The **accessibility shortcut**.

## How it works

- `VoiceInteractionService` / `VoiceInteractionSession`: as the default assistant the whole overlay
  (frozen screenshot, circle, pill, sheets, translation) is hosted in the session window. The
  screenshot comes from the assist pipeline or, without it, from the accessibility service.
- `AccessibilityService`: the double-tap trigger and the screenshot fallback; without the assistant
  role the overlay opens as an activity.
- Search: the circled area is posted directly to Google Lens, Bing Visual Search or TinEye, each in
  its own `WebView` tab. Cookies are cleared for every overlay; only the cookie-banner choice is kept.
- Select text: as soon as the overlay opens, PaddleOCR recognizes the text on the frozen screen;
  tapped words get selection handles and a Copy / Select all bar, and the bottom bar switches to
  Share / Search / Translate / Close for the selected text.
- Translate: PaddleOCR text recognition and Bergamot translation models, run through a Rust library
  (`OCR-translation/src/main/bindings`) from the offline Translator app.

## Build & install

```sh
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-arm64-v8a-debug.apk
```

`-Ppreview` builds a debug app that installs next to the release (`.preview`).

The native library is committed as a prebuilt `libbindings.so` (arm64-v8a). To build it from source
(Rust 1.88, `cargo-ndk`, NDK 27, libclang):

```sh
rm -rf OCR-translation/src/main/jniLibs
./gradlew :app:assembleRelease -PtargetAbi=arm64-v8a
```

### Tests

```sh
./gradlew testDebugUnitTest
```

## Permissions

- **Accessibility service**: screenshot on the double-tap and drawing the translation. It doesn't
  read or collect anything in the background.
- **Internet**: image search and downloading language packs only.
- Also: notifications (download progress), list of installed apps (app picker in the settings).

## Setup on the phone

_Requires Android 10 or newer._

1. Settings › Apps › Default apps › **Digital assistant app** › Search & Translate, and turn on
   **Use screenshot**.
2. Turn on the accessibility service too (recommended): it adds the status-bar double-tap and
   takes the screenshot when the assistant gets none. Without it and without a screenshot, the
   app opens its settings at Setup instead of an empty overlay.
3. Settings › Translator › **Language packs**: download the languages you need.

## Notes

- Only the area you circle is used. Image search sends it to the search engines of the tabs
  (Google, Bing, TinEye; the other tabs load right after the first). A text search sends only the
  selected text. There is no tracking or analytics in the app.
- Installing a release over a debug build (different signature) needs an uninstall, which resets
  the assistant role and removes the downloaded language packs.

## License

Licensed under the [GNU GPL v3](LICENSE). Third-party components: [THIRD_PARTY_LICENSES.md](third-party-licenses/THIRD_PARTY_LICENSES.md).

<sub>Google, Bing and TinEye are trademarks of their owners and only named to describe the search
services the app opens. This project is not affiliated with Google, Microsoft or Idée Inc.</sub>

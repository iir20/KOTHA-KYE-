# KothaKey — Offline Bangla Voice Keyboard

KothaKey is a privacy-first native Android Input Method Editor (IME) for **Bangla**, **Banglish**, and **English** typing with offline Bangla voice dictation designed around **Telegram TinyASR**.

> **ভয়েস ফোনেই থাকে · সম্পূর্ণ অফলাইন**  
> Speech recognition is designed strictly for on-device execution. KothaKey has **no `INTERNET` permission**, no cloud APIs, no Google `SpeechRecognizer`, no Gemini/OpenAI calls, no accounts, no analytics, and no ads.

---

## TinyASR Model & License Attribution

| Item | Verified Official Value |
| --- | --- |
| **Upstream Engine** | [`dkaraush/tinyasr`](https://github.com/dkaraush/tinyasr) (Rust + C API `include/tinyasr.h`) |
| **Model Repository** | [`TelegramMessenger/TinyASR`](https://huggingface.co/TelegramMessenger/TinyASR) |
| **Bengali Model File** | `models/bn.tzf.gz` |
| **Download Size** | ~34.17 MiB (INT4 quantized Zipformer/Zapformer pack; ~40–46 MB RAM loaded) |
| **Companion VAD** | `silero_vad.onnx` (MIT license) |
| **License** | **Apache License 2.0** (relicensed from GPL-3.0-or-later) |
| **Training Data** | YODAS v3 (ESPnet, CC BY 3.0) |
| **Official Benchmarks** | FLEURS `bn`: **14.45% WER / 4.60% CER** · Common Voice 17 `bn`: **9.86% WER / 2.60% CER** |
| **Required Audio Format** | 16 kHz mono PCM 16-bit normalized to `float` in `[-1.0, 1.0]` |
| **Streaming / Partials** | Yes — `tinyasr_session_push()` returns real-time partial & commit JSON events |

> **Important Truth Note:**  
> KothaKey **never fakes speech recognition**. If `libtinyasr_jni.so` or `bn.tzf.gz` is not packaged in the current APK build (for example in an environment without Rust/NDK/Cargo), KothaKey honestly displays `TinyASR নেটিভ ইঞ্জিন (.so) বিল্ডে নেই` / `বাংলা মডেল পাওয়া যায়নি` instead of emitting mock transcripts.

---

## Features Implemented

### Phase 1: Project & Real IME Keyboard Shell
- Real `InputMethodService` (`KothaKeyImeService`) registered in `AndroidManifest.xml` with `res/xml/method.xml` subtypes (`bn_BD`, `en_BD` Banglish, `en_US`).
- Compose-hosted tactile keyboard UI (`KothaKeyKeyboardView`) with:
  - **Bangla** layout (primary vowels/matras + consonants, shifted conjuncts/digits)
  - **English** QWERTY layout
  - **Banglish** layout with quick Bangla helper row and deterministic Banglish→Bangla suggestions
  - **Numbers & Symbols** layout (Bangla `০–৯` and English `0–9` + `৳`)
  - Spacebar with active language pill, Shift, Backspace (press-and-hold repeat), Enter (Send/Search/Done/Next/Newline), Language switch, and large prominent Mic button
  - Suggestion strip above keyboard
  - Light, Dark (AMOLED-friendly for Nothing Phone 3a), and System themes
- Real `InputConnection` handling (`commitText`, `deleteSurroundingText`, `performEditorAction`).
- Safe **password field handling**: disables voice dictation and hides suggestions automatically when focused on a password field.

### Phase 2: TinyASR Integration & Audio Capture
- Real `AudioRecord` capture at **16000 Hz, mono, PCM 16-bit**, converted to `FloatArray` in `[-1f, 1f]`.
- Local on-device energy VAD (`LocalVadDetector`) for live waveform meters and empty-speech guard (TinyASR runs Silero VAD internally when built natively).
- Tap mic to start/stop + press-and-hold support.
- Full C++ JNI bridge (`app/src/main/cpp/tinyasr_jni.cpp` + `CMakeLists.txt`) matching official `tinyasr.h`.
- Lazy model loading on first dictation and idle memory unloading (`onTrimMemory` + manual button).
- Zero-permission offline model import via Android Storage Access Framework (`OpenDocument`).
- Short Bangla error states for permission denied, model missing, model corrupt, empty speech, recognition failure, mic busy, and low memory.
- In-app Dictation Test screen showing recording duration, final transcript, recognition time, model load time, and approximate RAM usage.

### Phase 3: Local Rule-Based Bangla Text Intelligence
No LLM is included. All post-processing is deterministic Kotlin rules:
- **Punctuation commands**: `কমা` → `,`, `দাঁড়ি` → `।`, `প্রশ্নবোধক চিহ্ন` → `?`, `বিস্ময় চিহ্ন` → `!`, `নতুন লাইন` → `\n`, `নতুন অনুচ্ছেদ` → `\n\n`.
- **Editing commands**: `শেষ শব্দটা মুছো`, `শেষ লাইনটা মুছো`, `সব মুছে ফেলো` (asks confirmation; never wipes whole app field blindly).
- **Number formatting**: Keep Bangla words / Convert to Bangla digits (`০-৯`) / Convert to English digits (`0-9`).
- **Mixed Bangla-English handling**: Keep English (`Facebook`, `WhatsApp`, `meeting`, `office`, `online`, `class`, `mobile`, `internet`) or transliterate to Bangla spelling.
- **Personal Dictionary (Room SQLite)**: Add, edit, delete, search custom words and Banglish shortcuts; pre-seeded with `রাতুল`, `জামগড়া`, `আশুলিয়া`, `সাভার`.

### Phase 4: Settings & Polish
- Persisted locally via **DataStore Preferences**:
  - Default language (Bangla / Banglish / English)
  - Theme (System / Light / Dark)
  - Keyboard height (Small / Medium / Large)
  - Accessibility / Large-text mode (bigger keys & prominent mic button)
  - Key vibration on/off
  - Key sound on/off
  - Auto-space after dictation on/off
  - Auto-punctuation on/off
  - Number format mode
  - English-word handling mode
- Custom vector adaptive launcher icon and geometric vector hero illustration.
- Bangla-first UI with concise English subtitles.

---

## How to Enable KothaKey on Your Phone
1. Install the APK on Android 10+ (tested target: Nothing Phone 3a).
2. Open **KothaKey** → tap **সেটিংস খুলুন** under **কিবোর্ড চালু করুন** and enable **KothaKey বাংলা**.
3. Return to KothaKey → tap **কিবোর্ড বেছে নিন** and select **KothaKey বাংলা**.
4. Grant **Microphone permission** when prompted (used strictly offline).
5. Open WhatsApp, Messenger, browser, or the in-app **পরীক্ষা** screen and start typing or dictating.

---

## How to Build Locally

### Standard JVM / UI Build (without native Rust/NDK)
```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug
```
This compiles the complete app and IME shell cleanly, **without** `libtinyasr_jni.so` or `bn.tzf.gz`. Voice dictation honestly reports the missing native engine/model until built with `-PwithTinyAsrNative=true`.

### Full Offline Voice Build (with Official TinyASR Native + Bengali Model)
Requires: JDK 21, Android NDK (`27.2.12479018`), CMake (`3.22.1`), Rust toolchain (`rustup` + `cargo`), and `curl`.

```bash
export ANDROID_NDK_HOME=/path/to/Android/Sdk/ndk/27.2.12479018
chmod +x native/build_tinyasr_android.sh
./native/build_tinyasr_android.sh
./gradlew :app:assembleDebug -PwithTinyAsrNative=true
```

---

## How GitHub Actions Builds the APK
The workflow at `.github/workflows/build-debug-apk.yml`:
1. Installs JDK 21, Android SDK/NDK/CMake, and Rust targets (`aarch64-linux-android`, `x86_64-linux-android`). Optional legacy 32-bit ARM (`armv7-linux-androideabi`) builds with `INCLUDE_ARMV7=1` and `-C target-feature=+neon`.
2. Caches Cargo and Gradle dependencies.
3. Runs `native/build_tinyasr_android.sh` to clone `dkaraush/tinyasr`, compile `libtinyasr.a` (`--features c-api`), and download `models/bn.tzf.gz` + `silero_vad.onnx`.
4. **Fails clearly** if `tinyasr.h`, `libtinyasr.a`, or `bn.tzf.gz` is missing or truncated.
5. Runs unit tests (`:app:testDebugUnitTest`).
6. Builds the debug APK with `-PwithTinyAsrNative=true`.
7. Verifies via `aapt2 dump permissions` that **`android.permission.INTERNET` is absent**.
8. Uploads `kothakey-debug-apk` as a downloadable artifact.

---

## Known Limitations
- Pre-built `libtinyasr_jni.so` and the 34.17 MiB `bn.tzf.gz` binary are **not committed** to the repository or bundled in environments lacking Rust/NDK. Use the GitHub Actions workflow (or `native/build_tinyasr_android.sh`) to generate the complete offline voice APK.
- Exact `include/tinyasr.h` C API signatures can evolve upstream on `main`; pin `TINYASR_REF` to a tested commit SHA in CI if upstream changes ABI.
- Banglish suggestions use a deterministic local lexicon rather than a neural transliteration model.
- "সব মুছে ফেলো" safely asks confirmation and only clears the latest dictated span inside the keyboard (never wipes an entire app text field blindly).

---

## Privacy Statement
KothaKey processes all keyboard input, dictionary records, preferences, and microphone audio locally on your device. The merged APK manifest explicitly removes `android.permission.INTERNET`. No audio, transcripts, keystrokes, or personal dictionary entries are ever uploaded anywhere.

---

## Manual Device Test Checklist
- [ ] Install APK
- [ ] Enable keyboard in Android Input Method Settings
- [ ] Select KothaKey as the active keyboard
- [ ] Type Bangla (primary + shifted conjuncts/vowels)
- [ ] Type English (QWERTY + symbols)
- [ ] Dictate Bangla in the in-app test screen
- [ ] Dictate Bangla in WhatsApp / Messenger / browser
- [ ] Turn on airplane mode and dictate again
- [ ] Test punctuation commands (`কমা`, `দাঁড়ি`, `প্রশ্নবোধক চিহ্ন`, `বিস্ময় চিহ্ন`, `নতুন লাইন`, `নতুন অনুচ্ছেদ`)
- [ ] Test personal dictionary (add, edit, delete, suggestion tap)
- [ ] Test password field behavior (voice & suggestions disabled)
- [ ] Test microphone permission denied error handling
- [ ] Test long dictation (15–30 seconds continuous)
- [ ] Test noisy environment (VAD silence/noise handling)

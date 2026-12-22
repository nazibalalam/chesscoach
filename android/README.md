# Chess Coach 2.0 — Android

Native Kotlin + Jetpack Compose Android app wrapping the shared C++17 `Chess Coach` core (`board.hpp`, `tactics.hpp`, `book.hpp`, `knowledge.hpp`, `coach.hpp`, `ask.hpp`, `quiz.hpp`, `lessons.hpp`, `puzzles.hpp`, `puzzles_data.hpp`, `progress.hpp`, `report.hpp`, `uci.hpp`, `session.hpp`) via CMake/NDK/JNI.

The Android project compiles directly against the repository root C++17 headers—no duplicated chess logic lives inside `/android`.

## Build Without a PC (GitHub Actions)

You can compile both `libstockfish.so` and a sideloadable APK entirely in the cloud using `.github/workflows/build-android.yml`:

1. Sync this repository to **GitHub**.
2. Open your repo on GitHub from your phone browser → **Actions** tab → **Build Android APK**.
3. Tap **Run workflow** (it also runs automatically when you push changes to `android/**` or `*.hpp`).
4. When it finishes, open the run, download the **`ChessCoach-debug-apk`** artifact (zip), unzip it on your phone, and tap `app-debug.apk` to install.

Note: On a public repo GitHub Actions is free. If it fails on the first try, copy the failing step's error log back here to fix it.

## Current Build Requirements (Local PC)

- **Android Studio** (Meerkat / 2024.3+ recommended)
- **JDK 17** (bundled with Android Studio)
- **Android SDK 36** (`compileSdk = 36`, `targetSdk = 36`, `minSdk = 29` / Android 10+)
- **Android NDK r28** (`28.0.12674087`) & **CMake 3.22.1+**
- **64-bit ARM (`arm64-v8a`) device** (or arm64 emulator) for running Stockfish

## 1. Build & Package Stockfish (`libstockfish.so`)

Stockfish is executed as a standalone child process from the app's `nativeLibraryDir`. This matches `android:extractNativeLibs="true"` and `packaging.jniLibs.useLegacyPackaging = true`.

Run the included build script on Linux, macOS, or WSL2:

```bash
chmod +x android/scripts/build_stockfish_arm64.sh
ANDROID_NDK_HOME="$ANDROID_HOME/ndk/28.0.12674087" \
  ./android/scripts/build_stockfish_arm64.sh
```

This compiles Stockfish `sf_17` with NDK clang (`armv8`), applies `-Wl,-z,max-page-size=16384` for 16 KB page-size compatibility, strips symbols, and places the binary at:

```
android/app/src/main/jniLibs/arm64-v8a/libstockfish.so
```

You can override `STOCKFISH_TAG`, `STOCKFISH_DIR`, or `ARCH` via environment variables. Note: NNUE weights are large; if APK size is a concern for sideloading, verify embedded vs. classic evaluation settings for your chosen Stockfish tag.

## 2. Open & Build in Android Studio

1. Open the `/android` directory in Android Studio.
2. Let Gradle sync (downloads AGP 8.9.1, Kotlin 2.1.0, Jetpack Compose BOM 2025.01.00, DataStore, Coroutines).
3. Connect an Android 10+ `arm64-v8a` phone with USB debugging enabled and press **Run**, or build a sideloadable APK:

```bash
cd android
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

For a release build later, configure a signing keystore in `android/app/build.gradle.kts` (never commit keystores or passwords) and run `./gradlew bundleRelease` for Play or `./gradlew assembleRelease` for sideloading.

## 3. Verify 16 KB ELF Page Alignment

Google Play requires native libraries targeting Android 15+/16+ to support 16 KB page sizes. After building your APK/AAB or native binaries, verify both `libchesscoach_jni.so` and `libstockfish.so`:

```bash
"$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-objdump" -p \
  android/app/src/main/jniLibs/arm64-v8a/libstockfish.so | grep LOAD
```

Confirm each `LOAD` segment reports `align 2**14` (16 KB) or `2**16` (64 KB).

## 4. Mobile Engine Defaults

To balance responsiveness, heat, and battery on phones, `SettingsStore` defaults to:

- Analysis depth: **12**
- Engine threads: **2**
- Hash table: **64 MB**
- Opponent move time: **450 ms**
- Opponent strength: **1400 Elo** (`UCI_LimitStrength`)

All values are adjustable from the in-app **Settings** sheet.

## 5. Google Play & GPLv3 Checklist (Future Release)

- Stockfish is licensed under **GPLv3**. If you distribute builds publicly (including on Google Play), you must provide license notices (`android/NOTICE_GPLv3.txt`) and comply with GPLv3 source-code availability requirements for Stockfish (and any modified components).
- Keep the in-app **Open-source licenses** dialog accessible from Settings.
- Test on an Android 15/16 emulator configured for **16 KB page size** before Play upload.
- Add adaptive launcher icon background/monochrome variants and store listing screenshots when preparing for Play.
- Verify backup rules / SAF PGN import & export on scoped storage across Android 10–16.

## Desktop Verification (No Android SDK Required)

From the repository root:

```bash
make test
```

Runs `test_rules`, `test_content`, `test_ask`, and `test_session` (plus `test_review` when desktop `stockfish` is installed on `PATH`).

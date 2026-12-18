<div align="center">

# TruchoiosPlay

**A music playing app that will pick songs for you.**

[![Platform](https://img.shields.io/badge/Platform-Android-3DDC84?style=flat-square&logo=android&logoColor=white)](https://developer.android.com)
[![Language](https://img.shields.io/badge/Core-C%2B%2B17-00599C?style=flat-square&logo=cplusplus&logoColor=white)](https://isocpp.org/)
[![UI](https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue?style=flat-square)](LICENSE)

</div>

---

## Overview

**TruchoiosPlay** is an open-source Android application designed with a separation between native performance and a modern reactive UI. Heavy computation, state management, and core algorithms run inside a portable C++ engine via the Android NDK, while Jetpack Compose handles rendering and user interaction.

The app automatically chooses songs to play. The more often you listen to a song, the less likely it is to be selected again soon. This helps prevent a playlist of hundreds of songs from repeatedly playing the same small group of tracks.

If you manually select a song, it plays immediately and becomes more likely to be selected in future. If you skip a song by pressing Next while it is playing, that song becomes less likely to be selected in upcoming plays.

When you open a playlist, a song starts automatically based on the preferences the app has learned over time.

When a playlist (an `.xspf` file) is created, the app also generates an `.xtp` file. XTP stands for **XML For TruchoiosPlay**. It adds a `likely` field for each song, indicating how likely that song is to be selected next.

## Key Features

- **Pure C++ Core Engine:** Platform-agnostic C++ logic decoupled from Android framework headers for performance, portability, and straightforward unit testing.
- **JNI Bridge:** A clean, type-safe translation layer connecting Kotlin state holders to compiled native `.so` libraries.
- **Jetpack Compose UI:** A reactive Material 3 interface that remains responsive by running intensive native operations away from the main thread.
- **Modular CMake Build:** Native compilation targeting `arm64-v8a`, `armeabi-v7a`, and `x86_64` architectures.

---

## Getting Started

### Prerequisites

Ensure the following tools are installed via **Android Studio → Settings → Languages & Frameworks → Android SDK → SDK Tools**:

| Tool | Minimum Version | Purpose |
| :--- | :--- | :--- |
| **Android SDK** | API 37.0 (Android 12L)+ | Minimum target runtime |
| **Android NDK** | `26.1.10909125`+ | C++ toolchain and native headers |
| **CMake** | `3.22.1`+ | Native build system generator |

### Build & Run

1. **Clone the repository:**

   ```bash
   git clone https://github.com/slightSmash/truchoiosplay.git
   cd truchoiosplay
   ```

2. **Open in Android Studio:**

   Launch Android Studio, select **Open**, and choose the cloned `truchoiosplay` root directory.

3. **Sync Gradle and native targets:**

   Click **File → Sync Project with Gradle Files** and wait for CMake to configure the native targets.

4. **Deploy to a device or emulator:**

   Select an emulator or a physical Android device with USB debugging enabled, then click **Run** (`Shift + F10`).

   Alternatively, build from the command line:

   ```bash
   ./gradlew assembleDebug
   ```

---

## Usage & Development Notes

### Adding New C++ Modules

1. Create your `.h` and `.cpp` files inside `app/src/main/cpp/core/`.
2. Register every new `.cpp` file inside `add_library(...)` in `app/src/main/cpp/CMakeLists.txt`.
3. Expose functions through `truchoiosplay.cpp` using `extern "C" JNIEXPORT`, and declare the matching `external fun` signatures in `NativeBridge.kt`.

### Transferring Test Files to the Emulator

To test file-processing features on a virtual device:

```bash
adb push path/to/sample_file.ext /sdcard/Download/
```

## Contributing

Contributions are welcome and appreciated!

1. Fork the repository.
2. Create a feature branch (`git checkout -b feature/your-feature`).
3. Commit your changes with clear, descriptive messages (`git commit -m "Add native parser module"`).
4. Push to your branch (`git push origin feature/your-feature`).
5. Open a Pull Request describing your changes and how they were tested.

---

## License

This project is licensed under the GNU General Public License v3.0. See the `LICENSE` file for details.

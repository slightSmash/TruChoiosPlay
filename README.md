# 

# <div  align="center">

# 

# &#x20; 

# 

# \# TruchoiosPlay

# 

# &#x20; 

# 

# \*\*A music playing app that will pick songs for you.\*\*

# 

# &#x20; 

# 

# \[!\[Platform](https://img.shields.io/badge/Platform-Android-3DDC84?style=flat-square\&logo=android\&logoColor=white)](https://developer.android.com)

# 

# \[!\[Language](https://img.shields.io/badge/Core-C%2B%2B17-00599C?style=flat-square\&logo=cplusplus\&logoColor=white)](https://isocpp.org/)

# 

# \[!\[UI](https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4?style=flat-square\&logo=jetpackcompose\&logoColor=white)](https://developer.android.com/jetpack/compose)

# 

# \[!\[License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue?style=flat-square)](LICENSE)

# 

# &#x20; 

# 

# </div>

# \---

# \## Overview

# 

# &#x20; 

# 

# \*\*TruchoiosPlay\*\* is an open-source Android application engineered with a strict separation between native performance and modern reactive UI. Heavy computation, state management, and core algorithms execute inside a portable C++ engine via the Android NDK, while Jetpack Compose handles responsive rendering and user interaction.

# 

# The main job of this app is automate playing music, randomly. The more you listen to a song, less likely it will be played coming times so you don't get stuck in same (around)15 songs out of 500 (or any other number of) songs in your playlist. I if you select any song manually to play, it plays and because you like that song, it is more likely that will be played the coming times. if you skip a song that is press next while a song is playing, it will be less likely played the upcoming times.

# 

# When you open a playlist, a song starts automatically depending upon the preference you made overtime.

# Making a playlist, (that is .xspf file) it also generates an .xtp file, xtp is a new file format that stands for XML For TruchoiosPlay. It contains and additional field called likely for each song. It shows how \_likely\_ a song is selected next.

# \## Key Features

# 

# &#x20; 

# 

# \-  \*\*Pure C++ Core Engine:\*\* Platform-agnostic C++ logic decoupled from Android framework headers for speed, portability, and straightforward unit testing.

# 

# \-  \*\*Zero-Overhead JNI Bridge:\*\* Clean, type-safe translation layer connecting Kotlin state holders directly to compiled native `.so` libraries.

# 

# \-  \*\*Declarative Jetpack Compose UI:\*\* Reactive Material 3 interface that stays responsive by offloading intensive native operations off the main thread.

# 

# \-  \*\*Modular CMake Build:\*\* Reproducible native compilation targeting `arm64-v8a`, `armeabi-v7a`, and `x86\_64` architectures.

# 

# &#x20; 

# 

# \---

# 

# &#x20; 

# 

# \## Getting Started

# 

# &#x20; 

# 

# \### Prerequisites

# 

# &#x20; 

# 

# Ensure the following tools are installed via \*\*Android Studio → Settings → Languages \& Frameworks → Android SDK → SDK Tools\*\*:

# 

# &#x20; 

# 

# | Tool | Minimum Version | Purpose |

# | :--- | :--- | :--- |

# | \*\*Android SDK\*\* | API 37.0 (Android 12L)+ | Minimum target runtime |

# | \*\*Android NDK\*\* | `26.1.10909125`+ | C++ toolchain and native headers |

# | \*\*CMake\*\* | `3.22.1`+ | Native build system generator |

# 

# &#x20; 

# 

# \### Build \& Run

# 

# &#x20; 

# 

# 1\.  \*\*Clone the repository:\*\*

# 

# ```bash

# 

# git clone https://github.com/slightSmash/truchoiosplay.git

# 

# cd truchoiosplay

# 

# ```

# 

# &#x20; 

# 

# 2\.  \*\*Open in Android Studio:\*\*

# 

# Launch Android Studio, select \*\*Open\*\*, and choose the cloned `truchoiosplay` root directory.

# 

# &#x20; 

# 

# 3\.  \*\*Sync Gradle \& Native Targets:\*\*

# 

# Click \*\*File → Sync Project with Gradle Files\*\* and wait for CMake to configure the native targets.

# 

# 4\.  \*\*Deploy to Device or Emulator:\*\*

# 

# Select an emulator or physical Android device (with USB Debugging enabled) and click \*\*Run\*\* (`Shift + F10`), or build via CLI:

# 

# ```bash

# 

# ./gradlew assembleDebug

# 

# ```

# \---

# 

# &#x20; 

# 

# \## Usage \& Development Notes

# 

# &#x20; 

# 

# \### Adding New C++ Modules

# 

# 1\. Create your `.h` and `.cpp` files inside `app/src/main/cpp/core/`.

# 

# 2\. Register every new `.cpp` file inside `add\_library(...)` in `app/src/main/cpp/CMakeLists.txt`.

# 

# 3\. Expose functions through `truchoiosplay.cpp` using `extern "C" JNIEXPORT` and declare matching `external fun` signatures in `NativeBridge.kt`.

# 

# &#x20; 

# 

# \### Transferring Test Files to the Emulator

# 

# To test file-processing features on a virtual device:

# 

# ```bash

# 

# adb  push  path/to/sample\_file.ext  /sdcard/Download/

# 

# ```

# \## Contributing

# 

# &#x20; 

# 

# Contributions are welcome and appreciated!

# 

# &#x20; 

# 

# 1\. Fork the repository.

# 

# 2\. Create a feature branch (`git checkout -b feature/your-feature`).

# 

# 3\. Commit your changes with clear, descriptive messages (`git commit -m "Add native parser module"`).

# 

# 4\. Push to your branch (`git push origin feature/your-feature`).

# 

# 5\. Open a Pull Request describing your changes and how they were tested.

# 

# &#x20; 

# 

# \---

# 

# &#x20; 

# 

# \## License

# 

# &#x20; 

# 

# Distributed under the \*\*GNU General Public License v3.0 (GPL-3.0)\*\*. See \[`LICENSE`](LICENSE) for the full license text.


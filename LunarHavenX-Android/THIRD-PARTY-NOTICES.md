# Third-party notices — Android game engine

## Amethyst-Android

- Upstream: https://github.com/AngelAuraMC/Amethyst-Android
- Pinned revision: `9423d6054115767b56de7ed0b83ed18fc1eba3c2`
- Declared repository license: GNU Lesser General Public License v3.0 (LGPL-3.0)
- Local source reference: `LunarHavenX-Android/vendor/amethyst-android` (Git submodule)

The pinned upstream repository contains additional submodules and bundled components. The top-level LGPL declaration must not be treated as the license for every file or dependency.

In particular, upstream `app_pojavlauncher/src/main/jni/jre_launcher.c` contains an Oracle copyright header and is marked GPL version 2 only with the Classpath Exception. That file has **not** been copied into LunarHavenX. Any future source or binary incorporation requires a file-by-file license review, corresponding notices, and compliance with the applicable source and relinking obligations.

The small `com.oracle.dalvik.VMLauncher` Java declaration in LunarHavenX documents the JNI method signature expected by the upstream native library; it does not contain the upstream native implementation.

Do not copy upstream signing keystores, credentials, release artifacts, or proprietary Minecraft assets into this repository or APK.

## SDL3 and SDL2 compatibility runtime (Amethyst SDL AAR)

- Upstream: https://github.com/AngelAuraMC/Amethyst-Android
- Pinned revision: `9423d6054115767b56de7ed0b83ed18fc1eba3c2`
- Artifact: `app_pojavlauncher/libs/SDL-release.aar`
- Git blob SHA: `4b83457a47727cf4747e7da105f8614291670838`
- Artifact size: 4,064,412 bytes
- License files included in the AAR: `assets/licenses/sdl3-zlib-license.txt` and `assets/licenses/sdl2-compat-zlib-license.txt`
- The AAR provides native SDL3 and SDL2-compat libraries for `arm64-v8a`, `armeabi-v7a`, `x86` and `x86_64`. Its `classes.jar` is empty and it contains no Prefab package.

The AAR is downloaded by `scripts/download-pinned-sdl-aar.sh` from the immutable upstream commit. The script checks the exact byte size, Git blob SHA and ZIP integrity before placing it in the ignored `app/libs` directory. The Android app consumes it as a local AAR dependency; its embedded license assets are packaged with the app. Do not replace it with an unpinned or manually modified binary.

# SDL3 Android Java glue

This directory contains the unmodified Android Java glue from the official SDL
3.4.12 source release, pinned to upstream commit
`f87239e71e42da91ca317a12eefb82cfbf3393eb`.

Upstream source: https://github.com/libsdl-org/SDL/tree/release-3.4.12/android-project/app/src/main/java/org/libsdl/app

The source files are placed in the app module so the readiness probe can verify
that the Java classes are packaged. SDLActivity is deliberately **not**
registered in AndroidManifest.xml and is not launched by the Compose launcher.
This change does not call SDL.setupJNI(), SDL.initialize(), SDL_Init(), or
start an SDL main thread.

SDL's Android port uses a Java Activity shim to connect Android lifecycle and
input to the SDL native library through JNI. The existing SDL AAR supplies
native libraries but did not include these Java classes. The LunarHavenX JNI
bridge owns an Android Surface reference, but that alone does not establish
SDL's Activity, Java context, EGL window, or event routing.

Before making SDLActivity the game entry point, the project still needs a
dedicated native SDL application entry point and a deliberate lifecycle
handoff. Keep launch readiness closed until that work is implemented and
verified on an Android device/emulator.

Upstream Android documentation:
https://github.com/libsdl-org/SDL/blob/release-3.4.12/docs/README-android.md

The `Sdl3AndroidGlueInstrumentedTest` verifies only that SDLActivity can be loaded by the packaged app class loader. It does not start SDL, create an EGL context, or validate rendering/input delivery.

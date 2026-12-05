#include <jni.h>
#include <dlfcn.h>
#include <android/native_window.h>
#include <android/native_window_jni.h>
#include <cstdint>
#include <mutex>

// SDL_GetVersion is part of SDL3's public C ABI. CMake links the pinned
// SDL3 shared library for the current Android ABI.
extern "C" int SDL_GetVersion(void);

#if defined(__aarch64__)
#define LHX_ABI "arm64-v8a"
#elif defined(__arm__)
#define LHX_ABI "armeabi-v7a"
#elif defined(__x86_64__)
#define LHX_ABI "x86_64"
#elif defined(__i386__)
#define LHX_ABI "x86"
#else
#define LHX_ABI "unknown"
#endif

namespace {
std::mutex g_surface_mutex;
ANativeWindow *g_surface = nullptr;
uint64_t g_surface_generation = 0;

bool has_symbol(void *handle, const char *name) {
    return handle != nullptr && dlsym(handle, name) != nullptr;
}
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_lunarhavenx_engine_NativeEngineBridge_nativeBridgeVersion(JNIEnv *env, jclass) {
    return env->NewStringUTF("LunarHavenX-JNI-bridge-0.3.0");
}

extern "C" JNIEXPORT jint JNICALL
Java_com_lunarhavenx_engine_NativeEngineBridge_nativeSdl3Version(JNIEnv *, jclass) {
    return static_cast<jint>(SDL_GetVersion());
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_lunarhavenx_engine_NativeEngineBridge_nativeProcessAbi(JNIEnv *env, jclass) {
    return env->NewStringUTF(LHX_ABI);
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_lunarhavenx_engine_NativeEngineBridge_nativeHasSdl3Runtime(JNIEnv *, jclass) {
    // Capability probe only: SDL is linked, but this does not call SDL_Init.
    void *handle = dlopen("libSDL3.so", RTLD_NOW | RTLD_LOCAL);
    if (handle == nullptr) return JNI_FALSE;
    const bool available = has_symbol(handle, "SDL_Init") &&
                           has_symbol(handle, "SDL_Quit");
    dlclose(handle);
    return available ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_lunarhavenx_engine_NativeEngineBridge_nativeHasSdl3EventApi(JNIEnv *, jclass) {
    // Symbol check only; it does not access or mutate SDL's event queue.
    void *handle = dlopen("libSDL3.so", RTLD_NOW | RTLD_LOCAL);
    if (handle == nullptr) return JNI_FALSE;
    const bool available = has_symbol(handle, "SDL_PushEvent") &&
                           has_symbol(handle, "SDL_PollEvent") &&
                           has_symbol(handle, "SDL_PumpEvents");
    dlclose(handle);
    return available ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_lunarhavenx_engine_NativeEngineBridge_nativeHasSdlMain(JNIEnv *, jclass) {
    // SDLActivity resolves SDL_main from the final library returned by getLibraries().
    // Probe our own shared object without starting SDL or invoking the entry point.
    void *handle = dlopen("liblunarhavenx_engine.so", RTLD_NOW | RTLD_LOCAL);
    if (handle == nullptr) return JNI_FALSE;
    const bool available = has_symbol(handle, "SDL_main");
    dlclose(handle);
    return available ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_lunarhavenx_engine_NativeEngineBridge_nativeHasJvmBootstrap(JNIEnv *, jclass) {
    // Verify that the pinned Amethyst native library and its dependencies
    // load and export the expected JNI entry point. This does not launch Minecraft.
    void *handle = dlopen("libpojavexec.so", RTLD_NOW | RTLD_LOCAL);
    if (handle == nullptr) return JNI_FALSE;
    void *entry = dlsym(handle, "Java_com_oracle_dalvik_VMLauncher_launchJVM");
    dlclose(handle);
    return entry != nullptr ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_lunarhavenx_engine_NativeEngineBridge_nativeAttachSurface(
        JNIEnv *env, jclass, jobject surface) {
    if (surface == nullptr) return JNI_FALSE;
    ANativeWindow *next = ANativeWindow_fromSurface(env, surface);
    if (next == nullptr) return JNI_FALSE;

    ANativeWindow *previous = nullptr;
    {
        std::lock_guard<std::mutex> lock(g_surface_mutex);
        previous = g_surface;
        g_surface = next;
        ++g_surface_generation;
    }
    if (previous != nullptr) ANativeWindow_release(previous);
    return JNI_TRUE;
}

extern "C" JNIEXPORT void JNICALL
Java_com_lunarhavenx_engine_NativeEngineBridge_nativeDetachSurface(JNIEnv *, jclass) {
    ANativeWindow *previous = nullptr;
    {
        std::lock_guard<std::mutex> lock(g_surface_mutex);
        previous = g_surface;
        g_surface = nullptr;
        if (previous != nullptr) ++g_surface_generation;
    }
    if (previous != nullptr) ANativeWindow_release(previous);
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_lunarhavenx_engine_NativeEngineBridge_nativeHasSurface(JNIEnv *, jclass) {
    std::lock_guard<std::mutex> lock(g_surface_mutex);
    return g_surface != nullptr ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jlong JNICALL
Java_com_lunarhavenx_engine_NativeEngineBridge_nativeSurfaceGeneration(JNIEnv *, jclass) {
    std::lock_guard<std::mutex> lock(g_surface_mutex);
    return static_cast<jlong>(g_surface_generation);
}

extern "C" JNIEXPORT jint JNICALL
Java_com_lunarhavenx_engine_NativeEngineBridge_nativeSurfaceWidth(JNIEnv *, jclass) {
    std::lock_guard<std::mutex> lock(g_surface_mutex);
    return g_surface != nullptr ? ANativeWindow_getWidth(g_surface) : 0;
}

extern "C" JNIEXPORT jint JNICALL
Java_com_lunarhavenx_engine_NativeEngineBridge_nativeSurfaceHeight(JNIEnv *, jclass) {
    std::lock_guard<std::mutex> lock(g_surface_mutex);
    return g_surface != nullptr ? ANativeWindow_getHeight(g_surface) : 0;
}

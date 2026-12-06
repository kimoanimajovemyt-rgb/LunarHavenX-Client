#include <jni.h>
#include <dlfcn.h>
#include <android/log.h>
#include <GLES2/gl2.h>
#include <atomic>
#include <android/native_window.h>
#include <android/native_window_jni.h>
#include <cstdint>
#include <mutex>

// SDL 3.4.12 public C ABI declarations for the pinned shared library.
struct SDL_Window;
using SDL_GLContext = void *;
extern "C" int SDL_GetVersion(void);
extern "C" bool SDL_Init(uint32_t flags);
extern "C" void SDL_Quit(void);
extern "C" const char *SDL_GetError(void);
extern "C" SDL_Window *SDL_CreateWindow(const char *title, int width, int height, uint64_t flags);
extern "C" void SDL_DestroyWindow(SDL_Window *window);
extern "C" SDL_GLContext SDL_GL_CreateContext(SDL_Window *window);
extern "C" bool SDL_GL_MakeCurrent(SDL_Window *window, SDL_GLContext context);
extern "C" bool SDL_GL_SetAttribute(int attr, int value);
extern "C" bool SDL_GL_DestroyContext(SDL_GLContext context);
extern "C" bool SDL_GL_SwapWindow(SDL_Window *window);
extern "C" bool SDL_GetWindowSizeInPixels(SDL_Window *window, int *width, int *height);
extern "C" void SDL_PumpEvents(void);
extern "C" bool SDL_HasEvent(uint32_t type);
extern "C" void SDL_Delay(uint32_t milliseconds);

namespace {
constexpr uint32_t kSdlInitVideo = 0x00000020u;
constexpr uint32_t kSdlEventQuit = 0x00000100u;
constexpr uint64_t kSdlWindowFullscreen = 0x0000000000000001ULL;
constexpr uint64_t kSdlWindowOpenGl = 0x0000000000000002ULL;
constexpr int kSdlGlContextMajorVersion = 17;
constexpr int kSdlGlContextMinorVersion = 18;
constexpr int kSdlGlContextProfileMask = 20;
constexpr int kSdlGlContextProfileEs = 4;
constexpr int kHostNotStarted = 0;
constexpr int kHostStarting = 1;
constexpr int kHostWindowReady = 2;
constexpr int kHostStopping = 3;
constexpr int kHostStopped = 4;
constexpr int kHostFailed = 5;
std::atomic<int> g_sdl_host_state{kHostNotStarted};
std::atomic<int> g_sdl_host_error{0};
void log_sdl_error(const char *operation) {
    const char *detail = SDL_GetError();
    __android_log_print(ANDROID_LOG_ERROR, "LunarHavenXSDL", "%s: %s", operation,
                        detail != nullptr ? detail : "unknown SDL error");
}
}

// SDLActivity calls this on its SDLThread after loading SDL3 and this library.
extern "C" __attribute__((visibility("default"))) int SDL_main(int, char **) {
    g_sdl_host_state.store(kHostStarting, std::memory_order_release);
    g_sdl_host_error.store(0, std::memory_order_release);
    bool initialized = false;
    SDL_Window *window = nullptr;
    SDL_GLContext gl_context = nullptr;
    int result = -1;
    if (!SDL_Init(kSdlInitVideo)) {
        g_sdl_host_error.store(1, std::memory_order_release);
        log_sdl_error("SDL_Init(SDL_INIT_VIDEO) failed");
        goto cleanup;
    }
    initialized = true;
    if (!SDL_GL_SetAttribute(kSdlGlContextProfileMask, kSdlGlContextProfileEs) ||
        !SDL_GL_SetAttribute(kSdlGlContextMajorVersion, 2) ||
        !SDL_GL_SetAttribute(kSdlGlContextMinorVersion, 0)) {
        g_sdl_host_error.store(3, std::memory_order_release);
        log_sdl_error("SDL OpenGL ES 2.0 attributes could not be configured");
        goto cleanup;
    }
    window = SDL_CreateWindow("LunarHavenX SDL3 Host", 0, 0,
                              kSdlWindowFullscreen | kSdlWindowOpenGl);
    if (window == nullptr) {
        g_sdl_host_error.store(2, std::memory_order_release);
        log_sdl_error("SDL_CreateWindow failed");
        goto cleanup;
    }
    gl_context = SDL_GL_CreateContext(window);
    if (gl_context == nullptr || !SDL_GL_MakeCurrent(window, gl_context)) {
        g_sdl_host_error.store(4, std::memory_order_release);
        log_sdl_error("SDL OpenGL ES context creation failed");
        goto cleanup;
    }
    g_sdl_host_state.store(kHostWindowReady, std::memory_order_release);
    result = 0;
    while (true) {
        SDL_PumpEvents();
        if (SDL_HasEvent(kSdlEventQuit)) break;
        int width = 0;
        int height = 0;
        if (SDL_GetWindowSizeInPixels(window, &width, &height) && width > 0 && height > 0) {
            glViewport(0, 0, width, height);
            glClearColor(0.025f, 0.045f, 0.12f, 1.0f);
            glClear(GL_COLOR_BUFFER_BIT);
            if (!SDL_GL_SwapWindow(window)) {
                SDL_Delay(16);
                continue;
            }
        }
        SDL_Delay(16);
    }
    g_sdl_host_state.store(kHostStopping, std::memory_order_release);
cleanup:
    if (gl_context != nullptr) SDL_GL_DestroyContext(gl_context);
    if (window != nullptr) SDL_DestroyWindow(window);
    if (initialized) SDL_Quit();
    g_sdl_host_state.store(g_sdl_host_error.load(std::memory_order_acquire) == 0 ? kHostStopped : kHostFailed,
                           std::memory_order_release);
    return result;
}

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

extern "C" JNIEXPORT jint JNICALL
Java_com_lunarhavenx_engine_NativeEngineBridge_nativeSdlHostState(JNIEnv *, jclass) {
    return g_sdl_host_state.load(std::memory_order_acquire);
}
extern "C" JNIEXPORT jint JNICALL
Java_com_lunarhavenx_engine_NativeEngineBridge_nativeSdlHostError(JNIEnv *, jclass) {
    return g_sdl_host_error.load(std::memory_order_acquire);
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

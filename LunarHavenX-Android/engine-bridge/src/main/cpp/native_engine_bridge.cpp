#include <jni.h>
#include <dlfcn.h>
#include <string>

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

extern "C" JNIEXPORT jstring JNICALL
Java_com_lunarhavenx_engine_NativeEngineBridge_nativeBridgeVersion(JNIEnv *env, jclass) {
    return env->NewStringUTF("LunarHavenX-JNI-bridge-0.1.0");
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_lunarhavenx_engine_NativeEngineBridge_nativeProcessAbi(JNIEnv *env, jclass) {
    return env->NewStringUTF(LHX_ABI);
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_lunarhavenx_engine_NativeEngineBridge_nativeHasJvmBootstrap(JNIEnv *, jclass) {
    // Verify that the pinned Amethyst native library and its dependencies
    // load and export the expected JNI entry point. This does not launch Minecraft.
    void *handle = dlopen("libpojavexec.so", RTLD_NOW | RTLD_LOCAL);
    if (handle == nullptr) {
        return JNI_FALSE;
    }
    void *entry = dlsym(handle, "Java_com_oracle_dalvik_VMLauncher_launchJVM");
    dlclose(handle);
    return entry != nullptr ? JNI_TRUE : JNI_FALSE;
}

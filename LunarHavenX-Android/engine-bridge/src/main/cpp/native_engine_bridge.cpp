#include <jni.h>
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
    // Fail closed until the audited Amethyst/Pojav JNI runtime is ported.
    return JNI_FALSE;
}

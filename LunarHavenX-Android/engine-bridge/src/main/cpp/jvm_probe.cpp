// LunarHavenX - sonda da JVM (marco A): carrega o Java 8 ARM64 DENTRO do app e le algumas propriedades.
// Codigo proprio (nao derivado do Amethyst/Pojav). Usa so a API de invocacao JNI padrao:
// dlopen(libjvm.so) -> JNI_CreateJavaVM -> System.getProperty. Cada passo e anotado em arquivo
// (com fflush) para que, se o processo morrer num sinal, o ultimo passo atingido fique registrado.
#include <jni.h>
#include <dlfcn.h>
#include <pthread.h>
#include <sys/stat.h>

#include <cstdio>
#include <cstdlib>
#include <string>
#include <vector>

// O jni.h do NDK nao define JNI_VERSION_1_8 (so ate 1_6); o valor e o mesmo do JDK.
constexpr jint kJniVersion18 = 0x00010008;

namespace {

struct Context {
    std::string javaHome;
    std::string tmpDir;
    std::string logPath;
    std::string report;
    bool ok = false;
};

void note(Context *ctx, const std::string &line) {
    ctx->report += line;
    ctx->report += "\n";
    if (!ctx->logPath.empty()) {
        FILE *f = std::fopen(ctx->logPath.c_str(), "a");
        if (f != nullptr) {
            std::fputs(line.c_str(), f);
            std::fputc('\n', f);
            std::fflush(f);
            std::fclose(f);
        }
    }
}

bool fileExists(const std::string &path) {
    struct stat st;
    return ::stat(path.c_str(), &st) == 0;
}

std::string dlErrorText() {
    const char *e = ::dlerror();
    return e != nullptr ? std::string(e) : std::string("(sem mensagem)");
}

std::string readProperty(JNIEnv *env, jclass system, jmethodID getProperty, const char *key) {
    jstring jkey = env->NewStringUTF(key);
    if (jkey == nullptr) {
        return "(erro)";
    }
    jstring value = static_cast<jstring>(env->CallStaticObjectMethod(system, getProperty, jkey));
    env->DeleteLocalRef(jkey);
    if (env->ExceptionCheck()) {
        env->ExceptionClear();
        return "(excecao)";
    }
    if (value == nullptr) {
        return "(nulo)";
    }
    const char *chars = env->GetStringUTFChars(value, nullptr);
    std::string out = chars != nullptr ? chars : "";
    if (chars != nullptr) {
        env->ReleaseStringUTFChars(value, chars);
    }
    env->DeleteLocalRef(value);
    return out;
}

void *runProbe(void *arg) {
    Context *ctx = static_cast<Context *>(arg);
    // Java 8 guarda as bibliotecas em lib/<arquitetura>/; Java 9+ em lib/. A primeira que tiver server/libjvm.so vale.
    std::string libDir = ctx->javaHome + "/lib/aarch64";
    const char *candidates[] = {"/lib/aarch64", "/lib/arm", "/lib/amd64", "/lib/i386", "/lib"};
    for (const char *candidate : candidates) {
        const std::string dir = ctx->javaHome + candidate;
        if (fileExists(dir + "/server/libjvm.so")) {
            libDir = dir;
            break;
        }
    }
    const std::string jvmPath = libDir + "/server/libjvm.so";

    note(ctx, "[1] java.home = " + ctx->javaHome);
    note(ctx, std::string("[1] libjvm.so existe: ") + (fileExists(jvmPath) ? "sim" : "NAO") + " (" + jvmPath + ")");
    if (!fileExists(jvmPath)) {
        return nullptr;
    }

    ::setenv("JAVA_HOME", ctx->javaHome.c_str(), 1);
    ::setenv("HOME", ctx->tmpDir.c_str(), 1);
    ::setenv("TMPDIR", ctx->tmpDir.c_str(), 1);

    // O linker do Android so le LD_LIBRARY_PATH na partida do processo; esta funcao interna o atualiza.
    const std::string ldPath = libDir + ":" + libDir + "/server:" + libDir + "/jli";
    void *libdl = ::dlopen("libdl.so", RTLD_NOW);
    using UpdateFn = void (*)(const char *);
    UpdateFn update = libdl != nullptr
        ? reinterpret_cast<UpdateFn>(::dlsym(libdl, "android_update_LD_LIBRARY_PATH"))
        : nullptr;
    if (update != nullptr) {
        update(ldPath.c_str());
        note(ctx, "[2] LD_LIBRARY_PATH atualizado pelo linker do Android");
    } else {
        note(ctx, "[2] android_update_LD_LIBRARY_PATH indisponivel; as dependencias serao pre-carregadas depois da libjvm");
    }

    void *jvm = ::dlopen(jvmPath.c_str(), RTLD_NOW | RTLD_GLOBAL);
    if (jvm == nullptr) {
        note(ctx, "[3] dlopen(libjvm.so) FALHOU: " + dlErrorText());
        return nullptr;
    }
    note(ctx, "[3] dlopen(libjvm.so) ok");
    if (update == nullptr) {
        // libjava e cia. dependem da libjvm por nome; com ela ja carregada o linker as resolve.
        const char *deps[] = {"libverify.so", "libjava.so", "libzip.so", "libnio.so", "libnet.so"};
        for (const char *dep : deps) {
            const std::string path = libDir + "/" + dep;
            if (!fileExists(path)) {
                continue;
            }
            void *h = ::dlopen(path.c_str(), RTLD_NOW | RTLD_GLOBAL);
            note(ctx, std::string("      ") + dep + (h != nullptr ? ": ok" : (": FALHOU - " + dlErrorText()).c_str()));
        }
    }

    using CreateFn = jint (*)(JavaVM **, void **, void *);
    CreateFn create = reinterpret_cast<CreateFn>(::dlsym(jvm, "JNI_CreateJavaVM"));
    if (create == nullptr) {
        note(ctx, "[4] JNI_CreateJavaVM nao encontrado: " + dlErrorText());
        return nullptr;
    }
    note(ctx, "[4] JNI_CreateJavaVM encontrado");

    std::vector<std::string> opts = {
        "-Djava.class.path=.",
        "-Djava.io.tmpdir=" + ctx->tmpDir,
        "-Duser.home=" + ctx->tmpDir,
        "-Xms16m",
        "-Xmx192m",
        "-Xss1m",
        "-Xrs",
        "-Xshare:off",
        "-XX:+UseSerialGC",
        "-XX:-UsePerfData",
        "-XX:TieredStopAtLevel=1",
    };
    std::vector<JavaVMOption> options(opts.size());
    for (size_t i = 0; i < opts.size(); ++i) {
        options[i].optionString = const_cast<char *>(opts[i].c_str());
        options[i].extraInfo = nullptr;
    }
    JavaVMInitArgs args;
    args.version = kJniVersion18;
    args.nOptions = static_cast<jint>(options.size());
    args.options = options.data();
    args.ignoreUnrecognized = JNI_TRUE;

    note(ctx, "[5] criando a JVM...");
    JavaVM *vm = nullptr;
    JNIEnv *env = nullptr;
    const jint rc = create(&vm, reinterpret_cast<void **>(&env), &args);
    if (rc != JNI_OK || vm == nullptr || env == nullptr) {
        note(ctx, "[5] JNI_CreateJavaVM FALHOU, codigo " + std::to_string(rc));
        return nullptr;
    }
    note(ctx, "[5] JVM criada");

    jclass system = env->FindClass("java/lang/System");
    jmethodID getProperty = system != nullptr
        ? env->GetStaticMethodID(system, "getProperty", "(Ljava/lang/String;)Ljava/lang/String;")
        : nullptr;
    if (system == nullptr || getProperty == nullptr) {
        env->ExceptionClear();
        note(ctx, "[6] nao achei System.getProperty");
        vm->DetachCurrentThread();
        return nullptr;
    }
    const char *keys[] = {"java.version", "java.vm.name", "java.vm.version", "java.vendor",
                          "os.name", "os.arch", "java.home", "file.encoding"};
    for (const char *key : keys) {
        note(ctx, std::string("[6] ") + key + " = " + readProperty(env, system, getProperty, key));
    }

    jclass runtimeCls = env->FindClass("java/lang/Runtime");
    jmethodID getRuntime = runtimeCls != nullptr
        ? env->GetStaticMethodID(runtimeCls, "getRuntime", "()Ljava/lang/Runtime;")
        : nullptr;
    jmethodID maxMemory = runtimeCls != nullptr ? env->GetMethodID(runtimeCls, "maxMemory", "()J") : nullptr;
    if (getRuntime != nullptr && maxMemory != nullptr) {
        jobject rt = env->CallStaticObjectMethod(runtimeCls, getRuntime);
        if (rt != nullptr && !env->ExceptionCheck()) {
            const jlong max = env->CallLongMethod(rt, maxMemory);
            note(ctx, "[6] Runtime.maxMemory = " + std::to_string(static_cast<long long>(max / (1024 * 1024))) + " MB");
        }
    }
    env->ExceptionClear();

    ctx->ok = true;
    note(ctx, "[7] JAVA FUNCIONA DENTRO DO APP (a JVM fica ativa ate fechar o app; reabra o app para repetir)");
    vm->DetachCurrentThread();
    return nullptr;
}

}  // namespace

extern "C" JNIEXPORT jstring JNICALL
Java_com_lunarhavenx_engine_JvmProbe_nativeProbe(JNIEnv *env, jclass, jstring javaHome, jstring tmpDir, jstring logPath) {
    auto text = [env](jstring s) {
        std::string out;
        if (s != nullptr) {
            const char *chars = env->GetStringUTFChars(s, nullptr);
            if (chars != nullptr) {
                out = chars;
                env->ReleaseStringUTFChars(s, chars);
            }
        }
        return out;
    };
    Context ctx;
    ctx.javaHome = text(javaHome);
    ctx.tmpDir = text(tmpDir);
    ctx.logPath = text(logPath);
    note(&ctx, "--- sonda da JVM iniciada ---");

    // A JVM e criada numa thread nova (pthread) com pilha grande, como o launcher do JDK faz.
    pthread_attr_t attr;
    pthread_attr_init(&attr);
    pthread_attr_setstacksize(&attr, 8 * 1024 * 1024);
    pthread_t thread;
    if (pthread_create(&thread, &attr, runProbe, &ctx) != 0) {
        note(&ctx, "nao foi possivel criar a thread da JVM");
    } else {
        pthread_join(thread, nullptr);
    }
    pthread_attr_destroy(&attr);
    note(&ctx, ctx.ok ? "--- resultado: OK ---" : "--- resultado: FALHOU ---");
    return env->NewStringUTF(ctx.report.c_str());
}

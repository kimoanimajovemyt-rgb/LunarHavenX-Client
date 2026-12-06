#define SDL_MAIN_HANDLED
#include <SDL3/SDL.h>
#include <SDL3/SDL_opengl.h>

#include <cstdio>
#include <cstring>

namespace {
enum class HostState {
    NotStarted = 0,
    Starting = 1,
    WindowReady = 2,
    Stopping = 3,
    Stopped = 4,
    Failed = 5
};

HostState g_state = HostState::NotStarted;

bool transition(HostState expected, HostState next) {
    if (g_state != expected) return false;
    g_state = next;
    return true;
}

int fail(const char *operation) {
    std::fprintf(stderr, "[LunarHavenX SDL] %s: %s\n", operation, SDL_GetError());
    g_state = HostState::Failed;
    return 1;
}

int runLifecycleSelfTest() {
    if (!transition(HostState::NotStarted, HostState::Starting)) return 10;
    if (!SDL_Init(SDL_INIT_EVENTS)) return fail("SDL_Init(SDL_INIT_EVENTS)");
    if (!transition(HostState::Starting, HostState::WindowReady)) {
        SDL_Quit();
        return 11;
    }
    if (!transition(HostState::WindowReady, HostState::Stopping)) {
        SDL_Quit();
        return 12;
    }
    SDL_Quit();
    if (!transition(HostState::Stopping, HostState::Stopped)) return 13;
    std::printf("LunarHavenX SDL3 lifecycle OK; SDL %u; state=%d\n",
                SDL_GetVersion(), static_cast<int>(g_state));
    return 0;
}
}

int main(int argc, char **argv) {
    SDL_SetMainReady();
    if (argc > 1 && std::strcmp(argv[1], "--self-test") == 0) {
        return runLifecycleSelfTest();
    }

    if (!transition(HostState::NotStarted, HostState::Starting)) return 2;
    if (!SDL_Init(SDL_INIT_VIDEO)) return fail("SDL_Init(SDL_INIT_VIDEO)");

    SDL_GL_SetAttribute(SDL_GL_CONTEXT_MAJOR_VERSION, 2);
    SDL_GL_SetAttribute(SDL_GL_CONTEXT_MINOR_VERSION, 1);
    SDL_GL_SetAttribute(SDL_GL_DOUBLEBUFFER, 1);

    SDL_Window *window = SDL_CreateWindow(
        "LunarHavenX Client - SDL3 Host",
        1280,
        720,
        SDL_WINDOW_OPENGL | SDL_WINDOW_FULLSCREEN
    );
    if (window == nullptr) {
        const int result = fail("SDL_CreateWindow");
        SDL_Quit();
        return result;
    }

    SDL_GLContext context = SDL_GL_CreateContext(window);
    if (context == nullptr || !SDL_GL_MakeCurrent(window, context)) {
        const int result = fail("SDL_GL_CreateContext/SDL_GL_MakeCurrent");
        if (context != nullptr) SDL_GL_DestroyContext(context);
        SDL_DestroyWindow(window);
        SDL_Quit();
        return result;
    }

    SDL_GL_SetSwapInterval(1);
    if (!transition(HostState::Starting, HostState::WindowReady)) {
        SDL_GL_DestroyContext(context);
        SDL_DestroyWindow(window);
        SDL_Quit();
        return 3;
    }

    bool running = true;
    while (running) {
        SDL_Event event;
        while (SDL_PollEvent(&event)) {
            if (event.type == SDL_EVENT_QUIT ||
                (event.type == SDL_EVENT_KEY_DOWN && event.key.key == SDLK_ESCAPE)) {
                running = false;
            }
        }

        int width = 0;
        int height = 0;
        SDL_GetWindowSizeInPixels(window, &width, &height);
        glViewport(0, 0, width, height);
        glClearColor(0.025f, 0.045f, 0.12f, 1.0f);
        glClear(GL_COLOR_BUFFER_BIT);
        SDL_GL_SwapWindow(window);
    }

    transition(HostState::WindowReady, HostState::Stopping);
    SDL_GL_DestroyContext(context);
    SDL_DestroyWindow(window);
    SDL_Quit();
    transition(HostState::Stopping, HostState::Stopped);
    std::printf("LunarHavenX SDL3 host encerrado. state=%d\n", static_cast<int>(g_state));
    return 0;
}

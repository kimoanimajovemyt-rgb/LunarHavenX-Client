cmake_minimum_required(VERSION 3.24)
project(LunarHavenXWindowsHost LANGUAGES C CXX)

include(FetchContent)
set(SDL_SHARED OFF CACHE BOOL "" FORCE)
set(SDL_STATIC ON CACHE BOOL "" FORCE)
set(SDL_TEST_LIBRARY OFF CACHE BOOL "" FORCE)
set(SDL_TESTS OFF CACHE BOOL "" FORCE)
set(SDL_EXAMPLES OFF CACHE BOOL "" FORCE)
set(SDL_INSTALL OFF CACHE BOOL "" FORCE)

FetchContent_Declare(
    SDL3
    GIT_REPOSITORY https://github.com/libsdl-org/SDL.git
    GIT_TAG f87239e71e42da91ca317a12eefb82cfbf3393eb
    GIT_SHALLOW FALSE
)
FetchContent_MakeAvailable(SDL3)

add_executable(LunarHavenX-SDLHost src/main.cpp)
target_compile_features(LunarHavenX-SDLHost PRIVATE cxx_std_17)
target_compile_definitions(LunarHavenX-SDLHost PRIVATE SDL_MAIN_HANDLED)
target_link_libraries(LunarHavenX-SDLHost PRIVATE SDL3::SDL3 opengl32)
if(MSVC)
    target_compile_options(LunarHavenX-SDLHost PRIVATE /W4 /WX)
endif()

enable_testing()
add_test(NAME LunarHavenX_SDLHost_Lifecycle COMMAND LunarHavenX-SDLHost --self-test)

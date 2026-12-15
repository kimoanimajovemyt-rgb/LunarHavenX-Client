cmake_minimum_required(VERSION 3.22.1)
project(lunarhavenx_engine LANGUAGES CXX)

set(SDL3_LIBRARY_PATH "${CMAKE_CURRENT_LIST_DIR}/../../../build/sdl-aar/jniLibs/${ANDROID_ABI}/libSDL3.so")
if(NOT EXISTS "${SDL3_LIBRARY_PATH}")
    message(FATAL_ERROR "SDL3 native library missing for ABI ${ANDROID_ABI}: ${SDL3_LIBRARY_PATH}. Run scripts/download-pinned-sdl-aar.sh first.")
endif()

add_library(SDL3 SHARED IMPORTED GLOBAL)
set_target_properties(SDL3 PROPERTIES
    IMPORTED_LOCATION "${SDL3_LIBRARY_PATH}"
)

add_library(lunarhavenx_engine SHARED native_engine_bridge.cpp)

find_library(log-lib log)
find_library(dl-lib dl)
find_library(android-lib android)
find_library(glesv2-lib GLESv2)

target_compile_features(lunarhavenx_engine PRIVATE cxx_std_17)
target_compile_options(lunarhavenx_engine PRIVATE -Wall -Wextra -Werror)
target_link_libraries(lunarhavenx_engine PRIVATE SDL3 ${log-lib} ${dl-lib} ${android-lib} ${glesv2-lib})

# Sonda da JVM (marco A): independente do SDL3, so precisa de dlopen/pthread.
add_library(lunarhavenx_jvm SHARED jvm_probe.cpp)
target_compile_features(lunarhavenx_jvm PRIVATE cxx_std_17)
target_compile_options(lunarhavenx_jvm PRIVATE -Wall -Wextra -Werror)
target_link_libraries(lunarhavenx_jvm PRIVATE ${dl-lib} ${log-lib})

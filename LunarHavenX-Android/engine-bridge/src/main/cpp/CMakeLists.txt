cmake_minimum_required(VERSION 3.22.1)
project(lunarhavenx_engine LANGUAGES CXX)

add_library(lunarhavenx_engine SHARED native_engine_bridge.cpp)

find_library(log-lib log)
find_library(dl-lib dl)
find_library(android-lib android)

target_compile_features(lunarhavenx_engine PRIVATE cxx_std_17)
target_compile_options(lunarhavenx_engine PRIVATE -Wall -Wextra -Werror)
target_link_libraries(lunarhavenx_engine PRIVATE ${log-lib} ${dl-lib} ${android-lib})

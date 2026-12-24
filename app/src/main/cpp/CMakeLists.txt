cmake_minimum_required(VERSION 3.22.1)
project(padlab_audio LANGUAGES C CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

# Prebuilt FluidSynth shared libraries from jniLibs
set(JNILIBS_DIR "${CMAKE_CURRENT_SOURCE_DIR}/../jniLibs/${ANDROID_ABI}")

add_library(fluidsynth SHARED IMPORTED)
set_target_properties(fluidsynth PROPERTIES
    IMPORTED_LOCATION "${JNILIBS_DIR}/libfluidsynth.so"
)

add_library(padlab_audio SHARED
    PadLabAudioEngine.cpp
    native_bridge.cpp
)

target_include_directories(padlab_audio PRIVATE
    "${CMAKE_CURRENT_SOURCE_DIR}"
    "${CMAKE_CURRENT_SOURCE_DIR}/fluidsynth/include"
)

target_link_libraries(padlab_audio
    fluidsynth
    aaudio
    android
    log
    m
)

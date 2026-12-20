cmake_minimum_required(VERSION 3.22.1)
project(nothing_player_audio LANGUAGES C CXX)

set(LAME_ROOT "${CMAKE_CURRENT_SOURCE_DIR}/vendor/lame")
if(NOT EXISTS "${LAME_ROOT}/COPYING")
    message(FATAL_ERROR "LAME source missing. Run scripts/download-lame.ps1")
endif()

set(LAME_SOURCES
    VbrTag.c bitstream.c encoder.c fft.c gain_analysis.c id3tag.c lame.c newmdct.c
    presets.c psymodel.c quantize.c quantize_pvt.c reservoir.c set_get.c tables.c
    takehiro.c util.c vbrquantize.c version.c mpglib_interface.c
)
list(TRANSFORM LAME_SOURCES PREPEND "${LAME_ROOT}/libmp3lame/")

add_library(mp3lame SHARED ${LAME_SOURCES})
target_include_directories(mp3lame PRIVATE
    "${CMAKE_CURRENT_SOURCE_DIR}/lame-config"
    "${LAME_ROOT}"
    "${LAME_ROOT}/include"
    "${LAME_ROOT}/libmp3lame"
)
target_compile_definitions(mp3lame PRIVATE HAVE_CONFIG_H)
target_compile_options(mp3lame PRIVATE -O3)
target_link_libraries(mp3lame PRIVATE m)

add_library(nothing_lame SHARED LameEncoderJni.cpp)
target_include_directories(nothing_lame PRIVATE "${LAME_ROOT}/include")
target_compile_features(nothing_lame PRIVATE cxx_std_17)
target_compile_options(nothing_lame PRIVATE -Wall -Wextra -Werror)
target_link_libraries(nothing_lame PRIVATE mp3lame log)

# Chromaprint is linked as its own LGPL library so it can be replaced independently.
set(BUILD_TESTS OFF CACHE BOOL "" FORCE)
set(BUILD_TOOLS OFF CACHE BOOL "" FORCE)
set(FFT_LIB kissfft CACHE STRING "" FORCE)
set(KISSFFT_ROOT "${CMAKE_CURRENT_SOURCE_DIR}/vendor/chromaprint/src/3rdparty/kissfft")
set(KISSFFT_SOURCE_DIR "${KISSFFT_ROOT}" CACHE PATH "" FORCE)
add_subdirectory(vendor/chromaprint)

add_library(nothing_fingerprint SHARED ChromaprintJni.cpp)
target_compile_features(nothing_fingerprint PRIVATE cxx_std_17)
target_include_directories(nothing_fingerprint PRIVATE "${CMAKE_CURRENT_SOURCE_DIR}/vendor/chromaprint/src")
target_link_libraries(nothing_fingerprint PRIVATE chromaprint log)

# EBU R 128 / ITU-R BS.1770 meter, vendored from libebur128 v1.2.6.
add_library(ebur128 STATIC vendor/libebur128/ebur128.c)
set_target_properties(ebur128 PROPERTIES POSITION_INDEPENDENT_CODE ON)
target_include_directories(ebur128 PRIVATE "${CMAKE_CURRENT_SOURCE_DIR}/vendor/libebur128/queue")
target_compile_options(ebur128 PRIVATE -O3)
target_link_libraries(ebur128 PRIVATE m)

add_library(nothing_loudness SHARED LoudnessMeterJni.cpp)
target_compile_features(nothing_loudness PRIVATE cxx_std_17)
target_compile_options(nothing_loudness PRIVATE -Wall -Wextra -Werror)
target_include_directories(nothing_loudness PRIVATE "${CMAKE_CURRENT_SOURCE_DIR}/vendor/libebur128")
target_link_libraries(nothing_loudness PRIVATE ebur128 log m)

# The Kotlin FFmpeg adapter resolves libswresample at runtime. Keeping this JNI
# bridge independent from FFmpeg headers makes the adapter fail closed when a
# device/package does not provide the native FFmpeg libraries.
add_library(nothing_ffmpeg SHARED FfmpegAudioEngineJni.cpp)
target_compile_features(nothing_ffmpeg PRIVATE cxx_std_17)
target_compile_options(nothing_ffmpeg PRIVATE -Wall -Wextra -Werror)
target_include_directories(nothing_ffmpeg PRIVATE "${CMAKE_CURRENT_SOURCE_DIR}/vendor/ffmpeg-headers")
target_link_libraries(nothing_ffmpeg PRIVATE log)

# FAUST-generated realtime DSP. NothingFaustDsp.h is generated from
# faust/NothingFaust.dsp with the official Faust compiler and kept as a
# reproducible source artifact for the Android build.
add_library(nothing_faust_dsp SHARED FaustDspJni.cpp)
target_include_directories(nothing_faust_dsp PRIVATE "${CMAKE_CURRENT_SOURCE_DIR}")
target_compile_features(nothing_faust_dsp PRIVATE cxx_std_17)
target_compile_options(nothing_faust_dsp PRIVATE -O3 -Wall -Wextra)
target_link_libraries(nothing_faust_dsp PRIVATE log m)

# Standalone realtime plugin graph used by SotF DSP engine. The Kotlin/Media3
# layer only transports PCM; the effect chain is owned by this native library.
add_library(nothing_sotf_dsp SHARED SotfDspJni.cpp)
target_compile_features(nothing_sotf_dsp PRIVATE cxx_std_17)
target_compile_options(nothing_sotf_dsp PRIVATE -O3 -Wall -Wextra -Werror)
target_link_libraries(nothing_sotf_dsp PRIVATE log m)

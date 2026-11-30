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

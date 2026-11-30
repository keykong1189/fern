cmake_minimum_required(VERSION 3.22.1)
project(vidlingo_whisper)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(WHISPER_LIB_DIR ${CMAKE_SOURCE_DIR}/whisper.cpp)

find_library(LOG_LIB log)
include(FetchContent)

set(GGML_USE_CPU ON CACHE BOOL "" FORCE)
set(GGML_NATIVE OFF CACHE BOOL "" FORCE)
FetchContent_Declare(ggml SOURCE_DIR ${WHISPER_LIB_DIR}/ggml)
FetchContent_MakeAvailable(ggml)

add_library(vidlingo_whisper SHARED
    asr_jni.cpp
    ${WHISPER_LIB_DIR}/src/whisper.cpp
    ${WHISPER_LIB_DIR}/src/aneforge/whisper-aneforge.cpp
)

target_compile_definitions(vidlingo_whisper PRIVATE GGML_USE_CPU WHISPER_VERSION="1.9.6")
target_include_directories(vidlingo_whisper PRIVATE
    ${WHISPER_LIB_DIR}
    ${WHISPER_LIB_DIR}/src
    ${WHISPER_LIB_DIR}/include
    ${WHISPER_LIB_DIR}/ggml/include
    ${WHISPER_LIB_DIR}/ggml/src
    ${WHISPER_LIB_DIR}/ggml/src/ggml-cpu
)
target_link_libraries(vidlingo_whisper ${LOG_LIB} android ggml)

# Whisper 是 CPU 瓶颈：debug 包也必须 -O3，否则本机识别会比 release 慢数倍。
target_compile_options(vidlingo_whisper PRIVATE -O3 -ffunction-sections -fdata-sections)
if (NOT CMAKE_BUILD_TYPE STREQUAL "Debug")
    target_compile_options(vidlingo_whisper PRIVATE -fvisibility=hidden)
    target_link_options(vidlingo_whisper PRIVATE -Wl,--gc-sections -Wl,--exclude-libs,ALL)
endif()

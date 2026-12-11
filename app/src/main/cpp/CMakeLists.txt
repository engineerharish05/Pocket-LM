cmake_minimum_required(VERSION 3.22.1)
project(pocketlm C CXX)

include(FetchContent)

# llama.cpp version used by the app. Bump this to get newer model support.
set(LLAMA_CPP_TAG "b6500" CACHE STRING "llama.cpp git tag")

# Build only the library, nothing else.
set(BUILD_SHARED_LIBS     OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_TESTS     OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_EXAMPLES  OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_SERVER    OFF CACHE BOOL "" FORCE)
set(LLAMA_BUILD_TOOLS     OFF CACHE BOOL "" FORCE)
set(LLAMA_CURL            OFF CACHE BOOL "" FORCE)
set(GGML_NATIVE           OFF CACHE BOOL "" FORCE)
set(GGML_OPENMP           OFF CACHE BOOL "" FORCE)
set(GGML_LLAMAFILE        OFF CACHE BOOL "" FORCE)

# Faster maths on phones from 2018 onwards (dot-product and fp16 instructions).
if(ANDROID_ABI STREQUAL "arm64-v8a")
    set(CMAKE_C_FLAGS   "${CMAKE_C_FLAGS} -march=armv8.2-a+dotprod+fp16")
    set(CMAKE_CXX_FLAGS "${CMAKE_CXX_FLAGS} -march=armv8.2-a+dotprod+fp16")
endif()

FetchContent_Declare(
    llama
    GIT_REPOSITORY https://github.com/ggml-org/llama.cpp.git
    GIT_TAG        ${LLAMA_CPP_TAG}
    GIT_SHALLOW    TRUE
)
FetchContent_MakeAvailable(llama)

# Vision support (llama.cpp's "mtmd"). Built from source here so we skip its command-line tool.
set(MTMD_DIR ${llama_SOURCE_DIR}/tools/mtmd)
add_library(mtmd STATIC
    ${MTMD_DIR}/mtmd.cpp
    ${MTMD_DIR}/mtmd-audio.cpp
    ${MTMD_DIR}/clip.cpp
    ${MTMD_DIR}/mtmd-helper.cpp)
target_include_directories(mtmd PUBLIC ${MTMD_DIR} PRIVATE ${llama_SOURCE_DIR} ${llama_SOURCE_DIR}/vendor)
target_link_libraries(mtmd PUBLIC ggml llama)
target_compile_features(mtmd PRIVATE cxx_std_17)
target_compile_options(mtmd PRIVATE -Wno-cast-qual)

add_library(pocketlm SHARED llama_jni.cpp)
target_link_libraries(pocketlm PRIVATE mtmd llama android log)

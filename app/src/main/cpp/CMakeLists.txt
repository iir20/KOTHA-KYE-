cmake_minimum_required(VERSION 3.22.1)
project("tinyasr_jni" LANGUAGES CXX)

set(TINYASR_DIR "${CMAKE_SOURCE_DIR}/../../../../native/tinyasr" CACHE PATH "Path to cloned dkaraush/tinyasr")
set(TINYASR_LIB "${CMAKE_SOURCE_DIR}/../jniLibs/${ANDROID_ABI}/libtinyasr.a")

if(NOT EXISTS "${TINYASR_DIR}/include/tinyasr.h")
    message(FATAL_ERROR
        "Missing official TinyASR header at ${TINYASR_DIR}/include/tinyasr.h. "
        "Run native/build_tinyasr_android.sh before building with -PwithTinyAsrNative=true.")
endif()

if(NOT EXISTS "${TINYASR_LIB}")
    message(FATAL_ERROR
        "Missing compiled TinyASR static library at ${TINYASR_LIB}. "
        "Run native/build_tinyasr_android.sh to cross-compile libtinyasr.a with cargo --features c-api.")
endif()

add_library(tinyasr_static STATIC IMPORTED)
set_target_properties(tinyasr_static PROPERTIES IMPORTED_LOCATION "${TINYASR_LIB}")

add_library(tinyasr_jni SHARED tinyasr_jni.cpp)

target_include_directories(tinyasr_jni PRIVATE "${TINYASR_DIR}/include")
target_compile_options(tinyasr_jni PRIVATE -O3 -Wall -Wextra)

find_library(log-lib log)
target_link_libraries(tinyasr_jni tinyasr_static ${log-lib} dl m)

cmake_minimum_required(VERSION 3.22.1)
project(chesscoach_native LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

# Explicit 16 KB ELF page-size alignment (default in NDK r28+; required for NDK r27 & Play API 35/36+)
set(CMAKE_SHARED_LINKER_FLAGS "${CMAKE_SHARED_LINKER_FLAGS} -Wl,-z,max-page-size=16384")

# Concrete standalone C++17 core static library (zero Android/JNI/JSON dependencies)
add_subdirectory(${CMAKE_CURRENT_SOURCE_DIR}/../../../../core ${CMAKE_CURRENT_BINARY_DIR}/chesscoach_core)

add_library(chesscoach_native SHARED
    native_bridge.cpp
)

target_include_directories(chesscoach_native PRIVATE
    ${CMAKE_CURRENT_SOURCE_DIR}
)

target_compile_options(chesscoach_native PRIVATE
    -O2
    -Wall
    -Wextra
    -Wno-unused-parameter
    -fexceptions
    -frtti
)

find_library(log-lib log)
target_link_libraries(chesscoach_native
    chesscoach_core
    ${log-lib}
    android
)

cmake_minimum_required(VERSION 3.22.1)
project(chesscoach_core LANGUAGES CXX)

add_library(chesscoach_core STATIC
    src/engine/engine_unit.cpp
    src/coaching/coaching_unit.cpp
    src/learning/learning_unit.cpp
    src/session/session_coaching.cpp
)

target_include_directories(chesscoach_core PUBLIC
    ${CMAKE_CURRENT_SOURCE_DIR}/include
)

target_compile_features(chesscoach_core PUBLIC cxx_std_17)

target_compile_options(chesscoach_core PRIVATE
    -O2
    -Wall
    -Wextra
    -Wno-unused-parameter
    -fexceptions
    -frtti
)

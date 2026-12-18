cmake_minimum_required(VERSION 3.22.1)

project("switchos_native" LANGUAGES CXX)

set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

add_library(
    switchos_native
    SHARED
    chip8_core.cpp
    core_registry.cpp
    rom_parser.cpp
    native_bridge.cpp
)

find_library(log-lib log)

target_link_libraries(
    switchos_native
    ${log-lib}
)

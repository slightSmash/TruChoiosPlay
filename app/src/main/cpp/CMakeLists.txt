cmake_minimum_required(VERSION 3.22.1)
project("truchoiosplay")

add_library(${CMAKE_PROJECT_NAME} SHARED
    truchoiosplay.cpp          # JNI bridge (generated for you)
    core/MusicApp.cpp          # YOUR algorithm / hooks
    core/XspfFile.cpp)         # playlist file helpers
    # >>> add every new .cpp file you create here <<<

target_include_directories(${CMAKE_PROJECT_NAME} PRIVATE core)
target_compile_features(${CMAKE_PROJECT_NAME} PRIVATE cxx_std_17)

find_library(log-lib log)
target_link_libraries(${CMAKE_PROJECT_NAME} android ${log-lib})

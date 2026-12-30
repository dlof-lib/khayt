cmake_minimum_required(VERSION 3.22.1)
project(khayt_image CXX)
set(CMAKE_CXX_STANDARD 17)
add_library(khayt_image SHARED blur.cpp)

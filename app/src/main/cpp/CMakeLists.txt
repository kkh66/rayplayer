cmake_minimum_required(VERSION 3.22.1)
project(rayplayer_tracking LANGUAGES CXX)
# tracking_filter.* comes from Hiiva/air-vr180-player (BSD-3), vqf/ from VQF (MIT); see assets/licenses.
add_library(rayplayer_tracking SHARED tracking_jni.cpp tracking_filter.cpp vqf/vqf.cpp)
target_compile_features(rayplayer_tracking PRIVATE cxx_std_17)
target_compile_options(rayplayer_tracking PRIVATE -Wall -Wextra)
# Android devices with 16 KB pages must be able to load this library.
target_link_options(rayplayer_tracking PRIVATE -Wl,-z,max-page-size=16384)

cmake_minimum_required(VERSION 3.10.2)

project(privatellm)

# Create a dummy library. We don't use it, but building it forces STL packaging.
add_library(
        dummy_lib
        SHARED
        dummy.cpp)
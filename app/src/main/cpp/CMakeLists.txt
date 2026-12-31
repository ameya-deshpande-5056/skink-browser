cmake_minimum_required(VERSION 3.22.1)
project("skink_remux" C)

find_package(ffmpeg REQUIRED CONFIG)

add_library(skink_remux SHARED skink_remux.c)
target_link_libraries(skink_remux
    ffmpeg::ffmpeg
    log
)

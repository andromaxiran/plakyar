# Keep OpenCV JNI bindings intact when R8 minification is enabled
-keep class org.opencv.** { *; }
-dontwarn org.opencv.**

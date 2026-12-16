# Keep JNI entry points and the callback interface C++ calls by name
-keepclasseswithmembernames class * {
    native <methods>;
}
-keep class com.slightsmash.truchoiosplay.NativeBridge { *; }
-keep interface com.slightsmash.truchoiosplay.HostCallbacks { *; }
-keepclassmembers class * implements com.slightsmash.truchoiosplay.HostCallbacks { *; }

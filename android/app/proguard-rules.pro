# Keep JNI native bridge entry points
-keepclasseswithmembernames class com.chesscoach.app.nativebridge.NativeBridge {
    native <methods>;
}
-keep class com.chesscoach.app.nativebridge.NativeBridge { *; }

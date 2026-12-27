# Keep JNI native bridge entry points and callback
-keepclasseswithmembernames class com.chesscoach.app.nativebridge.NativeBridge {
    native <methods>;
}
-keep class com.chesscoach.app.nativebridge.NativeBridge { *; }

# Keep DTOs and DataStore models
-keep class com.chesscoach.app.nativebridge.** { *; }
-keep class com.chesscoach.app.data.** { *; }

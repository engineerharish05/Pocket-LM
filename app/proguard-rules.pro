# The native library calls these by name through JNI. Do not rename them.
-keep class com.engineerharish.openpocket.engine.LlamaBridge { *; }
-keep interface com.engineerharish.openpocket.engine.LlamaBridge$TokenCallback { *; }
-keepclasseswithmembernames class * {
    native <methods>;
}

# The native library calls these by name through JNI. Do not rename them.
-keep class com.engineerharish.pocketlm.engine.LlamaBridge { *; }
-keep interface com.engineerharish.pocketlm.engine.LlamaBridge$TokenCallback { *; }
-keep interface com.engineerharish.pocketlm.engine.LlamaBridge$ProgressCallback { *; }
-keepclasseswithmembernames class * {
    native <methods>;
}

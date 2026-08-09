package net.deepmoat.nativesecrets

object Constants {

    const val CMAKE_VERSION = "3.22.1"
    const val NATIVE_LIBRARY_NAME = "nativesecrets"

    const val KOTLIN_FILENAME = "NativeSecrets"
    const val CPP_FILENAME = "secrets"
    const val JNI_BRIDGE_FILE = "jni_bridge.cpp"
    const val C_BRIDGE_HEADER = "c_bridge.h"
    const val C_BRIDGE_FILE = "c_bridge.cpp"
    const val CMAKE_FILE = "CMakeLists.txt"
    const val DEF_FILE = "$NATIVE_LIBRARY_NAME.def"

    const val CPP_NAMESPACE = "secrets"
    const val INTEROP_PACKAGE = "net.deepmoat.nativesecrets.interop"

    const val EXTENSION_NAME = "nativeSecrets"
    const val GENERATED_ROOT = "generated/nativeSecrets"

    const val KOTLIN_MULTIPLATFORM_PLUGIN_ID = "org.jetbrains.kotlin.multiplatform"
    const val ANDROID_APPLICATION_PLUGIN_ID = "com.android.application"
    const val ANDROID_LIBRARY_PLUGIN_ID = "com.android.library"
    const val ANDROID_KMP_LIBRARY_PLUGIN_ID = "com.android.kotlin.multiplatform.library"

}

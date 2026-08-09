package com.test.jni

actual object NativeSecrets {
    init {
        System.loadLibrary("nativesecrets")
    }

    private external fun nativeMY_SECRET(): String
    actual val MY_SECRET: String get() = nativeMY_SECRET()
}

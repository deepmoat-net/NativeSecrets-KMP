package com.test.native

import kotlinx.cinterop.toKString
import kotlinx.cinterop.ExperimentalForeignApi
import net.deepmoat.nativesecrets.interop.*

@OptIn(ExperimentalForeignApi::class)
actual object NativeSecrets {
    actual val MY_SECRET: String get() = get_MY_SECRET()?.toKString() ?: ""
}

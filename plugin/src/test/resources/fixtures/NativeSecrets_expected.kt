package com.test.xor

actual object NativeSecrets {
    actual val MY_SECRET: String get() {
        val data = byteArrayOf((0xc3).toByte(), (0xce).toByte(), (0xc7).toByte(), (0xc7).toByte(), (0xc4).toByte())
        return data.map { ((it.toInt() and 0xFF) xor 0xAB).toChar() }.joinToString("")
    }

}

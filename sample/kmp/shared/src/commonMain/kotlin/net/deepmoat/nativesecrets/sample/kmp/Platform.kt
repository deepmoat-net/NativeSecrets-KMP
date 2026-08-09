package net.deepmoat.nativesecrets.sample.kmp

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform
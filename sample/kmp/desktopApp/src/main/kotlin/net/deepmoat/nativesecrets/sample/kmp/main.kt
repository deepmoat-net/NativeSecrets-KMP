@file:Suppress("Filename")

package net.deepmoat.nativesecrets.sample.kmp

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application

fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "NativeSecretsKMPSampleApp",
    ) {
        App()
    }
}

package net.deepmoat.nativesecrets.tasks

import org.gradle.testfixtures.ProjectBuilder
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ParseNativeSecretsTaskTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `task generates correct native kotlin and c bridge code`() {
        val project = ProjectBuilder.builder().build()
        val task = project.tasks.register("parseNative", ParseNativeSecretsTask::class.java).get()

        val secretsFile = tempFolder.newFile("secrets.properties")
        secretsFile.writeText("MY_SECRET=hello")

        val outputDir = tempFolder.newFolder("out")
        val cppOutputDir = tempFolder.newFolder("cpp")

        task.secretsFile.set(secretsFile)
        task.packageName.set("com.test.native")
        task.xorKey.set(0xAA)
        task.outputDir.set(outputDir)
        task.cppOutputDir.set(cppOutputDir)

        task.parse()

        // Check Kotlin
        val expectedKtFile = File(outputDir, "com/test/native/NativeSecrets.kt")
        assertTrue(expectedKtFile.exists())
        val actualKt = expectedKtFile.readText().replace("\r\n", "\n")
        val expectedKt = javaClass.getResourceAsStream("/fixtures/NativeSecrets_native_expected.kt")
            ?.bufferedReader()?.readText()?.replace("\r\n", "\n")
        assertEquals(expectedKt, actualKt)

        // Check C Bridge Header
        val expectedHFile = File(cppOutputDir, "c_bridge.h")
        assertTrue(expectedHFile.exists())
        val actualH = expectedHFile.readText().replace("\r\n", "\n")
        val expectedH = javaClass.getResourceAsStream("/fixtures/c_bridge_expected.h")
            ?.bufferedReader()?.readText()?.replace("\r\n", "\n")
        assertEquals(expectedH, actualH)
    }
}

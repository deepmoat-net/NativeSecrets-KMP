package net.deepmoat.nativesecrets.tasks

import org.gradle.testfixtures.ProjectBuilder
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ParseJniSecretsTaskTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `task generates correct jni kotlin and cpp code`() {
        val project = ProjectBuilder.builder().build()
        val task = project.tasks.register("parseJni", ParseJniSecretsTask::class.java).get()

        val secretsFile = tempFolder.newFile("secrets.properties")
        secretsFile.writeText("MY_SECRET=hello")

        val outputDir = tempFolder.newFolder("out")
        val cppOutputDir = tempFolder.newFolder("cpp")

        task.secretsFile.set(secretsFile)
        task.packageName.set("com.test.jni")
        task.outputDir.set(outputDir)
        task.cppOutputDir.set(cppOutputDir)
        task.useActual.set(true)
        task.xorKey.set(0xAA)

        task.parse()

        // Check Kotlin
        val expectedKtFile = File(outputDir, "com/test/jni/NativeSecrets.kt")
        assertTrue(expectedKtFile.exists())
        val actualKt = expectedKtFile.readText().replace("\r\n", "\n")
        val expectedKt = javaClass.getResourceAsStream("/fixtures/NativeSecrets_jni_expected.kt")
            ?.bufferedReader()?.readText()?.replace("\r\n", "\n")
        assertEquals(expectedKt, actualKt)

        // Check JNI Bridge
        val expectedCppFile = File(cppOutputDir, "jni_bridge.cpp")
        assertTrue(expectedCppFile.exists())
        val actualCpp = expectedCppFile.readText().replace("\r\n", "\n")
        val expectedCpp = javaClass.getResourceAsStream("/fixtures/jni_bridge_expected.cpp")
            ?.bufferedReader()?.readText()?.replace("\r\n", "\n")
        assertEquals(expectedCpp, actualCpp)
    }
}

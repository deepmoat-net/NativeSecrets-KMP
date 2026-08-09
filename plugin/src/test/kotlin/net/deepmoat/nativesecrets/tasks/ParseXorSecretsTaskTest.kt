package net.deepmoat.nativesecrets.tasks

import org.gradle.testfixtures.ProjectBuilder
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ParseXorSecretsTaskTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `task generates correct xor kotlin code`() {
        val project = ProjectBuilder.builder().build()
        val task = project.tasks.register("parseXor", ParseXorSecretsTask::class.java).get()

        val secretsFile = tempFolder.newFile("secrets.properties")
        secretsFile.writeText("MY_SECRET=hello")

        val outputDir = tempFolder.newFolder("out")

        task.secretsFile.set(secretsFile)
        task.packageName.set("com.test.xor")
        task.xorKey.set(0xAB)
        task.outputDir.set(outputDir)

        task.parse()

        val expectedFile = File(outputDir, "com/test/xor/NativeSecrets.kt")
        assertTrue(expectedFile.exists())
        
        val actualContent = expectedFile.readText().replace("\r\n", "\n")
        val expectedContent = javaClass.getResourceAsStream("/fixtures/NativeSecrets_expected.kt")
            ?.bufferedReader()?.readText()?.replace("\r\n", "\n")
        
        assertNotNull(expectedContent, "Fixture not found")
        assertEquals(expectedContent, actualContent)
    }
}

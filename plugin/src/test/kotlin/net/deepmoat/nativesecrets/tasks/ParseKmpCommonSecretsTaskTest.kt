package net.deepmoat.nativesecrets.tasks

import org.gradle.testfixtures.ProjectBuilder
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ParseKmpCommonSecretsTaskTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `task generates correct common kotlin code`() {
        val project = ProjectBuilder.builder().build()
        val task = project.tasks.register("parseCommon", ParseKmpCommonSecretsTask::class.java).get()

        val secretsFile = tempFolder.newFile("secrets.properties")
        secretsFile.writeText("MY_SECRET=hello")

        val outputDir = tempFolder.newFolder("out")

        task.secretsFile.set(secretsFile)
        task.packageName.set("com.test.common")
        task.outputDir.set(outputDir)

        task.parse()

        val expectedFile = File(outputDir, "com/test/common/NativeSecrets.kt")
        assertTrue(expectedFile.exists())
        
        val actualContent = expectedFile.readText().replace("\r\n", "\n")
        val expectedContent = javaClass.getResourceAsStream("/fixtures/NativeSecrets_common_expected.kt")
            ?.bufferedReader()?.readText()?.replace("\r\n", "\n")
        
        assertNotNull(expectedContent, "Fixture not found")
        assertEquals(expectedContent, actualContent)
    }
}

package net.deepmoat.nativesecrets

import org.gradle.testfixtures.ProjectBuilder
import kotlin.test.Test
import kotlin.test.assertNotNull

class NativeSecretsPluginTest {
    @Test
    fun `plugin registers extension`() {
        val project = ProjectBuilder.builder().build()
        project.plugins.apply("net.deepmoat.nativesecrets")

        val extension = project.extensions.findByName("nativeSecrets")
        assertNotNull(extension)
    }

    @Test
    fun `plugin registers parseAndroidSecrets task when android plugin is applied`() {
        val project = ProjectBuilder.builder().build()
        project.plugins.apply("com.android.library")
        project.plugins.apply("net.deepmoat.nativesecrets")

        val task = project.tasks.findByName("parseAndroidSecrets")
        assertNotNull(task)
    }
}

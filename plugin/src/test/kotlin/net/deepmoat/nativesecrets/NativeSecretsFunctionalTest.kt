package net.deepmoat.nativesecrets

import org.gradle.testkit.runner.GradleRunner
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.io.File
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertTrue

class NativeSecretsFunctionalTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var projectDir: File
    private lateinit var buildFile: File
    private lateinit var settingsFile: File

    @BeforeTest
    fun setup() {
        projectDir = tempFolder.newFolder()
        buildFile = File(projectDir, "build.gradle.kts")
        settingsFile = File(projectDir, "settings.gradle.kts")
    }

    @Test
    fun `can run parseAndroidSecrets task`() {
        settingsFile.writeText("rootProject.name = \"test-project\"")
        buildFile.writeText("""
            plugins {
                id("com.android.library")
                id("net.deepmoat.nativesecrets")
            }
            
            android {
                namespace = "com.example.test"
                compileSdk = 34
            }

            nativeSecrets {
                secretsFile.set(file("secrets.properties"))
            }
        """.trimIndent())

        File(projectDir, "secrets.properties").writeText("TEST_KEY=test_value")

        val runner = GradleRunner.create()
        runner.forwardOutput()
        runner.withPluginClasspath()
        runner.withArguments("parseAndroidSecrets")
        runner.withProjectDir(projectDir)
        val result = runner.build()

        assertTrue(result.output.contains("BUILD SUCCESSFUL"))
        
        val generatedFile = File(projectDir, "build/generated/nativeSecrets/kotlin/android/com/example/test/NativeSecrets.kt")
        assertTrue(generatedFile.exists(), "Generated Kotlin file should exist at ${generatedFile.absolutePath}")
    }

    @Test
    fun `can run parseKmpXorSecretsJvmMain task`() {
        settingsFile.writeText("rootProject.name = \"test-kmp-project\"")
        buildFile.writeText("""
            plugins {
                kotlin("multiplatform") version "2.4.10"
                id("net.deepmoat.nativesecrets")
            }
            
            kotlin {
                jvm()
                sourceSets {
                    commonMain.dependencies {
                        // no-op
                    }
                }
            }

            nativeSecrets {
                secretsFile.set(file("secrets.properties"))
                packageName.set("com.example.xor")
            }
        """.trimIndent())

        File(projectDir, "secrets.properties").writeText("JVM_SECRET=secret_value")

        val runner = GradleRunner.create()
        runner.forwardOutput()
        runner.withPluginClasspath()
        runner.withArguments("parseKmpXorSecretsJvmMain")
        runner.withProjectDir(projectDir)
        val result = runner.build()

        assertTrue(result.output.contains("BUILD SUCCESSFUL"))

        val generatedFile = File(projectDir, "build/generated/nativeSecrets/kotlin/jvmMain/com/example/xor/NativeSecrets.kt")
        assertTrue(generatedFile.exists(), "Generated Kotlin file should exist")
        
        val content = generatedFile.readText()
        assertTrue(content.contains("actual object NativeSecrets"), "Generated file should contain 'actual object NativeSecrets'")
        assertTrue(content.contains("val JVM_SECRET: String"), "Generated file should contain 'val JVM_SECRET'")
    }
}

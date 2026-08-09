package net.deepmoat.nativesecrets.tasks

import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.work.DisableCachingByDefault
import java.util.Properties

@DisableCachingByDefault(because = "Parsing secrets is fast and depends on external file content")
abstract class BaseSecretsTask : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val secretsFile: RegularFileProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @get:Input
    abstract val packageName: Property<String>

    @get:Input
    abstract val xorKey: Property<Int>

    protected fun loadSecrets(): Map<String, String> {
        val file = secretsFile.get().asFile
        if (!file.exists()) throw IllegalArgumentException("Secrets file not found at ${file.absolutePath}")
        val properties = Properties()
        file.inputStream().use { properties.load(it) }
        return properties
            .filterKeys { it is String }
            .mapKeys { it.key.toString() }
            .mapValues { it.value.toString() }
    }
}

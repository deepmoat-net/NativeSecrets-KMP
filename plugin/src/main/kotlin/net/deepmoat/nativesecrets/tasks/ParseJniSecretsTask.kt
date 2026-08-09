package net.deepmoat.nativesecrets.tasks

import net.deepmoat.nativesecrets.CodeGenerator
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault

@DisableCachingByDefault(because = "Parsing secrets is fast and depends on external file content")
abstract class ParseJniSecretsTask : BaseSecretsTask() {
    @get:OutputDirectory
    abstract val cppOutputDir: DirectoryProperty

    @get:Input
    abstract val useActual: Property<Boolean>

    @TaskAction
    fun parse() {
        val secrets = loadSecrets()
        val pkg = packageName.get()
        val jniPackage = CodeGenerator.jniEscapedPackage(pkg)

        CodeGenerator.generateAndroidCpp(secrets, cppOutputDir.get().asFile, jniPackage, xorKey.get())
        CodeGenerator.generateAndroidKotlin(outputDir.get().asFile, pkg, secrets, useActual.get())
    }
}

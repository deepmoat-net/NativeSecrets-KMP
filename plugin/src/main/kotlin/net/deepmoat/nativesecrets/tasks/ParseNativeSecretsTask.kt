package net.deepmoat.nativesecrets.tasks

import net.deepmoat.nativesecrets.CodeGenerator
import net.deepmoat.nativesecrets.Constants.INTEROP_PACKAGE
import net.deepmoat.nativesecrets.Constants.KOTLIN_FILENAME
import net.deepmoat.nativesecrets.TemplateEngine
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault
import java.io.File

@DisableCachingByDefault(because = "Parsing secrets is fast and depends on external file content")
abstract class ParseNativeSecretsTask : BaseSecretsTask() {
    @get:OutputDirectory
    abstract val cppOutputDir: DirectoryProperty

    @TaskAction
    fun parse() {
        val secrets = loadSecrets()
        val pkg = packageName.get()
        val currentXorKey = xorKey.get()
        val cppDir = cppOutputDir.get().asFile

        CodeGenerator.generateHeaderFile(secrets, cppDir)
        CodeGenerator.generateCppFile(secrets, cppDir, currentXorKey)
        CodeGenerator.generateCBridgeFile(secrets, cppDir)
        CodeGenerator.generateCMake(cppDir, isMultiplatform = true)

        val dir = File(outputDir.get().asFile, pkg.replace(".", "/"))
        dir.mkdirs()
        val entries = TemplateEngine.renderEntries(
            "NativeSecrets.native.kt.entry.tmpl", "\n",
            secrets.keys.map { key -> mapOf("KEY" to key) },
        )
        val content = TemplateEngine.render(
            "NativeSecrets.native.kt.tmpl",
            mapOf(
                "PACKAGE" to pkg,
                "INTEROP_PACKAGE" to INTEROP_PACKAGE,
                "OBJECT_NAME" to KOTLIN_FILENAME,
                "ENTRIES" to entries,
            ),
        )
        File(dir, "$KOTLIN_FILENAME.kt").writeText(content)
    }
}

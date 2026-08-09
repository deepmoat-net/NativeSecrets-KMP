package net.deepmoat.nativesecrets.tasks

import net.deepmoat.nativesecrets.CodeGenerator
import net.deepmoat.nativesecrets.Constants.KOTLIN_FILENAME
import net.deepmoat.nativesecrets.TemplateEngine
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault
import java.io.File

@DisableCachingByDefault(because = "Parsing secrets is fast and depends on external file content")
abstract class ParseXorSecretsTask : BaseSecretsTask() {
    @TaskAction
    fun parse() {
        val secrets = loadSecrets()
        val pkg = packageName.get()
        val currentXorKey = xorKey.get()
        val dir = File(outputDir.get().asFile, pkg.replace(".", "/"))
        dir.mkdirs()

        val xorHex = "0x" + currentXorKey.toString(16).uppercase()
        val entries = TemplateEngine.renderEntries(
            "NativeSecrets.xor.kt.entry.tmpl", "\n\n",
            secrets.map { (key, value) ->
                mapOf(
                    "KEY" to key,
                    "XOR_BYTES_KT" to CodeGenerator.obfuscate(value, currentXorKey)
                        .joinToString(", ") { "(0x${it.toString(16)}).toByte()" },
                    "XOR_HEX" to xorHex,
                )
            },
        )
        val content = TemplateEngine.render(
            "NativeSecrets.xor.kt.tmpl",
            mapOf(
                "PACKAGE" to pkg,
                "OBJECT_NAME" to KOTLIN_FILENAME,
                "ENTRIES" to entries,
            ),
        )
        File(dir, "$KOTLIN_FILENAME.kt").writeText(content)
    }
}

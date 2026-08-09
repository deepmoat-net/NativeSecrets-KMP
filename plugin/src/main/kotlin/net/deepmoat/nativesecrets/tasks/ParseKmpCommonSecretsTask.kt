package net.deepmoat.nativesecrets.tasks

import net.deepmoat.nativesecrets.Constants.KOTLIN_FILENAME
import net.deepmoat.nativesecrets.TemplateEngine
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault
import java.io.File

@DisableCachingByDefault(because = "Parsing secrets is fast and depends on external file content")
abstract class ParseKmpCommonSecretsTask : BaseSecretsTask() {
    @TaskAction
    fun parse() {
        val secrets = loadSecrets()
        val pkg = packageName.get()
        val dir = File(outputDir.get().asFile, pkg.replace(".", "/"))
        dir.mkdirs()
        val entries = TemplateEngine.renderEntries(
            "NativeSecrets.common.kt.entry.tmpl", "\n",
            secrets.keys.map { key -> mapOf("KEY" to key) },
        )
        val content = TemplateEngine.render(
            "NativeSecrets.common.kt.tmpl",
            mapOf(
                "PACKAGE" to pkg,
                "OBJECT_NAME" to KOTLIN_FILENAME,
                "ENTRIES" to entries,
            ),
        )
        File(dir, "$KOTLIN_FILENAME.kt").writeText(content)
    }
}

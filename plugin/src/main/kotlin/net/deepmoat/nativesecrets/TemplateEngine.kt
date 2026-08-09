package net.deepmoat.nativesecrets

object TemplateEngine {

    fun render(templateName: String, values: Map<String, String>): String =
        substitute(load(templateName), values).trimEnd() + "\n"

    fun renderEntries(
        entryTemplateName: String,
        separator: String,
        entries: List<Map<String, String>>,
    ): String {
        val template = load(entryTemplateName).trimEnd()
        return entries.joinToString(separator) { substitute(template, it) }
    }

    private fun substitute(template: String, values: Map<String, String>): String =
        values.entries.fold(template) { text, (key, value) -> text.replace("@$key@", value) }

    private fun load(templateName: String): String =
        javaClass.getResourceAsStream("/templates/$templateName")
            ?.bufferedReader()
            ?.use { it.readText() }
            ?: throw IllegalStateException("NativeSecrets template not found: $templateName")
}

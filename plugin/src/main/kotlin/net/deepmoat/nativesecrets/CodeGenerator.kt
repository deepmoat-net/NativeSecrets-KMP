package net.deepmoat.nativesecrets

import net.deepmoat.nativesecrets.Constants.CMAKE_FILE
import net.deepmoat.nativesecrets.Constants.CMAKE_VERSION
import net.deepmoat.nativesecrets.Constants.CPP_FILENAME
import net.deepmoat.nativesecrets.Constants.CPP_NAMESPACE
import net.deepmoat.nativesecrets.Constants.C_BRIDGE_FILE
import net.deepmoat.nativesecrets.Constants.C_BRIDGE_HEADER
import net.deepmoat.nativesecrets.Constants.INTEROP_PACKAGE
import net.deepmoat.nativesecrets.Constants.JNI_BRIDGE_FILE
import net.deepmoat.nativesecrets.Constants.KOTLIN_FILENAME
import net.deepmoat.nativesecrets.Constants.NATIVE_LIBRARY_NAME
import java.io.File

object CodeGenerator {

    const val HEADER_FILE = CPP_FILENAME.plus(".h")
    const val CPP_FILE = CPP_FILENAME.plus(".cpp")

    fun obfuscate(value: String, xorKey: Int): List<Int> {
        return value.map { it.code xor xorKey }
    }

    fun jniEscape(segment: String): String = segment.replace("_", "_1")

    fun jniEscapedPackage(pkg: String): String =
        pkg.split(".").joinToString("_") { jniEscape(it) }

    private fun xorHex(xorKey: Int): String = "0x" + xorKey.toString(16).uppercase()

    fun generateAndroidCpp(secrets: Map<String, String>, outputDir: File, jniPackage: String, xorKey: Int) {
        generateHeaderFile(secrets, outputDir)
        generateCppFile(secrets, outputDir, xorKey)
        generateJniBridgeFile(secrets, outputDir, jniPackage)
        generateCMake(outputDir, isMultiplatform = false)
    }

    fun generateAndroidKotlin(outputDir: File, packageName: String, secrets: Map<String, String>, isActual: Boolean) {
        val packageDir = File(outputDir, packageName.replace(".", "/"))
        packageDir.mkdirs()
        val modifier = if (isActual) "actual " else ""
        val entries = TemplateEngine.renderEntries(
            "NativeSecrets.android.kt.entry.tmpl", "\n",
            secrets.keys.map { key -> mapOf("MODIFIER" to modifier, "KEY" to key) },
        )
        val content = TemplateEngine.render(
            "NativeSecrets.android.kt.tmpl",
            mapOf(
                "PACKAGE" to packageName,
                "CLASS_KEYWORD" to if (isActual) "actual object" else "object",
                "OBJECT_NAME" to KOTLIN_FILENAME,
                "LIBRARY_NAME" to NATIVE_LIBRARY_NAME,
                "ENTRIES" to entries,
            ),
        )
        File(packageDir, "$KOTLIN_FILENAME.kt").writeText(content)
    }

    fun generateHeaderFile(secrets: Map<String, String>, outputDir: File) {
        val entries = TemplateEngine.renderEntries(
            "secrets.h.entry.tmpl", "\n",
            secrets.keys.map { key -> mapOf("KEY" to key) },
        )
        val content = TemplateEngine.render(
            "secrets.h.tmpl",
            mapOf(
                "HEADER_GUARD" to CPP_FILENAME.uppercase() + "_H",
                "NAMESPACE" to CPP_NAMESPACE,
                "ENTRIES" to entries,
            ),
        )
        File(outputDir, HEADER_FILE).writeText(content)
    }

    fun generateCppFile(secrets: Map<String, String>, outputDir: File, xorKey: Int) {
        val entries = TemplateEngine.renderEntries(
            "secrets.cpp.entry.tmpl", "\n\n",
            secrets.map { (key, value) ->
                mapOf(
                    "KEY" to key,
                    "BYTES" to obfuscate(value, xorKey).joinToString(", ") { "0x${it.toString(16)}" },
                    "XOR_HEX" to xorHex(xorKey),
                )
            },
        )
        val content = TemplateEngine.render(
            "secrets.cpp.tmpl",
            mapOf(
                "HEADER_FILE" to HEADER_FILE,
                "NAMESPACE" to CPP_NAMESPACE,
                "ENTRIES" to entries,
            ),
        )
        File(outputDir, CPP_FILE).writeText(content)
    }

    fun generateJniBridgeFile(secrets: Map<String, String>, outputDir: File, jniPackage: String) {
        val entries = TemplateEngine.renderEntries(
            "jni_bridge.cpp.entry.tmpl", "\n\n",
            secrets.keys.map { key ->
                mapOf(
                    "JNI_PACKAGE" to jniPackage,
                    "OBJECT_NAME" to KOTLIN_FILENAME,
                    "JNI_KEY" to jniEscape(key),
                    "NAMESPACE" to CPP_NAMESPACE,
                    "KEY" to key,
                )
            },
        )
        val content = TemplateEngine.render(
            "jni_bridge.cpp.tmpl",
            mapOf(
                "HEADER_FILE" to HEADER_FILE,
                "ENTRIES" to entries,
            ),
        )
        File(outputDir, JNI_BRIDGE_FILE).writeText(content)
    }

    fun generateCBridgeFile(secrets: Map<String, String>, outputDir: File) {
        val headerEntries = TemplateEngine.renderEntries(
            "c_bridge.h.entry.tmpl", "\n",
            secrets.keys.map { key -> mapOf("KEY" to key) },
        )
        File(outputDir, C_BRIDGE_HEADER).writeText(
            TemplateEngine.render("c_bridge.h.tmpl", mapOf("ENTRIES" to headerEntries)),
        )

        val cppEntries = TemplateEngine.renderEntries(
            "c_bridge.cpp.entry.tmpl", "\n\n",
            secrets.keys.map { key -> mapOf("KEY" to key, "NAMESPACE" to CPP_NAMESPACE) },
        )
        File(outputDir, C_BRIDGE_FILE).writeText(
            TemplateEngine.render(
                "c_bridge.cpp.tmpl",
                mapOf(
                    "C_BRIDGE_HEADER" to C_BRIDGE_HEADER,
                    "HEADER_FILE" to HEADER_FILE,
                    "ENTRIES" to cppEntries,
                ),
            ),
        )
    }

    fun generateNativeDefFile(defFile: File, libraryDir: File) {
        defFile.writeText(
            TemplateEngine.render(
                "nativesecrets.def.tmpl",
                mapOf(
                    "C_BRIDGE_HEADER" to C_BRIDGE_HEADER,
                    "INTEROP_PACKAGE" to INTEROP_PACKAGE,
                    "LIBRARY_NAME" to NATIVE_LIBRARY_NAME,
                    "LIBRARY_DIR" to libraryDir.absolutePath,
                ),
            ),
        )
    }

    fun generateCMake(outputDir: File, isMultiplatform: Boolean) {
        val template = if (isMultiplatform) "CMakeLists.multiplatform.tmpl" else "CMakeLists.android.tmpl"
        val content = TemplateEngine.render(
            template,
            mapOf(
                "CMAKE_VERSION" to CMAKE_VERSION,
                "LIBRARY_NAME" to NATIVE_LIBRARY_NAME,
                "CPP_FILE" to CPP_FILE,
                "JNI_BRIDGE_FILE" to JNI_BRIDGE_FILE,
                "C_BRIDGE_FILE" to C_BRIDGE_FILE,
            ),
        )
        File(outputDir, CMAKE_FILE).writeText(content)
    }
}

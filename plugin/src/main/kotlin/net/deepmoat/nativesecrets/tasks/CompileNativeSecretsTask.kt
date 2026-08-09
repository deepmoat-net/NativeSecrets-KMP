package net.deepmoat.nativesecrets.tasks

import net.deepmoat.nativesecrets.CodeGenerator
import net.deepmoat.nativesecrets.Constants.C_BRIDGE_FILE
import net.deepmoat.nativesecrets.Constants.DEF_FILE
import net.deepmoat.nativesecrets.Constants.NATIVE_LIBRARY_NAME
import net.deepmoat.nativesecrets.CodeGenerator.CPP_FILE
import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.process.ExecOperations
import org.gradle.work.DisableCachingByDefault
import java.io.ByteArrayOutputStream
import java.io.File
import javax.inject.Inject

@DisableCachingByDefault(because = "Compilation involves external xcrun tools")
abstract class CompileNativeSecretsTask : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val cppSourceDir: DirectoryProperty

    @get:Input
    abstract val konanTargetName: Property<String>

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @get:Inject
    abstract val execOps: ExecOperations

    @TaskAction
    fun compile() {
        val appleTarget = AppleTarget.fromKonan(konanTargetName.get())
        val sources = cppSourceDir.get().asFile
        val out = outputDir.get().asFile.apply { mkdirs() }
        val sdkPath = xcrun(appleTarget.sdk, "--show-sdk-path").trim()

        val objectFiles = listOf(CPP_FILE, C_BRIDGE_FILE).map { fileName ->
            val source = File(sources, fileName)
            val objectFile = File(out, fileName.removeSuffix(".cpp") + ".o")
            execOps.exec {
                commandLine(
                    "xcrun", "--sdk", appleTarget.sdk, "clang++",
                    "-target", appleTarget.triple,
                    "-isysroot", sdkPath,
                    "-I", sources.absolutePath,
                    "-std=c++17", "-fPIC", "-O2",
                    "-c", source.absolutePath,
                    "-o", objectFile.absolutePath,
                )
            }
            objectFile
        }

        val library = File(out, "lib$NATIVE_LIBRARY_NAME.a")
        library.delete()
        execOps.exec {
            commandLine(
                listOf("xcrun", "--sdk", appleTarget.sdk, "ar", "rcs", library.absolutePath) +
                    objectFiles.map { it.absolutePath },
            )
        }

        CodeGenerator.generateNativeDefFile(File(out, DEF_FILE), out)
    }

    private fun xcrun(sdk: String, vararg args: String): String {
        val stdout = ByteArrayOutputStream()
        execOps.exec {
            commandLine(listOf("xcrun", "--sdk", sdk) + args)
            standardOutput = stdout
        }
        return stdout.toString()
    }

    private data class AppleTarget(val triple: String, val sdk: String) {
        companion object {
            fun fromKonan(konanTargetName: String): AppleTarget = when (konanTargetName) {
                "ios_arm64" -> AppleTarget("arm64-apple-ios13.0", "iphoneos")
                "ios_simulator_arm64" -> AppleTarget("arm64-apple-ios13.0-simulator", "iphonesimulator")
                "ios_x64" -> AppleTarget("x86_64-apple-ios13.0-simulator", "iphonesimulator")
                "macos_arm64" -> AppleTarget("arm64-apple-macos11.0", "macosx")
                "macos_x64" -> AppleTarget("x86_64-apple-macos11.0", "macosx")
                else -> throw IllegalArgumentException(
                    "NativeSecrets: unsupported native target '$konanTargetName' — only iOS and macOS Apple targets are compiled.",
                )
            }
        }
    }
}

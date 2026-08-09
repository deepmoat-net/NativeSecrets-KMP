package net.deepmoat.nativesecrets.tasks

import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.process.ExecOperations
import org.gradle.work.DisableCachingByDefault
import java.io.File
import javax.inject.Inject

@DisableCachingByDefault(because = "Compilation involves external SDK/NDK tools")
abstract class CompileAndroidNativeSecretsTask : DefaultTask() {
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val cppSourceDir: DirectoryProperty

    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val ndkDir: DirectoryProperty

    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sdkDir: DirectoryProperty

    @get:Input
    abstract val minSdk: Property<Int>

    @get:Input
    abstract val abis: ListProperty<String>

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @get:Inject
    abstract val execOps: ExecOperations

    @TaskAction
    fun compile() {
        val isWindows = System.getProperty("os.name").lowercase().contains("windows")
        val exe = if (isWindows) ".exe" else ""

        val cmakeBin = pickCmakeBin(sdkDir.get().asFile, isWindows)
        val cmake = File(cmakeBin, "cmake$exe")
        val ninja = File(cmakeBin, "ninja$exe")
        val toolchain = File(ndkDir.get().asFile, "build/cmake/android.toolchain.cmake")
        check(cmake.isFile) { "cmake not found at ${cmake.absolutePath}" }
        check(ninja.isFile) { "ninja not found at ${ninja.absolutePath}" }
        check(toolchain.isFile) { "android.toolchain.cmake not found at ${toolchain.absolutePath}" }

        val sources = cppSourceDir.get().asFile
        val out = outputDir.get().asFile
        val minSdkVal = minSdk.get()
        val requestedAbis = abis.get()

        out.mkdirs()
        out.listFiles { f -> f.isDirectory && f.name !in requestedAbis }?.forEach { it.deleteRecursively() }

        requestedAbis.forEach { abi ->
            val buildDir = File(temporaryDir, abi).apply { mkdirs() }
            val abiOut = File(out, abi).apply { mkdirs() }

            execOps.exec {
                workingDir = buildDir
                commandLine(
                    cmake.absolutePath,
                    "-G", "Ninja",
                    "-DCMAKE_MAKE_PROGRAM=${ninja.absolutePath}",
                    "-DCMAKE_TOOLCHAIN_FILE=${toolchain.absolutePath}",
                    "-DANDROID_ABI=$abi",
                    "-DANDROID_PLATFORM=android-$minSdkVal",
                    "-DCMAKE_LIBRARY_OUTPUT_DIRECTORY=${abiOut.absolutePath}",
                    "-DCMAKE_BUILD_TYPE=Release",
                    sources.absolutePath,
                )
            }
            execOps.exec {
                workingDir = buildDir
                commandLine(cmake.absolutePath, "--build", ".")
            }
        }
    }

    private fun pickCmakeBin(sdkRoot: File, isWindows: Boolean): File {
        val cmakeRoot = File(sdkRoot, "cmake")
        val versions = cmakeRoot.listFiles { f -> f.isDirectory }?.sortedByDescending { it.name }
            ?: error("no cmake install under ${cmakeRoot.absolutePath}")
        for (v in versions) {
            val bin = File(v, "bin")
            val exe = if (isWindows) "cmake.exe" else "cmake"
            if (File(bin, exe).isFile) return bin
        }
        error("no usable cmake bin under ${cmakeRoot.absolutePath}")
    }
}

package net.deepmoat.nativesecrets

import com.android.build.api.dsl.CommonExtension
import com.android.build.api.variant.AndroidComponentsExtension
import com.android.build.api.variant.KotlinMultiplatformAndroidComponentsExtension
import com.android.build.api.variant.impl.capitalizeFirstChar
import net.deepmoat.nativesecrets.tasks.BaseSecretsTask
import net.deepmoat.nativesecrets.tasks.CompileAndroidNativeSecretsTask
import net.deepmoat.nativesecrets.tasks.CompileNativeSecretsTask
import net.deepmoat.nativesecrets.tasks.ParseJniSecretsTask
import net.deepmoat.nativesecrets.tasks.ParseKmpCommonSecretsTask
import net.deepmoat.nativesecrets.tasks.ParseNativeSecretsTask
import net.deepmoat.nativesecrets.tasks.ParseXorSecretsTask
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.tasks.TaskProvider
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeTarget

@Suppress("unused")
class NativeSecretsPlugin : Plugin<Project> {
    override fun apply(project: Project) {
        val extension = project.extensions.create(Constants.EXTENSION_NAME, NativeSecretsExtension::class.java)
        val cppDir = project.objects.directoryProperty()
            .convention(project.layout.buildDirectory.dir("${Constants.GENERATED_ROOT}/cpp"))
        val kotlinDir = project.objects.directoryProperty()
            .convention(project.layout.buildDirectory.dir("${Constants.GENERATED_ROOT}/kotlin"))

        project.plugins.withId(Constants.KOTLIN_MULTIPLATFORM_PLUGIN_ID) {
            configureKmp(project, extension, cppDir, kotlinDir)
        }

        listOf(Constants.ANDROID_APPLICATION_PLUGIN_ID, Constants.ANDROID_LIBRARY_PLUGIN_ID).forEach { pluginId ->
            project.plugins.withId(pluginId) {
                if (project.plugins.hasPlugin(Constants.KOTLIN_MULTIPLATFORM_PLUGIN_ID)) return@withId
                configureAndroid(project, extension, cppDir, kotlinDir)
            }
        }
    }

    private fun configureKmp(
        project: Project,
        extension: NativeSecretsExtension,
        cppDir: DirectoryProperty,
        kotlinDir: DirectoryProperty,
    ) {
        val kmpExtension = project.extensions.getByType(KotlinMultiplatformExtension::class.java)

        val commonTask = project.registerParseTask<ParseKmpCommonSecretsTask>(
            "parseKmpCommonSecrets", extension,
        ) {
            outputDir.set(kotlinDir.dir("commonMain"))
        }

        val androidTask = project.registerParseTask<ParseJniSecretsTask>(
            "parseKmpAndroidSecrets", extension,
        ) {
            outputDir.set(kotlinDir.dir("androidMain"))
            cppOutputDir.set(cppDir.dir("android"))
            useActual.set(true)
        }

        val nativeTask = project.registerParseTask<ParseNativeSecretsTask>(
            "parseKmpNativeSecrets", extension,
        ) {
            outputDir.set(kotlinDir.dir("nativeMain"))
            cppOutputDir.set(cppDir.dir("native"))
        }

        fun xorTask(sourceSetName: String) = project.registerParseTask<ParseXorSecretsTask>(
            "parseKmpXorSecrets${sourceSetName.capitalizeFirstChar()}", extension,
        ) {
            outputDir.set(kotlinDir.dir(sourceSetName))
        }

        kmpExtension.sourceSets.configureEach {
            val sourceSetName = name
            val task = when (sourceSetName) {
                "commonMain" -> commonTask
                "androidMain" -> androidTask
                "nativeMain" -> nativeTask
                in JVM_LIKE_SOURCE_SETS -> xorTask(sourceSetName)
                else -> null
            } ?: return@configureEach

            kotlin.srcDir(task.flatMap { it.outputDir })
            project.tasks.matching { it.name == "compile${sourceSetName.capitalizeFirstChar()}Kotlin" }.configureEach {
                dependsOn(task)
            }
        }

        kmpExtension.targets.configureEach {
            if (this is KotlinNativeTarget) {
                val targetName = name
                val konanTargetName = konanTarget.name
                val compileTask = project.tasks.register(
                    "compileKmpNativeSecrets${targetName.capitalizeFirstChar()}",
                    CompileNativeSecretsTask::class.java,
                ) {
                    cppSourceDir.set(nativeTask.flatMap { it.cppOutputDir })
                    this.konanTargetName.set(konanTargetName)
                    outputDir.set(project.layout.buildDirectory.dir("${Constants.GENERATED_ROOT}/native/$targetName"))
                    dependsOn(nativeTask)
                }
                compilations.named("main").configure {
                    cinterops.create("nativesecrets") {
                        definitionFile.set(compileTask.flatMap { it.outputDir.file(Constants.DEF_FILE) })
                        includeDirs(nativeTask.flatMap { it.cppOutputDir })
                    }
                }
            }
        }

        project.plugins.withId(Constants.ANDROID_KMP_LIBRARY_PLUGIN_ID) {
            configureKmpAndroidJni(project, extension, androidTask)
        }
    }

    private fun configureKmpAndroidJni(
        project: Project,
        extension: NativeSecretsExtension,
        androidTask: TaskProvider<ParseJniSecretsTask>,
    ) {
        val components = project.extensions.findByType(KotlinMultiplatformAndroidComponentsExtension::class.java)
            ?: return

        val minSdkProperty = project.objects.property(Int::class.java).convention(DEFAULT_MIN_SDK)
        components.finalizeDsl { dsl ->
            extension.packageName.convention(dsl.namespace)
            dsl.minSdk?.let { minSdkProperty.set(it) }
        }

        val compileTask = project.tasks.register(
            "compileKmpAndroidNativeSecrets",
            CompileAndroidNativeSecretsTask::class.java,
        ) {
            cppSourceDir.set(androidTask.flatMap { it.cppOutputDir })
            ndkDir.set(components.sdkComponents.ndkDirectory)
            sdkDir.set(components.sdkComponents.sdkDirectory)
            minSdk.set(minSdkProperty)
            abis.set(DEFAULT_ANDROID_ABIS)
            outputDir.set(project.layout.buildDirectory.dir("${Constants.GENERATED_ROOT}/jniLibs"))
            dependsOn(androidTask)
        }

        components.onVariants { variant ->
            variant.sources.jniLibs?.addGeneratedSourceDirectory(
                compileTask,
                CompileAndroidNativeSecretsTask::outputDir,
            )
        }
    }

    private fun configureAndroid(
        project: Project,
        extension: NativeSecretsExtension,
        cppDir: DirectoryProperty,
        kotlinDir: DirectoryProperty,
    ) {
        val androidTask = project.registerParseTask<ParseJniSecretsTask>(
            "parseAndroidSecrets", extension,
        ) {
            outputDir.set(kotlinDir.dir("android"))
            cppOutputDir.set(cppDir)
            useActual.set(false)
        }

        @Suppress("UNCHECKED_CAST")
        val components = project.extensions.findByType(AndroidComponentsExtension::class.java)
            as? AndroidComponentsExtension<CommonExtension, *, *>? ?: return

        components.finalizeDsl { dsl ->
            extension.packageName.convention(dsl.namespace)
            if (dsl.externalNativeBuild.cmake.path == null) {
                dsl.externalNativeBuild.cmake.path =
                    cppDir.get().asFile.resolve(Constants.CMAKE_FILE)
            }
        }
        components.onVariants { variant ->
            variant.sources.java?.addGeneratedSourceDirectory(androidTask, ParseJniSecretsTask::outputDir)
        }

        project.tasks.matching { it.name.matchesCmakeTaskName() }.configureEach {
            dependsOn(androidTask)
        }
    }

    private inline fun <reified T : BaseSecretsTask> Project.registerParseTask(
        name: String,
        extension: NativeSecretsExtension,
        crossinline configure: T.() -> Unit,
    ): TaskProvider<T> = tasks.register(name, T::class.java) {
        secretsFile.set(extension.secretsFile)
        packageName.set(extension.packageName)
        xorKey.set(extension.xorKey.map { it.toInt() })
        configure()
    }

    companion object {
        private const val DEFAULT_MIN_SDK = 21

        private val JVM_LIKE_SOURCE_SETS = setOf("jvmMain", "desktopMain", "jsMain", "wasmJsMain")

        private val DEFAULT_ANDROID_ABIS = listOf(
            "arm64-v8a", "armeabi-v7a", "x86", "x86_64",
        )

        private fun String.matchesCmakeTaskName(): Boolean =
            contains("externalNativeBuild", ignoreCase = true) ||
                startsWith("configureCMake") ||
                startsWith("buildCMake") ||
                startsWith("generateJsonModel")
    }
}

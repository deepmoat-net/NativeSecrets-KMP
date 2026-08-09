# AGENTS.md

This file provides guidance to AI agents (Claude Code, Cursor, etc.) when working with code in this repository.

## Repository purpose

This repo ships a Gradle plugin — `net.deepmoat.nativesecrets` (`plugin/`) — that reads a `secrets.properties` file and generates obfuscated accessors for those secrets. The rest of the tree is sample consumer apps that exercise the plugin against every supported target.

Secrets are XOR-obfuscated at build time (default key `0xAA`, configurable). Where a native runtime is available the deobfuscation lives in C++ behind a JNI or cinterop boundary; on pure-Kotlin targets (JVM/JS/WasmJS) the plugin emits Kotlin XOR fallback code.

## Layout

- `plugin/` — included build (`includeBuild("plugin")` in root `settings.gradle.kts`), published to `mavenLocal()`. Group `net.deepmoat.nativesecrets`, version `1.0.0`.
- `sample/android/app` — pure Android `com.android.application` consumer (JNI path).
- `sample/kmp/shared` — KMP library with Android/iOS/JVM/JS/WasmJS targets; applies the plugin to generate `expect`/`actual` `NativeSecrets` across source sets. On the Android target the plugin also compiles the JNI `.so` in-module — no separate Android library is needed.
- `sample/kmp/{androidApp,desktopApp,webApp,iosApp}` — thin sample apps that depend on `:sample:kmp:shared`.

Root project uses the version catalog `gradle/libs.versions.toml` (AGP 9.3.0, Kotlin 2.4.10, Compose Multiplatform 1.11.1). Configuration cache is enabled (`org.gradle.configuration-cache=true`).

## Plugin architecture

`NativeSecretsPlugin` (`plugin/src/main/kotlin/net/deepmoat/nativesecrets/NativeSecretsPlugin.kt`) reacts to whichever plugins are already applied to the target project and wires up the correct generator task per source set. The KMP path takes precedence — if `org.jetbrains.kotlin.multiplatform` is present, the Android-only path is skipped even if the AGP plugin is also applied.

DSL is `NativeSecretsExtension`:
```kotlin
nativeSecrets {
    secretsFile.set(project.file("secrets.properties"))
    packageName.set("com.example")            // defaults to android.namespace when unset
    xorKey.set(0xAAu.toUByte())               // default; typed UByte so 0..255 is enforced at the DSL level
}
```

`xorKey` is `Property<UByte>` on the extension so out-of-range integers are rejected at build-script compile time. Gradle can't fingerprint `UByte` as a task `@Input`, so the plugin bridges it via `extension.xorKey.map { it.toInt() }` when wiring the tasks — task-side reads remain `Property<Int>`.

Codegen tasks (all extend `BaseSecretsTask`, which loads the `.properties` file):

| Task | Applied to source sets | Emits |
|---|---|---|
| `ParseKmpCommonSecretsTask` | `commonMain` | Kotlin `expect object NativeSecrets` |
| `ParseJniSecretsTask` | Android app/library or KMP `androidMain` | C++ (`secrets.cpp/h`), `jni_bridge.cpp`, `CMakeLists.txt`, Kotlin `object`/`actual object` with `external fun`s loaded via `System.loadLibrary("nativesecrets")` |
| `ParseNativeSecretsTask` | KMP `nativeMain` only (shared across all `ios`/`apple`/native leaves) | C++ + C bridge (`c_bridge.h/cpp`), `CMakeLists.txt`, Kotlin `actual object` using cinterop |
| `ParseXorSecretsTask` | `jvmMain`, `desktopMain`, `jsMain`, `wasmJsMain` | Pure Kotlin `actual object` with inline XOR-decode (no native code) |

Plus two compile tasks:

| Task | Purpose |
|---|---|
| `CompileAndroidNativeSecretsTask` | KMP-Android path only. Runs SDK CMake + NDK toolchain per ABI on the output of `parseKmpAndroidSecrets`, dropping `libnativesecrets.so` into `build/generated/nativeSecrets/jniLibs/<abi>/`. AGP packages the dir automatically via `variant.sources.jniLibs`. |
| `CompileNativeSecretsTask` | KMP iOS/native path only. Registered **per `KotlinNativeTarget`** (`compileKmpNativeSecrets<Target>`). Uses `xcrun clang++` (target-specific clang triple + SDK, resolved from `konanTarget.name`) to compile `secrets.cpp` + `c_bridge.cpp` into `libnativesecrets.a`, then `ar rcs`, into `build/generated/nativeSecrets/native/<target>/`. It also writes that target's `nativesecrets.def` (with `staticLibraries`/`libraryPaths` pointing at the freshly-built `.a`). Only iOS and macOS Apple targets are supported; other native targets throw. |

The KMP wiring in `configureKmp`:
- iterates `kmpExtension.sourceSets` and matches names in the `when` block in `NativeSecretsPlugin.kt`. Common/Android/JVM-like sets match by exact name; the native `actual` is generated once into `nativeMain` (all `apple*`/`ios*`/native leaves inherit it through the hierarchy). **Do not** wire the native generated dir into every native-prefixed source set — the same file registered across overlapping hierarchical source sets fails compilation with a `-Xfragment-sources` "part of only one module" error.
- adds the generated dir to each source set with `kotlin.srcDir(...)` and hooks `compile<SourceSet>Kotlin` to depend on the corresponding parse task.
- for each `KotlinNativeTarget`, registers a `CompileNativeSecretsTask` (see above) and a `nativesecrets` cinterop pointing at **that target's** generated `.def`. Because the def carries `staticLibraries`, cinterop bundles `libnativesecrets.a` into the target's klib so the C-bridge implementation is actually linked into the framework — a headers-only def links but fails at the final `Ld` with undefined `get_*` symbols. Consuming iOS/native from the shared `nativeMain` source set also requires `kotlin.mpp.enableCInteropCommonization=true` (set in `gradle.properties`).
- when `com.android.kotlin.multiplatform.library` is also applied, `configureKmpAndroidJni` runs: it registers `compileKmpAndroidNativeSecrets`, wires NDK/SDK paths from `KotlinMultiplatformAndroidComponentsExtension.sdkComponents`, reads `minSdk` from the DSL via `finalizeDsl`, and hooks the per-ABI `.so` output into `variant.sources.jniLibs` — so the shared module can produce its own JNI library without a companion Android module. The ABI list is currently hardcoded to `arm64-v8a, armeabi-v7a, x86, x86_64` and the build is unconditionally `Release`.

The classic-Android wiring in `configureAndroid` (used by `sample/android/app` — the non-KMP path) is a single code path that handles all classic AGP module types (application/library/dynamic-feature/test) uniformly, via a cast to `com.android.build.api.dsl.CommonExtension` (non-generic in AGP 9). It:
- defaults `extension.packageName` to `android.namespace` via `finalizeDsl`.
- sets `externalNativeBuild.cmake.path` to the generated `CMakeLists.txt` **only if the consumer hasn't already configured one**.
- registers the generated Kotlin dir as a variant source via `variant.sources.java.addGeneratedSourceDirectory`.
- makes any CMake-facing task (name matches `externalNativeBuild*` / `configureCMake*` / `buildCMake*` / `generateJsonModel*`) depend on `parseAndroidSecrets` so C++ generation happens before CMake runs. The broader matcher exists because AGP 9's task names moved away from the older `externalNativeBuild*` naming.

Codegen helpers all live in `GeneratorUtils.kt` (shared C++/CMake generation plus the Android-specific `generateAndroidCpp` / `generateAndroidKotlin` facades) and `Constants.kt` (file names, namespaces, library name, the `generated/nativeSecrets` output root, the `.def` file name, the cinterop `INTEROP_PACKAGE`, and the applied plugin IDs — change these in one place). Task registration shares a `Project.registerParseTask<T>(...)` extension in `NativeSecretsPlugin.kt` that auto-wires `secretsFile` / `packageName` / `xorKey` from the extension.

**Templates**: the actual text of every generated file lives in `plugin/src/main/resources/templates/*.tmpl`, not in Kotlin string-building. Each artifact has a skeleton (`<file>.tmpl`) plus a per-secret entry template (`<file>.entry.tmpl`); `GeneratorUtils` / the parse tasks render an entry per secret, join them, and substitute into the skeleton. Placeholders are `@NAME@` (autoconf/`configure_file` style — chosen so they never collide with C++ `{ }` or CMake `${...}`; the literal `@OptIn` in the native Kotlin template is left untouched because no placeholder is named `OptIn`). `TemplateEngine.render(...)` / `renderEntries(...)` load templates from the classpath at task-execution time (config-cache safe) and normalize every output to end with a single trailing newline. To change generated formatting, edit the `.tmpl` — no Kotlin change needed; to change a value, thread a new `@PLACEHOLDER@` through the render call. Values that are `Constants` (header/namespace/library names, interop package) are passed as placeholders so `Constants.kt` stays the single source of truth.

**JNI naming quirk**: `_` in a Kotlin package or function name has to become `_1` in the JNI symbol. Use `GeneratorUtils.jniEscape(...)` for individual identifiers and `GeneratorUtils.jniEscapedPackage(...)` for a dotted package (which also swaps `.` → `_`) — both are used by `ParseJniSecretsTask` and `generateJniBridgeFile`. If you add another JNI-emitting path, go through the helpers or lookups from Kotlin will fail at runtime with `UnsatisfiedLinkError`.

## Common commands

Wrapper is `./gradlew` (Unix) / `gradlew.bat` (Windows).

- Full build: `./gradlew build`
- Publish plugin to local Maven (rarely needed — it's an included build): `./gradlew :plugin:publishToMavenLocal`
- Android sample: `./gradlew :sample:android:app:assembleDebug`
- KMP Android sample: `./gradlew :sample:kmp:androidApp:assembleDebug`
- KMP desktop sample: `./gradlew :sample:kmp:desktopApp:run`
- KMP web sample: `./gradlew :sample:kmp:webApp:jsBrowserDevelopmentRun` (or `wasmJsBrowserDevelopmentRun`)
- Run just the codegen for a module: `./gradlew :sample:kmp:shared:parseKmpCommonSecrets` (also `parseKmpAndroidSecrets`, `parseKmpNativeSecrets`, and one XOR task per JVM-like source set — `parseKmpXorSecretsJvmMain`, `parseKmpXorSecretsJsMain`, `parseKmpXorSecretsWasmJsMain`, `parseKmpXorSecretsDesktopMain`; Android-only modules use `parseAndroidSecrets`)
- Detekt (Static Analysis & Formatting): `./gradlew detekt` (automatically fixes formatting via `detekt-formatting`; use `--auto-correct` flag for explicit runs).
- Plugin Tests: `./gradlew :plugin:test` (runs unit and functional tests) and `./gradlew :plugin:validatePlugins` (verifies plugin task configuration and metadata).
- Just the KMP-Android JNI compile: `./gradlew :sample:kmp:shared:compileKmpAndroidNativeSecrets`
- iOS: build via Xcode (`sample/kmp/iosApp/iosApp.xcodeproj`); the shared framework is produced by the `iosArm64` / `iosSimulatorArm64` targets in `sample/kmp/shared`.

Generated sources land under each consuming module's `build/generated/nativeSecrets/{kotlin,cpp,jniLibs,native}/`. The C++ dir is split per path so producers/consumers stay unambiguous: classic-Android writes to `cpp/` directly, while the KMP paths use `cpp/android` (JNI variant) and `cpp/native` (multiplatform variant) — they must not share a directory or Gradle's implicit-dependency validation fails (both parse tasks would write the same `CMakeLists.txt`). `CompileNativeSecretsTask` output (the per-target `.a` + `.def`) lands in `native/<target>/`. The output roots are internal to the plugin (local `DirectoryProperty` conventions in `apply()`), not part of the `nativeSecrets { }` DSL. Nuke everything with `./gradlew clean` if codegen looks stale — but note that mixing `clean` with an assemble in the same invocation has hit a "Unable to make progress running work" scheduler deadlock in AGP 9's CMake path; wiping `build/` directories manually is a safer workaround.

## Working on the plugin

- The plugin is consumed as an included build via `pluginManagement { includeBuild("plugin") }` (root `settings.gradle.kts`), so edits to `plugin/src` are picked up on the next Gradle invocation of any sample — no republish step.
- `plugin/settings.gradle.kts` pulls the version catalog from `../gradle/libs.versions.toml`, so plugin code can reference the same `libs.*` accessors as the samples.
- When adding a new generator or output file, add a `.tmpl` (and, if it repeats per secret, a `.entry.tmpl`) under `plugin/src/main/resources/templates/`, render it via `TemplateEngine`, and key names off `Constants.kt` — don't hand-build file content with string concatenation in the task classes. The CMake, header, and JNI generators all share the same constants and the same template mechanism.
- `secrets.properties` files are checked in for the samples (with dummy values) so builds work out of the box. Real consumers should keep theirs untracked.

## Code Analysis & Formatting

- **Detekt**: Used for static analysis and formatting (via ktlint/detekt-formatting).
- **Configuration**: The main configuration file is `config/detekt/detekt.yml`.
- **Auto-formatting**: Enabled by default in the config. Running `./gradlew detekt` will automatically fix style violations.
- **Suppressions**: To suppress a rule, use `@file:Suppress("RuleName")` at the top of the file (e.g., `MagicNumber` in themes or `Filename` for specific entry points).

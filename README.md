# NativeSecrets

NativeSecrets is a Gradle plugin for Kotlin Multiplatform and Android projects that securely manages secrets (like API keys) by hiding them in native C++ code or obfuscated Kotlin.

Instead of storing secrets as plain Java/Kotlin strings—which are easily extractable via reverse engineering—NativeSecrets obfuscates your keys using XOR. On platforms where a native runtime is available, the deobfuscation happens in C++ behind a JNI or C-Interop boundary. On other platforms, it falls back to obfuscated Kotlin code.

## Features

- **XOR Obfuscation**: Keys are stored as obfuscated byte arrays and decoded only when accessed.
- **Native Security**: Moving secrets to the native layer (C++) for Android and Apple targets makes static analysis significantly more difficult.
- **Type-Safe Access**: Generates a Kotlin `NativeSecrets` object automatically for easy use in your code.
- **Full KMP Support**: Supports Android, iOS, macOS, JVM, JS, and WasmJS.

## Supported Targets & Security Levels

| Target | Architecture | Security Implementation |
|---|---|---|
| **Android** | arm64-v8a, armeabi-v7a, x86, x86_64 | **Native C++ (JNI)** - Compiled via NDK |
| **iOS / macOS** | arm64, x64, simulator | **Native C++ (C-Interop)** - Compiled via `xcrun` |
| **Desktop / JVM** | JVM-compatible | **Kotlin XOR Fallback** |
| **Web** | JavaScript / WebAssembly | **Kotlin XOR Fallback** |

## Installation

Add the following to your `settings.gradle.kts`:

```kotlin
pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}
```

Then apply the plugin in your module's `build.gradle.kts`:

```kotlin
plugins {
    id("net.deepmoat.nativesecrets") version "0.1.0"
}
```

## Configuration

In your `build.gradle.kts`, configure the plugin:

```kotlin
nativeSecrets {
    // Path to your properties file containing secrets
    secretsFile.set(file("secrets.properties"))
    
    // Optional: Package name for the generated object (defaults to android.namespace)
    packageName.set("net.deepmoat.sample")
    
    // Optional: Customize the XOR key (0-255)
    xorKey.set(0xAAu.toUByte())
}
```

### Create your secrets file
Create a `secrets.properties` file in your project:

```properties
API_KEY=your_extremely_secret_key
DATABASE_PASSWORD=another_secret
```

> [!IMPORTANT]
> Always add `secrets.properties` to your `.gitignore` to prevent leaking your keys to version control!

## Usage

Once configured, the plugin will generate a `NativeSecrets` object during the build. You can access your secrets directly in Kotlin:

```kotlin
val apiKey = NativeSecrets.API_KEY
println("My key is: $apiKey")
```

### Kotlin Multiplatform Requirements
For KMP projects using the shared `nativeMain` source set, you must enable C-Interop commonization in your `gradle.properties`:

```properties
kotlin.mpp.enableCInteropCommonization=true
```

## License

```
Copyright 2026 DeepMoat

Licensed under the Apache License, Version 2.0 (the "License");
you may not use this file except in compliance with the License.
You may obtain a copy of the License at

    http://www.apache.org/licenses/LICENSE-2.0

Unless required by applicable law or agreed to in writing, software
distributed under the License is distributed on an "AS IS" BASIS,
WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
See the License for the specific language governing permissions and
limitations under the License.
```

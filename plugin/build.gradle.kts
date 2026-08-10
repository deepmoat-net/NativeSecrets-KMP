import org.gradle.plugin.compatibility.compatibility

plugins {
    `java-gradle-plugin`
    `kotlin-dsl`
    alias(libs.plugins.gradlePluginPublish)
}

group = "net.deepmoat.nativesecrets"
version = "0.1.0"

dependencies {
    // Required to configure KMP targets
    implementation(libs.kotlin.gradle.plugin)
    // Required to configure Android apps/libraries (use the version matching your ecosystem)
    implementation(libs.android.gradle.plugin)

    testImplementation(libs.kotlin.test)
    testImplementation(libs.junit)
    testImplementation(gradleTestKit())
}

gradlePlugin {
    website.set("https://github.com/deepmoat-net/nativesecrets-kmp")
    vcsUrl.set("https://github.com/deepmoat-net/nativesecrets-kmp.git")

    plugins {
        create("nativeSecrets") {
            id = "net.deepmoat.nativesecrets"
            displayName = "NativeSecrets"
            description = "Securely hide secrets in native C++ code for Android and KMP projects."
            tags.set(listOf("security", "secrets", "kmp", "android", "obfuscation"))
            implementationClass = "net.deepmoat.nativesecrets.NativeSecretsPlugin"

            compatibility {
                features {
                    configurationCache = true
                }
            }
        }
    }
}

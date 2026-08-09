package net.deepmoat.nativesecrets

import org.gradle.api.file.RegularFileProperty
import org.gradle.api.model.ObjectFactory
import org.gradle.api.provider.Property
import javax.inject.Inject

abstract class NativeSecretsExtension @Inject constructor(objects: ObjectFactory) {
    val secretsFile: RegularFileProperty = objects.fileProperty()
    val packageName: Property<String> = objects.property(String::class.java)
    val xorKey: Property<UByte> = objects.property(UByte::class.java).convention(0xAAu.toUByte())
}

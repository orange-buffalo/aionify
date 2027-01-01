package io.orangebuffalo.aionify

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.testcontainers.utility.DockerImageName
import org.testcontainers.utility.ImageNameSubstitutor
import org.testcontainers.utility.TestcontainersConfiguration

class TestcontainersHelperImagesTest {
    @ParameterizedTest
    @CsvSource(
        "alpine:3.17, tinyimage.container.image",
        "alpine/socat:1.7.4.3-r0, socat.container.image",
    )
    fun `testcontainers selects the project helper image`(
        defaultImage: String,
        property: String,
    ) {
        val configuredImage = TestcontainersConfiguration.getInstance().classpathProperties.getProperty(property)
        assertNotNull(configuredImage, "$property is missing on the E2E runtime classpath")

        val selectedImage = defaultImage.let(DockerImageName::parse).let(ImageNameSubstitutor.instance()::apply)
        selectedImage.assertValid()
        assertEquals(configuredImage, selectedImage.asCanonicalNameString())
    }
}

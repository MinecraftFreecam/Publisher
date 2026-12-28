package net.xolt.freecam.model

import io.kotest.assertions.assertSoftly
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.maps.shouldNotContainKey
import io.kotest.matchers.shouldBe
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.*
import kotlin.test.Test

class ProjectReleaseMetadataSerializerTest {

    @Test
    fun `converts deprecated environments`() {
        val cases = listOf(
            listOf("client") to Environment.CLIENT_ONLY,
            listOf("server") to Environment.SERVER_ONLY,
            listOf("client", "server") to Environment.CLIENT_AND_SERVER,
            listOf("client", "client") to Environment.CLIENT_ONLY,
            listOf("server", "client", "server") to Environment.CLIENT_AND_SERVER,
        )

        assertSoftly(cases) {
            forEach { (environments, expected) ->
                val input = buildJsonObject {
                    put("environments", Json.encodeToJsonElement(environments))
                }

                val result = ProjectReleaseMetadataSerializer.transformDeserialize(input)

                result shouldNotContainKey "environments"
                result["environment"] shouldBe Json.encodeToJsonElement(expected)
            }
        }
    }

    @Test
    fun `leaves objects without deprecated environments unchanged`() {
        val input = buildJsonObject {
            put("environment", "singleplayer_only")
            put("other", "value")
        }

        ProjectReleaseMetadataSerializer.transformDeserialize(input) shouldBe input
    }

    @Test
    fun `rejects both environment fields`() {
        val input = buildJsonObject {
            put("environments", JsonArray(listOf(JsonPrimitive("client"))))
            put("environment", "server_only")
        }

        shouldThrow<SerializationException> {
            ProjectReleaseMetadataSerializer.transformDeserialize(input)
        }
    }

    @Test
    fun `rejects empty deprecated environments`() {
        val input = buildJsonObject {
            put("environments", JsonArray(emptyList()))
        }

        shouldThrow<SerializationException> {
            ProjectReleaseMetadataSerializer.transformDeserialize(input)
        }
    }

    @Test
    fun `rejects unknown deprecated environment values`() {
        val input = buildJsonObject {
            put("environments", JsonArray(listOf(JsonPrimitive("clarinet"))))
        }

        shouldThrow<SerializationException> {
            ProjectReleaseMetadataSerializer.transformDeserialize(input)
        }
    }

    @Test
    fun `rejects non-array deprecated environments`() {
        val input = buildJsonObject {
            put("environments", JsonPrimitive("client"))
        }

        shouldThrow<SerializationException> {
            ProjectReleaseMetadataSerializer.transformDeserialize(input)
        }
    }

    @Test
    fun `rejects null deprecated environments`() {
        val input = buildJsonObject {
            put("environments", JsonNull)
        }

        shouldThrow<SerializationException> {
            ProjectReleaseMetadataSerializer.transformDeserialize(input)
        }
    }
}

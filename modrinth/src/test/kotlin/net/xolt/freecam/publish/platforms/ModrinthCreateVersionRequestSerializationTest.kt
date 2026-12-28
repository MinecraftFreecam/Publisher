package net.xolt.freecam.publish.platforms

import com.google.gson.FieldNamingPolicy
import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import io.kotest.assertions.assertSoftly
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import net.xolt.freecam.model.Environment
import java.io.ByteArrayInputStream
import kotlin.test.Test

/**
 * Verifies the Modrinth4J adaptation emits the `environment` field under the
 * `environment` JSON key with the expected API value, while existing request
 * metadata remains intact.
 */
class ModrinthCreateVersionRequestSerializationTest {

    private val gson = GsonBuilder().setFieldNamingPolicy(FieldNamingPolicy.LOWER_CASE_WITH_UNDERSCORES).create()

    private fun createRequest(environment: ModrinthEnvironment? = null) =
        ModrinthCreateVersionRequest().apply {
            projectId = "test-project"
            name = "test-mod"
            versionNumber = "1.2.3"
            changelog = "Some changes"
            loaders = listOf("fabric")
            fileNames = listOf("test-mod.jar")
            fileStreams = listOf(ByteArrayInputStream(byteArrayOf()))
            environment?.let { this.environment = it }
        }

    @Test
    fun `emits environment under environment key with the api value`() {
        val request = createRequest(ModrinthEnvironment.CLIENT_ONLY)

        val json: JsonObject = gson.toJsonTree(request).asJsonObject

        json["project_id"].asString shouldBe "test-project"
        json["name"].asString shouldBe "test-mod"
        json["version_number"].asString shouldBe "1.2.3"
        json["changelog"].asString shouldBe "Some changes"
        json["loaders"].asJsonArray.map { it.asString } shouldContainExactly listOf("fabric")
        json["environment"].asString shouldBe "client_only"
    }

    @Test
    fun `omits environment when not set`() {
        val request = createRequest()

        val json: JsonObject = gson.toJsonTree(request).asJsonObject

        json["name"].asString shouldBe "test-mod"
        json.has("environment").shouldBeFalse()
    }

    @Test
    fun `emits server_only for the server environment`() {
        val request = createRequest(ModrinthEnvironment.SERVER_ONLY)

        val json: JsonObject = gson.toJsonTree(request).asJsonObject

        json["environment"].asString shouldBe "server_only"
    }

    @Test
    fun `emits client_and_server for the combined environment`() {
        val request = createRequest(ModrinthEnvironment.CLIENT_AND_SERVER)

        val json: JsonObject = gson.toJsonTree(request).asJsonObject

        json["environment"].asString shouldBe "client_and_server"
    }

    @Test
    fun `serializes environments using correct Modrinth API slugs`() {
        val expected = mapOf(
            Environment.CLIENT_ONLY to "client_only",
            Environment.SERVER_ONLY to "server_only",
            Environment.DEDICATED_SERVER_ONLY to "dedicated_server_only",
            Environment.CLIENT_AND_SERVER to "client_and_server",
            Environment.SERVER_ONLY_CLIENT_OPTIONAL to "server_only_client_optional",
            Environment.CLIENT_ONLY_SERVER_OPTIONAL to "client_only_server_optional",
            Environment.CLIENT_OR_SERVER_PREFERS_BOTH to "client_or_server_prefers_both",
            Environment.CLIENT_OR_SERVER to "client_or_server",
            Environment.SINGLEPLAYER_ONLY to "singleplayer_only",
        )

        assertSoftly(expected) {
            keys shouldContainExactlyInAnyOrder  Environment.entries

            forEach { (input, expected) ->
                val request = createRequest(input.toModrinth())

                gson.toJsonTree(request).asJsonObject["environment"].asString shouldBe expected
            }
        }
    }
}

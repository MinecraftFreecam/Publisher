package net.xolt.freecam.publish.platforms

import com.google.gson.FieldNamingPolicy
import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.shouldBe
import kotlin.test.Test

/**
 * Verifies the Modrinth4J adaptation emits the `environment` field under the
 * `environment` JSON key with the expected API value, while existing request
 * metadata remains intact.
 */
class ModrinthCreateVersionRequestSerializationTest {

    private val gson = GsonBuilder().setFieldNamingPolicy(FieldNamingPolicy.LOWER_CASE_WITH_UNDERSCORES).create()

    @Test
    fun `emits environment under environment key with the api value`() {
        val request = ModrinthCreateVersionRequest().apply {
            name = "test-mod"
            versionNumber = "1.2.3"
            changelog = "Some changes"
            environment = ModrinthVersionEnvironment.CLIENT_ONLY
        }

        val json: JsonObject = gson.toJsonTree(request).asJsonObject

        json["name"].asString shouldBe "test-mod"
        json["version_number"].asString shouldBe "1.2.3"
        json["changelog"].asString shouldBe "Some changes"
        json["environment"].asString shouldBe "client_only"
    }

    @Test
    fun `omits environment when not set`() {
        val request = ModrinthCreateVersionRequest().apply {
            name = "test-mod"
            versionNumber = "1.2.3"
        }

        val json: JsonObject = gson.toJsonTree(request).asJsonObject

        json["name"].asString shouldBe "test-mod"
        json.has("environment").shouldBeFalse()
    }

    @Test
    fun `emits server_only for the server environment`() {
        val request = ModrinthCreateVersionRequest().apply {
            name = "test-mod"
            versionNumber = "1.2.3"
            environment = ModrinthVersionEnvironment.SERVER_ONLY
        }

        val json: JsonObject = gson.toJsonTree(request).asJsonObject

        json["environment"].asString shouldBe "server_only"
    }

    @Test
    fun `emits client_and_server for the combined environment`() {
        val request = ModrinthCreateVersionRequest().apply {
            name = "test-mod"
            versionNumber = "1.2.3"
            environment = ModrinthVersionEnvironment.CLIENT_AND_SERVER
        }

        val json: JsonObject = gson.toJsonTree(request).asJsonObject

        json["environment"].asString shouldBe "client_and_server"
    }
}

package net.xolt.freecam.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.*

/**
 * A custom serializer for [ProjectReleaseMetadata] that handles the deprecated `environments` field.
 *
 * When the `environments` field is present, it is coerced into the new [`environment`][ProjectReleaseMetadata.environment]
 * field. The `environments` field is a non-empty list of [DeprecatedEnvironment] values.
 *
 * The new [`environment`][ProjectReleaseMetadata.environment] field should not be present alongside `environments`,
 * they are mutually exclusive.
 */
internal object ProjectReleaseMetadataSerializer :
    JsonTransformingSerializer<ProjectReleaseMetadata>(ProjectReleaseMetadata.generatedSerializer())
{

    override fun transformDeserialize(element: JsonElement): JsonElement
        = when (element) {
            is JsonObject -> transformDeserialize(element)
            else -> element
        }

    internal fun transformDeserialize(obj: JsonObject): JsonObject {
        if ("environments" !in obj) {
            // Nothing to transform
            return obj
        }
        if ("environment" in obj) {
            throw SerializationException("Cannot specify both 'environments' and 'environment' fields")
        }

        val environment = obj.getValue("environments").coerceToEnvironment()

        return JsonObject(
            obj - "environments" + ("environment" to Json.encodeToJsonElement(environment))
        )
    }

    private fun JsonElement.coerceToEnvironment(): Environment =
        Json.decodeFromJsonElement<List<DeprecatedEnvironment>>(this).toEnvironment()

    @Serializable
    private enum class DeprecatedEnvironment {
        @SerialName("client") CLIENT,
        @SerialName("server") SERVER,
    }

    private fun List<DeprecatedEnvironment>.toEnvironment(): Environment =
        when (toSet()) {
            setOf(DeprecatedEnvironment.CLIENT) -> Environment.CLIENT_ONLY
            setOf(DeprecatedEnvironment.SERVER) -> Environment.SERVER_ONLY
            setOf(DeprecatedEnvironment.CLIENT, DeprecatedEnvironment.SERVER) ->
                Environment.CLIENT_AND_SERVER
            else -> throw SerializationException("Invalid deprecated 'environments' value: $this")
        }
}

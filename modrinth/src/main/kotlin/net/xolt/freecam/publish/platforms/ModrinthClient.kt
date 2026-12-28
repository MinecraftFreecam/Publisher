package net.xolt.freecam.publish.platforms

import com.google.gson.GsonBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import masecla.modrinth4j.main.ModrinthAPI
import masecla.modrinth4j.model.version.FileHash
import masecla.modrinth4j.model.version.ProjectVersion
import net.xolt.freecam.publish.logging.Logger
import net.xolt.freecam.publish.model.ModrinthConfig
import net.xolt.freecam.publish.model.ReleaseArtifact
import kotlin.io.path.inputStream

internal class ModrinthClient(
    private val dryRun: Boolean,
    private val projectId: String,
    private val api: ModrinthAPI,
    private val logger: Logger,
) {

    private val gson by lazy { GsonBuilder().setPrettyPrinting().create() }

    constructor(
        dryRun: Boolean,
        config: ModrinthConfig,
        logger: Logger,
    ) : this(
        dryRun = dryRun,
        projectId = config.projectId,
        api = config.createModrinthApi(),
        logger = logger,
    )

    suspend fun getVersionsByHash(sha512s: List<ByteArray>): Map<ByteArray, ProjectVersion> {
        val hashes = sha512s.map { it.toHexString() }
        val result =
            if (dryRun) emptyMap()
            else withContext(Dispatchers.IO) {
                api.versions().files().getVersionByHash(FileHash.SHA512, hashes).join()
            } ?: error("Failed to retrieve versions for hashes: $hashes")
        return result.mapKeys { it.key.hexToByteArray() }
    }

    suspend fun uploadVersion(spec: ReleaseArtifact) = uploadVersion {
        projectId = this@ModrinthClient.projectId
        name = spec.displayName
        changelog = spec.releaseNotes
        versionNumber = spec.version
        versionType = spec.versionType.toModrinth()
        loaders = spec.loaders.toList()
        environment = spec.environment.toModrinth()
        fileNames = listOf(spec.artifact.fileName.toString())
        fileStreams = listOf(spec.artifact.inputStream())

        spec.modrinthGameVersions?.let { gameVersions = it }
        spec.modrinthRelationships?.let { dependencies = it }
    }

    private suspend fun uploadVersion(request: ModrinthCreateVersionRequest.() -> Unit) {
        val request = ModrinthCreateVersionRequest().apply(request)
        if (dryRun) logger.info {
            val json = gson.toJson(request)
            "Would upload '${request.name}' to project '$projectId': $json"
        } else withContext(Dispatchers.IO) {
            logger.debug { "Uploading '${request.name}' to project '$projectId'" }
            val result = api.versions().createProjectVersion(request).join()
            logger.info { "Uploaded '${result.name}' to project '$projectId' (ID '${result.id}')" }
        }
    }
}

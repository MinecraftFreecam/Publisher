package net.xolt.freecam.publish.platforms

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.hypherionmc.curseupload.CurseUploadApi
import me.hypherionmc.curseupload.constants.CurseChangelogType
import me.hypherionmc.curseupload.constants.GameType
import me.hypherionmc.curseupload.requests.CurseArtifact
import net.xolt.freecam.model.Relationship
import net.xolt.freecam.publish.logging.Logger
import net.xolt.freecam.publish.model.CurseForgeConfig
import net.xolt.freecam.publish.model.ReleaseArtifact
import java.io.File

internal class CurseForgeClient(
    private val projectId: Long,
    private val api: CurseUploadApi,
    private val logger: Logger,
    private val artifactFactory: (artifact: File, projectId: Long) -> CurseArtifact = { artifact, projectId ->
        CurseArtifact(artifact, projectId)
    },
) {

    constructor(
        dryRun: Boolean,
        config: CurseForgeConfig,
        logger: Logger,
    ) : this(
        projectId = config.projectId.toLong(),
        api = CurseUploadApi(config.token, logger::curseApiMessage).apply {
            // Instructs api.upload() to print instead of upload
            isDebug = dryRun
            gameType = GameType.MINECRAFT
        },
        logger,
    )

     suspend fun uploadFile(
         spec: ReleaseArtifact,
         excludeVersions: Set<String> = emptySet(),
     ) = uploadFile(spec.artifact.toFile()) {
         displayName(spec.displayName)
         releaseType(spec.versionType.toCurseForge())

         spec.releaseNotes.takeIf { it.isNotBlank() }?.let {
             changelog(it)
             changelogType(CurseChangelogType.MARKDOWN)
         }

         sequenceOf(
             spec.loaders,
             spec.curseForgeEnvironments,
             spec.curseForgeJavaVersions,
             spec.curseForgeMinecraftVersions.filterNot(excludeVersions::contains),
         ).flatten().forEach(::addGameVersion)

         spec.relationships.forEach { (slug, _, type) ->
             when (type) {
                 Relationship.Type.REQUIRED -> requirement(slug)
                 Relationship.Type.OPTIONAL -> optional(slug)
                 Relationship.Type.BUNDLED -> embedded(slug)
             }
         }
     }

    suspend fun uploadFile(file: File, builder: CurseArtifact.() -> Unit) {
        val artifact = artifactFactory(file, projectId).apply(builder)
        withContext(Dispatchers.IO) { api.upload(artifact) }
    }
}

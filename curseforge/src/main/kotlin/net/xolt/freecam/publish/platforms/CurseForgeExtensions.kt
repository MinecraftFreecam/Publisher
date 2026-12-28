package net.xolt.freecam.publish.platforms

import me.hypherionmc.curseupload.constants.CurseReleaseType
import me.hypherionmc.curseupload.errors.InvalidCurseVersionException
import net.xolt.freecam.model.Environment
import net.xolt.freecam.model.ReleaseType
import net.xolt.freecam.publish.logging.Logger
import net.xolt.freecam.publish.model.ReleaseArtifact

private val JAVA_VERSION_PATTERN = "^java_(\\d+)$".toRegex()
private val LEGACY_SNAPSHOT_PATTERN = "^[A-Za-z0-9]+$".toRegex()
private val PRE_RELEASE_PATTERN = "^(.*)-(pre|rc)-\\d+$".toRegex()
private val SNAPSHOT_PATTERN = "^(.*)-snapshot-\\d+$".toRegex()

internal fun Logger.curseApiMessage(msg: String) = info { msg }

internal fun ReleaseType.toCurseForge(): CurseReleaseType = when (this) {
    ReleaseType.RELEASE -> CurseReleaseType.RELEASE
    ReleaseType.RELEASE_CANDIDATE -> CurseReleaseType.BETA
    ReleaseType.BETA -> CurseReleaseType.BETA
    ReleaseType.ALPHA -> CurseReleaseType.ALPHA
}

internal val ReleaseArtifact.curseForgeEnvironments: List<String>
    get() = when (environment) {
        Environment.CLIENT_ONLY -> listOf("client")
        Environment.SERVER_ONLY -> listOf("server")
        Environment.DEDICATED_SERVER_ONLY -> listOf("server")
        Environment.CLIENT_AND_SERVER -> listOf("client", "server")
        Environment.SERVER_ONLY_CLIENT_OPTIONAL -> listOf("client", "server")
        Environment.CLIENT_ONLY_SERVER_OPTIONAL -> listOf("client", "server")
        Environment.CLIENT_OR_SERVER_PREFERS_BOTH -> listOf("client", "server")
        Environment.CLIENT_OR_SERVER -> listOf("client", "server")
        Environment.SINGLEPLAYER_ONLY -> listOf("client")
    }

internal val ReleaseArtifact.curseForgeJavaVersions: List<String>
    get() = javaVersions.map {
        val match = requireNotNull(JAVA_VERSION_PATTERN.find(it)) {
            "Invalid Java Version: $it"
        }
        val version = match.groupValues[1].toUInt()
        "Java $version"
    }

internal val ReleaseArtifact.curseForgeMinecraftVersions: List<String>
    get() = gameVersions
        .filter { version ->
            sequenceOf(
                LEGACY_SNAPSHOT_PATTERN,
                PRE_RELEASE_PATTERN,
            ).none(version::matches)
        }
        .map { version ->
            SNAPSHOT_PATTERN.find(version)
                ?.let { "${it.groupValues[1]}-snapshot" }
                ?: version
        }

/**
 * True when all [invalidVersions][InvalidCurseVersionException.invalidVersions]
 * are snapshot versions.
 *
 * Note: curseforge snapshot versions are suffixed with `"-snapshot"`.
 */
internal val InvalidCurseVersionException.isSnapshotOnly
    get() = invalidVersions.all { it.endsWith("-snapshot") }

package net.xolt.freecam.publish.platforms

import io.kotest.assertions.assertSoftly
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import masecla.modrinth4j.model.version.ProjectVersion.ProjectDependencyType
import masecla.modrinth4j.model.version.ProjectVersion.VersionType
import net.xolt.freecam.model.Relationship
import net.xolt.freecam.model.ReleaseType
import net.xolt.freecam.test.ReleaseArtifactFixtures.testArtifact
import kotlin.test.Test

class ModrinthExtensionsTest {

    @Test
    fun `lowercases and filters snapshots`() {
        val artifact = testArtifact(gameVersions = setOf(
            "1.20.1",
            "1.21-SNAPSHOT",
        ))

        artifact.modrinthGameVersions shouldContainExactly listOf(
            "1.20.1",
        )
    }

    @Test
    fun `returns null when no valid versions`() {
        val artifact = testArtifact(gameVersions = setOf(
            "1.21-SNAPSHOT",
        ))

        artifact.modrinthGameVersions.shouldBeNull()
    }

    @Test
    fun `maps relationships`() {
        val artifact = testArtifact(
            relationships = setOf(
                Relationship(curseforgeSlug = "slug1", modrinthId = "id1", type = Relationship.Type.REQUIRED),
                Relationship(curseforgeSlug = "slug2", modrinthId = "id2", type = Relationship.Type.OPTIONAL),
                Relationship(curseforgeSlug = "slug3", modrinthId = "id3", type = Relationship.Type.BUNDLED),
            )
        )

        val deps = artifact.modrinthRelationships!!

        deps.map { it.projectId to it.dependencyType } shouldContainExactly listOf(
            "id1" to ProjectDependencyType.REQUIRED,
            "id2" to ProjectDependencyType.OPTIONAL,
            "id3" to ProjectDependencyType.EMBEDDED,
        )
    }

    @Test
    fun `maps release types`() {
        val expected = mapOf(
            ReleaseType.RELEASE to VersionType.RELEASE,
            ReleaseType.RELEASE_CANDIDATE to VersionType.BETA,
            ReleaseType.BETA to VersionType.BETA,
            ReleaseType.ALPHA to VersionType.ALPHA,
        )

        assertSoftly(expected) {
            keys shouldContainExactlyInAnyOrder ReleaseType.entries
            forEach { (input, output) ->
                input.toModrinth() shouldBe output
            }
        }
    }
}

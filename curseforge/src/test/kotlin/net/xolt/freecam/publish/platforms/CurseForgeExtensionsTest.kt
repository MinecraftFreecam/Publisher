package net.xolt.freecam.publish.platforms

import io.kotest.assertions.assertSoftly
import io.kotest.assertions.throwables.shouldThrowExactly
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import me.hypherionmc.curseupload.constants.CurseReleaseType
import net.xolt.freecam.model.Environment
import net.xolt.freecam.model.ReleaseType
import net.xolt.freecam.test.ReleaseArtifactFixtures.testArtifact
import kotlin.test.Test

class CurseForgeExtensionsTest {

    @Test
    fun `maps valid java versions`() {
        val artifact = testArtifact(javaVersions = setOf("java_8", "java_17"))

        artifact.curseForgeJavaVersions shouldContainExactly listOf(
            "Java 8",
            "Java 17",
        )
    }

    @Test
    fun `fails on invalid java version`() {
        val artifact = testArtifact(javaVersions = setOf("java8"))

        shouldThrowExactly<IllegalArgumentException> {
            artifact.curseForgeJavaVersions
        }
    }

    @Test
    fun `filters legacy and pre-release versions`() {
        val artifact = testArtifact(gameVersions = setOf(
            "1.20.1",
            "1.21-pre-1",
            "23w13a",           // legacy snapshot
        ))

        artifact.curseForgeMinecraftVersions shouldContainExactly listOf(
            "1.20.1",
        )
    }

    @Test
    fun `normalizes snapshot versions`() {
        val artifact = testArtifact(gameVersions = setOf(
            "1.21-snapshot-5",
        ))

        artifact.curseForgeMinecraftVersions shouldContainExactly listOf(
            "1.21-snapshot",
        )
    }

    @Test
    fun `maps release types`() {
        val expected = mapOf(
            ReleaseType.RELEASE to CurseReleaseType.RELEASE,
            ReleaseType.RELEASE_CANDIDATE to CurseReleaseType.BETA,
            ReleaseType.BETA to CurseReleaseType.BETA,
            ReleaseType.ALPHA to CurseReleaseType.ALPHA,
        )

        assertSoftly(expected) {
            keys shouldContainExactlyInAnyOrder ReleaseType.entries
            forEach { (input, output) ->
                input.toCurseForge() shouldBe output
            }
        }
    }

    @Test
    fun `maps to the correct environment slugs`() {
        assertSoftly(Environment.entries) {
            forEach { environment ->
                val artifact = testArtifact(environment = environment)

                artifact.curseForgeEnvironments shouldContainExactly when (environment) {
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
            }
        }
    }
}

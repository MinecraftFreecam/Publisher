package net.xolt.freecam.publish.platforms

import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeSameInstanceAs
import io.mockk.*
import kotlinx.coroutines.test.runTest
import masecla.modrinth4j.model.version.ProjectVersion
import net.xolt.freecam.model.ReleaseMetadata
import net.xolt.freecam.publish.logging.LogLevel
import net.xolt.freecam.publish.logging.TestLogger
import net.xolt.freecam.test.ReleaseArtifactFixtures.testArtifact
import net.xolt.freecam.test.createTestFile
import kotlin.io.path.writeText
import kotlin.test.Test

class DefaultModrinthPlatformTest {

    @Test
    fun `matches artifacts by hash`() = runTest {
        val file = createTestFile().also { it.writeText("abc") }
        val artifact = testArtifact(artifact = file)
        val otherArtifact = testArtifact(artifact = createTestFile())
        val sha512 = artifact.sha512

        val release = mockk<ProjectVersion> {
            every { id } returns "id"
        }

        val client = mockk<ModrinthClient> {
            coEvery { getVersionsByHash(any()) } returns mapOf(
                sha512 to release,
            )
        }

        val platform = DefaultModrinthPlatform(client, TestLogger())

        val result = with(platform) {
            listOf(otherArtifact, artifact, otherArtifact).alreadyUploaded()
        }

        result shouldContainExactly listOf(artifact to release)
        result.single().first shouldBeSameInstanceAs artifact
    }

    @Test
    fun `uploads each artifact when no versions match by hash`() = runTest {
        val artifacts = listOf("a.jar", "b.jar").map { name ->
            testArtifact(artifact = createTestFile(name).also { it.writeText(name) })
        }

        val client = mockk<ModrinthClient> {
            coEvery { getVersionsByHash(any()) } returns emptyMap()
            coEvery { uploadVersion(any()) } just runs
        }

        val platform = DefaultModrinthPlatform(client, TestLogger())

        platform.publishRelease(mockk<ReleaseMetadata>(), artifacts)

        artifacts.forEach { artifact ->
            coVerify(exactly = 1) { client.uploadVersion(artifact) }
        }
        coVerify(exactly = artifacts.size) { client.uploadVersion(any()) }
    }

    @Test
    fun `logs hash lookup failure and still uploads each artifact`() = runTest {
        val artifacts = listOf("a.jar", "b.jar").map { name ->
            testArtifact(artifact = createTestFile(name).also { it.writeText(name) })
        }
        val logger = TestLogger(threshold = LogLevel.ERROR)

        val client = mockk<ModrinthClient> {
            coEvery { getVersionsByHash(any()) } throws IllegalStateException("lookup failed")
            coEvery { uploadVersion(any()) } just runs
        }

        val platform = DefaultModrinthPlatform(client, logger)

        platform.publishRelease(mockk<ReleaseMetadata>(), artifacts)

        artifacts.forEach { artifact ->
            coVerify(exactly = 1) { client.uploadVersion(artifact) }
        }
        coVerify(exactly = artifacts.size) { client.uploadVersion(any()) }
        val (level, message) = logger.logs.single()
        level shouldBe LogLevel.ERROR
        message shouldContain "Failed to check for already-uploaded artifacts by hash"
    }
}

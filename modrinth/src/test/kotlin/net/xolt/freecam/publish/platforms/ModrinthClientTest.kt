package net.xolt.freecam.publish.platforms

import com.google.gson.JsonParser
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import masecla.modrinth4j.endpoints.version.VersionEndpoints
import masecla.modrinth4j.main.ModrinthAPI
import masecla.modrinth4j.model.version.ProjectVersion
import masecla.modrinth4j.model.version.ProjectVersion.ProjectDependencyType
import net.xolt.freecam.model.Environment
import net.xolt.freecam.model.Relationship
import net.xolt.freecam.model.ReleaseType
import net.xolt.freecam.publish.logging.LogLevel
import net.xolt.freecam.publish.logging.TestLogger
import net.xolt.freecam.test.ReleaseArtifactFixtures.testArtifact
import net.xolt.freecam.test.createTestFile
import java.util.concurrent.CompletableFuture
import kotlin.io.path.writeText
import kotlin.test.Test

class ModrinthClientTest {

    @Test
    fun `dry run includes configured project id in upload request`() = runTest {
        val projectId = "test-project"
        val artifact = createTestFile("release.jar").also {
            it.writeText("artifact")
        }
        val logger = TestLogger(threshold = LogLevel.INFO)

        val client = ModrinthClient(
            dryRun = true,
            projectId = projectId,
            api = mockk<ModrinthAPI>(),
            logger = logger,
        )

        client.uploadVersion(
            testArtifact(
                displayName = "Test release",
                version = "1.2.3",
                releaseNotes = "Test changelog",
                loaders = setOf("fabric"),
                artifact = artifact,
            )
        )

        val request = JsonParser.parseString(
            logger.messages.single().substringAfter(": ")
        ).asJsonObject

        request["projectId"].asString shouldBe projectId
        request["name"].asString shouldBe "Test release"
        request["versionNumber"].asString shouldBe "1.2.3"
        request["changelog"].asString shouldBe "Test changelog"
        request["loaders"].asJsonArray.map { it.asString } shouldBe listOf("fabric")
    }

    @Test
    fun `uploads release metadata through the modrinth api`() = runTest {
        val projectId = "test-project"
        val artifact = createTestFile("release.jar").also {
            it.writeText("artifact")
        }
        val logger = TestLogger(threshold = LogLevel.INFO)

        val versionEndpoints = mockk<VersionEndpoints>()
        val api = mockk<ModrinthAPI>()
        every { api.versions() } returns versionEndpoints
        val uploaded = mockk<ProjectVersion> {
            every { name } returns "Test release"
            every { id } returns "version-id"
        }
        val requestSlot = slot<ModrinthCreateVersionRequest>()
        every { versionEndpoints.createProjectVersion(capture(requestSlot)) } returns
            CompletableFuture.completedFuture(uploaded)

        val client = ModrinthClient(
            dryRun = false,
            projectId = projectId,
            api = api,
            logger = logger,
        )

        client.uploadVersion(
            testArtifact(
                displayName = "Test release",
                version = "1.2.3",
                versionType = ReleaseType.ALPHA,
                releaseNotes = "Test changelog",
                environment = Environment.CLIENT_ONLY,
                loaders = setOf("fabric"),
                gameVersions = setOf("1.21.1"),
                relationships = setOf(
                    Relationship(
                        curseforgeSlug = "dependency-slug",
                        modrinthId = "dependency-id",
                        type = Relationship.Type.REQUIRED,
                    )
                ),
                artifact = artifact,
            )
        )

        val request = requestSlot.captured
        request.projectId shouldBe projectId
        request.name shouldBe "Test release"
        request.versionNumber shouldBe "1.2.3"
        request.changelog shouldBe "Test changelog"
        request.versionType shouldBe ProjectVersion.VersionType.ALPHA
        request.loaders shouldBe listOf("fabric")
        request.environment shouldBe ModrinthEnvironment.CLIENT_ONLY
        request.gameVersions shouldBe listOf("1.21.1")
        request.dependencies.single().let { dependency ->
            dependency.projectId shouldBe "dependency-id"
            dependency.dependencyType shouldBe ProjectDependencyType.REQUIRED
        }
        request.fileNames shouldBe listOf("release.jar")
        request.fileStreams.single().use {
            it.readAllBytes().decodeToString() shouldBe "artifact"
        }
        logger.messages.single() shouldBe "Uploaded 'Test release' to project 'test-project' (ID 'version-id')"
    }
}

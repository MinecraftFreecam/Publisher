package net.xolt.freecam.publish.platforms

import io.kotest.matchers.shouldBe
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import me.hypherionmc.curseupload.CurseUploadApi
import me.hypherionmc.curseupload.constants.CurseChangelogType
import me.hypherionmc.curseupload.constants.CurseReleaseType
import me.hypherionmc.curseupload.requests.CurseArtifact
import net.xolt.freecam.model.Environment
import net.xolt.freecam.model.Relationship
import net.xolt.freecam.model.ReleaseType
import net.xolt.freecam.publish.logging.TestLogger
import net.xolt.freecam.test.ReleaseArtifactFixtures.testArtifact
import net.xolt.freecam.test.createTestFile
import java.io.File
import kotlin.io.path.writeText
import kotlin.test.Test

class CurseForgeClientTest {

    @Test
    fun `uploads generated artifact with configured project id and release metadata`() = runTest {
        val artifactFile = createTestFile("release.jar").also { it.writeText("artifact") }
        val release = testArtifact(
            displayName = "Test release",
            versionType = ReleaseType.BETA,
            releaseNotes = "Test changelog",
            environment = Environment.CLIENT_ONLY,
            loaders = setOf("fabric", "quilt"),
            gameVersions = setOf("1.20.1", "1.21-snapshot-5"),
            javaVersions = setOf("java_17"),
            relationships = setOf(
                Relationship(
                    curseforgeSlug = "required-slug",
                    modrinthId = "required-id",
                    type = Relationship.Type.REQUIRED,
                ),
                Relationship(
                    curseforgeSlug = "optional-slug",
                    modrinthId = "optional-id",
                    type = Relationship.Type.OPTIONAL,
                ),
                Relationship(
                    curseforgeSlug = "bundled-slug",
                    modrinthId = "bundled-id",
                    type = Relationship.Type.BUNDLED,
                ),
            ),
            artifact = artifactFile,
        )

        val curseArtifact = mockk<CurseArtifact>(relaxed = true)
        val api = mockk<CurseUploadApi>(relaxed = true)
        var capturedProjectId: Long? = null
        var capturedFile: File? = null

        val client = CurseForgeClient(
            projectId = 1234L,
            api = api,
            logger = TestLogger(),
            artifactFactory = { file, projectId ->
                capturedFile = file
                capturedProjectId = projectId
                curseArtifact
            },
        )

        client.uploadFile(release, excludeVersions = setOf("1.21-snapshot"))

        capturedProjectId shouldBe 1234L
        capturedFile shouldBe artifactFile.toFile()

        verify(exactly = 1) { curseArtifact.displayName("Test release") }
        verify(exactly = 1) { curseArtifact.releaseType(CurseReleaseType.BETA) }
        verify(exactly = 1) { curseArtifact.changelog("Test changelog") }
        verify(exactly = 1) { curseArtifact.changelogType(CurseChangelogType.MARKDOWN) }
        verify(exactly = 1) { curseArtifact.addGameVersion("fabric") }
        verify(exactly = 1) { curseArtifact.addGameVersion("quilt") }
        verify(exactly = 1) { curseArtifact.addGameVersion("client") }
        verify(exactly = 1) { curseArtifact.addGameVersion("Java 17") }
        verify(exactly = 1) { curseArtifact.addGameVersion("1.20.1") }
        verify(exactly = 0) { curseArtifact.addGameVersion("1.21-snapshot") }
        verify(exactly = 0) { curseArtifact.addGameVersion("server") }
        verify(exactly = 1) { curseArtifact.requirement("required-slug") }
        verify(exactly = 1) { curseArtifact.optional("optional-slug") }
        verify(exactly = 1) { curseArtifact.embedded("bundled-slug") }
        verify(exactly = 1) { api.upload(curseArtifact) }
    }

    @Test
    fun `omits changelog when release notes are blank`() = runTest {
        val artifactFile = createTestFile("release.jar").also { it.writeText("artifact") }
        val curseArtifact = mockk<CurseArtifact>(relaxed = true)
        val api = mockk<CurseUploadApi>(relaxed = true)

        val client = CurseForgeClient(
            projectId = 1234L,
            api = api,
            logger = TestLogger(),
            artifactFactory = { _, _ -> curseArtifact },
        )

        client.uploadFile(testArtifact(releaseNotes = "  ", artifact = artifactFile))

        verify(exactly = 0) { curseArtifact.changelog(any()) }
        verify(exactly = 0) { curseArtifact.changelogType(any()) }
        verify(exactly = 1) { api.upload(curseArtifact) }
    }
}

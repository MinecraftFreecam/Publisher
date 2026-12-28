from __future__ import annotations

import contextlib
import hashlib
import io
import sys
import tarfile
import tempfile
import unittest
from pathlib import Path
from typing import Self
from urllib.error import HTTPError

sys.path.insert(0, str(Path(__file__).parent))

import setup_publisher


class FakeResponse:
    def __init__(self, data: bytes) -> None:
        self._data = io.BytesIO(data)

    def read(self, size: int = -1) -> bytes:
        return self._data.read(size)

    def __enter__(self) -> Self:
        return self

    def __exit__(self, *_args: object) -> bool:
        return False


class FakeOpener:
    def __init__(self, responses: dict[str, bytes | Exception]) -> None:
        self.responses = responses
        self.urls: list[str] = []
        self.requests: list[object] = []

    def __call__(self, request: object, timeout: int = 30) -> FakeResponse:
        url = getattr(request, "full_url", str(request))
        self.urls.append(url)
        self.requests.append(request)
        response = self.responses[url]
        if isinstance(response, Exception):
            raise response
        return FakeResponse(response)


def http_error(url: str, code: int) -> HTTPError:
    return HTTPError(url, code, "error", {}, io.BytesIO(b""))


class VersionFileTest(unittest.TestCase):
    def test_parse_version_ignores_comments_and_whitespace(self) -> None:
        contents = """
        # comment
        ! another comment
        schema_version=0.2.0
        version = 0.1.0
        """

        self.assertEqual(setup_publisher.parse_version(contents), "0.1.0")

    def test_parse_version_missing_raises(self) -> None:
        with self.assertRaisesRegex(
            setup_publisher.SetupError, "Failed to parse version"
        ):
            setup_publisher.parse_version("group=example\n")

    def test_find_version_file_prefers_action_path(self) -> None:
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            action_dir = root / "action"
            cwd = root / "workspace"
            action_dir.mkdir()
            cwd.mkdir()
            expected = action_dir / "gradle.properties"
            expected.write_text("version=1.0.0\n")
            (cwd / "gradle.properties").write_text("version=2.0.0\n")

            actual = setup_publisher.find_version_file(str(action_dir), cwd)

            self.assertEqual(actual, expected)

    def test_find_version_file_falls_back_to_cwd(self) -> None:
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            action_dir = root / "action"
            cwd = root / "workspace"
            action_dir.mkdir()
            cwd.mkdir()
            expected = cwd / "gradle.properties"
            expected.write_text("version=2.0.0\n")

            actual = setup_publisher.find_version_file(str(action_dir), cwd)

            self.assertEqual(actual, expected)

    def test_find_version_file_missing_raises(self) -> None:
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            with self.assertRaisesRegex(
                setup_publisher.SetupError, "gradle.properties not found"
            ):
                setup_publisher.find_version_file(str(root), root)

    def test_requested_version_prefers_input(self) -> None:
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            (root / "gradle.properties").write_text("version=2.0.0\n")
            env = {
                "VERSION": " 1.2.3 ",
                "GITHUB_ACTION_PATH": str(root),
            }

            actual = setup_publisher.requested_version(env, cwd=root)

            self.assertEqual(actual, "1.2.3")

    def test_requested_version_reads_properties_without_input(self) -> None:
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            (root / "gradle.properties").write_text("version=2.0.0\n")
            env = {
                "VERSION": "",
                "GITHUB_ACTION_PATH": str(root),
            }

            actual = setup_publisher.requested_version(env, cwd=root)

            self.assertEqual(actual, "2.0.0")


class ResolveVersionTest(unittest.TestCase):
    requested = "2.0.0"
    latest = "1.2.3"

    def tag_url(self) -> str:
        return f"{setup_publisher.RELEASE_API_BASE}/tags/v{self.requested}"

    def latest_url(self) -> str:
        return f"{setup_publisher.RELEASE_API_BASE}/latest"

    def test_uses_requested_version_when_release_exists(self) -> None:
        opener = FakeOpener({self.tag_url(): b"{}"})
        env = {
            "VERSION": self.requested,
            "FALLBACK_TO_LATEST": "true",
        }

        version = setup_publisher.resolve_version(env, opener=opener)

        self.assertEqual(version, self.requested)
        self.assertEqual(opener.urls, [self.tag_url()])

    def test_falls_back_to_latest_with_warning_when_release_missing(self) -> None:
        opener = FakeOpener(
            {
                self.tag_url(): http_error(self.tag_url(), 404),
                self.latest_url(): f'{{"tag_name":"v{self.latest}"}}'.encode(),
            }
        )
        env = {
            "VERSION": self.requested,
            "FALLBACK_TO_LATEST": "true",
            "GITHUB_TOKEN": "token",
        }
        stderr = io.StringIO()

        with contextlib.redirect_stderr(stderr):
            version = setup_publisher.resolve_version(env, opener=opener)

        self.assertEqual(version, self.latest)
        self.assertIn("::warning::", stderr.getvalue())
        self.assertIn(self.requested, stderr.getvalue())
        self.assertIn(self.latest, stderr.getvalue())
        self.assertEqual(opener.urls, [self.tag_url(), self.latest_url()])
        tag_request = opener.requests[0]
        self.assertEqual(
            tag_request.get_header("Authorization"),
            "Bearer token",
        )

    def test_does_not_check_releases_when_fallback_disabled(self) -> None:
        opener = FakeOpener({})
        env = {
            "VERSION": self.requested,
            "FALLBACK_TO_LATEST": "false",
        }

        version = setup_publisher.resolve_version(env, opener=opener)

        self.assertEqual(version, self.requested)
        self.assertEqual(opener.urls, [])

    def test_release_check_error_does_not_fall_back(self) -> None:
        opener = FakeOpener(
            {
                self.tag_url(): http_error(self.tag_url(), 500),
                self.latest_url(): f'{{"tag_name":"v{self.latest}"}}'.encode(),
            }
        )
        env = {
            "VERSION": self.requested,
            "FALLBACK_TO_LATEST": "true",
        }

        with self.assertRaisesRegex(
            setup_publisher.SetupError,
            "Failed to check release v2.0.0 \\(HTTP 500\\)",
        ):
            setup_publisher.resolve_version(env, opener=opener)


class DownloadReleaseTest(unittest.TestCase):
    version = "1.2.3"
    archive = b"release archive"
    archive_hash = hashlib.sha256(archive).hexdigest()

    def urls(self) -> tuple[str, str]:
        name = setup_publisher.archive_name(self.version)
        sha_name = setup_publisher.checksum_name(self.version)
        return (
            setup_publisher.release_download_url(self.version, sha_name),
            setup_publisher.release_download_url(self.version, name),
        )

    def test_download_release_verifies_checksum(self) -> None:
        sha_url, archive_url = self.urls()
        opener = FakeOpener(
            {
                sha_url: f"{self.archive_hash}  file\n".encode(),
                archive_url: self.archive,
            }
        )

        with tempfile.TemporaryDirectory() as temp:
            work_dir = Path(temp)
            name, archive_path = setup_publisher.download_release(
                self.version, work_dir, opener=opener
            )

            self.assertEqual(name, "freecam-publish-1.2.3.tar.gz")
            self.assertEqual(archive_path.read_bytes(), self.archive)
            self.assertEqual(opener.urls, [sha_url, archive_url])

    def test_download_release_rejects_checksum_mismatch(self) -> None:
        sha_url, archive_url = self.urls()
        opener = FakeOpener(
            {
                sha_url: b"0" * 64,
                archive_url: self.archive,
            }
        )

        with (
            tempfile.TemporaryDirectory() as temp,
            self.assertRaisesRegex(setup_publisher.SetupError, "SHA-256 hash mismatch"),
        ):
            setup_publisher.download_release(self.version, Path(temp), opener=opener)

    def test_download_release_missing_asset_fails(self) -> None:
        sha_url, archive_url = self.urls()
        opener = FakeOpener(
            {
                sha_url: self.archive_hash.encode(),
                archive_url: http_error(archive_url, 404),
            }
        )

        with (
            tempfile.TemporaryDirectory() as temp,
            self.assertRaisesRegex(
                setup_publisher.SetupError, "Release asset not found"
            ),
        ):
            setup_publisher.download_release(self.version, Path(temp), opener=opener)

    def test_download_release_allows_missing_checksum(self) -> None:
        sha_url, archive_url = self.urls()
        opener = FakeOpener(
            {
                sha_url: http_error(sha_url, 404),
                archive_url: self.archive,
            }
        )

        with tempfile.TemporaryDirectory() as temp:
            _, archive_path = setup_publisher.download_release(
                self.version, Path(temp), opener=opener
            )

            self.assertEqual(archive_path.read_bytes(), self.archive)


class ArchiveTest(unittest.TestCase):
    def test_extract_archive(self) -> None:
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            source = root / "payload.txt"
            source.write_text("contents")
            archive_path = root / "archive.tar.gz"
            with tarfile.open(archive_path, "w:gz") as tar:
                tar.add(source, arcname="package/payload.txt")

            destination = root / "out"
            destination.mkdir()
            setup_publisher.extract_archive(archive_path, destination)

            self.assertEqual(
                (destination / "package" / "payload.txt").read_text(),
                "contents",
            )

    def test_resolve_executable_posix(self) -> None:
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            exe = root / "freecam-publish-1.2.3" / "bin" / "freecam-publish"
            exe.parent.mkdir(parents=True)
            exe.write_text("")

            actual = setup_publisher.resolve_executable(root, "1.2.3", "Linux")

            self.assertEqual(actual, exe.resolve())

    def test_resolve_executable_windows(self) -> None:
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            exe = root / "freecam-publish-1.2.3" / "bin" / "freecam-publish.bat"
            exe.parent.mkdir(parents=True)
            exe.write_text("")

            actual = setup_publisher.resolve_executable(root, "1.2.3", "Windows")

            self.assertEqual(actual, exe.resolve())

    def test_resolve_executable_missing_fails(self) -> None:
        with (
            tempfile.TemporaryDirectory() as temp,
            self.assertRaisesRegex(setup_publisher.SetupError, "Executable not found"),
        ):
            setup_publisher.resolve_executable(Path(temp), "1.2.3", "Linux")


if __name__ == "__main__":
    unittest.main()

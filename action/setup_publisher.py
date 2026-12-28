"""Install the Freecam Publisher CLI from GitHub release assets."""

from __future__ import annotations

import hashlib
import json
import os
import sys
import tarfile
import tempfile
from collections.abc import Callable, Mapping
from pathlib import Path
from urllib.error import HTTPError, URLError
from urllib.request import Request, urlopen

REPOSITORY = "MinecraftFreecam/Publisher"
RELEASE_DOWNLOAD_BASE = f"https://github.com/{REPOSITORY}/releases/download"
RELEASE_API_BASE = f"https://api.github.com/repos/{REPOSITORY}/releases"

Opener = Callable[..., object]


class SetupError(Exception):
    """An error reported as a GitHub Actions error annotation."""

    def __init__(self, message: str) -> None:
        super().__init__(message)


def find_version_file(action_path: str | None, cwd: Path) -> Path:
    if action_path:
        path = Path(action_path) / "gradle.properties"
        if path.is_file():
            return path

    path = cwd / "gradle.properties"
    if path.is_file():
        return path

    raise SetupError("gradle.properties not found")


def parse_version(contents: str) -> str:
    for raw in contents.splitlines():
        line = raw.strip()
        if not line or line.startswith(("#", "!")):
            continue

        key, sep, value = line.partition("=")
        if sep and key.strip() == "version":
            return value.lstrip(" ")

    raise SetupError("Failed to parse version")


def read_version(path: Path) -> str:
    return parse_version(path.read_text())


def requested_version(
    env: Mapping[str, str],
    cwd: Path | None = None,
) -> str:
    version = env.get("VERSION", "").strip()
    if version:
        return version

    version_file = find_version_file(
        env.get("GITHUB_ACTION_PATH"),
        cwd or Path.cwd(),
    )
    return read_version(version_file)


def github_api_request(url: str, token: str | None = None) -> Request:
    headers = {
        "Accept": "application/vnd.github+json",
        "User-Agent": "freecam-publish-setup-action",
        "X-GitHub-Api-Version": "2022-11-28",
    }
    if token:
        headers["Authorization"] = f"Bearer {token}"
    return Request(url, headers=headers)


def release_exists(
    version: str,
    opener: Opener,
    token: str | None = None,
) -> bool:
    url = f"{RELEASE_API_BASE}/tags/v{version}"
    try:
        with opener(github_api_request(url, token), timeout=30):
            return True
    except HTTPError as e:
        if e.code == 404:
            return False
        raise SetupError(f"Failed to check release v{version} (HTTP {e.code})") from e
    except URLError as e:
        raise SetupError(f"Failed to check release v{version}: {e.reason}") from e


def latest_release_version(
    opener: Opener,
    token: str | None = None,
) -> str:
    url = f"{RELEASE_API_BASE}/latest"
    try:
        with opener(github_api_request(url, token), timeout=30) as response:
            data = json.loads(response.read().decode())
    except HTTPError as e:
        raise SetupError(f"Failed to resolve latest release (HTTP {e.code})") from e
    except URLError as e:
        raise SetupError(f"Failed to resolve latest release: {e.reason}") from e

    tag = str(data.get("tag_name", "")).strip()
    if not tag:
        raise SetupError("Latest release has no tag")
    return tag.removeprefix("v")


def resolve_version(
    env: Mapping[str, str],
    opener: Opener | None = None,
    cwd: Path | None = None,
) -> str:
    requested = requested_version(env, cwd=cwd)
    if env.get("FALLBACK_TO_LATEST", "false").strip().lower() != "true":
        return requested

    opener = opener or urlopen
    token = env.get("GITHUB_TOKEN") or None
    if release_exists(requested, opener, token):
        return requested

    latest = latest_release_version(opener, token)
    print(
        f"::warning::Release v{requested} not found; "
        f"falling back to latest release v{latest}",
        file=sys.stderr,
    )
    return latest


def archive_name(version: str) -> str:
    return f"freecam-publish-{version}.tar.gz"


def checksum_name(version: str) -> str:
    return f"{archive_name(version)}.sha256"


def release_download_url(version: str, asset: str) -> str:
    return f"{RELEASE_DOWNLOAD_BASE}/v{version}/{asset}"


def fetch_checksum(url: str, opener: Opener) -> str | None:
    print(f"Downloading SHA-256 checksum: {url}")
    try:
        with opener(url, timeout=30) as response:
            parts = response.read().decode().strip().split()
            if not parts:
                raise SetupError(f"Invalid SHA-256 checksum file: {url}")
            return parts[0]
    except HTTPError as e:
        if e.code == 404:
            return None
        raise SetupError(f"Failed to download {url} (HTTP {e.code})") from e
    except URLError as e:
        raise SetupError(f"Failed to download {url}: {e.reason}") from e


def download_archive(url: str, archive_path: Path, opener: Opener) -> str:
    print(f"Downloading archive: {url}")
    digest = hashlib.sha256()
    try:
        with opener(url, timeout=30) as response, archive_path.open("wb") as f:
            for chunk in iter(lambda: response.read(8192), b""):
                digest.update(chunk)
                f.write(chunk)
    except HTTPError as e:
        if e.code == 404:
            raise SetupError(f"Release asset not found: {url}") from e
        raise SetupError(f"Failed to download {url} (HTTP {e.code})") from e
    except URLError as e:
        raise SetupError(f"Failed to download {url}: {e.reason}") from e
    return digest.hexdigest()


def download_release(
    version: str,
    work_dir: Path,
    opener: Opener | None = None,
) -> tuple[str, Path]:
    opener = opener or urlopen
    name = archive_name(version)
    sha_name = checksum_name(version)
    archive_url = release_download_url(version, name)
    sha_url = release_download_url(version, sha_name)
    archive_path = work_dir / name

    expected = fetch_checksum(sha_url, opener)
    if expected is None:
        # TODO: fail when the checksum is missing
        print(f"::error::SHA-256 checksum not found: {sha_url}")

    actual = download_archive(archive_url, archive_path, opener)

    if expected is not None and actual != expected:
        raise SetupError(
            f"SHA-256 hash mismatch for {name}"
            "%0A"
            f"Expected: {expected}"
            "%0A"
            f"Actual:   {actual}"
            "%0A"
            f"URL: {archive_url}"
        )

    return name, archive_path


def extract_archive(archive_path: Path, destination: Path) -> None:
    with tarfile.open(archive_path, "r:gz") as tar:
        tar.extractall(destination, filter="tar")


def resolve_executable(work_dir: Path, version: str, runner_os: str) -> Path:
    root = work_dir / f"freecam-publish-{version}"

    if runner_os == "Windows":
        exe = root / "bin" / "freecam-publish.bat"
    else:
        exe = root / "bin" / "freecam-publish"

    if not exe.is_file():
        raise SetupError(f"Executable not found at {exe}")

    return exe.resolve()


def append_lines(path: Path, lines: list[str]) -> None:
    with path.open("a", encoding="utf-8") as f:
        for line in lines:
            print(line, file=f)


def append_key_values(path: Path, values: Mapping[str, str]) -> None:
    append_lines(path, [f"{key}={value}" for key, value in values.items()])


def run(env: Mapping[str, str], opener: Opener | None = None) -> None:
    version = resolve_version(env, opener=opener)

    work_dir = Path(tempfile.mkdtemp())
    _, archive_path = download_release(version, work_dir, opener=opener)
    extract_archive(archive_path, work_dir)
    exe = resolve_executable(work_dir, version, env.get("RUNNER_OS", ""))

    if env.get("INSTALL_TO_PATH", "true") == "true":
        append_lines(Path(env["GITHUB_PATH"]), [str(exe.parent)])

    append_key_values(
        Path(env["GITHUB_OUTPUT"]),
        {"version": version, "path": str(exe)},
    )


def main(env: Mapping[str, str] | None = None) -> int:
    env = os.environ if env is None else env
    try:
        run(env)
    except SetupError as e:
        print(f"::error::{e}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())

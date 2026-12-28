package net.xolt.freecam.publish.platforms

import masecla.modrinth4j.endpoints.version.CreateVersion

/**
 * Extends Modrinth4J's [CreateVersion.CreateVersionRequest] with an `environment` field.
 *
 * Adapted from the stand-in create-version request in [modrinth/minotaur@fc504b4](https://github.com/modrinth/minotaur/commit/fc504b4de5b33ffeb929ef52037ea04a49247d0),
 * which introduced the `environment` field in [modrinth/minotaur@9bfba04](https://github.com/modrinth/minotaur/commit/9bfba044f3a0c8deb5cea9cc62f286dc0279d6f5).
 *
 * @see <a href="https://docs.modrinth.com/api/operations/createversion/">Modrinth Create Version API</a>
 */
internal class ModrinthCreateVersionRequest : CreateVersion.CreateVersionRequest() {
    /** The Modrinth environment for the version, or null when not set. */
    var environment: ModrinthEnvironment? = null
}

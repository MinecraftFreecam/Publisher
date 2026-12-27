package net.xolt.freecam.publish.platforms

import com.google.gson.annotations.SerializedName

/**
 * The Modrinth API representation of the environments a version can be used in.
 *
 * @see <a href="https://docs.modrinth.com/api/operations/createversion/">Modrinth Create Version API</a>
 */
internal enum class ModrinthVersionEnvironment {
    @SerializedName("client_only")
    CLIENT_ONLY,

    @SerializedName("server_only")
    SERVER_ONLY,

    @SerializedName("dedicated_server_only")
    DEDICATED_SERVER_ONLY,

    @SerializedName("client_and_server")
    CLIENT_AND_SERVER,

    @SerializedName("server_only_client_optional")
    SERVER_ONLY_CLIENT_OPTIONAL,

    @SerializedName("client_only_server_optional")
    CLIENT_ONLY_SERVER_OPTIONAL,

    @SerializedName("client_or_server_prefers_both")
    CLIENT_OR_SERVER_PREFERS_BOTH,

    @SerializedName("client_or_server")
    CLIENT_OR_SERVER,

    @SerializedName("singleplayer_only")
    SINGLEPLAYER_ONLY,
}

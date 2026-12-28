package net.xolt.freecam.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * The environment a release supports.
 *
 * **Note:** This is currently aligned with [Modrinth's environment system](https://modrinth.com/news/article/new-environments/#new-system),
 * however these APIs may change in the future to support other platforms.
 *
 * When used for Modrinth releases, the environment is used as-is.
 * For CurseForge releases, the environment is simplified to either `client`, `server`, or both.
 */
@Serializable
enum class Environment {

    /**
     * **Client-side only:**
     * All functionality is performed exclusively on the client side.
     * Should be compatible with vanilla servers.
     *
     * @see <a href="https://modrinth.com/mod/modmenu">Example: Mod Menu</a>.
     *      It only adds a menu to view the list of mods installed on your client, which doesn't need to be installed on
     *      the server.
     */
    @SerialName("client_only")
    CLIENT_ONLY,

    /**
     * **Server-side only / Works in singleplayer:**
     * All functionality is performed exclusively on the server side.
     * Should be compatible with vanilla clients if only installed on the server.
     * Also works in Singleplayer.
     *
     * @see <a href="https://modrinth.com/mod/yungs-bridges">Example: YUNG's Bridges</a>.
     *      It only adds structures which don't need to be present on the client-side.
     */
    @SerialName("server_only")
    SERVER_ONLY,

    /**
     * **Server-side only / Dedicated server only:**
     * Only runs on a dedicated server, and not in Singleplayer.
     *
     * @see <a href="https://modrinth.com/mod/better-fabric-console">Example: Better Fabric Console</a>.
     *      Its functionality does not work in singleplayer, because it modifies the dedicated server console.
     */
    @SerialName("dedicated_server_only")
    DEDICATED_SERVER_ONLY,

    /**
     * **Client and server / Required on both:**
     * Must be installed on both the client and server.
     *
     * @see <a href="https://modrinth.com/mod/cobblemon">Example: Cobblemon</a>.
     *      It adds entities, blocks, and items that need to be on both the client and server to work.
     */
    @SerialName("client_and_server")
    CLIENT_AND_SERVER,

    /**
     * **Client and server / Optional on client:**
     * Must be on the server, but can be on the client as well for enhanced functionality
     *
     * @see <a href="https://modrinth.com/mod/polymer">Example: Polymer</a>.
     *      It functions on the server-side, but if installed on the client it can improve the experience when playing
     *      on a server running Polymer.
     */
    @SerialName("server_only_client_optional")
    SERVER_ONLY_CLIENT_OPTIONAL,

    /**
     * **Client and server / Optional on server:**
     * Must be on the client, but can be on the server as well for enhanced functionality
     *
     * @see <a href="https://modrinth.com/mod/appleskin">Example: AppleSkin</a>.
     *      It functions on the client-side, but if installed on the server it can provide more accurate saturation
     *      information.
     */
    @SerialName("client_only_server_optional")
    CLIENT_ONLY_SERVER_OPTIONAL,

    /**
     * **Client or server / Works best on both:**
     * Can be installed on just the client or just the server to function, but functionality is enhanced when it is on
     * both.
     *
     * @see <a href="https://modrinth.com/mod/no-chat-reports">Example: No Chat Reports</a>.
     *      The mod functions on just the client or just the server, but each comes with drawbacks.
     *      For the best functionality, you need to install it on both.
     */
    @SerialName("client_or_server_prefers_both")
    CLIENT_OR_SERVER_PREFERS_BOTH,

    /**
     * **Client or server / Works the same on either:**
     * Can be installed on just the client or just the server, and either one would enable full functionality.
     * There would be no reason to install it on both.
     *
     * @see <a href="https://modrinth.com/mod/entity-view-distance">Example: Entity View Distance</a>.
     *      It lets you perform the same functionality of limiting entity view distance on either the client or the
     *      server.
     */
    @SerialName("client_or_server")
    CLIENT_OR_SERVER,

    /**
     * **Singleplayer only:**
     * Only works in Singleplayer, does not function in a Multiplayer environment.
     *
     * @see <a href="https://modrinth.com/mod/lan-server-properties">LAN Server Properties</a>.
     *      It modifies a feature that only exists in Singleplayer, the Open to LAN menu.
     */
    @SerialName("singleplayer_only")
    SINGLEPLAYER_ONLY,
}

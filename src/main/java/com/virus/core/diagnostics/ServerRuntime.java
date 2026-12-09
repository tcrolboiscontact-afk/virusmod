package com.virus.core.diagnostics;

/**
 * Facts about the running Minecraft server, supplied by the Fabric adapter.
 *
 * @param dedicated     true for a dedicated server, false for an integrated (singleplayer/LAN) server
 * @param onlinePlayers players currently connected
 */
public record ServerRuntime(boolean dedicated, int onlinePlayers) {
}

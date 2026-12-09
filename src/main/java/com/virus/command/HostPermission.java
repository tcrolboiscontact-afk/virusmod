package com.virus.command;

import net.minecraft.server.level.ServerPlayer;

/** Host check outside commands (same rule as the host commands: operator level 2). */
public final class HostPermission {
	private HostPermission() {
	}

	public static boolean isHost(ServerPlayer player) {
		return VirusCommands.HOST.test(player.createCommandSourceStack());
	}
}

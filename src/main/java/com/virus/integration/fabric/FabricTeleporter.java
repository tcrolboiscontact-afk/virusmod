package com.virus.integration.fabric;

import com.virus.map.MapLocation;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Teleports players to map locations. */
public final class FabricTeleporter {
	private FabricTeleporter() {
	}

	public static void teleport(ServerPlayer player, ServerLevel level, MapLocation location) {
		player.teleportTo(level, location.x(), location.y(), location.z(), Set.of(), location.yaw(), location.pitch(), true);
	}

	public static MapLocation locationOf(ServerPlayer player) {
		return new MapLocation(player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot());
	}
}

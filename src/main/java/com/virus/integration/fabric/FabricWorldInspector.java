package com.virus.integration.fabric;

import com.virus.map.MapPosition;
import com.virus.map.WorldInspector;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.TrapDoorBlock;

/** {@link WorldInspector} backed by the running Minecraft server. Call from the server thread. */
public final class FabricWorldInspector implements WorldInspector {
	private final MinecraftServer server;

	public FabricWorldInspector(MinecraftServer server) {
		this.server = server;
	}

	public Optional<ServerLevel> level(String worldId) {
		Identifier id = Identifier.tryParse(worldId);
		if (id == null) {
			return Optional.empty();
		}
		return Optional.ofNullable(server.getLevel(ResourceKey.create(Registries.DIMENSION, id)));
	}

	@Override
	public boolean worldExists(String worldId) {
		return level(worldId).isPresent();
	}

	@Override
	public int minY(String worldId) {
		return level(worldId).map(ServerLevel::getMinY).orElse(0);
	}

	@Override
	public int maxY(String worldId) {
		return level(worldId).map(ServerLevel::getMaxY).orElse(0);
	}

	@Override
	public DoorSupport doorSupport(String worldId, MapPosition position) {
		Optional<ServerLevel> level = level(worldId);
		if (level.isEmpty()) {
			return DoorSupport.NOT_A_DOOR;
		}
		Block block = level.get().getBlockState(new BlockPos(position.x(), position.y(), position.z())).getBlock();
		boolean supported = block instanceof DoorBlock || block instanceof TrapDoorBlock || block instanceof FenceGateBlock;
		return supported ? DoorSupport.CONTROLLABLE : DoorSupport.NOT_A_DOOR;
	}
}

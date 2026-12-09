package com.virus.integration.fabric;

import com.virus.map.BlockBox;
import com.virus.map.MapDefinition;
import com.virus.map.MapLocation;
import com.virus.map.MapPosition;
import com.virus.map.MapService;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * {@code /virus map debug} (MAP_SPECIFICATION §9): particles on room outlines, markers, doors and
 * teleports, plus the label of the nearest element in the action bar. Shown only to the admins who
 * enabled it.
 */
public final class MapDebugRenderer {
	private static final int INTERVAL_TICKS = 10;
	private static final double RANGE = 48.0;
	private static final int MAX_POINTS_PER_BOX = 160;

	public enum Layer {
		ROOMS,
		MARKERS,
		TELEPORTS,
		DOORS
	}

	private final MapService map;
	private final Map<UUID, Set<Layer>> viewers = new HashMap<>();
	private int ticks;

	public MapDebugRenderer(MapService map) {
		this.map = map;
	}

	public void enable(UUID player, Set<Layer> layers) {
		viewers.computeIfAbsent(player, id -> EnumSet.noneOf(Layer.class)).addAll(layers);
	}

	public void disable(UUID player) {
		viewers.remove(player);
	}

	public void tick(MinecraftServer server) {
		if (viewers.isEmpty() || ++ticks % INTERVAL_TICKS != 0) {
			return;
		}
		FabricWorldInspector inspector = new FabricWorldInspector(server);
		MapDefinition definition = map.current();
		ServerLevel level = inspector.level(definition.worldId()).orElse(null);
		viewers.entrySet().removeIf(entry -> server.getPlayerList().getPlayer(entry.getKey()) == null);
		if (level == null) {
			return;
		}
		for (Map.Entry<UUID, Set<Layer>> entry : viewers.entrySet()) {
			ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
			if (player != null && player.level() == level) {
				render(level, player, definition, entry.getValue());
			}
		}
	}

	private void render(ServerLevel level, ServerPlayer player, MapDefinition definition, Set<Layer> layers) {
		Nearest nearest = new Nearest(player);
		if (layers.contains(Layer.ROOMS)) {
			definition.rooms().forEach(room -> {
				if (near(player, room.bounds())) {
					outline(level, player, room.bounds(), room.bedroom() ? ParticleTypes.HAPPY_VILLAGER : ParticleTypes.END_ROD);
					if (room.spawn() != null) {
						point(level, player, ParticleTypes.HEART, room.spawn().x(), room.spawn().y() + 0.5, room.spawn().z());
						nearest.offer(room.spawn(), "spawn " + room.id());
					}
				}
				MapPosition center = center(room.bounds());
				nearest.offer(new MapLocation(center.x() + 0.5, center.y(), center.z() + 0.5, 0, 0),
						(room.bedroom() ? "chambre " : "pièce ") + room.id());
			});
		}
		if (layers.contains(Layer.MARKERS)) {
			definition.markers().forEach(marker -> {
				MapLocation at = marker.location();
				point(level, player, ParticleTypes.FLAME, at.x(), at.y() + 0.5, at.z());
				nearest.offer(at, marker.type() + (marker.terminalType() == null ? "" : "/" + marker.terminalType()) + " " + marker.id());
			});
		}
		if (layers.contains(Layer.DOORS)) {
			definition.doors().forEach(door -> {
				MapPosition at = door.position();
				point(level, player, ParticleTypes.SOUL_FIRE_FLAME, at.x() + 0.5, at.y() + 1.0, at.z() + 0.5);
				nearest.offer(new MapLocation(at.x() + 0.5, at.y(), at.z() + 0.5, 0, 0),
						"porte " + door.id() + (door.roomId() == null ? "" : " → " + door.roomId()));
			});
		}
		if (layers.contains(Layer.TELEPORTS)) {
			definition.teleports().forEach(teleport -> {
				MapLocation at = teleport.destination();
				point(level, player, ParticleTypes.PORTAL, at.x(), at.y() + 0.5, at.z());
				nearest.offer(at, "téléportation " + teleport.id());
			});
			if (definition.gatheringPoint() != null) {
				MapLocation at = definition.gatheringPoint();
				point(level, player, ParticleTypes.TOTEM_OF_UNDYING, at.x(), at.y() + 0.5, at.z());
				nearest.offer(at, "point de rassemblement");
			}
		}
		if (nearest.label != null) {
			player.connection.send(new ClientboundSetActionBarTextPacket(Component.literal("[debug] " + nearest.label)));
		}
	}

	private static boolean near(ServerPlayer player, BlockBox box) {
		double dx = Math.max(Math.max(box.min().x() - player.getX(), 0), player.getX() - box.max().x() - 1);
		double dy = Math.max(Math.max(box.min().y() - player.getY(), 0), player.getY() - box.max().y() - 1);
		double dz = Math.max(Math.max(box.min().z() - player.getZ(), 0), player.getZ() - box.max().z() - 1);
		return dx * dx + dy * dy + dz * dz <= RANGE * RANGE;
	}

	private static MapPosition center(BlockBox box) {
		return new MapPosition((box.min().x() + box.max().x()) / 2, box.min().y(), (box.min().z() + box.max().z()) / 2);
	}

	private static void outline(ServerLevel level, ServerPlayer player, BlockBox box, ParticleOptions particle) {
		double x0 = box.min().x();
		double y0 = box.min().y();
		double z0 = box.min().z();
		double x1 = box.max().x() + 1;
		double y1 = box.max().y() + 1;
		double z1 = box.max().z() + 1;
		double perimeter = 4 * ((x1 - x0) + (y1 - y0) + (z1 - z0));
		double step = Math.max(1.0, perimeter / MAX_POINTS_PER_BOX);
		double[][] edges = {
				{x0, y0, z0, x1, y0, z0}, {x0, y0, z1, x1, y0, z1}, {x0, y1, z0, x1, y1, z0}, {x0, y1, z1, x1, y1, z1},
				{x0, y0, z0, x0, y1, z0}, {x1, y0, z0, x1, y1, z0}, {x0, y0, z1, x0, y1, z1}, {x1, y0, z1, x1, y1, z1},
				{x0, y0, z0, x0, y0, z1}, {x1, y0, z0, x1, y0, z1}, {x0, y1, z0, x0, y1, z1}, {x1, y1, z0, x1, y1, z1}};
		for (double[] edge : edges) {
			double length = Math.abs(edge[3] - edge[0]) + Math.abs(edge[4] - edge[1]) + Math.abs(edge[5] - edge[2]);
			for (double t = 0; t <= length; t += step) {
				double ratio = length == 0 ? 0 : t / length;
				point(level, player, particle,
						edge[0] + (edge[3] - edge[0]) * ratio,
						edge[1] + (edge[4] - edge[1]) * ratio,
						edge[2] + (edge[5] - edge[2]) * ratio);
			}
		}
	}

	private static void point(ServerLevel level, ServerPlayer player, ParticleOptions particle, double x, double y, double z) {
		double dx = x - player.getX();
		double dy = y - player.getY();
		double dz = z - player.getZ();
		if (dx * dx + dy * dy + dz * dz <= RANGE * RANGE) {
			level.sendParticles(player, particle, true, false, x, y, z, 1, 0.0, 0.0, 0.0, 0.0);
		}
	}

	private static final class Nearest {
		private final ServerPlayer player;
		private double best = 8.0 * 8.0;
		private String label;

		Nearest(ServerPlayer player) {
			this.player = player;
		}

		void offer(MapLocation at, String text) {
			double dx = at.x() - player.getX();
			double dy = at.y() - player.getY();
			double dz = at.z() - player.getZ();
			double distance = dx * dx + dy * dy + dz * dz;
			if (distance < best) {
				best = distance;
				label = text;
			}
		}
	}
}

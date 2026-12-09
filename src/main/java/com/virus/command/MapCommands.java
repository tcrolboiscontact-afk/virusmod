package com.virus.command;

import static com.virus.command.CommandSupport.*;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.virus.config.ValidationReport;
import com.virus.core.VirusContext;
import com.virus.integration.fabric.FabricTeleporter;
import com.virus.integration.fabric.FabricWorldInspector;
import com.virus.integration.fabric.MapDebugRenderer;
import com.virus.map.BlockBox;
import com.virus.map.MapDefinition;
import com.virus.map.MapEditor;
import com.virus.map.MapLocation;
import com.virus.map.MapPosition;
import com.virus.map.MapService;
import com.virus.map.MarkerType;
import com.virus.map.TerminalType;
import java.util.EnumSet;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * Map commands of MAP_SPECIFICATION §8 (admin only): {@code area}, {@code room}, {@code marker}
 * and {@code map}. Markers are placed at the player's position, or on the targeted block with
 * {@code --target}.
 */
final class MapCommands {
	private static final double TARGET_DISTANCE = 20.0;

	private final VirusContext context;
	private final MapDebugRenderer debug;

	MapCommands(VirusContext context, MapDebugRenderer debug) {
		this.context = context;
		this.debug = debug;
	}

	private MapService mapService() {
		return context.map();
	}

	private MapEditor editor() {
		return context.mapEditor();
	}

	private Stream<String> roomIds() {
		return mapService().current().rooms().stream().map(room -> room.id());
	}

	private Stream<String> areaIds() {
		return mapService().current().areas().stream().map(area -> area.id());
	}

	private Stream<String> markerIds() {
		MapDefinition current = mapService().current();
		return Stream.of(current.markers().stream().map(m -> m.id()), current.doors().stream().map(d -> d.id()),
				current.teleports().stream().map(t -> t.id())).flatMap(s -> s);
	}

	LiteralArgumentBuilder<CommandSourceStack> area() {
		return Commands.literal("area")
				.then(Commands.literal("create")
						.then(Commands.argument("id", StringArgumentType.word())
								.then(Commands.argument("from", BlockPosArgument.blockPos())
										.then(Commands.argument("to", BlockPosArgument.blockPos())
												.executes(ctx -> result(ctx, editor().createArea(
														StringArgumentType.getString(ctx, "id"), null, box(ctx))))))));
	}

	LiteralArgumentBuilder<CommandSourceStack> room() {
		return Commands.literal("room")
				.then(Commands.literal("create")
						.then(Commands.argument("id", StringArgumentType.word())
								.then(Commands.argument("from", BlockPosArgument.blockPos())
										.then(Commands.argument("to", BlockPosArgument.blockPos())
												.executes(ctx -> result(ctx, editor().createRoom(StringArgumentType.getString(ctx, "id"), box(ctx), false)))
												.then(Commands.literal("bedroom")
														.executes(ctx -> result(ctx, editor().createRoom(StringArgumentType.getString(ctx, "id"), box(ctx), true))))))))
				.then(Commands.literal("edit")
						.then(Commands.argument("id", StringArgumentType.word()).suggests(suggest(ctx -> roomIds()))
								.then(Commands.literal("spawn").executes(ctx -> {
									MapLocation here = playerLocation(ctx);
									return result(ctx, editor().editRoom(id(ctx), room -> room.withSpawn(here), "Spawn de " + id(ctx) + " défini."));
								}))
								.then(Commands.literal("bedroom")
										.then(Commands.argument("value", BoolArgumentType.bool()).executes(ctx -> {
											boolean value = BoolArgumentType.getBool(ctx, "value");
											return result(ctx, editor().editRoom(id(ctx), room -> room.withBedroom(value),
													id(ctx) + (value ? " est une chambre." : " n'est plus une chambre.")));
										})))
								.then(Commands.literal("area")
										.then(Commands.literal("none").executes(ctx ->
												result(ctx, editor().editRoom(id(ctx), room -> room.withArea(null), id(ctx) + " détachée de sa zone."))))
										.then(Commands.argument("area", StringArgumentType.word()).suggests(suggest(ctx -> areaIds())).executes(ctx -> {
											String area = StringArgumentType.getString(ctx, "area");
											return result(ctx, editor().editRoom(id(ctx), room -> room.withArea(area), id(ctx) + " rattachée à " + area + "."));
										})))
								.then(Commands.literal("bounds")
										.then(Commands.argument("from", BlockPosArgument.blockPos())
												.then(Commands.argument("to", BlockPosArgument.blockPos()).executes(ctx -> {
													BlockBox box = box(ctx);
													return result(ctx, editor().editRoom(id(ctx), room -> room.withBounds(box), "Limites de " + id(ctx) + " modifiées."));
												}))))
								.then(Commands.literal("name")
										.then(Commands.argument("name", StringArgumentType.greedyString()).executes(ctx -> {
											String name = StringArgumentType.getString(ctx, "name");
											return result(ctx, editor().editRoom(id(ctx), room -> room.withName(name), "Pièce " + id(ctx) + " renommée."));
										})))));
	}

	LiteralArgumentBuilder<CommandSourceStack> marker() {
		return Commands.literal("marker")
				.then(Commands.literal("create")
						.then(Commands.argument("type", StringArgumentType.word()).suggests(suggestEnum(MarkerType.class))
								.then(Commands.argument("id", StringArgumentType.word())
										.executes(ctx -> createMarker(ctx, null, false))
										.then(Commands.literal("--target").executes(ctx -> createMarker(ctx, null, true)))
										.then(Commands.argument("subtype", StringArgumentType.word()).suggests(suggestEnum(TerminalType.class))
												.executes(ctx -> createMarker(ctx, StringArgumentType.getString(ctx, "subtype"), false))
												.then(Commands.literal("--target").executes(ctx ->
														createMarker(ctx, StringArgumentType.getString(ctx, "subtype"), true)))))))
				.then(Commands.literal("remove")
						.then(Commands.argument("id", StringArgumentType.word()).suggests(suggest(ctx -> markerIds()))
								.executes(ctx -> result(ctx, editor().removeMarker(id(ctx))))))
				.then(Commands.literal("list")
						.executes(ctx -> list(ctx, null))
						.then(Commands.argument("type", StringArgumentType.word()).suggests(suggestEnum(MarkerType.class))
								.executes(ctx -> list(ctx, parseEnum(MarkerType.class, StringArgumentType.getString(ctx, "type"))))))
				.then(Commands.literal("info")
						.then(Commands.argument("id", StringArgumentType.word()).suggests(suggest(ctx -> markerIds()))
								.executes(this::markerInfo)))
				.then(Commands.literal("edit")
						.then(Commands.argument("id", StringArgumentType.word()).suggests(suggest(ctx -> markerIds()))
								.then(Commands.literal("move")
										.executes(ctx -> moveMarker(ctx, false))
										.then(Commands.literal("--target").executes(ctx -> moveMarker(ctx, true))))
								.then(Commands.literal("room")
										.then(Commands.literal("none").executes(ctx -> result(ctx, editor().setMarkerRoom(id(ctx), null))))
										.then(Commands.argument("room", StringArgumentType.word()).suggests(suggest(ctx -> roomIds()))
												.executes(ctx -> result(ctx, editor().setMarkerRoom(id(ctx), StringArgumentType.getString(ctx, "room"))))))));
	}

	LiteralArgumentBuilder<CommandSourceStack> map() {
		return Commands.literal("map")
				.then(Commands.literal("validate").executes(ctx -> {
					ValidationReport report = mapService().validate(new FabricWorldInspector(ctx.getSource().getServer()));
					report(ctx.getSource(), report, "Carte valide.", "Carte invalide : le lancement d'une partie serait bloqué.");
					if (mapService().isDirty()) {
						colored(ctx.getSource(), "Modifications non sauvegardées.", ChatFormatting.YELLOW);
					}
					return report.hasErrors() ? 0 : 1;
				}))
				.then(Commands.literal("save").executes(ctx -> result(ctx, mapService().save())))
				.then(Commands.literal("reload")
						.executes(ctx -> result(ctx, mapService().reload(false)))
						.then(Commands.literal("confirm").executes(ctx -> result(ctx, mapService().reload(true)))))
				.then(Commands.literal("setgathering").executes(ctx -> {
					requireMapWorld(ctx);
					return result(ctx, editor().setGatheringPoint(playerLocation(ctx)));
				}))
				.then(Commands.literal("tp")
						.then(Commands.argument("target", StringArgumentType.word())
								.suggests(suggest(ctx -> Stream.concat(Stream.of("gathering"),
										Stream.concat(mapService().current().teleports().stream().map(t -> t.id()), roomIds()))))
								.executes(this::teleport)))
				.then(Commands.literal("debug")
						.then(debugLayer("rooms", MapDebugRenderer.Layer.ROOMS))
						.then(debugLayer("markers", MapDebugRenderer.Layer.MARKERS))
						.then(debugLayer("teleports", MapDebugRenderer.Layer.TELEPORTS))
						.then(debugLayer("doors", MapDebugRenderer.Layer.DOORS))
						.then(Commands.literal("all").executes(ctx -> {
							debug.enable(ctx.getSource().getPlayerOrException().getUUID(), EnumSet.allOf(MapDebugRenderer.Layer.class));
							info(ctx.getSource(), "Debug de carte : tout afficher.");
							return 1;
						}))
						.then(Commands.literal("off").executes(ctx -> {
							debug.disable(ctx.getSource().getPlayerOrException().getUUID());
							info(ctx.getSource(), "Debug de carte désactivé.");
							return 1;
						})));
	}

	private LiteralArgumentBuilder<CommandSourceStack> debugLayer(String name, MapDebugRenderer.Layer layer) {
		return Commands.literal(name).executes(ctx -> {
			debug.enable(ctx.getSource().getPlayerOrException().getUUID(), EnumSet.of(layer));
			info(ctx.getSource(), "Debug de carte : " + name + " affiché.");
			return 1;
		});
	}

	private int createMarker(CommandContext<CommandSourceStack> ctx, String subtype, boolean target) throws CommandSyntaxException {
		MarkerType type = parseEnum(MarkerType.class, StringArgumentType.getString(ctx, "type"));
		if (type == null) {
			ctx.getSource().sendFailure(Component.literal("Type inconnu. Types : TERMINAL, CAMERA, TELEPORT, DOOR, OBJECT, SPAWN."));
			return 0;
		}
		TerminalType terminalType = null;
		if (subtype != null) {
			terminalType = parseEnum(TerminalType.class, subtype);
			if (terminalType == null) {
				ctx.getSource().sendFailure(Component.literal("Sous-type inconnu : " + subtype + "."));
				return 0;
			}
		}
		requireMapWorld(ctx);
		Optional<MapPosition> block = blockFor(ctx, type, target);
		if (block.isEmpty()) {
			return 0;
		}
		return result(ctx, editor().createMarker(type, id(ctx), terminalType, locationFor(ctx, target, block.get()), block.get()));
	}

	private int moveMarker(CommandContext<CommandSourceStack> ctx, boolean target) throws CommandSyntaxException {
		requireMapWorld(ctx);
		boolean door = mapService().current().door(id(ctx)).isPresent();
		Optional<MapPosition> block = blockFor(ctx, door ? MarkerType.DOOR : MarkerType.OBJECT, target);
		if (block.isEmpty()) {
			return 0;
		}
		return result(ctx, editor().moveMarker(id(ctx), locationFor(ctx, target, block.get()), block.get()));
	}

	/** Door markers need a block: targeted block, or the block at the player's feet. */
	private Optional<MapPosition> blockFor(CommandContext<CommandSourceStack> ctx, MarkerType type, boolean target) throws CommandSyntaxException {
		ServerPlayer player = ctx.getSource().getPlayerOrException();
		if (target) {
			HitResult hit = player.pick(TARGET_DISTANCE, 0.0f, false);
			if (!(hit instanceof BlockHitResult blockHit) || hit.getType() != HitResult.Type.BLOCK) {
				ctx.getSource().sendFailure(Component.literal("Aucun bloc visé à moins de " + (int) TARGET_DISTANCE + " blocs."));
				return Optional.empty();
			}
			BlockPos pos = blockHit.getBlockPos();
			return Optional.of(new MapPosition(pos.getX(), pos.getY(), pos.getZ()));
		}
		return Optional.of(FabricTeleporter.locationOf(player).blockPosition());
	}

	private static MapLocation locationFor(CommandContext<CommandSourceStack> ctx, boolean target, MapPosition block) throws CommandSyntaxException {
		MapLocation here = FabricTeleporter.locationOf(ctx.getSource().getPlayerOrException());
		if (target) {
			return new MapLocation(block.x() + 0.5, block.y() + 1.0, block.z() + 0.5, here.yaw(), here.pitch());
		}
		return here;
	}

	private int list(CommandContext<CommandSourceStack> ctx, MarkerType filter) {
		MapDefinition current = mapService().current();
		CommandSourceStack source = ctx.getSource();
		info(source, "=== Marqueurs de " + current.id() + " ===");
		current.markers().stream().filter(m -> filter == null || m.type() == filter).forEach(m -> info(source,
				m.id() + " : " + m.type() + (m.terminalType() == null ? "" : "/" + m.terminalType()) + " " + format(m.location())
						+ (m.roomId() == null ? "" : " [" + m.roomId() + "]")));
		if (filter == null || filter == MarkerType.DOOR) {
			current.doors().forEach(d -> info(source, d.id() + " : DOOR " + d.position().x() + " " + d.position().y() + " " + d.position().z()
					+ (d.roomId() == null ? "" : " [" + d.roomId() + "]")));
		}
		if (filter == null || filter == MarkerType.TELEPORT) {
			current.teleports().forEach(t -> info(source, t.id() + " : TELEPORT " + format(t.destination())
					+ (t.roomId() == null ? "" : " [" + t.roomId() + "]")));
		}
		return 1;
	}

	private int markerInfo(CommandContext<CommandSourceStack> ctx) {
		MapDefinition current = mapService().current();
		String id = id(ctx);
		Optional<String> text = current.marker(id).map(m -> m.type() + (m.terminalType() == null ? "" : "/" + m.terminalType())
						+ ", position " + format(m.location()) + ", pièce " + (m.roomId() == null ? "aucune" : m.roomId()))
				.or(() -> current.door(id).map(d -> "DOOR, bloc " + d.position().x() + " " + d.position().y() + " " + d.position().z()
						+ ", pièce " + (d.roomId() == null ? "aucune" : d.roomId())))
				.or(() -> current.teleport(id).map(t -> "TELEPORT, destination " + format(t.destination())
						+ ", pièce " + (t.roomId() == null ? "aucune" : t.roomId())));
		if (text.isEmpty()) {
			ctx.getSource().sendFailure(Component.literal("Marqueur inconnu : " + id + "."));
			return 0;
		}
		info(ctx.getSource(), id + " : " + text.get());
		return 1;
	}

	private int teleport(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
		String target = StringArgumentType.getString(ctx, "target");
		Optional<MapLocation> destination = mapService().current().destinationOf(target);
		Optional<ServerLevel> level = new FabricWorldInspector(ctx.getSource().getServer()).level(mapService().current().worldId());
		if (destination.isEmpty() || level.isEmpty()) {
			ctx.getSource().sendFailure(Component.literal("Destination inconnue ou non configurée : " + target + "."));
			return 0;
		}
		FabricTeleporter.teleport(ctx.getSource().getPlayerOrException(), level.get(), destination.get());
		info(ctx.getSource(), "Téléporté vers " + target + ".");
		return 1;
	}

	private void requireMapWorld(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
		ServerPlayer player = ctx.getSource().getPlayerOrException();
		Optional<ServerLevel> level = new FabricWorldInspector(ctx.getSource().getServer()).level(mapService().current().worldId());
		if (level.isPresent() && player.level() != level.get()) {
			colored(ctx.getSource(), "Attention : vous n'êtes pas dans le monde de la carte (" + mapService().current().worldId() + ").",
					ChatFormatting.YELLOW);
		}
	}

	private static MapLocation playerLocation(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
		return FabricTeleporter.locationOf(ctx.getSource().getPlayerOrException());
	}

	private static BlockBox box(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
		BlockPos from = BlockPosArgument.getBlockPos(ctx, "from");
		BlockPos to = BlockPosArgument.getBlockPos(ctx, "to");
		return BlockBox.of(new MapPosition(from.getX(), from.getY(), from.getZ()), new MapPosition(to.getX(), to.getY(), to.getZ()));
	}

	private static String id(CommandContext<CommandSourceStack> ctx) {
		return StringArgumentType.getString(ctx, "id");
	}

	private static String format(MapLocation location) {
		return String.format(java.util.Locale.ROOT, "%.1f %.1f %.1f", location.x(), location.y(), location.z());
	}
}

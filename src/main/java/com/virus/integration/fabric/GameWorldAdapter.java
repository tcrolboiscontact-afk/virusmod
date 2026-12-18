package com.virus.integration.fabric;

import com.virus.core.VirusContext;
import com.virus.core.VirusLog;
import com.virus.game.DoorLockPolicy;
import com.virus.game.GameEngine;
import com.virus.game.GameEvents.*;
import com.virus.game.GamePhase;
import com.virus.game.GameSession;
import com.virus.game.PauseFreeze;
import com.virus.game.RevealMessages;
import com.virus.game.SessionPlayer;
import com.virus.game.rules.EliminationCause;
import com.virus.game.roles.PlayerLocator;
import com.virus.game.roles.Point;
import com.virus.lobby.LobbyMember;
import com.virus.map.MapDefinition;
import com.virus.map.MapLocation;
import com.virus.map.MapPosition;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.slf4j.Logger;

/**
 * Applies the game state to the Minecraft world: game modes, teleports, bedroom doors, titles,
 * timer and end-of-game cleanup (GAME_RULES §4 and §9). Reacts to engine events; holds no rule.
 */
public final class GameWorldAdapter {
	private static final Logger LOGGER = VirusLog.get("world");

	private final VirusContext context;
	/** Players and spectators of the current game, to reset when it ends. */
	private final Set<UUID> members = new HashSet<>();
	private final CorpseService corpses = new CorpseService();
	private final PauseFreeze freeze = new PauseFreeze();
	private MinecraftServer server;
	private UiBridge ui;
	private RoleItems items;
	private VoiceBridge voice;
	private SkinBridge skins;
	private int ticks;

	public GameWorldAdapter(VirusContext context) {
		this.context = context;
		context.events().subscribe(GameStartedEvent.class, event -> onGameStarted());
		context.events().subscribe(GameRestoredEvent.class, event -> onGameRestored());
		context.events().subscribe(GamePhaseChangedEvent.class, this::onPhaseChanged);
		context.events().subscribe(NightStartedEvent.class, event -> onNightStarted());
		context.events().subscribe(NightEndedEvent.class, event -> broadcast("Les portes des chambres sont déverrouillées.", ChatFormatting.GRAY));
		context.events().subscribe(GamePausedEvent.class, event -> broadcast("Partie en pause.", ChatFormatting.YELLOW));
		context.events().subscribe(GameResumedEvent.class, event -> broadcast("Reprise de la partie.", ChatFormatting.GREEN));
		context.events().subscribe(GameFinishedEvent.class, this::onGameFinished);
		context.events().subscribe(PublicAnnouncementEvent.class, event -> event.lines().forEach(line -> broadcast(line, ChatFormatting.GOLD)));
		context.events().subscribe(PrivateNoticeEvent.class, this::onPrivateNotice);
		context.events().subscribe(PlayerEliminatedEvent.class, this::onPlayerEliminated);
		context.events().subscribe(FinalRevealEvent.class, event -> event.lines().forEach(line -> broadcast(line, ChatFormatting.GOLD)));
		context.events().subscribe(AnnouncementStartedEvent.class, event -> corpses.removeAll());
	}

	/** Wires the interface bridge and the role items (created after this adapter). */
	public void bind(UiBridge bridge, RoleItems roleItems, VoiceBridge voiceBridge, SkinBridge skinBridge) {
		this.ui = bridge;
		this.items = roleItems;
		this.voice = voiceBridge;
		this.skins = skinBridge;
	}

	public void attach(MinecraftServer minecraftServer) {
		this.server = minecraftServer;
		context.roleWorld().setLocator(this::locate);
	}

	MinecraftServer server() {
		return server;
	}

	public void detach() {
		context.roleWorld().setLocator(PlayerLocator.NONE);
		this.server = null;
	}

	/** Position of an online player standing in the game map's world (role proximity checks). */
	private Optional<Point> locate(UUID playerId) {
		Optional<ServerLevel> level = mapLevel();
		return online(playerId)
				.filter(player -> level.isPresent() && player.level() == level.get())
				.map(player -> new Point(player.getX(), player.getY(), player.getZ()));
	}

	private GameEngine engine() {
		return context.engine();
	}

	Optional<ServerPlayer> online(UUID id) {
		return server == null ? Optional.empty() : Optional.ofNullable(server.getPlayerList().getPlayer(id));
	}

	Optional<ServerLevel> mapLevel() {
		return server == null ? Optional.empty() : new FabricWorldInspector(server).level(context.map().current().worldId());
	}

	// ----- game lifecycle -----

	private void onGameStarted() {
		GameSession session = engine().session().orElseThrow();
		for (SessionPlayer player : session.players()) {
			online(player.id()).ifPresent(serverPlayer -> {
				members.add(player.id());
				resetPlayer(serverPlayer);
				serverPlayer.setGameMode(GameType.ADVENTURE);
				teleportToGathering(serverPlayer);
				sendReveal(session, player, serverPlayer);
			});
		}
		for (UUID spectator : session.spectators()) {
			online(spectator).ifPresent(serverPlayer -> {
				members.add(spectator);
				serverPlayer.setGameMode(GameType.SPECTATOR);
				teleportToGathering(serverPlayer);
			});
		}
		broadcast(RevealMessages.numbers(session), ChatFormatting.AQUA);
	}

	/** A saved game resumed (GAME_FLOW §11): lobby locked again, online players get their place back. */
	private void onGameRestored() {
		GameSession session = engine().session().orElseThrow();
		java.util.Map<UUID, String> bedrooms = new java.util.HashMap<>();
		List<LobbyMember> participants = new java.util.ArrayList<>();
		for (SessionPlayer player : session.circle()) {
			participants.add(new LobbyMember(player.id(), player.name(), false, player.number()));
			if (player.bedroomId() != null) {
				bedrooms.put(player.id(), player.bedroomId());
			}
		}
		List<LobbyMember> spectators = session.spectators().stream().map(id -> new LobbyMember(id, "", false, 0)).toList();
		context.lobby().lockForRecovery(new com.virus.lobby.LaunchPlan(participants, spectators, bedrooms));
		broadcastAll("Reprise de la partie sauvegardée (" + session.phase() + ", jour " + session.day() + ").");
		if (server != null) {
			for (ServerPlayer player : List.copyOf(server.getPlayerList().getPlayers())) {
				onJoin(player, engine().onPlayerConnected(player.getUUID()));
			}
		}
	}

	private void sendReveal(GameSession session, SessionPlayer player, ServerPlayer serverPlayer) {
		serverPlayer.sendSystemMessage(Component.literal("=== Révélation privée ===").withStyle(ChatFormatting.GOLD));
		for (String line : RevealMessages.forPlayer(session, player)) {
			serverPlayer.sendSystemMessage(Component.literal(line));
		}
		long minimum = session.settings().revealMinimumMillis() / 1000;
		serverPlayer.sendSystemMessage(Component.literal("Après " + minimum + " s de lecture, confirmez avec « /virus confirm ».")
				.withStyle(ChatFormatting.GRAY));
	}

	private void onGameFinished(GameFinishedEvent event) {
		corpses.removeAll();
		List<ServerPlayer> players = server == null ? List.of() : server.getPlayerList().getPlayers();
		for (ServerPlayer player : players) {
			if (members.remove(player.getUUID())) {
				resetPlayer(player);
				// Decision 2026-12-09: everyone returns to adventure mode after a game.
				player.setGameMode(GameType.ADVENTURE);
				teleportToGathering(player);
			}
		}
		members.clear();
		context.lobby().reopen(players.stream()
				.map(player -> new LobbyMember(player.getUUID(), player.getName().getString(), false, 0)).toList());
		broadcastAll("Partie terminée (" + event.reason() + "). Retour au lobby.");
	}

	private void onPrivateNotice(PrivateNoticeEvent event) {
		Component component = Component.literal("[VIRUS] " + event.text()).withStyle(ChatFormatting.RED);
		event.recipients().forEach(id -> online(id).ifPresent(player -> player.sendSystemMessage(component)));
	}

	/** An eliminated player keeps watching the game as a spectator (GAME_RULES §4). */
	private void onPlayerEliminated(PlayerEliminatedEvent event) {
		online(event.playerId()).ifPresent(player -> {
			// GAME_RULES §6: a shot victim leaves a body until the end-of-day announcements.
			if (event.cause() != EliminationCause.VIRUS) {
				corpses.spawn(player, skins == null ? Optional.empty() : skins.bodyProfile(player.getUUID()));
			}
			resetPlayer(player);
			player.setGameMode(GameType.SPECTATOR);
			player.sendSystemMessage(Component.literal("[VIRUS] Vous êtes éliminé. Vous suivez la suite en spectateur.")
					.withStyle(ChatFormatting.DARK_RED));
		});
	}

	/** GAME_RULES §9: inventory, health, hunger, saturation, effects and XP are reset. */
	private static void resetPlayer(ServerPlayer player) {
		player.getInventory().clearContent();
		player.removeAllEffects();
		player.setHealth(player.getMaxHealth());
		player.getFoodData().setFoodLevel(20);
		player.getFoodData().setSaturation(5.0f);
		player.setExperienceLevels(0);
		player.setExperiencePoints(0);
	}

	// ----- phases -----

	private void onPhaseChanged(GamePhaseChangedEvent event) {
		String title = switch (event.to()) {
			case REVEAL -> "Révélation";
			case INTRODUCTION -> "Introduction";
			case NIGHT -> "Nuit " + event.day();
			case DAY -> "Jour " + event.day();
			case ANNOUNCEMENTS -> "Annonces";
			case FINISHED -> "Fin de partie";
		};
		String subtitle = switch (event.to()) {
			case REVEAL -> "Découvrez votre rôle";
			case INTRODUCTION -> "Présentation publique";
			case NIGHT -> "Retour en chambre, portes verrouillées";
			case DAY -> "Les portes sont ouvertes";
			case ANNOUNCEMENTS -> "Fin de la journée";
			case FINISHED -> "Révélation finale";
		};
		forEachSessionMember(player -> {
			player.connection.send(new ClientboundSetTitlesAnimationPacket(10, 50, 10));
			player.connection.send(new ClientboundSetTitleTextPacket(Component.literal(title).withStyle(ChatFormatting.GOLD)));
			player.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal(subtitle)));
		});
	}

	private void onNightStarted() {
		closeBedroomDoors();
		GameSession session = engine().session().orElseThrow();
		for (SessionPlayer player : session.players()) {
			if (player.alive()) {
				online(player.id()).ifPresent(serverPlayer -> teleportToBedroom(player, serverPlayer));
			}
		}
	}

	private void closeBedroomDoors() {
		mapLevel().ifPresent(level -> {
			for (MapPosition door : DoorLockPolicy.bedroomDoors(context.map().current())) {
				BlockPos pos = new BlockPos(door.x(), door.y(), door.z());
				BlockState state = level.getBlockState(pos);
				if (state.hasProperty(BlockStateProperties.OPEN) && state.getValue(BlockStateProperties.OPEN)) {
					level.setBlock(pos, state.setValue(BlockStateProperties.OPEN, false), Block.UPDATE_ALL);
				}
			}
		});
	}

	private void teleportToBedroom(SessionPlayer player, ServerPlayer serverPlayer) {
		MapDefinition map = context.map().current();
		Optional<MapLocation> spawn = map.room(player.bedroomId()).map(room -> room.spawn());
		Optional<ServerLevel> level = mapLevel();
		if (spawn.isPresent() && level.isPresent()) {
			FabricTeleporter.teleport(serverPlayer, level.get(), spawn.get());
		} else {
			LOGGER.warn("Bedroom {} has no usable spawn", player.bedroomId());
		}
	}

	private void teleportToGathering(ServerPlayer player) {
		MapLocation gathering = context.map().current().gatheringPoint();
		Optional<ServerLevel> level = mapLevel();
		if (gathering != null && level.isPresent()) {
			FabricTeleporter.teleport(player, level.get(), gathering);
		}
	}

	// ----- connections -----

	/** Restores a player who joins while a game runs. */
	public void onJoin(ServerPlayer player, GameEngine.ConnectionOutcome outcome) {
		GameSession session = engine().session().orElse(null);
		if (session == null) {
			return;
		}
		members.add(player.getUUID());
		if (outcome == GameEngine.ConnectionOutcome.SPECTATOR) {
			player.setGameMode(GameType.SPECTATOR);
			player.sendSystemMessage(Component.literal("[VIRUS] Une partie est en cours : vous la suivez en spectateur."));
			return;
		}
		SessionPlayer sessionPlayer = session.player(player.getUUID()).orElseThrow();
		player.setGameMode(GameType.ADVENTURE);
		player.sendSystemMessage(Component.literal("[VIRUS] Vous retrouvez votre place dans la partie (n° " + sessionPlayer.number() + ")."));
		if (session.phase() == GamePhase.REVEAL) {
			sendReveal(session, sessionPlayer, player);
		} else if (session.phase() == GamePhase.NIGHT) {
			teleportToBedroom(sessionPlayer, player);
		}
	}

	// ----- per tick -----

	public void tick() {
		if (voice != null) {
			voice.tick();
		}
		if (server == null || !engine().isRunning()) {
			freeze.clear();
			return;
		}
		holdPausedPlayers();
		ui.tick();
		if (++ticks % 20 != 0) {
			return;
		}
		GameSession session = engine().session().orElseThrow();
		ui.tickSecond();
		items.sync();
		// GAME_RULES §6: no hunger during the game.
		for (SessionPlayer player : session.players()) {
			online(player.id()).ifPresent(serverPlayer -> serverPlayer.getFoodData().setFoodLevel(20));
		}
	}

	/** GAME_FLOW §12: living participants cannot move during a pause (checked every tick). */
	private void holdPausedPlayers() {
		if (!engine().paused()) {
			if (!freeze.isEmpty()) {
				freeze.clear();
			}
			return;
		}
		GameSession session = engine().session().orElseThrow();
		for (SessionPlayer player : session.players()) {
			if (!PauseFreeze.applies(session, true, player.id())) {
				freeze.release(player.id());
				continue;
			}
			Optional<ServerPlayer> online = online(player.id());
			if (online.isEmpty()) {
				freeze.release(player.id());
				continue;
			}
			ServerPlayer serverPlayer = online.get();
			freeze.correction(player.id(), FabricTeleporter.locationOf(serverPlayer)).ifPresent(anchor -> {
				FabricTeleporter.teleport(serverPlayer, (ServerLevel) serverPlayer.level(), anchor);
				serverPlayer.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
			});
		}
	}

	// ----- protections -----

	/** True when the block at {@code pos} is a locked bedroom door (both halves of a door are covered). */
	public boolean isLockedDoor(ServerLevel level, BlockPos pos) {
		Optional<GameSession> session = engine().session();
		if (session.isEmpty() || !DoorLockPolicy.doorsLocked(session.get())) {
			return false;
		}
		if (mapLevel().filter(mapLevel -> mapLevel == level).isEmpty()) {
			return false;
		}
		Set<MapPosition> doors = DoorLockPolicy.bedroomDoors(context.map().current());
		return doors.contains(new MapPosition(pos.getX(), pos.getY(), pos.getZ()))
				|| doors.contains(new MapPosition(pos.getX(), pos.getY() - 1, pos.getZ()));
	}

	/** GAME_RULES §6: no vanilla damage for game members while a game runs. */
	public boolean isProtected(UUID playerId) {
		return engine().session().map(session -> session.isParticipant(playerId) || session.isSpectator(playerId)).orElse(false);
	}

	// ----- messaging -----

	void forEachSessionMember(java.util.function.Consumer<ServerPlayer> action) {
		engine().session().ifPresent(session -> {
			session.players().forEach(player -> online(player.id()).ifPresent(action));
			session.spectators().forEach(id -> online(id).ifPresent(action));
		});
	}

	private void broadcast(String text, ChatFormatting color) {
		Component component = Component.literal("[VIRUS] " + text).withStyle(color);
		forEachSessionMember(player -> player.sendSystemMessage(component));
	}

	private void broadcastAll(String text) {
		if (server != null) {
			server.getPlayerList().broadcastSystemMessage(Component.literal("[VIRUS] " + text), false);
		}
	}
}

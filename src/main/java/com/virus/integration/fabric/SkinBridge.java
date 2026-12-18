package com.virus.integration.fabric;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import com.virus.config.VirusConfig;
import com.virus.core.VirusContext;
import com.virus.core.VirusLog;
import com.virus.cosmetics.SkinAssignmentService;
import com.virus.game.GameEvents.GameRestoredEvent;
import com.virus.game.GameEvents.GameStartedEvent;
import com.virus.game.GameSession;
import com.virus.game.SessionPlayer;
import com.virus.integration.fabric.network.VirusPayloads;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.component.ResolvableProfile;
import org.slf4j.Logger;

/**
 * Roleplay skins (GAMEPLAY_SYSTEMS §18): draws them with {@link SkinAssignmentService} and sends the
 * table to every client, which shows the skin in place of the player's own and the skin's name in
 * place of the player's name in the player list (client mixins). The
 * same skin is given to the body of a shot victim, so the body matches what players saw.
 */
public final class SkinBridge {
	/** Folder of the skin textures, under {@code assets/virus/textures/}. */
	public static final String TEXTURE_FOLDER = "entity/skins/";
	private static final Logger LOGGER = VirusLog.get("skins");

	private final VirusContext context;
	private final SkinAssignmentService skins;
	private MinecraftServer server;

	public SkinBridge(VirusContext context) {
		this.context = context;
		this.skins = new SkinAssignmentService(() -> context.config().current().skins(), new SecureRandom());
		context.events().subscribe(GameStartedEvent.class, event -> dealForGame());
		context.events().subscribe(GameRestoredEvent.class, event -> dealForGame());
	}

	public void attach(MinecraftServer minecraftServer) {
		this.server = minecraftServer;
	}

	public void detach() {
		this.server = null;
	}

	public void onJoin(ServerPlayer player) {
		skins.assign(player.getUUID());
		broadcast();
	}

	/** In the lobby the skin is freed; during a game it is kept for the reconnection. */
	public void onLeave(UUID playerId) {
		if (!context.engine().isRunning()) {
			skins.release(playerId);
		}
		broadcast();
	}

	public Optional<VirusConfig.SkinEntry> skinOf(UUID playerId) {
		return skins.skinOf(playerId);
	}

	/**
	 * Profile of a mannequin showing the roleplay skin of {@code playerId}, without the player's
	 * name or real skin; empty when the player has no roleplay skin.
	 */
	Optional<ResolvableProfile> bodyProfile(UUID playerId) {
		return skinOf(playerId).flatMap(skin -> {
			JsonObject json = new JsonObject();
			json.addProperty("texture", "virus:" + TEXTURE_FOLDER + skin.texture());
			json.addProperty("model", skin.model() == VirusConfig.SkinModel.SLIM ? "slim" : "wide");
			Optional<ResolvableProfile> profile = ResolvableProfile.CODEC.parse(JsonOps.INSTANCE, json)
					.resultOrPartial(error -> LOGGER.warn("Cannot build the body profile of skin {}: {}", skin.id(), error));
			return profile;
		});
	}

	private void dealForGame() {
		context.engine().session().ifPresent(session -> {
			skins.dealForGame(session.id(), numbers(session));
			broadcast();
		});
	}

	private static Map<UUID, Integer> numbers(GameSession session) {
		Map<UUID, Integer> numbers = new HashMap<>();
		for (SessionPlayer player : session.players()) {
			numbers.put(player.id(), player.number());
		}
		return numbers;
	}

	/** Sends the whole table to every connected player (12 entries at most in practice). */
	void broadcast() {
		if (server == null) {
			return;
		}
		List<UUID> players = new ArrayList<>();
		List<String> textures = new ArrayList<>();
		List<Boolean> slim = new ArrayList<>();
		List<String> names = new ArrayList<>();
		for (ServerPlayer online : server.getPlayerList().getPlayers()) {
			skins.skinOf(online.getUUID()).ifPresent(skin -> {
				players.add(online.getUUID());
				textures.add(skin.texture());
				slim.add(skin.model() == VirusConfig.SkinModel.SLIM);
				names.add(skin.name());
			});
		}
		VirusPayloads.Skins payload = new VirusPayloads.Skins(players, textures, slim, names);
		for (ServerPlayer online : server.getPlayerList().getPlayers()) {
			UiBridge.send(online, payload);
		}
	}
}

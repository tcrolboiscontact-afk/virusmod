package com.virus.integration.fabric;

import com.virus.config.VirusConfig;
import com.virus.core.VirusContext;
import com.virus.core.VirusLog;
import java.util.List;
import java.util.Set;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.ServerScoreboard;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Team;
import org.slf4j.Logger;

/**
 * Lobby and game atmosphere (GAMEPLAY_SYSTEMS §18): no name above players' heads (a scoreboard team
 * whose name tags are never shown) and no mob spawns (world game rules, plus a refusal of the
 * spawns those rules do not cover, such as breeding or iron golems).
 */
public final class WorldRules {
	/** Scoreboard team holding every player while names are hidden. */
	public static final String HIDDEN_NAMES_TEAM = "virus_hidden";
	private static final Logger LOGGER = VirusLog.get("world");

	/** Spawn game rules turned off. */
	private static final List<GameRule<Boolean>> SPAWN_RULES = List.of(
			GameRules.SPAWN_MOBS, GameRules.SPAWN_MONSTERS, GameRules.SPAWN_PATROLS, GameRules.SPAWN_PHANTOMS,
			GameRules.SPAWN_WANDERING_TRADERS, GameRules.SPAWN_WARDENS, GameRules.SPAWNER_BLOCKS_WORK, GameRules.RAIDS);

	/** Mob arrivals still allowed: saved mobs, dimension changes and deliberate spawns (commands, eggs in creative). */
	private static final Set<EntitySpawnReason> KEPT_REASONS = Set.of(
			EntitySpawnReason.LOAD, EntitySpawnReason.DIMENSION_TRAVEL, EntitySpawnReason.COMMAND,
			EntitySpawnReason.SPAWN_ITEM_USE, EntitySpawnReason.BUCKET);

	private final VirusContext context;

	public WorldRules(VirusContext context) {
		this.context = context;
	}

	private VirusConfig.WorldConfig config() {
		return context.config().current().world();
	}

	/** Applied at server start (the game rules are saved with the world). */
	public void onServerStarted(MinecraftServer server) {
		if (config().disableMobSpawning()) {
			GameRules rules = server.getGameRules();
			for (GameRule<Boolean> rule : SPAWN_RULES) {
				if (Boolean.TRUE.equals(rules.get(rule))) {
					rules.set(rule, false, server);
				}
			}
			LOGGER.info("Mob spawning disabled (world game rules)");
		}
		hiddenNamesTeam(server);
	}

	/** Puts a joining player in (or out of) the team that hides name tags. */
	public void onJoin(MinecraftServer server, ServerPlayer player) {
		ServerScoreboard scoreboard = server.getScoreboard();
		String name = player.getScoreboardName();
		PlayerTeam team = hiddenNamesTeam(server);
		if (config().hideNameTags()) {
			if (scoreboard.getPlayersTeam(name) != team) {
				scoreboard.addPlayerToTeam(name, team);
			}
		} else if (scoreboard.getPlayersTeam(name) == team) {
			scoreboard.removePlayerFromTeam(name, team);
		}
	}

	private static PlayerTeam hiddenNamesTeam(MinecraftServer server) {
		ServerScoreboard scoreboard = server.getScoreboard();
		PlayerTeam team = scoreboard.getPlayerTeam(HIDDEN_NAMES_TEAM);
		if (team == null) {
			team = scoreboard.addPlayerTeam(HIDDEN_NAMES_TEAM);
		}
		if (team.getNameTagVisibility() != Team.Visibility.NEVER) {
			team.setNameTagVisibility(Team.Visibility.NEVER);
		}
		return team;
	}

	/** False for a mob arriving by a natural way (spawn, breeding, conversion, summon…) while spawns are off. */
	public boolean allowsLoad(Entity entity, EntitySpawnReason reason) {
		return !(entity instanceof Mob) || !config().disableMobSpawning() || reason == null || KEPT_REASONS.contains(reason);
	}
}

package com.virus.cosmetics;

import com.virus.config.ConfigLimits;
import com.virus.config.VirusConfig;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Draws a roleplay skin for each player (GAMEPLAY_SYSTEMS §18). In the lobby a skin is drawn at
 * random among the least used ones, so players get distinct skins while there are enough. When a
 * game starts, skins are dealt again from a shuffle seeded by the session id and indexed by the
 * public number: every participant gets a distinct skin (12 skins, 12 players at most) and the
 * same draw is found again after a saved game is resumed, without storing anything.
 *
 * <p>Pure Java, no Minecraft dependency. Not thread-safe: server thread only.
 */
public final class SkinAssignmentService {
	private final Supplier<VirusConfig.SkinsConfig> config;
	private final Random random;
	private final Map<UUID, VirusConfig.SkinEntry> assignments = new LinkedHashMap<>();

	public SkinAssignmentService(Supplier<VirusConfig.SkinsConfig> config, Random random) {
		this.config = Objects.requireNonNull(config, "config");
		this.random = Objects.requireNonNull(random, "random");
	}

	/** Skins in use: the configured list, capped at {@link ConfigLimits#SKIN_COUNT}; empty when disabled. */
	public List<VirusConfig.SkinEntry> pool() {
		VirusConfig.SkinsConfig skins = config.get();
		if (!skins.enabled()) {
			return List.of();
		}
		return skins.list().subList(0, Math.min(skins.list().size(), ConfigLimits.SKIN_COUNT));
	}

	public boolean enabled() {
		return !pool().isEmpty();
	}

	/**
	 * Gives a skin to a player who joins. A player who already has one keeps it (reconnection during
	 * a game). Returns empty when skins are disabled.
	 */
	public Optional<VirusConfig.SkinEntry> assign(UUID playerId) {
		List<VirusConfig.SkinEntry> pool = pool();
		if (pool.isEmpty()) {
			return Optional.empty();
		}
		VirusConfig.SkinEntry current = assignments.get(playerId);
		if (current != null && pool.contains(current)) {
			return Optional.of(current);
		}
		Map<String, Integer> uses = new HashMap<>();
		assignments.values().forEach(skin -> uses.merge(skin.id(), 1, Integer::sum));
		int fewest = pool.stream().mapToInt(skin -> uses.getOrDefault(skin.id(), 0)).min().orElse(0);
		List<VirusConfig.SkinEntry> candidates = pool.stream()
				.filter(skin -> uses.getOrDefault(skin.id(), 0) == fewest)
				.toList();
		VirusConfig.SkinEntry drawn = candidates.get(random.nextInt(candidates.size()));
		assignments.put(playerId, drawn);
		return Optional.of(drawn);
	}

	/** Frees the skin of a player who left the lobby (no game running). */
	public void release(UUID playerId) {
		assignments.remove(playerId);
	}

	/**
	 * Deals the skins of a game: participant number {@code n} gets the {@code n}-th skin of a shuffle
	 * seeded by the session id. Distinct for up to {@link ConfigLimits#SKIN_COUNT} players.
	 *
	 * @param numbers public number (1-based) of each participant
	 */
	public void dealForGame(UUID sessionId, Map<UUID, Integer> numbers) {
		List<VirusConfig.SkinEntry> pool = pool();
		if (pool.isEmpty()) {
			return;
		}
		List<VirusConfig.SkinEntry> deck = new ArrayList<>(pool);
		Collections.shuffle(deck, new Random(sessionId.getMostSignificantBits() ^ sessionId.getLeastSignificantBits()));
		numbers.forEach((playerId, number) ->
				assignments.put(playerId, deck.get(Math.floorMod(number - 1, deck.size()))));
	}

	public Optional<VirusConfig.SkinEntry> skinOf(UUID playerId) {
		return Optional.ofNullable(assignments.get(playerId)).filter(pool()::contains);
	}

	/** Current skin of every player, for the clients. */
	public Map<UUID, VirusConfig.SkinEntry> snapshot() {
		Map<UUID, VirusConfig.SkinEntry> copy = new LinkedHashMap<>();
		List<VirusConfig.SkinEntry> pool = pool();
		assignments.forEach((id, skin) -> {
			if (pool.contains(skin)) {
				copy.put(id, skin);
			}
		});
		return Collections.unmodifiableMap(copy);
	}
}

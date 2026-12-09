package com.virus.game;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * The single game of the server (ADR-004). Mutable, owned by {@link GameEngine}, server thread only.
 */
public final class GameSession {
	private final UUID id;
	private final GameSettings settings;
	private final Map<UUID, SessionPlayer> players = new LinkedHashMap<>();
	private final List<UUID> spectators;
	private GamePhase phase = GamePhase.REVEAL;
	private int day;

	GameSession(UUID id, GameSettings settings, List<SessionPlayer> players, List<UUID> spectators) {
		this.id = id;
		this.settings = settings;
		players.forEach(player -> this.players.put(player.id(), player));
		this.spectators = new ArrayList<>(spectators);
	}

	public UUID id() {
		return id;
	}

	public GameSettings settings() {
		return settings;
	}

	public GamePhase phase() {
		return phase;
	}

	/** Night N and day N share the same number; 0 during reveal and introduction. */
	public int day() {
		return day;
	}

	public Collection<SessionPlayer> players() {
		return List.copyOf(players.values());
	}

	public Optional<SessionPlayer> player(UUID playerId) {
		return Optional.ofNullable(players.get(playerId));
	}

	public boolean isParticipant(UUID playerId) {
		return players.containsKey(playerId);
	}

	public List<UUID> spectators() {
		return List.copyOf(spectators);
	}

	public boolean isSpectator(UUID playerId) {
		return spectators.contains(playerId) || player(playerId).map(player -> !player.alive()).orElse(false);
	}

	void addSpectator(UUID playerId) {
		if (!spectators.contains(playerId) && !players.containsKey(playerId)) {
			spectators.add(playerId);
		}
	}

	/** Players ordered by their public number (the infection circle). */
	public java.util.List<SessionPlayer> circle() {
		return players.values().stream().sorted(java.util.Comparator.comparingInt(SessionPlayer::number)).toList();
	}

	public Optional<SessionPlayer> playerByNumber(int number) {
		return players.values().stream().filter(player -> player.number() == number).findFirst();
	}

	/** @return false when the player was already eliminated (eliminations are idempotent) */
	public boolean eliminate(UUID playerId) {
		SessionPlayer player = players.get(playerId);
		if (player == null || !player.alive()) {
			return false;
		}
		players.put(playerId, player.eliminated());
		return true;
	}

	void update(SessionPlayer player) {
		players.put(player.id(), player);
	}

	void setPhase(GamePhase newPhase, int newDay) {
		phase = newPhase;
		day = newDay;
	}
}

package com.virus.game;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import com.virus.game.state.State;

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

	// ----------------------------------------------------------------- saved state (phase 8)

	Map<String, Object> exportState() {
		Map<String, Object> state = State.map();
		state.put("id", id.toString());
		state.put("phase", phase.name());
		state.put("day", day);
		Map<String, Object> durations = State.map();
		durations.put("reveal_minimum", settings.revealMinimumMillis());
		durations.put("reveal_timeout", settings.revealTimeoutMillis());
		durations.put("introduction", settings.introductionMillis());
		durations.put("night", settings.nightMillis());
		durations.put("day", settings.dayMillis());
		durations.put("announcements", settings.announcementMillis());
		state.put("settings", durations);
		List<Map<String, Object>> list = new ArrayList<>();
		for (SessionPlayer player : circle()) {
			Map<String, Object> entry = State.map();
			entry.put("id", player.id().toString());
			entry.put("name", player.name());
			entry.put("number", player.number());
			entry.put("role", player.role().name());
			entry.put("carrier", player.antibodyCarrier());
			entry.put("bedroom", player.bedroomId());
			entry.put("life", player.life().name());
			entry.put("reveal_confirmed", player.revealConfirmed());
			list.add(entry);
		}
		state.put("players", list);
		state.put("spectators", spectators.stream().map(UUID::toString).toList());
		return state;
	}

	/** Every player comes back disconnected: they reconnect one by one (GAME_FLOW §11). */
	static GameSession restore(Map<String, Object> state) {
		Map<String, Object> durations = State.section(state, "settings");
		GameSettings settings = new GameSettings(State.longValue(durations, "reveal_minimum"),
				State.longValue(durations, "reveal_timeout"), State.longValue(durations, "introduction"),
				State.longValue(durations, "night"), State.longValue(durations, "day"), State.longValue(durations, "announcements"));
		List<SessionPlayer> players = new ArrayList<>();
		for (Map<String, Object> entry : State.sections(state, "players")) {
			players.add(new SessionPlayer(State.uuid(entry, "id"), State.string(entry, "name"), State.integer(entry, "number"),
					State.enumValue(entry, "role", Role.class), State.bool(entry, "carrier"), State.optionalString(entry, "bedroom"),
					State.enumValue(entry, "life", LifeState.class), ConnectionState.DISCONNECTED, State.bool(entry, "reveal_confirmed")));
		}
		if (players.isEmpty()) {
			throw new IllegalArgumentException("Saved game without players");
		}
		GameSession session = new GameSession(State.uuid(state, "id"), settings, players, State.uuids(state, "spectators"));
		session.setPhase(State.enumValue(state, "phase", GamePhase.class), State.integer(state, "day"));
		return session;
	}
}

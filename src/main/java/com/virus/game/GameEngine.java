package com.virus.game;

import com.virus.core.VirusLog;
import com.virus.core.event.EventBus;
import com.virus.game.GameEvents.*;
import com.virus.lobby.LaunchPlan;
import com.virus.lobby.LobbyMember;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;

/**
 * Coordinates the single game: creation from a launch plan, phase transitions driven by the
 * {@link GameClock}, pause, reveal confirmations, connections and the host stop. Server thread only.
 *
 * <p>Sequence (GAME_FLOW): REVEAL → INTRODUCTION → NIGHT 1 → DAY 1 → ANNOUNCEMENTS 1 → NIGHT 2 → …
 * Infection, eliminations and victories arrive in roadmap phase 4.
 */
public final class GameEngine {
	private static final Logger LOGGER = VirusLog.get("game");

	private final EventBus events;
	private final GameClock clock;
	private final RoleAssignmentService roles;

	private GameSession session;
	private boolean pauseRequested;

	public GameEngine(EventBus events, TimeSource time, RoleAssignmentService roles) {
		this.events = events;
		this.clock = new GameClock(time);
		this.roles = roles;
	}

	public Optional<GameSession> session() {
		return Optional.ofNullable(session);
	}

	public boolean isRunning() {
		return session != null;
	}

	public GameClock clock() {
		return clock;
	}

	public boolean paused() {
		return clock.paused();
	}

	public boolean pauseRequested() {
		return pauseRequested;
	}

	/** GAME_FLOW §2 steps 3 to 7 and 10: creates the session and opens the private reveal. */
	public GameSession start(LaunchPlan plan, GameSettings settings) {
		if (session != null) {
			throw new IllegalStateException("A game is already running");
		}
		List<SessionPlayer> players = roles.assign(plan.participants(), plan.bedrooms());
		session = new GameSession(UUID.randomUUID(), settings, players, plan.spectators().stream().map(LobbyMember::id).toList());
		pauseRequested = false;
		if (clock.paused()) {
			clock.resume();
		}
		LOGGER.info("Game {} created: {} players, {} spectators", session.id(), players.size(), plan.spectators().size());
		events.post(new GameSessionCreatedEvent(session.id()));
		clock.startPhase(settings.durationOf(GamePhase.REVEAL));
		events.post(new GameStartedEvent(session.id()));
		events.post(new GamePhaseChangedEvent(session.id(), null, GamePhase.REVEAL, 0));
		return session;
	}

	/** Call once per server tick. */
	public void tick() {
		if (session == null) {
			return;
		}
		clock.advance();
		// A long freeze can cross several short phases: catch up in order.
		int guard = 0;
		while (session != null && !clock.paused() && clock.expired() && guard++ < 16) {
			next(clock.overrunMillis());
		}
	}

	/** Moves to the following phase, as if the current one had expired. */
	private void next(long carryMillis) {
		GamePhase phase = session.phase();
		int day = session.day();
		switch (phase) {
			case REVEAL -> enter(GamePhase.INTRODUCTION, 0, carryMillis);
			case INTRODUCTION -> enter(GamePhase.NIGHT, 1, carryMillis);
			case NIGHT -> enter(GamePhase.DAY, day, carryMillis);
			case DAY -> enter(GamePhase.ANNOUNCEMENTS, day, carryMillis);
			case ANNOUNCEMENTS -> enter(GamePhase.NIGHT, day + 1, carryMillis);
		}
	}

	private void enter(GamePhase target, int day, long carryMillis) {
		GamePhase from = session.phase();
		int fromDay = session.day();
		switch (from) {
			case NIGHT -> events.post(new NightEndedEvent(session.id(), fromDay));
			case DAY -> events.post(new DayEndedEvent(session.id(), fromDay));
			case ANNOUNCEMENTS -> events.post(new AnnouncementEndedEvent(session.id(), fromDay));
			default -> {
			}
		}
		session.setPhase(target, day);
		clock.startPhaseWithCarry(session.settings().durationOf(target), carryMillis);
		LOGGER.info("Phase {} (day {})", target, day);
		events.post(new GamePhaseChangedEvent(session.id(), from, target, day));
		switch (target) {
			case NIGHT -> events.post(new NightStartedEvent(session.id(), day));
			case DAY -> events.post(new DayStartedEvent(session.id(), day));
			case ANNOUNCEMENTS -> events.post(new AnnouncementStartedEvent(session.id(), day));
			default -> {
			}
		}
		// GAME_FLOW §12: a pause requested during announcements takes effect when they end.
		if (from == GamePhase.ANNOUNCEMENTS && pauseRequested) {
			pauseRequested = false;
			clock.pause();
			events.post(new GamePausedEvent(session.id()));
		}
	}

	/** GAME_FLOW §3: a player confirms the reveal once the minimum reading time has passed. */
	public RevealOutcome confirmReveal(UUID playerId) {
		if (session == null || session.phase() != GamePhase.REVEAL) {
			return RevealOutcome.NOT_IN_REVEAL;
		}
		Optional<SessionPlayer> player = session.player(playerId);
		if (player.isEmpty()) {
			return RevealOutcome.NOT_A_PLAYER;
		}
		if (clock.elapsedMillis() < session.settings().revealMinimumMillis()) {
			return RevealOutcome.TOO_EARLY;
		}
		if (!player.get().revealConfirmed()) {
			session.update(player.get().withRevealConfirmed());
		}
		if (session.players().stream().allMatch(SessionPlayer::revealConfirmed) && !clock.paused()) {
			next(0);
		}
		return RevealOutcome.CONFIRMED;
	}

	/** GAME_FLOW §4: a host can skip the public introduction. */
	public boolean skipIntroduction() {
		if (session == null || session.phase() != GamePhase.INTRODUCTION || clock.paused()) {
			return false;
		}
		next(0);
		return true;
	}

	/** GAME_FLOW §12: host only; during announcements the pause waits for their end. */
	public PauseOutcome pause() {
		if (session == null) {
			return PauseOutcome.NO_GAME;
		}
		if (clock.paused() || pauseRequested) {
			return PauseOutcome.ALREADY_PAUSED;
		}
		if (session.phase() == GamePhase.ANNOUNCEMENTS) {
			pauseRequested = true;
			return PauseOutcome.DEFERRED;
		}
		clock.pause();
		events.post(new GamePausedEvent(session.id()));
		return PauseOutcome.PAUSED;
	}

	public boolean resume() {
		if (session == null) {
			return false;
		}
		if (pauseRequested) {
			pauseRequested = false;
			return true;
		}
		if (!clock.paused()) {
			return false;
		}
		clock.resume();
		events.post(new GameResumedEvent(session.id()));
		if (session.phase() == GamePhase.REVEAL && session.players().stream().allMatch(SessionPlayer::revealConfirmed)) {
			next(0);
		}
		return true;
	}

	/** Ends the game without a winner (host stop). Victories arrive in phase 4. */
	public boolean stop(String reason) {
		if (session == null) {
			return false;
		}
		UUID id = session.id();
		LOGGER.info("Game {} finished: {}", id, reason);
		events.post(new GameFinishedEvent(id, reason));
		session = null;
		pauseRequested = false;
		if (clock.paused()) {
			clock.resume();
		}
		return true;
	}

	/**
	 * A player connects while a game runs. Participants keep everything (GAMEPLAY_SYSTEMS §4);
	 * anyone else becomes a spectator.
	 */
	public ConnectionOutcome onPlayerConnected(UUID playerId) {
		if (session == null) {
			return ConnectionOutcome.NO_GAME;
		}
		Optional<SessionPlayer> player = session.player(playerId);
		if (player.isEmpty()) {
			session.addSpectator(playerId);
			events.post(new PlayerBecameSpectatorEvent(session.id(), playerId));
			return ConnectionOutcome.SPECTATOR;
		}
		boolean wasDisconnected = !player.get().connected();
		session.update(player.get().withConnection(ConnectionState.CONNECTED));
		events.post(new PlayerConnectedEvent(session.id(), playerId));
		if (wasDisconnected) {
			events.post(new PlayerReconnectedEvent(session.id(), playerId));
		}
		return player.get().alive() ? ConnectionOutcome.PLAYER : ConnectionOutcome.SPECTATOR;
	}

	/** The player stays in the simulation: alive, targetable, nothing redistributed. */
	public void onPlayerDisconnected(UUID playerId) {
		if (session == null) {
			return;
		}
		session.player(playerId).ifPresent(player -> {
			session.update(player.withConnection(ConnectionState.DISCONNECTED));
			events.post(new PlayerDisconnectedEvent(session.id(), playerId));
		});
	}

	public enum RevealOutcome {
		CONFIRMED,
		TOO_EARLY,
		NOT_IN_REVEAL,
		NOT_A_PLAYER
	}

	public enum PauseOutcome {
		PAUSED,
		DEFERRED,
		ALREADY_PAUSED,
		NO_GAME
	}

	public enum ConnectionOutcome {
		NO_GAME,
		PLAYER,
		SPECTATOR
	}
}

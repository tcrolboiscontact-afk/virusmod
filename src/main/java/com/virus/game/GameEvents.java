package com.virus.game;

import com.virus.core.event.GameEvent;
import java.util.UUID;

/** Session, phase and player events of EVENT_SYSTEM §3 to §5. They carry no secret. */
public final class GameEvents {
	private GameEvents() {
	}

	public record GameSessionCreatedEvent(UUID sessionId) implements GameEvent {
	}

	/** A saved game was restored after a server restart (phase 8); every player is disconnected. */
	public record GameRestoredEvent(UUID sessionId) implements GameEvent {
	}

	public record GameStartedEvent(UUID sessionId) implements GameEvent {
	}

	public record GamePausedEvent(UUID sessionId) implements GameEvent {
	}

	public record GameResumedEvent(UUID sessionId) implements GameEvent {
	}

	/** @param reason why the game ended, e.g. stopped by a host */
	public record GameFinishedEvent(UUID sessionId, String reason) implements GameEvent {
	}

	/** A victory (or draw) was reached; the final screen lasts 15 s before {@link GameFinishedEvent}. */
	public record GameEndedEvent(UUID sessionId, com.virus.game.rules.VictoryResult result) implements GameEvent {
	}

	/** Final screen content: winners and the final reveal of every role (GAME_RULES §9). */
	public record FinalRevealEvent(UUID sessionId, java.util.List<String> lines) implements GameEvent {
	}

	/** @param cause public cause; the role in the announcement hides the antibody status */
	public record PlayerEliminatedEvent(UUID sessionId, UUID playerId, com.virus.game.rules.EliminationCause cause) implements GameEvent {
	}

	/** Public lines to show to every member of the game (announcements). */
	public record PublicAnnouncementEvent(UUID sessionId, java.util.List<String> lines) implements GameEvent {
	}

	/**
	 * Private message for some players only (e.g. the terrorists' infection vote). Never broadcast.
	 */
	public record PrivateNoticeEvent(UUID sessionId, java.util.List<UUID> recipients, String text) implements GameEvent {
	}

	public record GamePhaseChangedEvent(UUID sessionId, GamePhase from, GamePhase to, int day) implements GameEvent {
	}

	public record NightStartedEvent(UUID sessionId, int day) implements GameEvent {
	}

	public record NightEndedEvent(UUID sessionId, int day) implements GameEvent {
	}

	public record DayStartedEvent(UUID sessionId, int day) implements GameEvent {
	}

	public record DayEndedEvent(UUID sessionId, int day) implements GameEvent {
	}

	public record AnnouncementStartedEvent(UUID sessionId, int day) implements GameEvent {
	}

	public record AnnouncementEndedEvent(UUID sessionId, int day) implements GameEvent {
	}

	public record PlayerConnectedEvent(UUID sessionId, UUID playerId) implements GameEvent {
	}

	public record PlayerDisconnectedEvent(UUID sessionId, UUID playerId) implements GameEvent {
	}

	public record PlayerReconnectedEvent(UUID sessionId, UUID playerId) implements GameEvent {
	}

	public record PlayerBecameSpectatorEvent(UUID sessionId, UUID playerId) implements GameEvent {
	}
}

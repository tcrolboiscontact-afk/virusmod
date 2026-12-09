package com.virus.game;

import com.virus.core.event.GameEvent;
import java.util.UUID;

/** Session, phase and player events of EVENT_SYSTEM §3 to §5. They carry no secret. */
public final class GameEvents {
	private GameEvents() {
	}

	public record GameSessionCreatedEvent(UUID sessionId) implements GameEvent {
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

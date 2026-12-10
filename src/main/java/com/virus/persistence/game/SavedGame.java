package com.virus.persistence.game;

import java.util.Objects;
import java.util.UUID;

/**
 * The saved state of the running game (DATABASE_SCHEMA, table {@code game_session}).
 *
 * @param state   the encoded state ({@link GameStateCodec}); may contain private messages: never log it
 * @param version format of {@code state}
 */
public record SavedGame(UUID sessionId, String phase, int day, String worldId, int version, String state, long createdAt,
		long updatedAt) {
	public SavedGame {
		Objects.requireNonNull(sessionId, "sessionId");
		Objects.requireNonNull(phase, "phase");
		Objects.requireNonNull(state, "state");
	}

	@Override
	public String toString() {
		// Never print the state: it holds private messages (VOICE_AND_COMMUNICATION §8).
		return "SavedGame[" + sessionId + ", " + phase + " " + day + ", v" + version + "]";
	}
}

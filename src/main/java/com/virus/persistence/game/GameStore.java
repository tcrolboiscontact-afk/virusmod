package com.virus.persistence.game;

import java.util.Optional;

/** Storage of the single saved game (ADR-004: one game per server). Implementations are interchangeable. */
public interface GameStore {
	/**
	 * @return the saved game, if any
	 * @throws GameStoreException when the storage is unreadable or incompatible
	 */
	Optional<SavedGame> load();

	/** Replaces the saved game, atomically. */
	void save(SavedGame game);

	/** Deletes the saved game (end of a game, restart). */
	void clear();

	/** Raised when the storage cannot be read or written. */
	final class GameStoreException extends RuntimeException {
		private static final long serialVersionUID = 1L;

		public GameStoreException(String message, Throwable cause) {
			super(message, cause);
		}

		public GameStoreException(String message) {
			super(message);
		}
	}
}

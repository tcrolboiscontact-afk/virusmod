package com.virus.persistence.game;

import java.util.Optional;

/** In-memory store: survives disconnections, lost on a stop or a crash (DATABASE_SCHEMA §6). */
public final class MemoryGameStore implements GameStore {
	private volatile SavedGame saved;

	@Override
	public Optional<SavedGame> load() {
		return Optional.ofNullable(saved);
	}

	@Override
	public void save(SavedGame game) {
		saved = java.util.Objects.requireNonNull(game);
	}

	@Override
	public void clear() {
		saved = null;
	}
}

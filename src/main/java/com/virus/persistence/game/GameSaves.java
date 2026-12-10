package com.virus.persistence.game;

import com.virus.core.VirusLog;
import com.virus.core.event.EventBus;
import com.virus.game.GameEngine;
import com.virus.game.GameEvents.GameFinishedEvent;
import com.virus.game.GameSession;
import com.virus.game.TimeSource;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import org.slf4j.Logger;

/**
 * Saves the running game and resumes it after a restart (GAME_FLOW §11, DATABASE_SCHEMA §5).
 * <ul>
 * <li>A critical change (anything but the passing of time) is written at once, in one transaction.</li>
 * <li>The clock is written every {@code snapshot_interval_seconds}; it is frozen while the server is down.</li>
 * <li>At startup, a saved game waits for a host: {@code RESUME_GAME} or {@code RESTART_GAME}. With no host
 * connected {@link #AUTO_RESUME_MILLIS} after the start, the game resumes by itself.</li>
 * <li>An unreadable or incompatible save blocks the recovery ({@code RECOVERY}) until a host discards it.</li>
 * </ul>
 * Server thread only. The engine never sees the storage.
 */
public final class GameSaves {
	private static final Logger LOGGER = VirusLog.get("persistence");

	/** GAME_FLOW §11: automatic resume when no host is connected 60 s after the restart. */
	public static final long AUTO_RESUME_MILLIS = 60_000;

	public enum Status {
		/** No saved game waiting. */
		NONE,
		/** A saved game waits for a host's choice (or the automatic resume). */
		PENDING,
		/** The save is corrupt or incompatible: launches are blocked until a host discards it. */
		RECOVERY
	}

	private final GameEngine engine;
	private final GameStore store;
	private final boolean durable;
	private final TimeSource time;
	private final long intervalMillis;
	private final Supplier<String> worldId;
	private final GameStateCodec codec = new GameStateCodec();

	private Status status = Status.NONE;
	private SavedGame pending;
	private String problem;
	private long startedAt;

	private String lastCritical;
	private long lastSaveAt;
	private long createdAt;
	private boolean failing;

	public GameSaves(GameEngine engine, GameStore store, boolean durable, EventBus events, TimeSource time,
			int snapshotIntervalSeconds, Supplier<String> worldId) {
		this.engine = engine;
		this.store = store;
		this.durable = durable;
		this.time = time;
		this.intervalMillis = Math.max(1, snapshotIntervalSeconds) * 1000L;
		this.worldId = worldId;
		// DATABASE_SCHEMA §1: session data is deleted when the game ends.
		events.subscribe(GameFinishedEvent.class, event -> discardSave());
	}

	public Status status() {
		return status;
	}

	/** Why the save cannot be resumed ({@link Status#RECOVERY}). */
	public Optional<String> problem() {
		return Optional.ofNullable(problem);
	}

	public Optional<SavedGame> pending() {
		return Optional.ofNullable(pending);
	}

	/** True while a launch must wait: a saved game is pending or blocked. */
	public boolean blocksLaunch() {
		return status != Status.NONE;
	}

	/** Server started: looks for a saved game. */
	public Status onServerStarted() {
		startedAt = time.nowMillis();
		if (engine.isRunning()) {
			return status;
		}
		try {
			Optional<SavedGame> saved = store.load();
			if (saved.isEmpty()) {
				status = Status.NONE;
			} else if (saved.get().version() != GameEngine.STATE_VERSION) {
				block("version de sauvegarde " + saved.get().version() + " incompatible");
			} else {
				codec.decode(saved.get().state());
				pending = saved.get();
				status = Status.PENDING;
				LOGGER.info("Saved game found: {}", pending);
			}
		} catch (RuntimeException exception) {
			LOGGER.error("Saved game unreadable", exception);
			block("sauvegarde illisible");
		}
		return status;
	}

	private void block(String reason) {
		status = Status.RECOVERY;
		problem = reason;
		pending = null;
		LOGGER.error("Game recovery blocked: {}", reason);
	}

	/** RESUME_GAME: restores the pending game. Turns to RECOVERY if the save is invalid. */
	public Optional<GameSession> resume() {
		if (status != Status.PENDING || pending == null) {
			return Optional.empty();
		}
		try {
			Map<String, Object> state = codec.decode(pending.state());
			GameSession session = engine.restore(state);
			createdAt = pending.createdAt();
			lastCritical = critical(state);
			lastSaveAt = time.nowMillis();
			pending = null;
			status = Status.NONE;
			return Optional.of(session);
		} catch (RuntimeException exception) {
			LOGGER.error("Saved game cannot be restored", exception);
			block("sauvegarde incohérente");
			return Optional.empty();
		}
	}

	/** RESTART_GAME (or discarding a blocked save): deletes the save and frees the lobby. */
	public boolean restart() {
		if (status == Status.NONE) {
			return false;
		}
		discardSave();
		status = Status.NONE;
		pending = null;
		problem = null;
		return true;
	}

	/**
	 * Call every server tick.
	 *
	 * @param hostOnline whether a host is connected (only asked while a saved game is pending)
	 */
	public void tick(BooleanSupplier hostOnline) {
		long now = time.nowMillis();
		if (status == Status.PENDING) {
			if (now - startedAt >= AUTO_RESUME_MILLIS && !hostOnline.getAsBoolean()) {
				LOGGER.info("No host connected {} s after the restart: resuming the saved game", AUTO_RESUME_MILLIS / 1000);
				resume();
			}
			return;
		}
		if (!engine.isRunning() || !durable) {
			return;
		}
		Map<String, Object> state = engine.exportState();
		String critical = critical(state);
		if (!critical.equals(lastCritical) || now - lastSaveAt >= intervalMillis) {
			write(state, critical, now);
		}
	}

	/** Writes the running game now (server stopping). */
	public void flush() {
		if (durable && engine.isRunning()) {
			Map<String, Object> state = engine.exportState();
			write(state, critical(state), time.nowMillis());
		}
	}

	private void write(Map<String, Object> state, String critical, long now) {
		GameSession session = engine.session().orElseThrow();
		long wallClock = System.currentTimeMillis();
		if (createdAt == 0 || lastCritical == null) {
			createdAt = createdAt == 0 ? wallClock : createdAt;
		}
		try {
			store.save(new SavedGame(session.id(), session.phase().name(), session.day(), worldId.get(), GameEngine.STATE_VERSION,
					codec.encode(state), createdAt, wallClock));
			if (failing) {
				LOGGER.info("Game saves work again");
				failing = false;
			}
		} catch (RuntimeException exception) {
			if (!failing) {
				LOGGER.error("Cannot save the running game", exception);
				failing = true;
			}
		}
		// Even after a failure: retried at the next change or interval, not on every tick.
		lastCritical = critical;
		lastSaveAt = now;
	}

	private void discardSave() {
		lastCritical = null;
		createdAt = 0;
		try {
			store.clear();
		} catch (RuntimeException exception) {
			LOGGER.error("Cannot delete the saved game", exception);
		}
	}

	/** The state without the clock: what changes only through actions and phase transitions. */
	private String critical(Map<String, Object> state) {
		Map<String, Object> copy = new LinkedHashMap<>(state);
		copy.remove("clock");
		return codec.encode(copy);
	}
}

package com.virus.game;

/**
 * Single time source of a game (GAMEPLAY_SYSTEMS §3). Counts real elapsed time, so server lag
 * does not stretch phases. Frozen while paused.
 */
public final class GameClock {
	private final TimeSource time;
	private long durationMillis;
	private long elapsedMillis;
	private long lastMillis;
	private boolean paused;

	public GameClock(TimeSource time) {
		this.time = time;
		this.lastMillis = time.nowMillis();
	}

	/** Starts a new phase countdown. */
	public void startPhase(long durationMillis) {
		advance();
		this.durationMillis = Math.max(0, durationMillis);
		this.elapsedMillis = 0;
	}

	/** Brings the clock up to date; call once per server tick. */
	public void advance() {
		long now = time.nowMillis();
		if (!paused) {
			elapsedMillis += Math.max(0, now - lastMillis);
		}
		lastMillis = now;
	}

	public void pause() {
		advance();
		paused = true;
	}

	public void resume() {
		advance();
		paused = false;
	}

	public boolean paused() {
		return paused;
	}

	public long elapsedMillis() {
		return elapsedMillis;
	}

	/** Length of the current phase. */
	public long durationMillis() {
		return durationMillis;
	}

	public long remainingMillis() {
		return Math.max(0, durationMillis - elapsedMillis);
	}

	public boolean expired() {
		return elapsedMillis >= durationMillis;
	}

	/** Time left over after the deadline, carried into the next phase so no time is lost on slow ticks. */
	long overrunMillis() {
		return Math.max(0, elapsedMillis - durationMillis);
	}

	/** Saved clock (phase 8): frozen while the server was down, it goes on from here. */
	void restore(long duration, long elapsed, boolean wasPaused) {
		this.durationMillis = Math.max(0, duration);
		this.elapsedMillis = Math.max(0, elapsed);
		this.paused = wasPaused;
		this.lastMillis = time.nowMillis();
	}

	void startPhaseWithCarry(long durationMillis, long carry) {
		this.durationMillis = Math.max(0, durationMillis);
		this.elapsedMillis = carry;
	}
}

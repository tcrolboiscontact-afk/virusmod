package com.virus.game;

/** Monotonic milliseconds, injectable for tests. */
@FunctionalInterface
public interface TimeSource {
	long nowMillis();

	static TimeSource system() {
		return () -> System.nanoTime() / 1_000_000L;
	}
}

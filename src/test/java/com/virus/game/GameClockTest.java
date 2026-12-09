package com.virus.game;

import static org.junit.jupiter.api.Assertions.*;

import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class GameClockTest {
	@Test
	void countsRealTimeAndFreezesWhilePaused() {
		AtomicLong now = new AtomicLong(1_000);
		GameClock clock = new GameClock(now::get);
		clock.startPhase(10_000);
		now.addAndGet(4_000);
		clock.advance();
		assertEquals(6_000, clock.remainingMillis());
		clock.pause();
		now.addAndGet(60_000);
		clock.advance();
		assertEquals(6_000, clock.remainingMillis());
		clock.resume();
		now.addAndGet(6_000);
		clock.advance();
		assertTrue(clock.expired());
		assertEquals(0, clock.remainingMillis());
	}
}

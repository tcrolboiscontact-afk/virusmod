package com.virus.game;

import static org.junit.jupiter.api.Assertions.*;

import com.virus.map.MapLocation;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PauseFreezeTest {
	private static final MapLocation START = new MapLocation(10.5, 64, 10.5, 90, 0);

	@Test
	void onlyLivingParticipantsAreFrozenDuringAPause() {
		GameSession session = TestSessions.standard();
		UUID first = TestSessions.id(session, 1);
		UUID second = TestSessions.id(session, 2);
		session.eliminate(second);
		assertTrue(PauseFreeze.applies(session, true, first));
		assertFalse(PauseFreeze.applies(session, false, first), "no freeze outside a pause");
		assertFalse(PauseFreeze.applies(session, true, second), "eliminated players are spectators");
		assertFalse(PauseFreeze.applies(session, true, UUID.randomUUID()), "spectators move freely");
		assertFalse(PauseFreeze.applies(null, true, first));
	}

	@Test
	void firstPositionBecomesTheAnchorAndSmallDriftIsTolerated() {
		PauseFreeze freeze = new PauseFreeze();
		UUID player = UUID.randomUUID();
		assertTrue(freeze.correction(player, START).isEmpty());
		assertTrue(freeze.correction(player, new MapLocation(10.6, 64, 10.5, 90, 0)).isEmpty());
	}

	@Test
	void movingAwaySendsBackToTheAnchorButKeepsTheView() {
		PauseFreeze freeze = new PauseFreeze();
		UUID player = UUID.randomUUID();
		freeze.correction(player, START);
		MapLocation back = freeze.correction(player, new MapLocation(12.0, 64, 10.5, -45, 30)).orElseThrow();
		assertEquals(10.5, back.x());
		assertEquals(64, back.y());
		assertEquals(10.5, back.z());
		assertEquals(-45, back.yaw());
		assertEquals(30, back.pitch());
		assertTrue(freeze.correction(player, new MapLocation(10.5, 62.5, 10.5, 0, 0)).isPresent(), "falling is held too");
	}

	@Test
	void clearAndReleaseForgetAnchors() {
		PauseFreeze freeze = new PauseFreeze();
		UUID player = UUID.randomUUID();
		freeze.correction(player, START);
		freeze.release(player);
		assertTrue(freeze.isEmpty());
		freeze.correction(player, START);
		freeze.clear();
		assertTrue(freeze.correction(player, new MapLocation(30, 64, 30, 0, 0)).isEmpty(), "new pause, new anchor");
	}
}

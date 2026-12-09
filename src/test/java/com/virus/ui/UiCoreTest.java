package com.virus.ui;

import static org.junit.jupiter.api.Assertions.*;

import com.virus.game.GamePhase;
import com.virus.game.GameSession;
import com.virus.game.TestSessions;
import com.virus.map.MapDefinition;
import com.virus.map.MapLocation;
import com.virus.map.MarkerDefinition;
import com.virus.map.MarkerType;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class UiCoreTest {
	@Test
	void virtualClockRunsFromEightToEight() {
		assertEquals("08:00", VirtualClock.format(GamePhase.DAY, 0));
		assertEquals("14:00", VirtualClock.format(GamePhase.DAY, 0.5));
		assertEquals("20:00", VirtualClock.format(GamePhase.DAY, 1));
		assertEquals("20:00", VirtualClock.format(GamePhase.ANNOUNCEMENTS, 0.3));
		assertEquals("02:00", VirtualClock.format(GamePhase.NIGHT, 0.5));
		assertEquals("", VirtualClock.format(GamePhase.REVEAL, 0.5));
	}

	@Test
	void miniGameAcceptsOnlyTheIssuedTokenInAPlausibleTime() {
		MiniGameService games = new MiniGameService();
		UUID player = UUID.randomUUID();
		MiniGameService.Challenge challenge = games.issue(player, MiniGameKind.ANALYSIS, 0);
		assertEquals(MiniGameService.Verdict.INVALID, games.report(player, UUID.randomUUID(), true, 2000));
		assertEquals(MiniGameService.Verdict.LOST, games.report(player, challenge.token(), true, 200), "too fast");
		assertEquals(MiniGameService.Verdict.INVALID, games.report(player, challenge.token(), true, 2000), "consumed");

		challenge = games.issue(player, MiniGameKind.CLONING, 0);
		assertEquals(MiniGameService.Verdict.WON, games.report(player, challenge.token(), true, 3000));
		challenge = games.issue(player, MiniGameKind.CLONING, 0);
		assertEquals(MiniGameService.Verdict.LOST, games.report(player, challenge.token(), true, 60_000), "too late");
		challenge = games.issue(player, MiniGameKind.CLONING, 0);
		assertEquals(MiniGameService.Verdict.LOST, games.report(player, challenge.token(), false, 3000));
		assertTrue(games.pending(player).isEmpty());
	}

	@Test
	void hudHoldsNoSecretAndOffersThePhoneExceptDuringAPause() {
		GameSession session = TestSessions.standard();
		UUID alive = TestSessions.id(session, 4);
		TestSessions.at(session, GamePhase.DAY, 2);
		HudSnapshot day = HudSnapshot.of(session, alive, 360_000, 180_000, false);
		assertEquals("Jour 2", day.phaseLabel());
		assertEquals("14:00", day.virtualTime());
		assertTrue(day.phoneAvailable(), "all the time");
		TestSessions.at(session, GamePhase.INTRODUCTION, 0);
		assertFalse(HudSnapshot.of(session, alive, 30_000, 0, false).phoneAvailable(), "not before the first night");
		assertFalse(day.spectator());
		TestSessions.at(session, GamePhase.NIGHT, 3);
		assertTrue(HudSnapshot.of(session, alive, 60_000, 60_000, false).phoneAvailable());
		assertFalse(HudSnapshot.of(session, alive, 60_000, 60_000, true).phoneAvailable(), "cut during a pause");
		session.eliminate(alive);
		HudSnapshot dead = HudSnapshot.of(session, alive, 60_000, 60_000, false);
		assertTrue(dead.spectator());
		assertFalse(dead.phoneAvailable());
		assertTrue(HudSnapshot.of(session, UUID.randomUUID(), 60_000, 0, false).spectator());
	}

	@Test
	void voteScreenListsLivingPlayersAndBothChoices() {
		GameSession session = TestSessions.standard();
		session.eliminate(TestSessions.id(session, 9));
		TerminalView view = TerminalViews.vote(session, Map.of(TestSessions.id(session, 1), 5));
		assertEquals(8, view.options().size());
		assertTrue(view.lines().stream().anyMatch(line -> line.contains("n° 5")));
		assertTrue(view.lines().stream().anyMatch(line -> line.contains("aucun choix")));
	}

	@Test
	void camerasAreListedInIdOrder() {
		MapDefinition map = MapDefinition.empty("m").withMarkers(List.of(
				new MarkerDefinition("cam_b", MarkerType.CAMERA, null, new MapLocation(0, 0, 0, 0, 0), null),
				new MarkerDefinition("cam_a", MarkerType.CAMERA, null, new MapLocation(1, 0, 0, 0, 0), null)));
		assertEquals(List.of("cam_a", "cam_b"), TerminalViews.cameraMarkers(map).stream().map(MarkerDefinition::id).toList());
	}
}

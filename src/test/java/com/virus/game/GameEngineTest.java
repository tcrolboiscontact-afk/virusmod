package com.virus.game;

import static org.junit.jupiter.api.Assertions.*;

import com.virus.core.event.EventBus;
import com.virus.game.rules.RulesEngine;
import com.virus.core.event.GameEvent;
import com.virus.game.GameEvents.*;
import com.virus.lobby.LaunchPlan;
import com.virus.lobby.LobbyMember;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class GameEngineTest {
	private static final GameSettings SETTINGS = new GameSettings(10_000, 60_000, 30_000, 60_000, 360_000, 15_000);

	private final AtomicLong now = new AtomicLong();
	private final List<GameEvent> events = new ArrayList<>();
	private GameEngine engine;
	private List<LobbyMember> members;

	@BeforeEach
	void setUp() {
		EventBus bus = new EventBus();
		bus.subscribe(GameEvent.class, events::add);
		engine = new GameEngine(bus, now::get, new RoleAssignmentService(new Random(3)), new Random(3), RulesEngine.ReinfectionPolicy.IGNORE_WHILE_ACTIVE);
		members = RoleAssignmentServiceTest.members(8);
	}

	private GameSession start() {
		return engine.start(new LaunchPlan(members, List.of(), RoleAssignmentServiceTest.bedrooms(members)), SETTINGS);
	}

	private void elapse(long millis) {
		now.addAndGet(millis);
		engine.tick();
	}

	private GamePhase phase() {
		return engine.session().orElseThrow().phase();
	}

	@Test
	void fullCycleFollowsTheGameFlow() {
		start();
		assertEquals(GamePhase.REVEAL, phase());
		elapse(60_000);
		assertEquals(GamePhase.INTRODUCTION, phase());
		elapse(30_000);
		assertEquals(GamePhase.NIGHT, phase());
		assertEquals(1, engine.session().orElseThrow().day());
		elapse(60_000);
		assertEquals(GamePhase.DAY, phase());
		assertEquals(1, engine.session().orElseThrow().day());
		elapse(360_000);
		assertEquals(GamePhase.ANNOUNCEMENTS, phase());
		elapse(15_000);
		assertEquals(GamePhase.NIGHT, phase());
		assertEquals(2, engine.session().orElseThrow().day());
		assertTrue(events.contains(new NightStartedEvent(engine.session().orElseThrow().id(), 1)));
		assertTrue(events.contains(new DayEndedEvent(engine.session().orElseThrow().id(), 1)));
		assertTrue(events.contains(new NightEndedEvent(engine.session().orElseThrow().id(), 1)));
	}

	@Test
	void revealNeedsTheMinimumReadingTimeThenEveryoneToConfirm() {
		start();
		assertEquals(GameEngine.RevealOutcome.TOO_EARLY, engine.confirmReveal(members.get(0).id()));
		elapse(10_000);
		for (int i = 0; i < members.size() - 1; i++) {
			assertEquals(GameEngine.RevealOutcome.CONFIRMED, engine.confirmReveal(members.get(i).id()));
		}
		assertEquals(GamePhase.REVEAL, phase());
		assertEquals(GameEngine.RevealOutcome.NOT_A_PLAYER, engine.confirmReveal(UUID.randomUUID()));
		engine.confirmReveal(members.get(members.size() - 1).id());
		assertEquals(GamePhase.INTRODUCTION, phase());
	}

	@Test
	void introductionCanBeSkippedOrDisabled() {
		start();
		elapse(60_000);
		assertTrue(engine.skipIntroduction());
		assertEquals(GamePhase.NIGHT, phase());
		assertFalse(engine.skipIntroduction());

		engine.stop("test");
		engine.start(new LaunchPlan(members, List.of(), RoleAssignmentServiceTest.bedrooms(members)),
				new GameSettings(10_000, 60_000, 0, 60_000, 360_000, 15_000));
		elapse(60_000);
		engine.tick();
		assertEquals(GamePhase.NIGHT, phase());
	}

	@Test
	void pauseFreezesTheClock() {
		start();
		elapse(30_000);
		assertEquals(GameEngine.PauseOutcome.PAUSED, engine.pause());
		assertEquals(GameEngine.PauseOutcome.ALREADY_PAUSED, engine.pause());
		elapse(600_000);
		assertEquals(GamePhase.REVEAL, phase());
		assertEquals(30_000, engine.clock().remainingMillis());
		assertTrue(engine.resume());
		elapse(30_000);
		assertEquals(GamePhase.INTRODUCTION, phase());
	}

	@Test
	void pauseDuringAnnouncementsWaitsForTheirEnd() {
		start();
		elapse(60_000 + 30_000 + 60_000 + 360_000);
		assertEquals(GamePhase.ANNOUNCEMENTS, phase());
		assertEquals(GameEngine.PauseOutcome.DEFERRED, engine.pause());
		assertFalse(engine.paused());
		elapse(15_000);
		assertEquals(GamePhase.NIGHT, phase());
		assertTrue(engine.paused());
		elapse(600_000);
		assertEquals(GamePhase.NIGHT, phase());
	}

	@Test
	void disconnectedPlayersKeepEverythingAndOutsidersBecomeSpectators() {
		GameSession session = start();
		UUID id = members.get(0).id();
		SessionPlayer before = session.player(id).orElseThrow();
		engine.onPlayerDisconnected(id);
		assertFalse(session.player(id).orElseThrow().connected());
		assertTrue(session.player(id).orElseThrow().alive());
		assertEquals(GameEngine.ConnectionOutcome.PLAYER, engine.onPlayerConnected(id));
		SessionPlayer after = session.player(id).orElseThrow();
		assertEquals(before.role(), after.role());
		assertEquals(before.number(), after.number());
		assertEquals(before.bedroomId(), after.bedroomId());
		assertTrue(events.contains(new PlayerReconnectedEvent(session.id(), id)));

		UUID stranger = UUID.randomUUID();
		assertEquals(GameEngine.ConnectionOutcome.SPECTATOR, engine.onPlayerConnected(stranger));
		assertTrue(session.isSpectator(stranger));
	}

	@Test
	void slowTicksDoNotLoseTime() {
		start();
		elapse(60_000 + 30_000 + 10_000);
		assertEquals(GamePhase.NIGHT, phase());
		assertEquals(50_000, engine.clock().remainingMillis());
	}

	@Test
	void onlyOneGameAndStopEndsIt() {
		start();
		assertThrows(IllegalStateException.class, this::start);
		assertTrue(engine.stop("host"));
		assertFalse(engine.isRunning());
		assertFalse(engine.stop("again"));
		assertTrue(events.stream().anyMatch(event -> event instanceof GameFinishedEvent));
	}

	@Test
	void positiveAnalysisIsAnnouncedAndCloningTheNextDayWinsTheGame() {
		engine.setRoleWorld(com.virus.game.roles.RoleWorld.ANYWHERE);
		GameSession session = start();
		elapse(60_000 + 30_000 + 60_000);
		assertEquals(GamePhase.DAY, phase());
		com.virus.game.roles.RoleActions roles = engine.roleActions().orElseThrow();
		UUID sampler = roles.samplerOf(1).orElseThrow();
		UUID analyst = roles.analystOf(1).orElseThrow();
		int carrier = session.players().stream().filter(SessionPlayer::antibodyCarrier).findFirst().orElseThrow().number();
		assertTrue(engine.takeSample(sampler, carrier).success());
		assertTrue(engine.giveSample(sampler).success());
		assertTrue(engine.analyze(analyst).success());
		elapse(com.virus.game.roles.RoleSettings.TIMED_ACTION_MILLIS);
		assertTrue(events.stream().anyMatch(e -> e instanceof PrivateNoticeEvent notice && notice.text().contains("PRÉSENCE")
				&& notice.recipients().contains(sampler) && notice.recipients().contains(analyst)));

		elapse(360_000);
		assertEquals(GamePhase.ANNOUNCEMENTS, phase());
		assertTrue(events.stream().anyMatch(e -> e instanceof PublicAnnouncementEvent a && a.lines().contains("Le porteur d'anticorps a été trouvé.")));
		elapse(15_000 + 60_000);
		assertEquals(GamePhase.DAY, phase());
		assertTrue(engine.cloneDna(sampler).success());
		elapse(com.virus.game.roles.RoleSettings.TIMED_ACTION_MILLIS);
		assertEquals(GamePhase.FINISHED, phase());
		assertTrue(events.stream().anyMatch(e -> e instanceof GameEndedEvent ended
				&& ended.result().winners().contains(com.virus.game.rules.Winner.CITIZENS)));
	}

	@Test
	void roleActionsAreRefusedFarFromTerminalsByDefault() {
		start();
		elapse(60_000 + 30_000 + 60_000);
		UUID citizen = engine.session().orElseThrow().players().stream()
				.filter(p -> p.role() == Role.ORDINARY_CITIZEN).findFirst().orElseThrow().id();
		assertFalse(engine.medicalTest(citizen).success());
	}
}

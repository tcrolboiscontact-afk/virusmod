package com.virus.game;

import static org.junit.jupiter.api.Assertions.*;

import com.virus.core.event.EventBus;
import com.virus.core.event.GameEvent;
import com.virus.game.GameEvents.PrivateNoticeEvent;
import com.virus.game.roles.RoleWorld;
import com.virus.game.rules.ActionResult;
import com.virus.game.rules.RulesEngine;
import com.virus.lobby.LaunchPlan;
import com.virus.lobby.LobbyMember;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BiFunction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Phase 9, TESTING_STRATEGY §4: whatever a modified client sends, the server refuses what the sender may
 * not do and nothing changes (the state revision stays the same).
 */
class SecurityTest {
	private static final GameSettings SETTINGS = new GameSettings(10_000, 60_000, 30_000, 60_000, 360_000, 15_000);

	private final AtomicLong now = new AtomicLong();
	private final List<GameEvent> events = new ArrayList<>();
	private GameEngine engine;
	private GameSession session;

	@BeforeEach
	void setUp() {
		EventBus bus = new EventBus();
		bus.subscribe(GameEvent.class, events::add);
		engine = new GameEngine(bus, now::get, new RoleAssignmentService(new Random(7)), new Random(7),
				RulesEngine.ReinfectionPolicy.IGNORE_WHILE_ACTIVE);
		engine.setRoleWorld(RoleWorld.ANYWHERE);
		List<LobbyMember> members = RoleAssignmentServiceTest.members(8);
		session = engine.start(new LaunchPlan(members, List.of(), RoleAssignmentServiceTest.bedrooms(members)), SETTINGS);
		now.addAndGet(90_000);
		engine.tick();
		assertEquals(GamePhase.NIGHT, session.phase());
	}

	private SessionPlayer first(Role role) {
		return session.circle().stream().filter(p -> p.role() == role).findFirst().orElseThrow();
	}

	private List<BiFunction<UUID, Integer, ActionResult>> everyAction() {
		return List.of(engine::voteInfection, engine::inject, engine::shoot, engine::investigate, engine::takeSample,
				engine::call, (id, n) -> engine.sendMessage(id, n, "hello"), (id, n) -> engine.medicalTest(id),
				(id, n) -> engine.giveSample(id), (id, n) -> engine.analyze(id), (id, n) -> engine.cloneDna(id),
				(id, n) -> engine.acceptCall(id), (id, n) -> engine.declineCall(id), (id, n) -> engine.hangUp(id));
	}

	private void assertAllRefused(UUID actor, int target) {
		long revision = engine.revision();
		for (BiFunction<UUID, Integer, ActionResult> action : everyAction()) {
			assertFalse(action.apply(actor, target).success());
		}
		assertEquals(revision, engine.revision(), "a refused action changed the game");
	}

	@Test
	void strangersCannotActAtAll() {
		assertAllRefused(UUID.randomUUID(), 1);
		assertFalse(engine.session().orElseThrow().isParticipant(UUID.randomUUID()));
	}

	@Test
	void deadPlayersCannotAct() {
		SessionPlayer victim = first(Role.ORDINARY_CITIZEN);
		session.eliminate(victim.id());
		assertAllRefused(victim.id(), 1);
	}

	@Test
	void invalidTargetsAreRefused() {
		SessionPlayer terrorist = first(Role.TERRORIST);
		long revision = engine.revision();
		for (int number : new int[] {0, -1, 9, Integer.MAX_VALUE, Integer.MIN_VALUE}) {
			assertFalse(engine.voteInfection(terrorist.id(), number).success());
			assertFalse(engine.sendMessage(terrorist.id(), number, "x").success());
			assertFalse(engine.call(terrorist.id(), number).success());
		}
		assertFalse(engine.sendMessage(terrorist.id(), terrorist.number(), "to myself").success());
		assertFalse(engine.sendMessage(terrorist.id(), 1 + terrorist.number() % 8, "x".repeat(201)).success());
		assertFalse(engine.sendMessage(terrorist.id(), 1 + terrorist.number() % 8, "   ").success());
		assertEquals(revision, engine.revision());
	}

	@Test
	void abilitiesBelongToTheirRoleAndPhase() {
		SessionPlayer citizen = first(Role.ORDINARY_CITIZEN);
		SessionPlayer journalist = first(Role.JOURNALIST);
		SessionPlayer terrorist = first(Role.TERRORIST);
		assertFalse(engine.voteInfection(citizen.id(), terrorist.number()).success(), "only terrorists vote");
		assertFalse(engine.inject(terrorist.id(), citizen.number()).success(), "syringe in daytime only");
		assertFalse(engine.shoot(terrorist.id(), citizen.number()).success(), "no shot at night");
		assertFalse(engine.investigate(citizen.id(), terrorist.number()).success(), "only the journalist investigates");
		assertFalse(engine.takeSample(journalist.id(), citizen.number()).success(), "only researchers sample");
	}

	@Test
	void pauseFreezesEveryAction() {
		engine.pause();
		assertAllRefused(first(Role.TERRORIST).id(), first(Role.ORDINARY_CITIZEN).number());
	}

	@Test
	void secretsAreNeverSentToOtherPlayers() {
		SessionPlayer terrorist = first(Role.TERRORIST);
		SessionPlayer target = first(Role.ORDINARY_CITIZEN);
		engine.voteInfection(terrorist.id(), target.number());
		List<UUID> terrorists = session.circle().stream().filter(p -> p.role() == Role.TERRORIST).map(SessionPlayer::id).toList();
		events.stream().filter(PrivateNoticeEvent.class::isInstance).map(PrivateNoticeEvent.class::cast)
				.filter(notice -> notice.text().startsWith("[Terroristes]"))
				.forEach(notice -> assertTrue(terrorists.containsAll(notice.recipients()), "vote shown to a non-terrorist"));
		// The phone of someone else is unreadable: conversations are per player.
		SessionPlayer other = first(Role.RESEARCHER);
		assertTrue(engine.sendMessage(terrorist.id(), other.number(), "secret").success());
		assertTrue(engine.phone().orElseThrow().conversations(target.id()).isEmpty());
	}
}

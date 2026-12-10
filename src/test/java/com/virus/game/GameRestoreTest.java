package com.virus.game;

import static org.junit.jupiter.api.Assertions.*;

import com.virus.core.event.EventBus;
import com.virus.core.event.GameEvent;
import com.virus.game.GameEvents.GameRestoredEvent;
import com.virus.game.rules.RulesEngine;
import com.virus.lobby.LaunchPlan;
import com.virus.lobby.LobbyMember;
import com.virus.persistence.game.GameStateCodec;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

/** Phase 8: a game saved, encoded and restored in a new engine goes on exactly where it was. */
class GameRestoreTest {
	private static final GameSettings SETTINGS = new GameSettings(10_000, 60_000, 30_000, 60_000, 360_000, 15_000);
	private final GameStateCodec codec = new GameStateCodec();

	private static GameEngine engine(AtomicLong now, List<GameEvent> events) {
		EventBus bus = new EventBus();
		bus.subscribe(GameEvent.class, events::add);
		return new GameEngine(bus, now::get, new RoleAssignmentService(new Random(5)), new Random(5),
				RulesEngine.ReinfectionPolicy.IGNORE_WHILE_ACTIVE);
	}

	/** A game in day 1 with an infection, a message, a used syringe and some time spent. */
	private static GameEngine playedGame(AtomicLong now) {
		GameEngine engine = engine(now, new ArrayList<>());
		List<LobbyMember> members = RoleAssignmentServiceTest.members(8);
		engine.start(new LaunchPlan(members, List.of(), RoleAssignmentServiceTest.bedrooms(members)), SETTINGS);
		now.addAndGet(90_000);
		engine.tick();
		GameSession session = engine.session().orElseThrow();
		assertEquals(GamePhase.NIGHT, session.phase());
		List<SessionPlayer> terrorists = session.circle().stream().filter(p -> p.role() == Role.TERRORIST).toList();
		SessionPlayer target = session.circle().stream().filter(p -> p.role() == Role.ORDINARY_CITIZEN).findFirst().orElseThrow();
		terrorists.forEach(t -> assertTrue(engine.voteInfection(t.id(), target.number()).success()));
		SessionPlayer other = session.circle().stream().filter(p -> !p.id().equals(terrorists.get(0).id())).findFirst().orElseThrow();
		assertTrue(engine.sendMessage(terrorists.get(0).id(), other.number(), "Rendez-vous au labo").success());
		now.addAndGet(60_000);
		engine.tick();
		assertEquals(GamePhase.DAY, engine.session().orElseThrow().phase());
		assertTrue(engine.inject(terrorists.get(1).id(), target.number()).success());
		now.addAndGet(42_000);
		engine.tick();
		return engine;
	}

	private static Map<String, Object> withoutClock(Map<String, Object> state) {
		Map<String, Object> copy = new LinkedHashMap<>(state);
		copy.remove("clock");
		return copy;
	}

	@Test
	void restoredGameHasTheSameStateAndTimeLeft() {
		AtomicLong now = new AtomicLong();
		GameEngine original = playedGame(now);
		Map<String, Object> saved = original.exportState();
		String text = codec.encode(saved);
		assertTrue(text.contains("Rendez-vous au labo"));

		AtomicLong later = new AtomicLong(5_000_000);
		List<GameEvent> events = new ArrayList<>();
		GameEngine restored = engine(later, events);
		GameSession session = restored.restore(codec.decode(text));
		assertEquals(GamePhase.DAY, session.phase());
		assertEquals(1, session.day());
		assertTrue(session.players().stream().noneMatch(SessionPlayer::connected));
		assertTrue(events.contains(new GameRestoredEvent(session.id())));
		assertEquals(codec.encode(withoutClock(saved)), codec.encode(withoutClock(restored.exportState())));
		// The clock was frozen while the server was down.
		assertEquals(original.clock().remainingMillis(), restored.clock().remainingMillis());
		later.addAndGet(restored.clock().remainingMillis());
		restored.tick();
		assertEquals(GamePhase.ANNOUNCEMENTS, restored.session().orElseThrow().phase());
	}

	@Test
	void restoredRulesDoNotReplayResolvedEvents() {
		AtomicLong now = new AtomicLong();
		GameEngine original = playedGame(now);
		GameEngine restored = engine(new AtomicLong(), new ArrayList<>());
		restored.restore(codec.decode(codec.encode(original.exportState())));
		RulesEngine rules = restored.rules().orElseThrow();
		assertEquals(original.rules().orElseThrow().infections(), rules.infections());
		GameSession session = restored.session().orElseThrow();
		session.circle().stream().filter(p -> p.role() == Role.TERRORIST)
				.forEach(t -> assertEquals(original.rules().orElseThrow().hasSyringe(t.id()), rules.hasSyringe(t.id())));
		// The vote is resolved: a new vote is refused.
		SessionPlayer terrorist = session.circle().stream().filter(p -> p.role() == Role.TERRORIST).findFirst().orElseThrow();
		assertFalse(restored.voteInfection(terrorist.id(), 1).success());
	}

	@Test
	void offlineMessagesAreDeliveredAfterTheRestart() {
		GameEngine original = playedGame(new AtomicLong());
		GameEngine restored = engine(new AtomicLong(), new ArrayList<>());
		restored.restore(codec.decode(codec.encode(original.exportState())));
		GameSession session = restored.session().orElseThrow();
		SessionPlayer sender = session.circle().get(0);
		SessionPlayer receiver = session.circle().get(1);
		restored.onPlayerConnected(sender.id());
		assertTrue(restored.sendMessage(sender.id(), receiver.number(), "Tu es là ?").success());
		assertEquals(1, restored.phone().orElseThrow().deliverPending(receiver.id()).size());
	}

	@Test
	void invalidSavesAreRejectedWithoutStartingAGame() {
		GameEngine original = playedGame(new AtomicLong());
		Map<String, Object> state = original.exportState();
		GameEngine target = engine(new AtomicLong(), new ArrayList<>());

		Map<String, Object> wrongVersion = new LinkedHashMap<>(state);
		wrongVersion.put("version", 99);
		assertThrows(IllegalArgumentException.class, () -> target.restore(wrongVersion));

		Map<String, Object> missing = new LinkedHashMap<>(state);
		missing.remove("rules");
		assertThrows(IllegalArgumentException.class, () -> target.restore(missing));

		@SuppressWarnings("unchecked")
		Map<String, Object> session = new LinkedHashMap<>((Map<String, Object>) state.get("session"));
		session.put("phase", "LUNCH");
		Map<String, Object> badPhase = new LinkedHashMap<>(state);
		badPhase.put("session", session);
		assertThrows(IllegalArgumentException.class, () -> target.restore(badPhase));
		assertFalse(target.isRunning());
		assertNotNull(UUID.randomUUID());
	}
}

package com.virus.game;

import static org.junit.jupiter.api.Assertions.*;

import com.virus.core.event.EventBus;
import com.virus.game.GameEvents.GameEndedEvent;
import com.virus.game.GameEvents.PlayerEliminatedEvent;
import com.virus.game.roles.RoleWorld;
import com.virus.game.rules.RulesEngine;
import com.virus.lobby.LaunchPlan;
import com.virus.lobby.LobbyMember;
import com.virus.persistence.game.GameStateCodec;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Phase 9: complete games at 8 and 12 players with random, often invalid, actions (TESTING_STRATEGY §3, §4).
 * Every few steps the game is saved and restored into a new engine, which then carries on (§3 persistence).
 * Invariants: no exception, an elimination happens once and is final, exactly one end of game, the state
 * survives a restore unchanged.
 */
class GameSimulationTest {
	private static final GameSettings SETTINGS = new GameSettings(10_000, 60_000, 30_000, 60_000, 360_000, 15_000);
	private static final int GAMES_PER_SIZE = 40;
	private static final int MAX_DAYS = 60;
	private static final long STEP_MILLIS = 5_000;

	private final GameStateCodec codec = new GameStateCodec();

	private final class Simulation {
		final Random random;
		final AtomicLong now = new AtomicLong();
		final EventBus bus = new EventBus();
		final List<GameEndedEvent> endings = new ArrayList<>();
		final Set<UUID> eliminated = new HashSet<>();
		GameEngine engine;
		int restores;

		Simulation(long seed) {
			random = new Random(seed);
			bus.subscribe(GameEndedEvent.class, endings::add);
			bus.subscribe(PlayerEliminatedEvent.class, event -> assertTrue(eliminated.add(event.playerId()),
					"eliminated twice: " + event.playerId()));
			engine = newEngine();
		}

		GameEngine newEngine() {
			GameEngine created = new GameEngine(bus, now::get, new RoleAssignmentService(new Random(random.nextLong())),
					new Random(random.nextLong()), RulesEngine.ReinfectionPolicy.IGNORE_WHILE_ACTIVE);
			created.setRoleWorld(RoleWorld.ANYWHERE);
			return created;
		}

		void run(int size) {
			List<LobbyMember> members = RoleAssignmentServiceTest.members(size);
			engine.start(new LaunchPlan(members, List.of(), RoleAssignmentServiceTest.bedrooms(members)), SETTINGS);
			int steps = 0;
			while (engine.isRunning()) {
				GameSession session = engine.session().orElseThrow();
				assertTrue(session.day() <= MAX_DAYS, "game still running on day " + session.day());
				checkInvariants(session, size);
				assertTrue(steps < 20_000, "game stuck in " + session.phase() + " day " + session.day());
				if (session.phase() == GamePhase.REVEAL) {
					if (engine.paused()) {
						engine.resume();
					}
					if (engine.clock().elapsedMillis() >= SETTINGS.revealMinimumMillis()) {
						session.players().forEach(p -> engine.confirmReveal(p.id()));
					}
				} else if (session.phase() == GamePhase.INTRODUCTION) {
					if (engine.paused()) {
						engine.resume();
					}
					engine.skipIntroduction();
				} else {
					act(session);
				}
				if (++steps % 25 == 0 && engine.isRunning() && engine.session().orElseThrow().phase() != GamePhase.FINISHED) {
					restore();
				}
				now.addAndGet(STEP_MILLIS);
				engine.tick();
			}
			assertEquals(1, endings.size(), "exactly one end of game");
		}

		void checkInvariants(GameSession session, int size) {
			assertEquals(size, session.players().size());
			assertEquals(size, session.players().stream().map(SessionPlayer::number).distinct().count());
			for (UUID dead : eliminated) {
				assertFalse(session.player(dead).orElseThrow().alive(), "an eliminated player came back");
			}
			assertEquals(2, session.players().stream().filter(p -> p.role() == Role.TERRORIST).count());
			assertTrue(session.players().stream().filter(SessionPlayer::antibodyCarrier).count() <= 1);
		}

		void act(GameSession session) {
			List<SessionPlayer> players = session.circle();
			int n = players.size();
			for (SessionPlayer actor : players) {
				if (random.nextInt(3) != 0) {
					continue;
				}
				UUID id = actor.id();
				int target = random.nextInt(n + 2); // 0 and n+1 are invalid numbers
				switch (random.nextInt(16)) {
					case 0 -> engine.voteInfection(id, target);
					case 1 -> engine.inject(id, target);
					case 2 -> {
						if (random.nextInt(4) == 0) {
							engine.shoot(id, target);
						}
					}
					case 3 -> engine.medicalTest(id);
					case 4 -> engine.investigate(id, target);
					case 5 -> engine.takeSample(id, target);
					case 6 -> engine.giveSample(id);
					case 7 -> engine.analyze(id);
					case 8 -> engine.cloneDna(id);
					case 9 -> {
						if (random.nextInt(4) == 0) {
							engine.sendMessage(id, target, random.nextBoolean() ? "message " + random.nextInt() : "x".repeat(300));
						}
					}
					case 10 -> engine.call(id, target);
					case 11 -> engine.acceptCall(id);
					case 12 -> engine.hangUp(id);
					case 13 -> {
						if (actor.connected()) {
							engine.onPlayerDisconnected(id);
						} else {
							engine.onPlayerConnected(id);
						}
					}
					case 14 -> {
						if (random.nextInt(10) == 0) {
							if (engine.paused()) {
								engine.resume();
							} else {
								engine.pause();
							}
						}
					}
					default -> engine.declineCall(id);
				}
				if (!engine.isRunning() || engine.session().orElseThrow().phase() == GamePhase.FINISHED) {
					return;
				}
			}
			// Hosts do not forget a pause for ever.
			if (engine.paused() && random.nextInt(3) == 0) {
				engine.resume();
			}
		}

		void restore() {
			Map<String, Object> state = engine.exportState();
			GameEngine restored = newEngine();
			restored.restore(codec.decode(codec.encode(state)));
			assertEquals(codec.encode(withoutConnections(state)), codec.encode(withoutConnections(restored.exportState())));
			// After a restart everyone is disconnected; they come back.
			restored.session().orElseThrow().players().forEach(p -> restored.onPlayerConnected(p.id()));
			engine = restored;
			restores++;
		}
	}

	/** Connections are not saved (everyone comes back disconnected) and the clock moves on read. */
	private static Map<String, Object> withoutConnections(Map<String, Object> state) {
		Map<String, Object> copy = new LinkedHashMap<>(state);
		copy.remove("clock");
		return copy;
	}

	@ParameterizedTest
	@ValueSource(ints = {8, 9, 10, 11, 12})
	void randomGamesAlwaysEndCleanly(int size) {
		int restores = 0;
		for (int game = 0; game < GAMES_PER_SIZE; game++) {
			Simulation simulation = new Simulation(size * 1000L + game);
			simulation.run(size);
			restores += simulation.restores;
		}
		assertTrue(restores > GAMES_PER_SIZE, "games were saved and restored along the way");
	}
}

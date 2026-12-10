package com.virus.game;

import static org.junit.jupiter.api.Assertions.*;

import com.virus.comms.VoiceRouter;
import com.virus.config.VirusConfig;
import com.virus.core.event.EventBus;
import com.virus.game.roles.Point;
import com.virus.game.roles.RoleWorld;
import com.virus.game.rules.RulesEngine;
import com.virus.lobby.LaunchPlan;
import com.virus.lobby.LobbyMember;
import com.virus.persistence.game.GameSaves;
import com.virus.persistence.game.MemoryGameStore;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

/**
 * Phase 9, TESTING_STRATEGY §5: a 12-player game costs little per server tick (50 ms budget). Bounds are
 * ten times above what a developer machine measures, so they catch a regression without being flaky.
 */
class PerformanceTest {
	private static final GameSettings SETTINGS = new GameSettings(10_000, 60_000, 30_000, 60_000, 360_000, 15_000);

	private final AtomicLong now = new AtomicLong();

	private GameEngine twelvePlayerDay(EventBus bus) {
		GameEngine engine = new GameEngine(bus, now::get, new RoleAssignmentService(new Random(2)), new Random(2),
				RulesEngine.ReinfectionPolicy.IGNORE_WHILE_ACTIVE);
		engine.setRoleWorld(RoleWorld.ANYWHERE);
		List<LobbyMember> members = RoleAssignmentServiceTest.members(12);
		engine.start(new LaunchPlan(members, List.of(), RoleAssignmentServiceTest.bedrooms(members)), SETTINGS);
		now.addAndGet(150_000);
		engine.tick();
		assertEquals(GamePhase.DAY, engine.session().orElseThrow().phase());
		return engine;
	}

	@Test
	void engineAndSavesStayFarBelowTheTickBudget() {
		EventBus bus = new EventBus();
		GameEngine engine = twelvePlayerDay(bus);
		GameSession session = engine.session().orElseThrow();
		// A busy phone: 1,000 messages in the state.
		List<SessionPlayer> players = session.circle();
		for (int i = 0; i < 1_000; i++) {
			SessionPlayer from = players.get(i % 12);
			engine.sendMessage(from.id(), players.get((i + 1) % 12).number(), "Message numéro " + i + " avec un peu de texte.");
		}
		GameSaves saves = new GameSaves(engine, new MemoryGameStore(), true, bus, now::get, 30, () -> "minecraft:overworld");
		int ticks = 2_000;
		long start = System.nanoTime();
		for (int i = 0; i < ticks; i++) {
			now.addAndGet(50);
			engine.tick();
			saves.tick(() -> false);
		}
		double perTickMillis = (System.nanoTime() - start) / 1e6 / ticks;
		System.out.println("[perf] engine + saves per tick: " + perTickMillis + " ms");
		assertTrue(perTickMillis < 2.0, "engine + saves per tick: " + perTickMillis + " ms");

		// A critical change on every tick (worst case): each one is saved.
		start = System.nanoTime();
		for (int i = 0; i < 200; i++) {
			engine.sendMessage(players.get(0).id(), players.get(1).number(), "x" + i);
			saves.tick(() -> false);
		}
		double perSaveMillis = (System.nanoTime() - start) / 1e6 / 200;
		System.out.println("[perf] full save: " + perSaveMillis + " ms");
		assertTrue(perSaveMillis < 50.0, "full save of a busy game: " + perSaveMillis + " ms");
	}

	@Test
	void voiceRoutingFor12SpeakersIsCheap() {
		GameEngine engine = twelvePlayerDay(new EventBus());
		GameSession session = engine.session().orElseThrow();
		VoiceRouter router = new VoiceRouter(new VirusConfig.ProximityVoiceConfig(16, true, false, false, false));
		Map<UUID, Point> positions = new HashMap<>();
		Random random = new Random(1);
		List<UUID> online = session.circle().stream().map(SessionPlayer::id).toList();
		online.forEach(id -> positions.put(id, new Point(random.nextInt(40), 64, random.nextInt(40))));
		// 12 speakers, 50 microphone packets per second each, for 10 seconds.
		int packets = 12 * 50 * 10;
		long start = System.nanoTime();
		int deliveries = 0;
		for (int i = 0; i < packets; i++) {
			UUID speaker = online.get(i % 12);
			deliveries += router.route(id -> true, true, speaker, online, Optional.empty(), id -> Optional.ofNullable(positions.get(id)))
					.size();
		}
		double perPacketMicros = (System.nanoTime() - start) / 1e3 / packets;
		assertTrue(deliveries > 0);
		System.out.println("[perf] voice routing per packet: " + perPacketMicros + " µs");
		assertTrue(perPacketMicros < 200.0, "voice routing per packet: " + perPacketMicros + " µs");
	}
}

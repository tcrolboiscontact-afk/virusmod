package com.virus.persistence.game;

import static org.junit.jupiter.api.Assertions.*;

import com.virus.core.event.EventBus;
import com.virus.game.GameEngine;
import com.virus.game.GamePhase;
import com.virus.game.GameSettings;
import com.virus.game.RoleAssignmentService;
import com.virus.game.rules.RulesEngine;
import com.virus.lobby.LaunchPlan;
import com.virus.lobby.LobbyMember;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class GameSavesTest {
	private static final GameSettings SETTINGS = new GameSettings(10_000, 60_000, 30_000, 60_000, 360_000, 15_000);

	private final AtomicLong now = new AtomicLong();

	/** Counts writes. */
	private static final class CountingStore implements GameStore {
		final MemoryGameStore delegate = new MemoryGameStore();
		final AtomicInteger saves = new AtomicInteger();

		@Override
		public Optional<SavedGame> load() {
			return delegate.load();
		}

		@Override
		public void save(SavedGame game) {
			saves.incrementAndGet();
			delegate.save(game);
		}

		@Override
		public void clear() {
			delegate.clear();
		}
	}

	private record Server(GameEngine engine, GameSaves saves) {
	}

	private Server server(GameStore store) {
		EventBus bus = new EventBus();
		GameEngine engine = new GameEngine(bus, now::get, new RoleAssignmentService(new Random(1)), new Random(1),
				RulesEngine.ReinfectionPolicy.IGNORE_WHILE_ACTIVE);
		return new Server(engine, new GameSaves(engine, store, true, bus, now::get, 30, () -> "minecraft:overworld"));
	}

	private static void start(GameEngine engine) {
		List<LobbyMember> members = new ArrayList<>();
		Map<UUID, String> bedrooms = new HashMap<>();
		for (int i = 0; i < 8; i++) {
			LobbyMember member = new LobbyMember(UUID.randomUUID(), "P" + i, true, i);
			members.add(member);
			bedrooms.put(member.id(), "room_" + i);
		}
		engine.start(new LaunchPlan(members, List.of(), bedrooms), SETTINGS);
	}

	private void elapse(Server server, long millis) {
		now.addAndGet(millis);
		server.engine().tick();
		server.saves().tick(() -> false);
	}

	@Test
	void criticalChangesAreSavedAtOnceAndTheClockEveryInterval() {
		CountingStore store = new CountingStore();
		Server server = server(store);
		start(server.engine());
		server.saves().tick(() -> false);
		assertEquals(1, store.saves.get(), "first save right after the launch");
		elapse(server, 1_000);
		elapse(server, 1_000);
		assertEquals(1, store.saves.get(), "the passing of time alone waits for the interval");
		elapse(server, 30_000);
		assertEquals(2, store.saves.get());
		elapse(server, 30_000); // reveal timeout: phase change
		assertEquals(GamePhase.INTRODUCTION, server.engine().session().orElseThrow().phase());
		assertEquals(3, store.saves.get());
		assertEquals("INTRODUCTION", store.load().orElseThrow().phase());
	}

	@Test
	void theEndOfTheGameDeletesTheSave() {
		CountingStore store = new CountingStore();
		Server server = server(store);
		start(server.engine());
		server.saves().tick(() -> false);
		assertTrue(store.load().isPresent());
		server.engine().stop("test");
		assertTrue(store.load().isEmpty());
	}

	private SavedGame savedDuringNight() {
		MemoryGameStore store = new MemoryGameStore();
		Server first = server(store);
		start(first.engine());
		elapse(first, 90_000);
		elapse(first, 10_000);
		first.saves().flush();
		return store.load().orElseThrow();
	}

	@Test
	void aHostChoosesToResumeOrRestart() {
		SavedGame saved = savedDuringNight();
		MemoryGameStore store = new MemoryGameStore();
		store.save(saved);
		Server server = server(store);
		assertEquals(GameSaves.Status.PENDING, server.saves().onServerStarted());
		assertTrue(server.saves().blocksLaunch());
		now.addAndGet(120_000);
		server.saves().tick(() -> true);
		assertFalse(server.engine().isRunning(), "a connected host decides");
		assertEquals(GamePhase.NIGHT, server.saves().resume().orElseThrow().phase());
		assertEquals(50_000, server.engine().clock().remainingMillis());
		assertFalse(server.saves().blocksLaunch());

		MemoryGameStore other = new MemoryGameStore();
		other.save(saved);
		Server restarted = server(other);
		restarted.saves().onServerStarted();
		assertTrue(restarted.saves().restart());
		assertTrue(other.load().isEmpty());
		assertFalse(restarted.engine().isRunning());
		assertFalse(restarted.saves().blocksLaunch());
	}

	@Test
	void withoutAHostTheGameResumesAfterSixtySeconds() {
		MemoryGameStore store = new MemoryGameStore();
		store.save(savedDuringNight());
		Server server = server(store);
		server.saves().onServerStarted();
		now.addAndGet(GameSaves.AUTO_RESUME_MILLIS - 1);
		server.saves().tick(() -> false);
		assertFalse(server.engine().isRunning());
		now.addAndGet(1);
		server.saves().tick(() -> false);
		assertTrue(server.engine().isRunning());
	}

	@Test
	void anUnreadableSaveBlocksTheRecoveryUntilDiscarded() {
		MemoryGameStore store = new MemoryGameStore();
		SavedGame saved = savedDuringNight();
		store.save(new SavedGame(saved.sessionId(), saved.phase(), saved.day(), saved.worldId(), saved.version(), "{session: [",
				saved.createdAt(), saved.updatedAt()));
		Server server = server(store);
		assertEquals(GameSaves.Status.RECOVERY, server.saves().onServerStarted());
		assertTrue(server.saves().problem().isPresent());
		assertTrue(server.saves().resume().isEmpty());
		now.addAndGet(120_000);
		server.saves().tick(() -> false);
		assertFalse(server.engine().isRunning(), "never resumed automatically");
		assertTrue(server.saves().restart());
		assertEquals(GameSaves.Status.NONE, server.saves().status());

		MemoryGameStore incompatible = new MemoryGameStore();
		incompatible.save(new SavedGame(saved.sessionId(), saved.phase(), saved.day(), saved.worldId(), 99, saved.state(),
				saved.createdAt(), saved.updatedAt()));
		assertEquals(GameSaves.Status.RECOVERY, server(incompatible).saves().onServerStarted());
	}

	@Test
	void aStoreFailureDoesNotStopTheGame() {
		GameStore broken = new GameStore() {
			@Override
			public Optional<SavedGame> load() {
				return Optional.empty();
			}

			@Override
			public void save(SavedGame game) {
				throw new GameStoreException("disk full");
			}

			@Override
			public void clear() {
			}
		};
		Server server = server(broken);
		start(server.engine());
		elapse(server, 61_000);
		assertTrue(server.engine().isRunning());
	}
}

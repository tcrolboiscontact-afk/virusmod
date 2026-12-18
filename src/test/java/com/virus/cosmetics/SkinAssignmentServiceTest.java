package com.virus.cosmetics;

import static org.junit.jupiter.api.Assertions.*;

import com.virus.config.VirusConfig;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SkinAssignmentServiceTest {

	private static SkinAssignmentService service(VirusConfig.SkinsConfig skins, long seed) {
		return new SkinAssignmentService(() -> skins, new Random(seed));
	}

	private static List<UUID> players(int count) {
		List<UUID> ids = new ArrayList<>();
		for (int i = 0; i < count; i++) {
			ids.add(UUID.randomUUID());
		}
		return ids;
	}

	@Test
	void twelvePlayersInTheLobbyGetTwelveDistinctSkins() {
		for (long seed = 0; seed < 50; seed++) {
			SkinAssignmentService service = service(VirusConfig.SkinsConfig.placeholders(), seed);
			Set<String> seen = new HashSet<>();
			for (UUID id : players(12)) {
				seen.add(service.assign(id).orElseThrow().id());
			}
			assertEquals(12, seen.size());
		}
	}

	@Test
	void aThirteenthPlayerSharesASkinButNoSkinIsUsedThreeTimes() {
		SkinAssignmentService service = service(VirusConfig.SkinsConfig.placeholders(), 7);
		Map<String, Integer> uses = new HashMap<>();
		for (UUID id : players(24)) {
			uses.merge(service.assign(id).orElseThrow().id(), 1, Integer::sum);
		}
		assertTrue(uses.values().stream().allMatch(count -> count == 2));
	}

	@Test
	void aPlayerKeepsTheirSkinWhenAssignedAgain() {
		SkinAssignmentService service = service(VirusConfig.SkinsConfig.placeholders(), 1);
		UUID id = UUID.randomUUID();
		VirusConfig.SkinEntry first = service.assign(id).orElseThrow();
		for (int i = 0; i < 10; i++) {
			assertEquals(first, service.assign(id).orElseThrow());
		}
	}

	@Test
	void aReleasedSkinCanBeDrawnAgain() {
		SkinAssignmentService service = service(VirusConfig.SkinsConfig.placeholders(), 3);
		List<UUID> ids = players(12);
		ids.forEach(service::assign);
		VirusConfig.SkinEntry freed = service.skinOf(ids.get(0)).orElseThrow();
		service.release(ids.get(0));
		assertEquals(freed, service.assign(UUID.randomUUID()).orElseThrow());
	}

	@Test
	void gameDealIsDistinctAndReproducibleFromTheSessionId() {
		UUID session = UUID.randomUUID();
		List<UUID> ids = players(12);
		Map<UUID, Integer> numbers = new HashMap<>();
		for (int i = 0; i < ids.size(); i++) {
			numbers.put(ids.get(i), i + 1);
		}
		SkinAssignmentService first = service(VirusConfig.SkinsConfig.placeholders(), 1);
		SkinAssignmentService resumed = service(VirusConfig.SkinsConfig.placeholders(), 99);
		first.dealForGame(session, numbers);
		resumed.dealForGame(session, numbers);
		Set<String> seen = new HashSet<>();
		for (UUID id : ids) {
			assertEquals(first.skinOf(id), resumed.skinOf(id));
			seen.add(first.skinOf(id).orElseThrow().id());
		}
		assertEquals(12, seen.size());
	}

	@Test
	void disabledSkinsAssignNothing() {
		SkinAssignmentService service = service(new VirusConfig.SkinsConfig(false, VirusConfig.SkinsConfig.placeholders().list()), 1);
		assertTrue(service.assign(UUID.randomUUID()).isEmpty());
		assertTrue(service.snapshot().isEmpty());
		assertFalse(service.enabled());
	}

	@Test
	void onlyTheFirstTwelveSkinsAreUsed() {
		List<VirusConfig.SkinEntry> entries = new ArrayList<>(VirusConfig.SkinsConfig.placeholders().list());
		entries.add(new VirusConfig.SkinEntry("extra", "Extra", "extra", VirusConfig.SkinModel.SLIM));
		SkinAssignmentService service = service(new VirusConfig.SkinsConfig(true, entries), 5);
		assertEquals(12, service.pool().size());
		for (UUID id : players(40)) {
			assertNotEquals("extra", service.assign(id).orElseThrow().id());
		}
	}
}

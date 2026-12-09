package com.virus.comms;

import static com.virus.game.TestSessions.id;
import static org.junit.jupiter.api.Assertions.*;

import com.virus.config.VirusConfig;
import com.virus.game.GamePhase;
import com.virus.game.GameSession;
import com.virus.game.TestSessions;
import com.virus.game.roles.Point;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class VoiceRouterTest {
	private final VoiceRouter router = new VoiceRouter(new VirusConfig.ProximityVoiceConfig(16, true, false, false, false));
	private GameSession session;
	private final Map<UUID, Point> positions = new HashMap<>();
	private List<UUID> online;

	@BeforeEach
	void setUp() {
		session = TestSessions.standard();
		TestSessions.at(session, GamePhase.DAY, 1);
		online = session.circle().stream().map(p -> p.id()).toList();
		// Player n stands at x = (n - 1) * 3 blocks.
		session.circle().forEach(p -> positions.put(p.id(), new Point((p.number() - 1) * 3, 64, 0)));
	}

	private Map<UUID, VoiceRouter.Delivery> route(int speaker, Optional<UUID> partner, boolean paused) {
		boolean proximity = router.proximityEnabled(session.phase(), paused);
		return router.route(id -> session.player(id).map(p -> p.alive()).orElse(false), proximity, id(session, speaker), online,
				partner, id -> Optional.ofNullable(positions.get(id)))
				.stream().collect(Collectors.toMap(VoiceRouter.Delivery::listenerId, d -> d));
	}

	@Test
	void proximityByDayWithinTheRange() {
		Map<UUID, VoiceRouter.Delivery> heard = route(1, Optional.empty(), false);
		assertTrue(heard.containsKey(id(session, 6)), "15 blocks");
		assertFalse(heard.containsKey(id(session, 7)), "18 blocks");
		assertEquals(VoiceRouter.Mode.NEARBY, heard.get(id(session, 2)).mode());
	}

	@Test
	void noProximityAtNightOrDuringAPause() {
		TestSessions.at(session, GamePhase.NIGHT, 2);
		assertTrue(route(1, Optional.empty(), false).isEmpty());
		TestSessions.at(session, GamePhase.DAY, 2);
		assertTrue(route(1, Optional.empty(), true).isEmpty());
	}

	@Test
	void callPartnerHearsEverywhereOthersOnlyWithinTwoBlocks() {
		positions.put(id(session, 9), new Point(500, 64, 0));
		Map<UUID, VoiceRouter.Delivery> heard = route(1, Optional.of(id(session, 9)), false);
		assertEquals(VoiceRouter.Mode.DIRECT, heard.get(id(session, 9)).mode());
		assertFalse(heard.containsKey(id(session, 2)), "3 blocks away: beyond the 2-block leak");
		positions.put(id(session, 2), new Point(1.5, 64, 0));
		heard = route(1, Optional.of(id(session, 9)), false);
		assertEquals(VoiceRouter.CALL_LEAK_RANGE, heard.get(id(session, 2)).range());

		TestSessions.at(session, GamePhase.NIGHT, 2);
		heard = route(1, Optional.of(id(session, 9)), false);
		assertEquals(1, heard.size(), "at night only the partner");
	}

	@Test
	void spectatorsAndLivingNeverHearEachOther() {
		session.eliminate(id(session, 2));
		session.eliminate(id(session, 3));
		Map<UUID, VoiceRouter.Delivery> fromLiving = route(1, Optional.empty(), false);
		assertFalse(fromLiving.containsKey(id(session, 2)));
		Map<UUID, VoiceRouter.Delivery> fromDead = route(2, Optional.empty(), false);
		assertEquals(List.of(id(session, 3)), List.copyOf(fromDead.keySet()));
		TestSessions.at(session, GamePhase.NIGHT, 2);
		assertEquals(1, route(2, Optional.empty(), false).size(), "spectators talk at any time");
	}
}

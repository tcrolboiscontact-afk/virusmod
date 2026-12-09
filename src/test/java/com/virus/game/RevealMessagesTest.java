package com.virus.game;

import static org.junit.jupiter.api.Assertions.*;

import com.virus.core.event.EventBus;
import com.virus.game.rules.RulesEngine;
import com.virus.lobby.LaunchPlan;
import com.virus.lobby.LobbyMember;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class RevealMessagesTest {
	private GameSession session() {
		List<LobbyMember> members = RoleAssignmentServiceTest.members(12);
		return new GameEngine(new EventBus(), () -> 0L, new RoleAssignmentService(new Random(5)), new Random(5), RulesEngine.ReinfectionPolicy.IGNORE_WHILE_ACTIVE)
				.start(new LaunchPlan(members, List.of(), RoleAssignmentServiceTest.bedrooms(members)),
						new GameSettings(10_000, 60_000, 30_000, 60_000, 360_000, 15_000));
	}

	@Test
	void partnersAreRevealedOnlyToTerroristsAndResearchers() {
		GameSession session = session();
		for (SessionPlayer player : session.players()) {
			String text = String.join("\n", RevealMessages.forPlayer(session, player));
			boolean shouldKnowPartner = player.role() == Role.TERRORIST || player.role() == Role.RESEARCHER;
			assertEquals(shouldKnowPartner, text.contains("partenaire"), player.role().name());
			assertTrue(text.contains(player.role().displayName()));
		}
	}

	@Test
	void theCarrierIsNeverTold() {
		GameSession session = session();
		SessionPlayer carrier = session.players().stream().filter(SessionPlayer::antibodyCarrier).findFirst().orElseThrow();
		String text = String.join("\n", RevealMessages.forPlayer(session, carrier)).toLowerCase();
		assertFalse(text.contains("anticorps"));
		assertTrue(text.contains("citoyen ordinaire"));
	}
}

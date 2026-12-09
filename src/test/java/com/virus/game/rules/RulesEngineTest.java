package com.virus.game.rules;

import static com.virus.game.TestSessions.alive;
import static com.virus.game.TestSessions.id;
import static org.junit.jupiter.api.Assertions.*;

import com.virus.game.GamePhase;
import com.virus.game.GameSession;
import com.virus.game.Role;
import com.virus.game.TestSessions;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class RulesEngineTest {
	private static RulesEngine rules(GameSession session) {
		return new RulesEngine(session, new Random(1), RulesEngine.ReinfectionPolicy.IGNORE_WHILE_ACTIVE);
	}

	/** Infects player {@code number} on day 1 through a unanimous terrorist vote. */
	private static void infectOnDayOne(GameSession session, RulesEngine rules, int number) {
		assertTrue(rules.voteInfection(id(session, 1), number, GamePhase.NIGHT, 1).success());
		assertTrue(rules.voteInfection(id(session, 2), number, GamePhase.NIGHT, 1).success());
		rules.resolveInfectionVote();
		rules.onDayStart(1);
	}

	private static boolean infected(GameSession session, RulesEngine rules, int number) {
		return rules.currentInfection(id(session, number)).isPresent();
	}

	// ----- infection vote

	@Test
	void voteRules() {
		GameSession session = TestSessions.standard();
		RulesEngine rules = rules(session);
		assertFalse(rules.voteInfection(id(session, 3), 4, GamePhase.NIGHT, 1).success(), "not a terrorist");
		assertFalse(rules.voteInfection(id(session, 1), 4, GamePhase.DAY, 1).success(), "not at night");
		assertFalse(rules.voteInfection(id(session, 1), 4, GamePhase.NIGHT, 2).success(), "only night 1");
		assertFalse(rules.voteInfection(id(session, 1), 42, GamePhase.NIGHT, 1).success(), "unknown number");
		assertTrue(rules.voteInfection(id(session, 1), 1, GamePhase.NIGHT, 1).success(), "self allowed");
		assertTrue(rules.voteInfection(id(session, 1), 2, GamePhase.NIGHT, 1).success(), "partner allowed, vote changed");
		assertEquals(2, rules.infectionVotes().get(id(session, 1)));
	}

	@Test
	void sameTargetIsInfected() {
		GameSession session = TestSessions.standard();
		RulesEngine rules = rules(session);
		infectOnDayOne(session, rules, 5);
		assertEquals(1, rules.currentInfection(id(session, 5)).orElseThrow().createdDay());
	}

	@Test
	void differentTargetsPickOneOfTheTwoAndASingleVoteCounts() {
		Set<UUID> chosen = new HashSet<>();
		Random shared = new Random(42);
		for (int draw = 0; draw < 30; draw++) {
			GameSession session = TestSessions.standard();
			RulesEngine rules = new RulesEngine(session, shared, RulesEngine.ReinfectionPolicy.IGNORE_WHILE_ACTIVE);
			rules.voteInfection(id(session, 1), 4, GamePhase.NIGHT, 1);
			rules.voteInfection(id(session, 2), 6, GamePhase.NIGHT, 1);
			UUID target = rules.resolveInfectionVote().orElseThrow();
			assertTrue(target.equals(id(session, 4)) || target.equals(id(session, 6)));
			chosen.add(target.equals(id(session, 4)) ? new UUID(0, 4) : new UUID(0, 6));
		}
		assertEquals(2, chosen.size(), "both targets can be drawn");

		GameSession session = TestSessions.standard();
		RulesEngine rules = rules(session);
		rules.voteInfection(id(session, 2), 7, GamePhase.NIGHT, 1);
		assertEquals(id(session, 7), rules.resolveInfectionVote().orElseThrow());
		assertTrue(rules.resolveInfectionVote().isEmpty(), "resolved once");
	}

	@Test
	void noVoteInfectsSomeoneAtRandom() {
		GameSession session = TestSessions.standard();
		RulesEngine rules = rules(session);
		assertTrue(rules.resolveInfectionVote().isPresent());
		assertEquals(1, rules.infections().size());
	}

	// ----- propagation and deaths

	@Test
	void infectionTimelinePropagatesThenKills() {
		GameSession session = TestSessions.standard();
		RulesEngine rules = rules(session);
		infectOnDayOne(session, rules, 5);

		rules.onDayStart(2);
		assertTrue(infected(session, rules, 4));
		assertTrue(infected(session, rules, 6));
		assertTrue(alive(session, 5), "death only at J+2");

		RulesEngine.Outcome day3 = rules.onDayStart(3);
		assertFalse(alive(session, 5));
		assertEquals(List.of(EliminationCause.VIRUS), day3.eliminations().stream().map(RulesEngine.Elimination::cause).toList());
		assertTrue(infected(session, rules, 3), "propagation from 4");
		assertTrue(infected(session, rules, 7), "propagation from 6");
		assertEquals(2, rules.currentInfection(id(session, 4)).orElseThrow().createdDay(), "active infection not replaced");

		rules.onDayStart(4);
		assertFalse(alive(session, 4));
		assertFalse(alive(session, 6));
	}

	@Test
	void deadPlayersAreSkippedAndDisconnectedOnesIncluded() {
		GameSession session = TestSessions.standard();
		RulesEngine rules = rules(session);
		session.eliminate(id(session, 4));
		session.eliminate(id(session, 6));
		infectOnDayOne(session, rules, 5);
		rules.onDayStart(2);
		assertTrue(infected(session, rules, 3));
		assertTrue(infected(session, rules, 7));
	}

	@Test
	void circleWrapsAround() {
		GameSession session = TestSessions.standard();
		RulesEngine rules = rules(session);
		infectOnDayOne(session, rules, 1);
		rules.onDayStart(2);
		assertTrue(infected(session, rules, 9));
		assertTrue(infected(session, rules, 2));
	}

	@Test
	void theCarrierSurvivesButStillPropagates() {
		GameSession session = TestSessions.standard();
		RulesEngine rules = rules(session);
		infectOnDayOne(session, rules, 3);
		rules.onDayStart(2);
		rules.onDayStart(3);
		rules.onDayStart(4);
		assertTrue(alive(session, 3));
		assertFalse(alive(session, 2));
		assertFalse(alive(session, 4));
	}

	@Test
	void propagationOfADeadPlayerStillHappens() {
		GameSession session = TestSessions.standard();
		RulesEngine rules = rules(session);
		infectOnDayOne(session, rules, 5);
		session.eliminate(id(session, 5));
		rules.onDayStart(2);
		assertTrue(infected(session, rules, 4));
		assertTrue(infected(session, rules, 6));
	}

	@Test
	void twoPropagationsOnTheSameTargetMakeOneInfection() {
		GameSession session = TestSessions.standard();
		RulesEngine rules = rules(session);
		infectOnDayOne(session, rules, 5);
		rules.onDayStart(2); // 4 and 6 infected
		int before = rules.infections().size();
		rules.onDayStart(3); // 4 → 3 and 5(dead? no, dies after) ; 6 → 5 and 7: 5 still infected, absorbed
		assertEquals(before + 2, rules.infections().size());
	}

	// ----- antidote

	@Test
	void syringePreventsOnlyTheCurrentDeath() {
		GameSession session = TestSessions.standard();
		RulesEngine rules = rules(session);
		infectOnDayOne(session, rules, 5);
		assertFalse(rules.inject(id(session, 1), 5, GamePhase.NIGHT).success(), "daytime only");
		assertTrue(rules.inject(id(session, 1), 5, GamePhase.DAY).success());
		assertFalse(rules.inject(id(session, 1), 4, GamePhase.DAY).success(), "one syringe");
		rules.onDayStart(2);
		assertTrue(infected(session, rules, 4), "propagation not blocked");
		rules.onDayStart(3);
		assertTrue(alive(session, 5));
	}

	@Test
	void treatedPlayerCanBeReinfected() {
		GameSession session = TestSessions.standard();
		RulesEngine rules = rules(session);
		infectOnDayOne(session, rules, 5);
		rules.inject(id(session, 1), 5, GamePhase.DAY);
		rules.onDayStart(2);
		rules.onDayStart(3); // 4 and 6 propagate back to 5: new infection created day 3
		assertEquals(3, rules.currentInfection(id(session, 5)).orElseThrow().createdDay());
		rules.onDayStart(4);
		assertTrue(alive(session, 5));
		rules.onDayStart(5);
		assertFalse(alive(session, 5));
	}

	@Test
	void syringeOnHealthyTargetIsConsumedAndOnDeadTargetRefused() {
		GameSession session = TestSessions.standard();
		RulesEngine rules = rules(session);
		session.eliminate(id(session, 4));
		assertFalse(rules.inject(id(session, 1), 4, GamePhase.DAY).success());
		assertTrue(rules.hasSyringe(id(session, 1)), "not consumed on a dead target");
		assertTrue(rules.inject(id(session, 1), 1, GamePhase.DAY).success(), "self allowed");
		assertFalse(rules.hasSyringe(id(session, 1)));
		assertFalse(rules.inject(id(session, 5), 6, GamePhase.DAY).success(), "not a terrorist");
	}

	@Test
	void alwaysPolicyResetsTheCountdown() {
		GameSession session = TestSessions.standard();
		RulesEngine rules = new RulesEngine(session, new Random(1), RulesEngine.ReinfectionPolicy.ALWAYS);
		infectOnDayOne(session, rules, 5);
		rules.onDayStart(2);
		rules.onDayStart(3);
		assertEquals(3, rules.currentInfection(id(session, 5)).orElseThrow().createdDay());
		assertTrue(alive(session, 5));
	}

	// ----- shots

	@Test
	void terroristHasOneBullet() {
		GameSession session = TestSessions.standard();
		RulesEngine rules = rules(session);
		assertFalse(rules.shoot(id(session, 1), 4, GamePhase.NIGHT, 1).result().success());
		assertFalse(rules.shoot(id(session, 1), 1, GamePhase.DAY, 1).result().success(), "not self");
		session.eliminate(id(session, 6));
		assertFalse(rules.shoot(id(session, 1), 6, GamePhase.DAY, 1).result().success());
		assertTrue(rules.hasPistolBullet(id(session, 1)), "not consumed on a dead target");
		RulesEngine.ActionOutcome shot = rules.shoot(id(session, 1), 4, GamePhase.DAY, 1);
		assertTrue(shot.result().success());
		assertEquals(EliminationCause.TERRORIST_SHOT, shot.outcome().eliminations().get(0).cause());
		assertFalse(alive(session, 4));
		assertFalse(rules.shoot(id(session, 1), 5, GamePhase.DAY, 2).result().success(), "one bullet per game");
		assertFalse(rules.shoot(id(session, 3), 5, GamePhase.DAY, 1).result().success(), "citizens have no weapon");
	}

	@Test
	void vigilanteHasOneBulletPerDayAndDiesWithAnInnocent() {
		GameSession session = TestSessions.standard();
		RulesEngine rules = rules(session);
		assertTrue(rules.shoot(id(session, 8), 1, GamePhase.DAY, 1).result().success());
		assertFalse(alive(session, 1));
		assertTrue(alive(session, 8));
		assertFalse(rules.shoot(id(session, 8), 2, GamePhase.DAY, 1).result().success(), "once per day");

		RulesEngine.ActionOutcome innocent = rules.shoot(id(session, 8), 4, GamePhase.DAY, 2);
		assertTrue(innocent.result().success());
		assertFalse(alive(session, 4));
		assertFalse(alive(session, 8));
		assertTrue(innocent.outcome().eliminations().stream().anyMatch(e -> e.cause() == EliminationCause.VIGILANTE_SUICIDE));
	}

	// ----- victories

	@Test
	void vigilanteKillingBothTerroristsWinsWithTheCitizens() {
		GameSession session = TestSessions.standard();
		RulesEngine rules = rules(session);
		assertTrue(rules.shoot(id(session, 8), 1, GamePhase.DAY, 1).outcome().victory().isEmpty());
		VictoryResult result = rules.shoot(id(session, 8), 2, GamePhase.DAY, 2).outcome().victory().orElseThrow();
		assertEquals(Set.of(Winner.CITIZENS, Winner.VIGILANTE), result.winners());
	}

	@Test
	void terroristsDyingOtherwiseGiveVictoryToCitizensOnly() {
		GameSession session = TestSessions.standard();
		RulesEngine rules = rules(session);
		rules.shoot(id(session, 8), 1, GamePhase.DAY, 1);
		session.eliminate(id(session, 2));
		assertEquals(Set.of(Winner.CITIZENS), rules.evaluateVictory(Set.of()).orElseThrow().winners());
	}

	@Test
	void terroristsWinWhenOnlyTheCarrierIsLeft() {
		GameSession session = TestSessions.standard();
		RulesEngine rules = rules(session);
		for (int number = 4; number <= 9; number++) {
			if (number != 6) {
				session.eliminate(id(session, number));
			}
		}
		session.eliminate(id(session, 2));
		assertTrue(rules.evaluateVictory(Set.of()).isEmpty());
		VictoryResult result = rules.shoot(id(session, 1), 6, GamePhase.DAY, 3).outcome().victory().orElseThrow();
		assertEquals(Set.of(Winner.TERRORISTS), result.winners());
		assertTrue(alive(session, 3), "the carrier may stay alive");
	}

	@Test
	void fanaticShotByATerroristOrTheVigilanteWins() {
		GameSession session = TestSessions.standard();
		RulesEngine rules = rules(session);
		assertEquals(Set.of(Winner.FANATIC), rules.shoot(id(session, 1), 9, GamePhase.DAY, 1).outcome().victory().orElseThrow().winners());

		GameSession other = TestSessions.standard();
		RulesEngine otherRules = rules(other);
		RulesEngine.ActionOutcome shot = otherRules.shoot(id(other, 8), 9, GamePhase.DAY, 1);
		assertEquals(Set.of(Winner.FANATIC), shot.outcome().victory().orElseThrow().winners());
		assertFalse(alive(other, 8), "the Vigilante dies too");
	}

	@Test
	void fanaticDyingOfTheVirusLoses() {
		GameSession session = TestSessions.standard();
		RulesEngine rules = rules(session);
		infectOnDayOne(session, rules, 9);
		rules.onDayStart(2);
		RulesEngine.Outcome day3 = rules.onDayStart(3);
		assertFalse(alive(session, 9));
		assertTrue(day3.victory().isEmpty());
	}

	@Test
	void vaccineGivesCitizensTheVictory() {
		GameSession session = TestSessions.standard();
		assertEquals(Set.of(Winner.CITIZENS), rules(session).vaccineCompleted().victory().orElseThrow().winners());
	}

	@Test
	void eliminationIsIdempotent() {
		GameSession session = TestSessions.standard();
		assertTrue(session.eliminate(id(session, 4)));
		assertFalse(session.eliminate(id(session, 4)));
		assertEquals(Role.ORDINARY_CITIZEN, session.playerByNumber(4).orElseThrow().role());
	}
}

package com.virus.game.roles;

import static com.virus.game.TestSessions.id;
import static org.junit.jupiter.api.Assertions.*;

import com.virus.game.GamePhase;
import com.virus.game.GameSession;
import com.virus.game.TestSessions;
import com.virus.game.rules.RulesEngine;
import com.virus.map.TerminalType;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Standard table: 1-2 terrorists, 3 carrier citizen, 4 citizen, 5-6 researchers, 7 journalist, 8 Vigilante, 9 Fanatic. */
class RoleActionsTest {
	private static final long STEP = RoleSettings.TIMED_ACTION_MILLIS;

	/** Mutable proximity: everything near unless switched off. */
	static final class FakeWorld implements RoleWorld {
		final Set<TerminalType> farTerminals = new HashSet<>();
		boolean playersNear = true;
		final Set<UUID> inCell = new HashSet<>();

		@Override
		public boolean nearTerminal(UUID playerId, TerminalType type) {
			return !farTerminals.contains(type);
		}

		@Override
		public boolean nearPlayer(UUID playerId, UUID otherId) {
			return playersNear;
		}

		@Override
		public boolean inCloningCell(UUID playerId) {
			return inCell.contains(playerId);
		}
	}

	private GameSession session;
	private RulesEngine rules;
	private FakeWorld world;
	private RoleActions roles;
	private UUID sampler;
	private UUID analyst;
	private int samplerNumber;

	@BeforeEach
	void setUp() {
		session = TestSessions.standard();
		rules = new RulesEngine(session, new Random(1), RulesEngine.ReinfectionPolicy.IGNORE_WHILE_ACTIVE);
		world = new FakeWorld();
		roles = new RoleActions(session, rules, world, new Random(1));
		TestSessions.at(session, GamePhase.DAY, 1);
		sampler = roles.samplerOf(1).orElseThrow();
		analyst = roles.analystOf(1).orElseThrow();
		samplerNumber = session.player(sampler).orElseThrow().number();
	}

	private List<Notice> noticesFor(List<RoleActions.Result> results, UUID player) {
		return results.stream().flatMap(r -> r.notices().stream()).filter(n -> n.recipients().contains(player)).toList();
	}

	// ----- medical terminal

	@Test
	void medicalTestOncePerGameForOrdinaryCitizensOnly() {
		assertFalse(roles.medicalTest(id(session, 5), 0).result().success(), "researcher");
		assertFalse(roles.medicalTest(id(session, 1), 0).result().success(), "terrorist");
		world.farTerminals.add(TerminalType.MEDICAL);
		assertFalse(roles.medicalTest(id(session, 4), 0).result().success(), "too far");
		assertFalse(roles.medicalUsed(id(session, 4)), "not consumed when refused");
		world.farTerminals.clear();
		TestSessions.at(session, GamePhase.NIGHT, 2);
		assertFalse(roles.medicalTest(id(session, 4), 0).result().success(), "daytime only");
		TestSessions.at(session, GamePhase.DAY, 2);
		RoleActions.Result result = roles.medicalTest(id(session, 4), 0);
		assertTrue(result.result().success());
		assertTrue(result.result().message().contains("NON INFECTÉ"));
		assertFalse(roles.medicalTest(id(session, 4), 0).result().success(), "once per game");
	}

	@Test
	void medicalResultShowsCurrentUntreatedInfectionAndNeverAntibodies() {
		rules.voteInfection(id(session, 1), 3, GamePhase.NIGHT, 1);
		rules.resolveInfectionVote();
		assertEquals(MedicalResult.INFECTED, roles.medicalResultOf(id(session, 3)), "carrier shows as infected");
		assertEquals(MedicalResult.NOT_INFECTED, roles.medicalResultOf(id(session, 4)));
		rules.inject(id(session, 1), 3, GamePhase.DAY);
		assertEquals(MedicalResult.NOT_INFECTED, roles.medicalResultOf(id(session, 3)), "treated");
	}

	// ----- journalist

	@Test
	void investigationTakesTimeAndRevealsTheRoleExceptTheCarrier() {
		UUID journalist = id(session, 7);
		assertFalse(roles.startInvestigation(id(session, 4), 1, 0).result().success(), "not the journalist");
		assertTrue(roles.startInvestigation(journalist, 3, 0).result().success());
		assertFalse(roles.startInvestigation(journalist, 1, 10).result().success(), "already running");
		assertTrue(roles.tick(STEP - 1).isEmpty(), "not yet");
		List<RoleActions.Result> done = roles.tick(STEP);
		List<Notice> notices = noticesFor(done, journalist);
		assertEquals(1, notices.size());
		assertTrue(notices.get(0).text().contains("Citoyen ordinaire"), notices.get(0).text());
		assertFalse(notices.get(0).text().contains("porteur"));
		assertEquals(1, roles.history(journalist).size());
		assertFalse(roles.startInvestigation(journalist, 1, STEP).result().success(), "once per day");

		TestSessions.at(session, GamePhase.DAY, 2);
		assertTrue(roles.startInvestigation(journalist, 1, 0).result().success());
		roles.tick(STEP);
		assertTrue(roles.history(journalist).get(1).contains("Terroriste"), roles.history(journalist).get(1));
	}

	@Test
	void interruptedInvestigationKeepsTheAttempt() {
		UUID journalist = id(session, 7);
		roles.startInvestigation(journalist, 1, 0);
		world.farTerminals.add(TerminalType.JOURNALIST);
		List<RoleActions.Result> results = roles.tick(1000);
		assertTrue(noticesFor(results, journalist).get(0).text().contains("interrompue"));
		assertTrue(roles.running(journalist).isEmpty());
		world.farTerminals.clear();
		assertTrue(roles.startInvestigation(journalist, 1, 2000).result().success(), "attempt kept");
	}

	@Test
	void investigationRefusedOnDeadTargetAndCancelledWhenTheTargetDies() {
		UUID journalist = id(session, 7);
		session.eliminate(id(session, 9));
		assertFalse(roles.startInvestigation(journalist, 9, 0).result().success());
		roles.startInvestigation(journalist, 4, 0);
		session.eliminate(id(session, 4));
		assertTrue(noticesFor(roles.tick(STEP), journalist).get(0).text().contains("interrompue"));
		assertTrue(roles.history(journalist).isEmpty());
	}

	@Test
	void disconnectionCancelsAndPauseCancelsAll() {
		UUID journalist = id(session, 7);
		roles.startInvestigation(journalist, 1, 0);
		TestSessions.disconnect(session, 7);
		assertTrue(noticesFor(roles.tick(STEP), journalist).get(0).text().contains("déconnexion"));

		roles.startInvestigation(id(session, 7), 1, 0);
		List<Notice> cancelled = roles.cancelAll("pause");
		assertEquals(1, cancelled.size());
		assertTrue(roles.running(journalist).isEmpty());
	}

	// ----- researchers

	@Test
	void rolesAlternateDaily() {
		assertNotEquals(sampler, analyst);
		assertEquals(analyst, roles.samplerOf(2).orElseThrow());
		assertEquals(sampler, roles.analystOf(2).orElseThrow());
		assertEquals(sampler, roles.samplerOf(3).orElseThrow());
	}

	@Test
	void day1SamplerIsDrawnAtRandom() {
		Set<UUID> firstSamplers = new HashSet<>();
		Random random = new Random(7);
		GameSession table = TestSessions.standard();
		RulesEngine tableRules = new RulesEngine(table, new Random(1), RulesEngine.ReinfectionPolicy.IGNORE_WHILE_ACTIVE);
		for (int i = 0; i < 20; i++) {
			firstSamplers.add(new RoleActions(table, tableRules, world, random).samplerOf(1).orElseThrow());
		}
		assertEquals(2, firstSamplers.size());
	}

	@Test
	void sampleTransferAnalysisNegative() {
		assertFalse(roles.takeSample(analyst, 4, 0).result().success(), "not the sampler today");
		world.playersNear = false;
		assertFalse(roles.takeSample(sampler, 4, 0).result().success(), "too far");
		world.playersNear = true;
		RoleActions.Result taken = roles.takeSample(sampler, 4, 0);
		assertTrue(taken.result().success());
		assertTrue(taken.notices().get(0).recipients().contains(analyst));
		assertFalse(roles.takeSample(sampler, 3, 0).result().success(), "one sample per day");
		assertFalse(roles.analyze(analyst).result().success(), "analyst has no sample yet");
		assertTrue(roles.giveSample(sampler, 0).result().success());
		assertEquals(analyst, roles.sample().orElseThrow().holderId());
		assertFalse(roles.analyze(sampler).result().success(), "not the analyst today");
		RoleActions.Result done = roles.analyze(analyst);
		assertTrue(done.result().success());
		Notice result = done.notices().get(0);
		assertTrue(result.recipients().containsAll(List.of(sampler, analyst)));
		assertTrue(result.text().contains("absence"));
		assertTrue(roles.sample().isEmpty());
		assertFalse(roles.onDayEnd(1), "carrier not found");
	}

	@Test
	void analysisFarFromTheLabIsRefusedAndKeepsTheSample() {
		roles.takeSample(sampler, 3, 0);
		roles.giveSample(sampler, 0);
		world.farTerminals.add(TerminalType.LAB);
		assertTrue(roles.analysisRefusal(analyst).isPresent());
		assertFalse(roles.analyze(analyst).result().success());
		assertTrue(roles.sample().isPresent());
		world.farTerminals.clear();
		assertTrue(roles.analysisRefusal(analyst).isEmpty());
		assertTrue(roles.analyze(analyst).result().success());
		assertFalse(roles.analyze(analyst).result().success(), "once per day");
	}

	@Test
	void sampleExpiresAtTheEndOfTheDay() {
		roles.takeSample(sampler, 3, 0);
		roles.onDayEnd(1);
		assertTrue(roles.sample().isEmpty());
	}

	@Test
	void survivorDoesEverythingAlone() {
		session.eliminate(analyst);
		roles.onEliminated(analyst);
		assertEquals(sampler, roles.samplerOf(1).orElseThrow());
		assertEquals(sampler, roles.analystOf(1).orElseThrow());
		assertTrue(roles.takeSample(sampler, 4, 0).result().success());
		assertFalse(roles.giveSample(sampler, 0).result().success(), "nobody to give to");
		assertTrue(roles.analyze(sampler).result().success());
	}

	@Test
	void eliminatedHolderLosesTheSample() {
		roles.takeSample(sampler, 4, 0);
		session.eliminate(sampler);
		roles.onEliminated(sampler);
		assertTrue(roles.sample().isEmpty());
	}

	// ----- vaccine

	private void positiveAnalysisOnDay1() {
		roles.takeSample(sampler, 3, 0);
		roles.giveSample(sampler, 0);
		Notice result = roles.analyze(analyst).notices().get(0);
		assertTrue(result.text().contains("PRÉSENCE"));
	}

	@Test
	void positiveAnalysisThenCloningTheNextDayCompletesTheVaccine() {
		positiveAnalysisOnDay1();
		assertTrue(roles.onDayEnd(1), "evening announcement");
		assertFalse(roles.cloneDna(sampler).result().success(), "not the same day");
		TestSessions.at(session, GamePhase.DAY, 2);
		assertTrue(roles.onDayStart(2).isEmpty());
		assertFalse(roles.cloneDna(sampler).result().success(), "carrier not in the cell");
		world.inCell.add(id(session, 3));
		assertTrue(roles.cloningRefusal(sampler).isEmpty());
		RoleActions.Result done = roles.cloneDna(sampler);
		assertTrue(done.result().success());
		assertTrue(done.vaccineCompleted());
	}

	@Test
	void carrierLeavingTheCellBeforeTheEndOfTheMiniGameFailsTheCloning() {
		positiveAnalysisOnDay1();
		TestSessions.at(session, GamePhase.DAY, 2);
		world.inCell.add(id(session, 3));
		assertTrue(roles.cloningRefusal(analyst).isEmpty());
		world.inCell.clear();
		RoleActions.Result result = roles.cloneDna(analyst);
		assertFalse(result.vaccineCompleted());
		assertTrue(result.result().message().contains("cellule"));
	}

	@Test
	void noCloningTheNextDayResetsTheProgress() {
		positiveAnalysisOnDay1();
		TestSessions.at(session, GamePhase.DAY, 3);
		List<Notice> lost = roles.onDayStart(3);
		assertEquals(1, lost.size());
		assertEquals(0, roles.positiveDay());
		world.inCell.add(id(session, 3));
		assertFalse(roles.cloneDna(sampler).result().success());
	}

	@Test
	void deadCarrierCannotBeCloned() {
		positiveAnalysisOnDay1();
		TestSessions.at(session, GamePhase.DAY, 2);
		session.eliminate(id(session, 3));
		world.inCell.add(id(session, 3));
		assertFalse(roles.cloneDna(sampler).result().success());
	}

	@Test
	void nobodyElseCanUseTheLab() {
		assertFalse(roles.takeSample(id(session, 4), 3, 0).result().success());
		assertFalse(roles.analyze(id(session, 7)).result().success());
		assertFalse(roles.cloneDna(id(session, 1)).result().success());
		assertTrue(roles.takeSample(sampler, samplerNumber, 0).result().success(), "a researcher can sample himself");
	}
}

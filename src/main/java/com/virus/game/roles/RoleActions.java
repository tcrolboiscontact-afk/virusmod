package com.virus.game.roles;

import com.virus.game.state.State;
import com.virus.core.VirusLog;
import com.virus.game.GamePhase;
import com.virus.game.GameSession;
import com.virus.game.Role;
import com.virus.game.SessionPlayer;
import com.virus.game.rules.ActionResult;
import com.virus.game.rules.RulesEngine;
import com.virus.map.TerminalType;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;

/**
 * Role mechanics of phase 5 (ROLES_SPECIFICATION §3, §4 and §7): medical terminal, journalist
 * investigation, researchers' DNA sample, analysis and cloning (the last two complete when the
 * player wins the mini-game, checked by the interface layer). Terrorists, Vigilante and Fanatic
 * live in {@link RulesEngine}. Server authority: every request is validated here (role, life,
 * phase, daily limits, distance). Results are private {@link Notice}s; nothing secret is logged.
 */
public final class RoleActions {
	private static final Logger LOGGER = VirusLog.get("roles");

	private final GameSession session;
	private final RulesEngine rules;
	private final RoleWorld world;

	// Medical terminal: one test per game.
	private final Set<UUID> medicalUsed = new HashSet<>();

	// Journalist: one investigation per day, private history.
	private final Map<UUID, Integer> investigationDay = new HashMap<>();
	private final Map<UUID, List<String>> history = new HashMap<>();

	// Researchers: researchers.get(0) samples on odd days, researchers.get(1) on even days.
	private List<UUID> researchers;
	private int sampleDay;
	private int analysisDay;
	private Sample sample;
	private int positiveDay;
	private UUID carrierFound;

	private final Map<UUID, TimedAction> running = new LinkedHashMap<>();

	public RoleActions(GameSession session, RulesEngine rules, RoleWorld world, Random random) {
		this.session = session;
		this.rules = rules;
		this.world = world;
		List<UUID> found = new ArrayList<>(session.circle().stream()
				.filter(p -> p.role() == Role.RESEARCHER).map(SessionPlayer::id).toList());
		// ROLES_SPECIFICATION §3: the day-1 sampler is drawn at random.
		if (found.size() == 2 && random.nextBoolean()) {
			java.util.Collections.swap(found, 0, 1);
		}
		this.researchers = List.copyOf(found);
	}

	/** A DNA sample: taken from {@code targetId} on {@code day}, held by {@code holderId}. */
	public record Sample(UUID targetId, UUID holderId, int day) {
	}

	/** What an action produced: the answer to the caller, private notices, and whether the vaccine is done. */
	public record Result(ActionResult result, List<Notice> notices, boolean vaccineCompleted) {
		static Result refused(String message) {
			return new Result(ActionResult.refused(message), List.of(), false);
		}

		static Result ok(String message, List<Notice> notices) {
			return new Result(ActionResult.ok(message), notices, false);
		}
	}

	// ----------------------------------------------------------------- saved state (phase 8)

	/** Actions in progress are not saved: after a restart they are cancelled, attempts kept (like a pause). */
	public Map<String, Object> exportState() {
		Map<String, Object> state = State.map();
		state.put("medical_used", State.ids(medicalUsed));
		state.put("investigation_day", State.byId(investigationDay));
		Map<String, Object> notes = new java.util.TreeMap<>();
		history.forEach((journalist, lines) -> notes.put(journalist.toString(), List.copyOf(lines)));
		state.put("history", notes);
		state.put("researchers", researchers.stream().map(UUID::toString).toList());
		state.put("sample_day", sampleDay);
		state.put("analysis_day", analysisDay);
		if (sample != null) {
			Map<String, Object> entry = State.map();
			entry.put("target", sample.targetId().toString());
			entry.put("holder", sample.holderId().toString());
			entry.put("day", sample.day());
			state.put("sample", entry);
		}
		state.put("positive_day", positiveDay);
		state.put("carrier_found", State.id(carrierFound));
		return state;
	}

	public void restoreState(Map<String, Object> state) {
		running.clear();
		medicalUsed.clear();
		medicalUsed.addAll(State.uuids(state, "medical_used"));
		investigationDay.clear();
		State.section(state, "investigation_day").forEach((id, day) -> investigationDay.put(State.uuid(id), State.integer(day)));
		history.clear();
		State.section(state, "history").forEach((id, lines) -> {
			if (!(lines instanceof List<?> list)) {
				throw new IllegalArgumentException("Invalid history");
			}
			history.put(State.uuid(id), new ArrayList<>(list.stream().map(String::valueOf).toList()));
		});
		researchers = State.uuids(state, "researchers");
		sampleDay = State.integer(state, "sample_day");
		analysisDay = State.integer(state, "analysis_day");
		Object saved = state.get("sample");
		if (saved == null) {
			sample = null;
		} else {
			Map<String, Object> entry = State.asSection(saved);
			sample = new Sample(State.uuid(entry, "target"), State.uuid(entry, "holder"), State.integer(entry, "day"));
		}
		positiveDay = State.integer(state, "positive_day");
		carrierFound = State.optionalUuid(state, "carrier_found");
	}

	// ----------------------------------------------------------------- queries

	public Optional<Sample> sample() {
		return Optional.ofNullable(sample);
	}

	public Optional<TimedAction> running(UUID actorId) {
		return Optional.ofNullable(running.get(actorId));
	}

	public List<String> history(UUID journalistId) {
		return List.copyOf(history.getOrDefault(journalistId, List.of()));
	}

	/** True when the day's sample has already been taken. */
	public boolean sampleTakenOn(int day) {
		return sampleDay == day;
	}

	public boolean medicalUsed(UUID playerId) {
		return medicalUsed.contains(playerId);
	}

	/** Day of the last positive analysis whose cloning is still possible, or 0. */
	public int positiveDay() {
		return positiveDay;
	}

	/** The researcher in charge of the sample on {@code day}; the survivor does everything alone. */
	public Optional<UUID> samplerOf(int day) {
		List<UUID> alive = aliveResearchers();
		if (alive.size() == 1) {
			return Optional.of(alive.get(0));
		}
		if (alive.isEmpty() || researchers.size() < 2) {
			return alive.stream().findFirst();
		}
		return Optional.of(researchers.get((day - 1) % 2));
	}

	/** The researcher in charge of the analysis on {@code day}. */
	public Optional<UUID> analystOf(int day) {
		List<UUID> alive = aliveResearchers();
		if (alive.size() == 1) {
			return Optional.of(alive.get(0));
		}
		if (alive.isEmpty() || researchers.size() < 2) {
			return alive.stream().findFirst();
		}
		return Optional.of(researchers.get(day % 2));
	}

	private List<UUID> aliveResearchers() {
		return researchers.stream().filter(this::alive).toList();
	}

	private boolean alive(UUID playerId) {
		return session.player(playerId).map(SessionPlayer::alive).orElse(false);
	}

	private Optional<SessionPlayer> aliveWithRole(UUID playerId, Role role) {
		return session.player(playerId).filter(p -> p.alive() && p.role() == role);
	}

	// ----------------------------------------------------------------- medical terminal

	/** ROLES_SPECIFICATION §7: ordinary citizens (carrier included), one private test per game. */
	public Result medicalTest(UUID playerId, long now) {
		if (aliveWithRole(playerId, Role.ORDINARY_CITIZEN).isEmpty()) {
			return Result.refused("La borne médicale est réservée aux citoyens ordinaires vivants.");
		}
		if (session.phase() != GamePhase.DAY) {
			return Result.refused("La borne médicale ne s'utilise qu'en journée.");
		}
		if (medicalUsed.contains(playerId)) {
			return Result.refused("Vous avez déjà utilisé votre test médical.");
		}
		if (!world.nearTerminal(playerId, TerminalType.MEDICAL)) {
			return Result.refused("Approchez-vous d'une borne médicale.");
		}
		medicalUsed.add(playerId);
		MedicalResult result = medicalResultOf(playerId);
		return Result.ok("Test médical : " + result.displayName() + ".", List.of());
	}

	/** Infected = a current infection not treated by the antidote. The carrier's infection shows. */
	MedicalResult medicalResultOf(UUID playerId) {
		return rules.currentInfection(playerId).filter(infection -> !infection.treated()).isPresent()
				? MedicalResult.INFECTED : MedicalResult.NOT_INFECTED;
	}

	// ----------------------------------------------------------------- journalist

	/** ROLES_SPECIFICATION §4: one investigation per day on a living player, at a terminal, timed. */
	public Result startInvestigation(UUID journalistId, int targetNumber, long now) {
		if (aliveWithRole(journalistId, Role.JOURNALIST).isEmpty()) {
			return Result.refused("Seul le journaliste vivant peut enquêter.");
		}
		if (session.phase() != GamePhase.DAY) {
			return Result.refused("L'enquête ne se fait qu'en journée.");
		}
		if (investigationDay.getOrDefault(journalistId, 0) == session.day()) {
			return Result.refused("Vous avez déjà enquêté aujourd'hui.");
		}
		if (running.containsKey(journalistId)) {
			return Result.refused("Une action est déjà en cours.");
		}
		Optional<SessionPlayer> target = session.playerByNumber(targetNumber);
		if (target.isEmpty()) {
			return Result.refused("Numéro inconnu : " + targetNumber + ".");
		}
		if (!target.get().alive()) {
			return Result.refused("On n'enquête que sur un joueur vivant.");
		}
		if (!world.nearTerminal(journalistId, TerminalType.JOURNALIST)) {
			return Result.refused("Approchez-vous d'un terminal d'enquête.");
		}
		running.put(journalistId, new TimedAction(TimedAction.Kind.INVESTIGATION, journalistId, target.get().id(), now));
		return Result.ok("Enquête en cours sur le n° " + targetNumber + ". Restez près du terminal.", List.of());
	}

	// ----------------------------------------------------------------- researchers

	/** ROLES_SPECIFICATION §3: the day's sampler takes one DNA sample per day from a nearby living player. */
	public Result takeSample(UUID researcherId, int targetNumber, long now) {
		if (aliveWithRole(researcherId, Role.RESEARCHER).isEmpty()) {
			return Result.refused("Seuls les chercheurs vivants font des prélèvements.");
		}
		if (session.phase() != GamePhase.DAY) {
			return Result.refused("Les prélèvements se font en journée.");
		}
		if (!samplerOf(session.day()).map(researcherId::equals).orElse(false)) {
			return Result.refused("Aujourd'hui, c'est l'autre chercheur qui fait le prélèvement.");
		}
		if (sampleDay == session.day()) {
			return Result.refused("Le prélèvement du jour a déjà été fait.");
		}
		Optional<SessionPlayer> target = session.playerByNumber(targetNumber);
		if (target.isEmpty()) {
			return Result.refused("Numéro inconnu : " + targetNumber + ".");
		}
		if (!target.get().alive()) {
			return Result.refused("On ne prélève que sur un joueur vivant.");
		}
		if (!target.get().id().equals(researcherId) && !world.nearPlayer(researcherId, target.get().id())) {
			return Result.refused("Approchez-vous du joueur n° " + targetNumber + ".");
		}
		sampleDay = session.day();
		sample = new Sample(target.get().id(), researcherId, session.day());
		return Result.ok("Échantillon d'ADN du n° " + targetNumber + " prélevé. À analyser aujourd'hui.",
				List.of(new Notice(otherResearchers(researcherId), "[Chercheurs] Échantillon prélevé sur le n° " + targetNumber + ".")));
	}

	/** ROLES_SPECIFICATION §3: the sample can be handed to the other researcher. */
	public Result giveSample(UUID researcherId, long now) {
		if (aliveWithRole(researcherId, Role.RESEARCHER).isEmpty() || sample == null || !sample.holderId().equals(researcherId)) {
			return Result.refused("Vous n'avez pas d'échantillon.");
		}
		if (running.containsKey(researcherId)) {
			return Result.refused("Une action est en cours.");
		}
		List<UUID> others = aliveResearchers().stream().filter(id -> !id.equals(researcherId)).toList();
		if (others.isEmpty()) {
			return Result.refused("Aucun autre chercheur vivant.");
		}
		UUID other = others.get(0);
		if (!world.nearPlayer(researcherId, other)) {
			return Result.refused("Approchez-vous de l'autre chercheur.");
		}
		sample = new Sample(sample.targetId(), other, sample.day());
		return Result.ok("Échantillon transmis.", List.of(Notice.to(other, "[Chercheurs] Vous avez reçu l'échantillon.")));
	}

	/**
	 * ROLES_SPECIFICATION §3: why the researcher cannot analyse now, if anything. The analysis itself
	 * is validated by the lab mini-game, then {@link #analyze} completes it.
	 */
	public Optional<String> analysisRefusal(UUID researcherId) {
		if (aliveWithRole(researcherId, Role.RESEARCHER).isEmpty()) {
			return Optional.of("Seuls les chercheurs vivants font des analyses.");
		}
		if (session.phase() != GamePhase.DAY) {
			return Optional.of("Les analyses se font en journée.");
		}
		if (!analystOf(session.day()).map(researcherId::equals).orElse(false)) {
			return Optional.of("Aujourd'hui, c'est l'autre chercheur qui fait l'analyse.");
		}
		if (analysisDay == session.day()) {
			return Optional.of("L'analyse du jour a déjà été faite.");
		}
		if (sample == null || !sample.holderId().equals(researcherId)) {
			return Optional.of("Vous n'avez pas d'échantillon à analyser.");
		}
		if (!world.nearTerminal(researcherId, TerminalType.LAB)) {
			return Optional.of("Approchez-vous d'un ordinateur de laboratoire.");
		}
		return Optional.empty();
	}

	/** Completes the analysis once the mini-game is won; every condition is checked again. */
	public Result analyze(UUID researcherId) {
		Optional<String> refusal = analysisRefusal(researcherId);
		if (refusal.isPresent()) {
			return Result.refused(refusal.get());
		}
		analysisDay = session.day();
		SessionPlayer target = session.player(sample.targetId()).orElseThrow();
		sample = null;
		boolean positive = target.antibodyCarrier();
		String text = "[Chercheurs] Analyse de l'ADN du n° " + target.number() + " " + target.name() + " : "
				+ (positive ? "PRÉSENCE d'anticorps. Amenez ce joueur demain dans la cellule de clonage." : "absence d'anticorps.");
		if (positive) {
			positiveDay = session.day();
			carrierFound = target.id();
		}
		return Result.ok("Analyse terminée.", List.of(new Notice(aliveResearchers(), text)));
	}

	/**
	 * Vaccine §2: why the researcher cannot clone now, if anything. The day after a positive analysis,
	 * a researcher at the cloning cell terminal clones the carrier's DNA while the carrier stands in the cell.
	 */
	public Optional<String> cloningRefusal(UUID researcherId) {
		if (aliveWithRole(researcherId, Role.RESEARCHER).isEmpty()) {
			return Optional.of("Seuls les chercheurs vivants peuvent cloner l'ADN.");
		}
		if (session.phase() != GamePhase.DAY) {
			return Optional.of("Le clonage se fait en journée.");
		}
		if (positiveDay == 0 || session.day() != positiveDay + 1) {
			return Optional.of("Le clonage n'est possible que le lendemain d'une analyse positive.");
		}
		if (!world.nearTerminal(researcherId, TerminalType.CLONING_CELL)) {
			return Optional.of("Approchez-vous du terminal de la cellule de clonage.");
		}
		return carrierProblem();
	}

	/** Completes the cloning once the mini-game is won: the vaccine is done. */
	public Result cloneDna(UUID researcherId) {
		Optional<String> refusal = cloningRefusal(researcherId);
		if (refusal.isPresent()) {
			return Result.refused(refusal.get());
		}
		LOGGER.info("Vaccine completed");
		return new Result(ActionResult.ok("Vaccin terminé."), List.of(), true);
	}

	private Optional<String> carrierProblem() {
		if (carrierFound == null || !alive(carrierFound)) {
			return Optional.of("Le porteur d'anticorps n'est plus en vie.");
		}
		if (!world.inCloningCell(carrierFound)) {
			return Optional.of("Le porteur d'anticorps doit se trouver dans la cellule.");
		}
		return Optional.empty();
	}

	private List<UUID> otherResearchers(UUID researcherId) {
		return aliveResearchers().stream().filter(id -> !id.equals(researcherId)).toList();
	}

	// ----------------------------------------------------------------- timed actions

	/** Checks every running action; completes those whose time has come. Call during the day, unpaused. */
	public List<Result> tick(long now) {
		List<Result> results = new ArrayList<>();
		Iterator<TimedAction> iterator = running.values().iterator();
		List<TimedAction> due = new ArrayList<>();
		while (iterator.hasNext()) {
			TimedAction action = iterator.next();
			Optional<String> problem = interruption(action);
			if (problem.isPresent()) {
				iterator.remove();
				results.add(new Result(ActionResult.refused(problem.get()), List.of(Notice.to(action.actorId(),
						capitalize(action.kind().displayName()) + " interrompue : " + problem.get() + " Vous pourrez recommencer.")), false));
			} else if (now - action.startedAtMillis() >= RoleSettings.TIMED_ACTION_MILLIS) {
				iterator.remove();
				due.add(action);
			}
		}
		for (TimedAction action : due) {
			results.add(complete(action));
		}
		return results;
	}

	private Optional<String> interruption(TimedAction action) {
		Optional<SessionPlayer> actor = session.player(action.actorId());
		if (actor.isEmpty() || !actor.get().alive()) {
			return Optional.of("vous n'êtes plus en jeu.");
		}
		if (!actor.get().connected()) {
			return Optional.of("déconnexion.");
		}
		if (!world.nearTerminal(action.actorId(), TerminalType.JOURNALIST)) {
			return Optional.of("vous vous êtes éloigné du terminal.");
		}
		return alive(action.targetId()) ? Optional.empty() : Optional.of("la cible n'est plus en vie.");
	}

	private Result complete(TimedAction action) {
		return completeInvestigation(action);
	}

	private Result completeInvestigation(TimedAction action) {
		investigationDay.put(action.actorId(), session.day());
		SessionPlayer target = session.player(action.targetId()).orElseThrow();
		// ROLES_SPECIFICATION §4: the carrier is not distinguished from ordinary citizens.
		String line = "Jour " + session.day() + " — n° " + target.number() + " " + target.name() + " : " + target.publicRoleName();
		history.computeIfAbsent(action.actorId(), id -> new ArrayList<>()).add(line);
		return Result.ok("Enquête terminée.", List.of(Notice.to(action.actorId(), "[Enquête] " + line)));
	}

	// ----------------------------------------------------------------- phase hooks

	/** Cancels every running action (pause, end of day); attempts and the sample are kept. */
	public List<Notice> cancelAll(String reason) {
		List<Notice> notices = new ArrayList<>();
		for (TimedAction action : running.values()) {
			notices.add(Notice.to(action.actorId(), capitalize(action.kind().displayName()) + " annulée : " + reason + "."));
		}
		running.clear();
		return notices;
	}

	/** End of day: the sample expires (GAMEPLAY_SYSTEMS §10). Returns whether the carrier was found today. */
	public boolean onDayEnd(int day) {
		sample = null;
		return positiveDay == day;
	}

	/** Start of day: a positive analysis not followed by a cloning the day after is lost. */
	public List<Notice> onDayStart(int day) {
		if (positiveDay != 0 && day > positiveDay + 1) {
			positiveDay = 0;
			carrierFound = null;
			return List.of(new Notice(aliveResearchers(), "[Chercheurs] Le clonage n'a pas eu lieu : la progression du vaccin est perdue."));
		}
		return List.of();
	}

	/** An eliminated researcher's sample is lost (ROLES_SPECIFICATION §8). */
	public void onEliminated(UUID playerId) {
		running.remove(playerId);
		if (sample != null && sample.holderId().equals(playerId)) {
			sample = null;
		}
		history.remove(playerId);
	}

	private static String capitalize(String text) {
		return Character.toUpperCase(text.charAt(0)) + text.substring(1);
	}
}

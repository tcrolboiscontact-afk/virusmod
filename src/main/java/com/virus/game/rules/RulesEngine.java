package com.virus.game.rules;

import com.virus.game.state.State;
import com.virus.core.VirusLog;
import com.virus.game.GamePhase;
import com.virus.game.GameSession;
import com.virus.game.Role;
import com.virus.game.SessionPlayer;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;

/**
 * Central rules of GAME_RULES §5 to §7 and ROLES_SPECIFICATION §2, §5, §6 for one game:
 * infection vote, infections and propagations, antidote (terrorist syringe), antibodies,
 * shots, eliminations and victories. Pure logic: the caller supplies the phase and day and
 * turns the returned outcomes into Minecraft effects. Server thread only.
 *
 * <p>Order at the start of each day (GAME_RULES §10): propagations, then virus deaths, then victories.
 */
public final class RulesEngine {
	private static final Logger LOGGER = VirusLog.get("rules");

	/**
	 * What a propagation does to a player whose current infection is still active (untreated).
	 * IGNORE_WHILE_ACTIVE is the rule decided on 2026-12-09 (DECISION_REGISTER, phase 4); ALWAYS is kept for tests.
	 */
	public enum ReinfectionPolicy {
		/** Absorbed: no new infection, no new countdown, no new propagation. */
		IGNORE_WHILE_ACTIVE,
		/** Always a new infection that resets the countdown and propagates again. */
		ALWAYS
	}

	private final GameSession session;
	private final Random random;
	private final ReinfectionPolicy reinfection;

	private final Map<UUID, Infection> currentInfection = new HashMap<>();
	private final List<Infection> infections = new ArrayList<>();
	private int nextInfectionId = 1;

	private final Map<UUID, Integer> infectionVotes = new LinkedHashMap<>();
	private boolean infectionVoteResolved;

	private final Set<UUID> pistolUsed = new HashSet<>();
	private final Set<UUID> syringeUsed = new HashSet<>();
	private final Map<UUID, Integer> vigilanteShotDay = new HashMap<>();
	private final Set<UUID> killedByVigilante = new HashSet<>();

	private final List<Elimination> eliminations = new ArrayList<>();

	public RulesEngine(GameSession session, Random random, ReinfectionPolicy reinfection) {
		this.session = session;
		this.random = random;
		this.reinfection = reinfection;
	}

	/** An elimination, kept for the public announcements. */
	public record Elimination(UUID playerId, EliminationCause cause, UUID killerId, int day) {
	}

	/** State changes produced by one event, already applied to the session. */
	public record Outcome(List<Elimination> eliminations, Optional<VictoryResult> victory, List<String> privateNotes) {
		static Outcome none() {
			return new Outcome(List.of(), Optional.empty(), List.of());
		}
	}

	// ----------------------------------------------------------------- saved state (phase 8)

	public Map<String, Object> exportState() {
		Map<String, Object> state = State.map();
		List<Map<String, Object>> list = new ArrayList<>();
		for (Infection infection : infections) {
			Map<String, Object> entry = State.map();
			entry.put("id", infection.id());
			entry.put("target", infection.targetId().toString());
			entry.put("day", infection.createdDay());
			entry.put("propagated", infection.propagated());
			entry.put("treated", infection.treated());
			list.add(entry);
		}
		state.put("infections", list);
		Map<String, Object> current = new java.util.TreeMap<>();
		currentInfection.forEach((player, infection) -> current.put(player.toString(), infection.id()));
		state.put("current", current);
		state.put("next_infection_id", nextInfectionId);
		Map<String, Object> votes = State.map();
		infectionVotes.forEach((voter, target) -> votes.put(voter.toString(), target));
		state.put("votes", votes);
		state.put("vote_resolved", infectionVoteResolved);
		state.put("pistol_used", State.ids(pistolUsed));
		state.put("syringe_used", State.ids(syringeUsed));
		state.put("vigilante_shot_day", State.byId(vigilanteShotDay));
		state.put("killed_by_vigilante", State.ids(killedByVigilante));
		List<Map<String, Object>> deaths = new ArrayList<>();
		for (Elimination elimination : eliminations) {
			Map<String, Object> entry = State.map();
			entry.put("player", elimination.playerId().toString());
			entry.put("cause", elimination.cause().name());
			entry.put("killer", State.id(elimination.killerId()));
			entry.put("day", elimination.day());
			deaths.add(entry);
		}
		state.put("eliminations", deaths);
		return state;
	}

	/** Restores a fresh engine; already resolved propagations and eliminations are never replayed. */
	public void restoreState(Map<String, Object> state) {
		infections.clear();
		for (Map<String, Object> entry : State.sections(state, "infections")) {
			infections.add(new Infection(State.integer(entry, "id"), State.uuid(entry, "target"), State.integer(entry, "day"),
					State.bool(entry, "propagated"), State.bool(entry, "treated")));
		}
		currentInfection.clear();
		State.section(state, "current").forEach((player, id) -> {
			int infectionId = State.integer(id);
			Infection infection = infections.stream().filter(i -> i.id() == infectionId).findFirst()
					.orElseThrow(() -> new IllegalArgumentException("Unknown infection " + infectionId));
			currentInfection.put(State.uuid(player), infection);
		});
		nextInfectionId = State.integer(state, "next_infection_id");
		infectionVotes.clear();
		State.section(state, "votes").forEach((voter, target) -> infectionVotes.put(State.uuid(voter), State.integer(target)));
		infectionVoteResolved = State.bool(state, "vote_resolved");
		pistolUsed.clear();
		pistolUsed.addAll(State.uuids(state, "pistol_used"));
		syringeUsed.clear();
		syringeUsed.addAll(State.uuids(state, "syringe_used"));
		vigilanteShotDay.clear();
		State.section(state, "vigilante_shot_day").forEach((player, day) -> vigilanteShotDay.put(State.uuid(player), State.integer(day)));
		killedByVigilante.clear();
		killedByVigilante.addAll(State.uuids(state, "killed_by_vigilante"));
		eliminations.clear();
		for (Map<String, Object> entry : State.sections(state, "eliminations")) {
			eliminations.add(new Elimination(State.uuid(entry, "player"), State.enumValue(entry, "cause", EliminationCause.class),
					State.optionalUuid(entry, "killer"), State.integer(entry, "day")));
		}
	}

	// ----------------------------------------------------------------- queries

	public Optional<Infection> currentInfection(UUID playerId) {
		return Optional.ofNullable(currentInfection.get(playerId));
	}

	public List<Infection> infections() {
		return List.copyOf(infections);
	}

	public List<Elimination> eliminations() {
		return List.copyOf(eliminations);
	}

	public Map<UUID, Integer> infectionVotes() {
		return Map.copyOf(infectionVotes);
	}

	public boolean hasPistolBullet(UUID terroristId) {
		return !pistolUsed.contains(terroristId);
	}

	/** True when the Vigilante has not fired yet on {@code day}. */
	public boolean hasVigilanteBullet(UUID vigilanteId, int day) {
		return vigilanteShotDay.getOrDefault(vigilanteId, -1) != day;
	}

	public boolean hasSyringe(UUID terroristId) {
		return !syringeUsed.contains(terroristId);
	}

	// ----------------------------------------------------------------- infection vote (night 1)

	/** ROLES_SPECIFICATION §2: each terrorist picks a target (anyone, self or partner included) until the end of night 1. */
	public ActionResult voteInfection(UUID terroristId, int targetNumber, GamePhase phase, int day) {
		Optional<SessionPlayer> voter = session.player(terroristId);
		if (voter.isEmpty() || voter.get().role() != Role.TERRORIST || !voter.get().alive()) {
			return ActionResult.refused("Seuls les terroristes votent l'infection.");
		}
		if (phase != GamePhase.NIGHT || day != 1 || infectionVoteResolved) {
			return ActionResult.refused("Le vote d'infection n'a lieu que pendant la première nuit.");
		}
		Optional<SessionPlayer> target = session.playerByNumber(targetNumber);
		if (target.isEmpty()) {
			return ActionResult.refused("Numéro inconnu : " + targetNumber + ".");
		}
		if (!target.get().alive()) {
			return ActionResult.refused("Ce joueur est mort.");
		}
		infectionVotes.put(terroristId, targetNumber);
		return ActionResult.ok(voter.get().name() + " vote pour infecter le n° " + targetNumber + " (" + target.get().name() + ").");
	}

	/** Terrorists who must see the current votes (each sees the other's choice). */
	public List<UUID> terrorists() {
		return session.players().stream().filter(p -> p.role() == Role.TERRORIST).map(SessionPlayer::id).toList();
	}

	/**
	 * End of night 1: same target → that target; different → random between the two; one vote →
	 * that vote; no vote → random among all players. The infection counts as a day-1 infection.
	 */
	public Optional<UUID> resolveInfectionVote() {
		if (infectionVoteResolved) {
			return Optional.empty();
		}
		infectionVoteResolved = true;
		List<Integer> votes = new ArrayList<>();
		for (Map.Entry<UUID, Integer> vote : infectionVotes.entrySet()) {
			if (session.player(vote.getKey()).map(SessionPlayer::alive).orElse(false)) {
				votes.add(vote.getValue());
			}
		}
		Optional<SessionPlayer> target;
		if (votes.isEmpty()) {
			List<SessionPlayer> candidates = session.players().stream().filter(SessionPlayer::alive).toList();
			target = candidates.isEmpty() ? Optional.empty() : Optional.of(candidates.get(random.nextInt(candidates.size())));
		} else {
			int chosen = votes.size() == 1 || votes.get(0).equals(votes.get(1)) ? votes.get(0) : votes.get(random.nextInt(2));
			target = session.playerByNumber(chosen);
		}
		target.ifPresent(player -> infect(player.id(), 1));
		LOGGER.info("Infection vote resolved");
		return target.map(SessionPlayer::id);
	}

	// ----------------------------------------------------------------- daily resolution

	/** Start of day {@code day}: propagations, then virus deaths, then victories. Also renews the Vigilante's bullet. */
	public Outcome onDayStart(int day) {
		// 1. Propagations of the infections created the day before.
		Set<UUID> targets = new LinkedHashSet<>();
		for (int i = 0; i < infections.size(); i++) {
			Infection infection = infections.get(i);
			if (!infection.propagated() && infection.createdDay() == day - 1) {
				infections.set(i, infection.markPropagated());
				targets.addAll(neighbours(infection.targetId()));
			}
		}
		// Two propagations reaching the same target the same day create a single infection.
		targets.forEach(target -> infect(target, day));

		// 2. Virus deaths: current infection created two days ago, untreated, not the carrier.
		List<Elimination> deaths = new ArrayList<>();
		for (SessionPlayer player : session.circle()) {
			Infection infection = currentInfection.get(player.id());
			if (player.alive() && infection != null && !infection.treated() && !player.antibodyCarrier()
					&& day >= infection.createdDay() + 2) {
				deaths.add(eliminate(player.id(), EliminationCause.VIRUS, null, day));
			}
		}
		deaths.removeIf(java.util.Objects::isNull);

		// 3. Victories.
		return new Outcome(deaths, evaluateVictory(Set.of()), List.of());
	}

	/** First alive player in each direction of the circle, dead players skipped, disconnected included. */
	List<UUID> neighbours(UUID origin) {
		List<SessionPlayer> circle = session.circle();
		int size = circle.size();
		int index = -1;
		for (int i = 0; i < size; i++) {
			if (circle.get(i).id().equals(origin)) {
				index = i;
			}
		}
		if (index < 0) {
			return List.of();
		}
		Set<UUID> result = new LinkedHashSet<>();
		for (int direction : new int[] {-1, 1}) {
			for (int step = 1; step < size; step++) {
				SessionPlayer candidate = circle.get(Math.floorMod(index + direction * step, size));
				if (candidate.alive()) {
					if (!candidate.id().equals(origin)) {
						result.add(candidate.id());
					}
					break;
				}
			}
		}
		return List.copyOf(result);
	}

	private void infect(UUID targetId, int day) {
		SessionPlayer target = session.player(targetId).orElse(null);
		if (target == null || !target.alive()) {
			return;
		}
		Infection current = currentInfection.get(targetId);
		if (current != null && !current.treated() && reinfection == ReinfectionPolicy.IGNORE_WHILE_ACTIVE) {
			return;
		}
		Infection infection = new Infection(nextInfectionId++, targetId, day, false, false);
		infections.add(infection);
		currentInfection.put(targetId, infection);
	}

	// ----------------------------------------------------------------- abilities

	/**
	 * Terrorist syringe (one per game), daytime, on self or anyone alive. On an infected target it
	 * prevents only the death of the current infection; on a healthy target it does nothing and is used up.
	 */
	public ActionResult inject(UUID terroristId, int targetNumber, GamePhase phase) {
		Optional<SessionPlayer> user = session.player(terroristId);
		if (user.isEmpty() || user.get().role() != Role.TERRORIST || !user.get().alive()) {
			return ActionResult.refused("Seuls les terroristes vivants ont une seringue.");
		}
		if (phase != GamePhase.DAY) {
			return ActionResult.refused("La seringue ne s'utilise qu'en journée.");
		}
		if (syringeUsed.contains(terroristId)) {
			return ActionResult.refused("Votre seringue a déjà été utilisée.");
		}
		Optional<SessionPlayer> target = session.playerByNumber(targetNumber);
		if (target.isEmpty()) {
			return ActionResult.refused("Numéro inconnu : " + targetNumber + ".");
		}
		if (!target.get().alive()) {
			return ActionResult.refused("Ce joueur est mort : la seringue n'est pas utilisée.");
		}
		syringeUsed.add(terroristId);
		Infection infection = currentInfection.get(target.get().id());
		if (infection != null && !infection.treated()) {
			Infection treated = infection.markTreated();
			currentInfection.put(target.get().id(), treated);
			infections.replaceAll(existing -> existing.id() == treated.id() ? treated : existing);
		}
		// Same message whatever the effect: the syringe reveals nothing about the infection.
		return ActionResult.ok("Seringue utilisée sur le n° " + targetNumber + ".");
	}

	/**
	 * Pistol shot, daytime, on another living player. Terrorists: one bullet per game. Vigilante:
	 * one bullet per day; shooting a non-terrorist kills the target and the Vigilante.
	 */
	public ActionOutcome shoot(UUID shooterId, int targetNumber, GamePhase phase, int day) {
		Optional<SessionPlayer> shooter = session.player(shooterId);
		if (shooter.isEmpty() || !shooter.get().alive()
				|| (shooter.get().role() != Role.TERRORIST && shooter.get().role() != Role.VIGILANTE)) {
			return ActionOutcome.refused("Vous n'avez pas d'arme.");
		}
		if (phase != GamePhase.DAY) {
			return ActionOutcome.refused("On ne tire qu'en journée.");
		}
		Role role = shooter.get().role();
		if (role == Role.TERRORIST && pistolUsed.contains(shooterId)) {
			return ActionOutcome.refused("Votre unique balle a déjà été tirée.");
		}
		if (role == Role.VIGILANTE && vigilanteShotDay.getOrDefault(shooterId, -1) == day) {
			return ActionOutcome.refused("Vous avez déjà tiré aujourd'hui.");
		}
		Optional<SessionPlayer> target = session.playerByNumber(targetNumber);
		if (target.isEmpty()) {
			return ActionOutcome.refused("Numéro inconnu : " + targetNumber + ".");
		}
		if (!target.get().alive()) {
			return ActionOutcome.refused("Ce joueur est déjà mort : la balle n'est pas tirée.");
		}
		if (target.get().id().equals(shooterId)) {
			return ActionOutcome.refused("Vous ne pouvez pas vous viser.");
		}

		List<Elimination> killed = new ArrayList<>();
		Set<UUID> fanaticShot = new HashSet<>();
		if (role == Role.TERRORIST) {
			pistolUsed.add(shooterId);
			killed.add(eliminate(target.get().id(), EliminationCause.TERRORIST_SHOT, shooterId, day));
		} else {
			vigilanteShotDay.put(shooterId, day);
			killed.add(eliminate(target.get().id(), EliminationCause.VIGILANTE_SHOT, shooterId, day));
			if (target.get().role() == Role.TERRORIST) {
				killedByVigilante.add(target.get().id());
			} else {
				killed.add(eliminate(shooterId, EliminationCause.VIGILANTE_SUICIDE, null, day));
			}
		}
		if (target.get().role() == Role.FANATIC) {
			fanaticShot.add(target.get().id());
		}
		killed.removeIf(java.util.Objects::isNull);
		Outcome outcome = new Outcome(killed, evaluateVictory(fanaticShot), List.of());
		return new ActionOutcome(ActionResult.ok("Tir sur le n° " + targetNumber + "."), outcome);
	}

	/** Result of an action that may change the game. */
	public record ActionOutcome(ActionResult result, Outcome outcome) {
		static ActionOutcome refused(String message) {
			return new ActionOutcome(ActionResult.refused(message), Outcome.none());
		}
	}

	/** Phase 5 hook: the cloning succeeded, the vaccine is complete. */
	public Outcome vaccineCompleted() {
		Optional<VictoryResult> victory = Optional.of(new VictoryResult(withCitizens(evaluateWinners(Set.of()))));
		return new Outcome(List.of(), victory, List.of());
	}

	private static Set<Winner> withCitizens(Set<Winner> winners) {
		Set<Winner> result = EnumSet.noneOf(Winner.class);
		result.addAll(winners);
		result.add(Winner.CITIZENS);
		return result;
	}

	// ----------------------------------------------------------------- eliminations and victories

	/** Idempotent: returns null when the player was already eliminated. */
	private Elimination eliminate(UUID playerId, EliminationCause cause, UUID killerId, int day) {
		if (!session.eliminate(playerId)) {
			return null;
		}
		Elimination elimination = new Elimination(playerId, cause, killerId, day);
		eliminations.add(elimination);
		LOGGER.info("Player eliminated ({})", cause);
		return elimination;
	}

	/**
	 * Evaluates every condition at the same instant (GAME_RULES §7).
	 *
	 * @param fanaticsShotNow fanatics killed by a shot in the event being evaluated
	 */
	Optional<VictoryResult> evaluateVictory(Set<UUID> fanaticsShotNow) {
		Set<Winner> winners = evaluateWinners(fanaticsShotNow);
		if (!winners.isEmpty()) {
			return Optional.of(new VictoryResult(winners));
		}
		if (session.players().stream().noneMatch(SessionPlayer::alive)) {
			return Optional.of(new VictoryResult(Set.of()));
		}
		return Optional.empty();
	}

	private Set<Winner> evaluateWinners(Set<UUID> fanaticsShotNow) {
		Set<Winner> winners = EnumSet.noneOf(Winner.class);
		List<SessionPlayer> players = session.circle();
		List<SessionPlayer> terrorists = players.stream().filter(p -> p.role() == Role.TERRORIST).toList();
		boolean terroristAlive = terrorists.stream().anyMatch(SessionPlayer::alive);
		boolean allTerroristsDead = !terrorists.isEmpty() && !terroristAlive;

		if (terroristAlive && players.stream()
				.filter(p -> p.role() != Role.TERRORIST && !p.antibodyCarrier())
				.noneMatch(SessionPlayer::alive)) {
			winners.add(Winner.TERRORISTS);
		}
		if (allTerroristsDead) {
			winners.add(Winner.CITIZENS);
		}
		for (SessionPlayer vigilante : players.stream().filter(p -> p.role() == Role.VIGILANTE).toList()) {
			boolean killedBoth = terrorists.stream().allMatch(t -> killedByVigilante.contains(t.id()));
			if (vigilante.alive() && allTerroristsDead && killedBoth) {
				winners.add(Winner.VIGILANTE);
			}
		}
		if (!fanaticsShotNow.isEmpty()) {
			winners.add(Winner.FANATIC);
		}
		return winners;
	}
}

package com.virus.game;

import com.virus.core.VirusLog;
import com.virus.core.event.EventBus;
import com.virus.game.GameEvents.*;
import com.virus.comms.PhoneService;
import com.virus.game.roles.Notice;
import com.virus.game.roles.RoleActions;
import com.virus.game.roles.RoleWorld;
import com.virus.game.rules.ActionResult;
import com.virus.game.rules.EliminationCause;
import com.virus.game.rules.RulesEngine;
import com.virus.game.rules.VictoryResult;
import com.virus.game.rules.Winner;
import com.virus.lobby.LaunchPlan;
import com.virus.lobby.LobbyMember;
import java.util.ArrayList;
import com.virus.game.state.State;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import org.slf4j.Logger;

/**
 * Coordinates the single game: creation from a launch plan, phase transitions driven by the
 * {@link GameClock}, pause, reveal confirmations, connections and the host stop. Server thread only.
 *
 * <p>Sequence (GAME_FLOW): REVEAL → INTRODUCTION → NIGHT 1 → DAY 1 → ANNOUNCEMENTS 1 → NIGHT 2 → …
 * Infection, eliminations and victories are delegated to {@link RulesEngine}; medical tests,
 * investigations and the laboratory to {@link RoleActions}.
 */
public final class GameEngine {
	private static final Logger LOGGER = VirusLog.get("game");

	private final EventBus events;
	private final GameClock clock;
	private final RoleAssignmentService roles;
	private final Random random;
	private final RulesEngine.ReinfectionPolicy reinfection;
	private final TimeSource time;
	private RoleWorld world = RoleWorld.NOWHERE;

	private GameSession session;
	private RulesEngine rules;
	private RoleActions roleActions;
	private PhoneService phone;
	private boolean pauseRequested;

	public GameEngine(EventBus events, TimeSource time, RoleAssignmentService roles, Random random,
			RulesEngine.ReinfectionPolicy reinfection) {
		this.events = events;
		this.clock = new GameClock(time);
		this.roles = roles;
		this.random = random;
		this.reinfection = reinfection;
		this.time = time;
	}

	/** Proximity checks for the role mechanics; {@link RoleWorld#NOWHERE} until set. */
	public void setRoleWorld(RoleWorld newWorld) {
		this.world = java.util.Objects.requireNonNull(newWorld);
	}

	/** Phone of the running game (calls and messages). */
	public Optional<PhoneService> phone() {
		return Optional.ofNullable(session == null ? null : phone);
	}

	/** Role mechanics of the running game. */
	public Optional<RoleActions> roleActions() {
		return Optional.ofNullable(session == null ? null : roleActions);
	}

	/** Rules of the running game. */
	public Optional<RulesEngine> rules() {
		return Optional.ofNullable(session == null ? null : rules);
	}

	public Optional<GameSession> session() {
		return Optional.ofNullable(session);
	}

	public boolean isRunning() {
		return session != null;
	}

	public GameClock clock() {
		return clock;
	}

	public boolean paused() {
		return clock.paused();
	}

	public boolean pauseRequested() {
		return pauseRequested;
	}

	/** GAME_FLOW §2 steps 3 to 7 and 10: creates the session and opens the private reveal. */
	public GameSession start(LaunchPlan plan, GameSettings settings) {
		if (session != null) {
			throw new IllegalStateException("A game is already running");
		}
		List<SessionPlayer> players = roles.assign(plan.participants(), plan.bedrooms());
		session = new GameSession(UUID.randomUUID(), settings, players, plan.spectators().stream().map(LobbyMember::id).toList());
		rules = new RulesEngine(session, random, reinfection);
		roleActions = new RoleActions(session, rules, world, random);
		phone = new PhoneService(session, clock::paused);
		pauseRequested = false;
		if (clock.paused()) {
			clock.resume();
		}
		LOGGER.info("Game {} created: {} players, {} spectators", session.id(), players.size(), plan.spectators().size());
		post(new GameSessionCreatedEvent(session.id()));
		clock.startPhase(settings.durationOf(GamePhase.REVEAL));
		post(new GameStartedEvent(session.id()));
		post(new GamePhaseChangedEvent(session.id(), null, GamePhase.REVEAL, 0));
		return session;
	}

	// ----------------------------------------------------------------- saved state (phase 8)

	/** Increases on every change of the game's state except the passing of time (used to save at once). */
	private long revision;

	public long revision() {
		return revision;
	}

	private void post(com.virus.core.event.GameEvent event) {
		revision++;
		events.post(event);
	}

	private ActionResult changed(ActionResult result) {
		if (result.success()) {
			revision++;
		}
		return result;
	}

	/** Version of {@link #exportState()}; a save with another version is not restored. */
	public static final int STATE_VERSION = 1;

	/**
	 * Everything needed to resume the running game (DATABASE_SCHEMA §5), as plain values. The clock
	 * is in its own section so callers can tell critical changes from the passing of time.
	 */
	public Map<String, Object> exportState() {
		if (session == null) {
			throw new IllegalStateException("No game running");
		}
		clock.advance();
		Map<String, Object> state = State.map();
		state.put("version", STATE_VERSION);
		state.put("session", session.exportState());
		state.put("rules", rules.exportState());
		state.put("roles", roleActions.exportState());
		state.put("phone", phone.exportState());
		state.put("pause_requested", pauseRequested);
		Map<String, Object> clockState = State.map();
		clockState.put("duration", clock.durationMillis());
		clockState.put("elapsed", clock.elapsedMillis());
		clockState.put("paused", clock.paused());
		state.put("clock", clockState);
		return state;
	}

	/**
	 * Resumes a saved game (GAME_FLOW §11): the phase goes on with the time left at the last save.
	 * Calls in progress and timed actions are not restored. Nothing is changed if the save is invalid.
	 *
	 * @throws IllegalArgumentException when the save is incompatible or corrupt
	 */
	public GameSession restore(Map<String, Object> state) {
		if (session != null) {
			throw new IllegalStateException("A game is already running");
		}
		if (State.integer(state, "version") != STATE_VERSION) {
			throw new IllegalArgumentException("Unsupported saved game version " + state.get("version"));
		}
		GameSession restored = GameSession.restore(State.section(state, "session"));
		RulesEngine restoredRules = new RulesEngine(restored, random, reinfection);
		restoredRules.restoreState(State.section(state, "rules"));
		RoleActions restoredRoles = new RoleActions(restored, restoredRules, world, random);
		restoredRoles.restoreState(State.section(state, "roles"));
		PhoneService restoredPhone = new PhoneService(restored, clock::paused);
		restoredPhone.restoreState(State.section(state, "phone"));
		Map<String, Object> clockState = State.section(state, "clock");
		long duration = State.longValue(clockState, "duration");
		long elapsed = State.longValue(clockState, "elapsed");
		boolean wasPaused = State.bool(clockState, "paused");
		boolean deferredPause = State.bool(state, "pause_requested");

		session = restored;
		rules = restoredRules;
		roleActions = restoredRoles;
		phone = restoredPhone;
		pauseRequested = deferredPause;
		clock.restore(duration, elapsed, wasPaused);
		revision++;
		LOGGER.info("Game {} restored: {} {}", session.id(), session.phase(), session.day());
		post(new GameRestoredEvent(session.id()));
		return session;
	}

	/** Call once per server tick. */
	public void tick() {
		if (session == null) {
			return;
		}
		clock.advance();
		// A long freeze can cross several short phases: catch up in order.
		int guard = 0;
		while (session != null && !clock.paused() && clock.expired() && guard++ < 16) {
			next(clock.overrunMillis());
		}
		if (session != null && session.phase() == GamePhase.DAY && !clock.paused()) {
			boolean vaccine = false;
			for (RoleActions.Result result : roleActions.tick(time.nowMillis())) {
				notify(result.notices());
				vaccine |= result.vaccineCompleted();
			}
			if (vaccine) {
				apply(rules.vaccineCompleted());
			}
		}
	}

	private void notify(List<Notice> notices) {
		for (Notice notice : notices) {
			if (!notice.recipients().isEmpty()) {
				post(new PrivateNoticeEvent(session.id(), notice.recipients(), notice.text()));
			}
		}
	}

	/** Moves to the following phase, as if the current one had expired. */
	private void next(long carryMillis) {
		GamePhase phase = session.phase();
		int day = session.day();
		switch (phase) {
			case REVEAL -> enter(GamePhase.INTRODUCTION, 0, carryMillis);
			case INTRODUCTION -> enter(GamePhase.NIGHT, 1, carryMillis);
			case NIGHT -> enter(GamePhase.DAY, day, carryMillis);
			case DAY -> enter(GamePhase.ANNOUNCEMENTS, day, carryMillis);
			case ANNOUNCEMENTS -> enter(GamePhase.NIGHT, day + 1, carryMillis);
			case FINISHED -> stop("fin de partie");
		}
	}

	private void enter(GamePhase target, int day, long carryMillis) {
		GamePhase from = session.phase();
		int fromDay = session.day();
		boolean carrierFound = false;
		switch (from) {
			case NIGHT -> post(new NightEndedEvent(session.id(), fromDay));
			case DAY -> {
				notify(roleActions.cancelAll("fin de la journée"));
				carrierFound = roleActions.onDayEnd(fromDay);
				post(new DayEndedEvent(session.id(), fromDay));
			}
			case ANNOUNCEMENTS -> post(new AnnouncementEndedEvent(session.id(), fromDay));
			default -> {
			}
		}
		session.setPhase(target, day);
		clock.startPhaseWithCarry(session.settings().durationOf(target), carryMillis);
		LOGGER.info("Phase {} (day {})", target, day);
		post(new GamePhaseChangedEvent(session.id(), from, target, day));
		switch (target) {
			case NIGHT -> post(new NightStartedEvent(session.id(), day));
			case DAY -> {
				post(new DayStartedEvent(session.id(), day));
				if (from == GamePhase.NIGHT && day == 1) {
					rules.resolveInfectionVote();
				}
				// GAME_RULES §10: propagations, then virus deaths, then victories.
				RulesEngine.Outcome outcome = rules.onDayStart(day);
				announceEliminations(outcome.eliminations(), "Début du jour " + day + " :");
				if (apply(outcome)) {
					return;
				}
				notify(roleActions.onDayStart(day));
			}
			case ANNOUNCEMENTS -> {
				post(new AnnouncementStartedEvent(session.id(), day));
				List<RulesEngine.Elimination> shots = rules.eliminations().stream()
						.filter(e -> e.day() == day && e.cause() != EliminationCause.VIRUS).toList();
				announceEliminations(shots, "Annonces du jour " + day + " :");
				if (shots.isEmpty()) {
					post(new PublicAnnouncementEvent(session.id(), List.of("Annonces du jour " + day + " : aucune élimination par balle.")));
				}
				// Vaccine §1: public, without the carrier's name.
				if (carrierFound) {
					post(new PublicAnnouncementEvent(session.id(), List.of("Le porteur d'anticorps a été trouvé.")));
				}
			}
			default -> {
			}
		}
		// GAME_FLOW §12: a pause requested during announcements takes effect when they end.
		if (from == GamePhase.ANNOUNCEMENTS && pauseRequested) {
			pauseRequested = false;
			clock.pause();
			post(new GamePausedEvent(session.id()));
		}
	}

	// ----------------------------------------------------------------- rules

	private void announceEliminations(List<RulesEngine.Elimination> eliminations, String header) {
		if (eliminations.isEmpty()) {
			return;
		}
		List<String> lines = new ArrayList<>();
		lines.add(header);
		for (RulesEngine.Elimination elimination : eliminations) {
			session.player(elimination.playerId()).ifPresent(player -> lines.add("n° " + player.number() + " " + player.name()
					+ " (" + player.publicRoleName() + ") — " + elimination.cause().publicText()));
		}
		post(new PublicAnnouncementEvent(session.id(), lines));
	}

	/**
	 * Publishes eliminations and ends the game on a victory.
	 *
	 * @return true when the game ended
	 */
	private boolean apply(RulesEngine.Outcome outcome) {
		for (RulesEngine.Elimination elimination : outcome.eliminations()) {
			roleActions.onEliminated(elimination.playerId());
			notify(phone.drop(elimination.playerId(), "élimination"));
			post(new PlayerEliminatedEvent(session.id(), elimination.playerId(), elimination.cause()));
		}
		if (outcome.victory().isEmpty()) {
			return false;
		}
		end(outcome.victory().get());
		return true;
	}

	/** GAME_FLOW §9: first victory ends the game at once; final reveal, then the 15 s final screen. */
	private void end(VictoryResult result) {
		List<String> lines = new ArrayList<>();
		if (result.draw()) {
			lines.add("Fin de partie : match nul.");
		} else {
			lines.add("Fin de partie — victoire : " + String.join(", ",
					result.winners().stream().sorted().map(Winner::displayName).toList()) + ".");
		}
		lines.add("Révélation finale :");
		for (SessionPlayer player : session.circle()) {
			lines.add("n° " + player.number() + " " + player.name() + " : " + player.role().displayName()
					+ (player.antibodyCarrier() ? " (porteur d'anticorps)" : "") + (player.alive() ? "" : " — mort"));
		}
		post(new GameEndedEvent(session.id(), result));
		post(new FinalRevealEvent(session.id(), lines));
		if (clock.paused()) {
			clock.resume();
		}
		pauseRequested = false;
		GamePhase from = session.phase();
		session.setPhase(GamePhase.FINISHED, session.day());
		clock.startPhaseWithCarry(GameSettings.FINAL_SCREEN_MILLIS, 0);
		post(new GamePhaseChangedEvent(session.id(), from, GamePhase.FINISHED, session.day()));
	}

	private Optional<String> actionRefusal() {
		if (session == null) {
			return Optional.of("Aucune partie en cours.");
		}
		if (clock.paused()) {
			return Optional.of("La partie est en pause.");
		}
		return Optional.empty();
	}

	/** Terrorist infection vote (night 1). Both terrorists are told the current choices. */
	public ActionResult voteInfection(UUID playerId, int targetNumber) {
		Optional<String> refusal = actionRefusal();
		if (refusal.isPresent()) {
			return ActionResult.refused(refusal.get());
		}
		ActionResult result = rules.voteInfection(playerId, targetNumber, session.phase(), session.day());
		if (result.success()) {
			post(new PrivateNoticeEvent(session.id(), rules.terrorists(), "[Terroristes] " + result.message()));
		}
		return changed(result);
	}

	public ActionResult inject(UUID playerId, int targetNumber) {
		Optional<String> refusal = actionRefusal();
		return changed(refusal.map(ActionResult::refused).orElseGet(() -> rules.inject(playerId, targetNumber, session.phase())));
	}

	public ActionResult shoot(UUID playerId, int targetNumber) {
		Optional<String> refusal = actionRefusal();
		if (refusal.isPresent()) {
			return ActionResult.refused(refusal.get());
		}
		RulesEngine.ActionOutcome outcome = rules.shoot(playerId, targetNumber, session.phase(), session.day());
		if (outcome.result().success()) {
			apply(outcome.outcome());
		}
		return changed(outcome.result());
	}

	// ----------------------------------------------------------------- phone (phase 7)

	public ActionResult call(UUID playerId, int number) {
		return phoneAction(() -> phone.call(playerId, number));
	}

	public ActionResult acceptCall(UUID playerId) {
		return phoneAction(() -> phone.accept(playerId));
	}

	public ActionResult declineCall(UUID playerId) {
		return phoneAction(() -> phone.decline(playerId));
	}

	public ActionResult hangUp(UUID playerId) {
		return phoneAction(() -> phone.hangUp(playerId));
	}

	public ActionResult sendMessage(UUID playerId, int number, String text) {
		return phoneAction(() -> phone.send(playerId, number, text));
	}

	private ActionResult phoneAction(java.util.function.Supplier<PhoneService.Result> action) {
		if (session == null) {
			return ActionResult.refused("Aucune partie en cours.");
		}
		PhoneService.Result result = action.get();
		notify(result.notices());
		return changed(result.result());
	}

	// ----------------------------------------------------------------- role mechanics (phase 5)

	public ActionResult medicalTest(UUID playerId) {
		return roleAction(() -> roleActions.medicalTest(playerId, time.nowMillis()));
	}

	public ActionResult investigate(UUID playerId, int targetNumber) {
		return roleAction(() -> roleActions.startInvestigation(playerId, targetNumber, time.nowMillis()));
	}

	public ActionResult takeSample(UUID playerId, int targetNumber) {
		return roleAction(() -> roleActions.takeSample(playerId, targetNumber, time.nowMillis()));
	}

	public ActionResult giveSample(UUID playerId) {
		return roleAction(() -> roleActions.giveSample(playerId, time.nowMillis()));
	}

	/** Checked before the lab mini-game opens. */
	public ActionResult prepareAnalysis(UUID playerId) {
		return refusalOrOk(() -> roleActions.analysisRefusal(playerId));
	}

	/** Called once the lab mini-game is won. */
	public ActionResult analyze(UUID playerId) {
		return roleAction(() -> roleActions.analyze(playerId));
	}

	/** Checked before the cloning mini-game opens. */
	public ActionResult prepareCloning(UUID playerId) {
		return refusalOrOk(() -> roleActions.cloningRefusal(playerId));
	}

	/** Called once the cloning mini-game is won: completes the vaccine. */
	public ActionResult cloneDna(UUID playerId) {
		Optional<String> refusal = actionRefusal();
		if (refusal.isPresent()) {
			return ActionResult.refused(refusal.get());
		}
		RoleActions.Result result = roleActions.cloneDna(playerId);
		notify(result.notices());
		if (result.vaccineCompleted()) {
			apply(rules.vaccineCompleted());
		}
		return changed(result.result());
	}

	private ActionResult refusalOrOk(java.util.function.Supplier<Optional<String>> check) {
		Optional<String> refusal = actionRefusal();
		if (refusal.isEmpty()) {
			refusal = check.get();
		}
		return refusal.map(ActionResult::refused).orElseGet(() -> ActionResult.ok(""));
	}

	private ActionResult roleAction(java.util.function.Supplier<RoleActions.Result> action) {
		Optional<String> refusal = actionRefusal();
		if (refusal.isPresent()) {
			return ActionResult.refused(refusal.get());
		}
		RoleActions.Result result = action.get();
		notify(result.notices());
		return changed(result.result());
	}

	/** GAME_FLOW §3: a player confirms the reveal once the minimum reading time has passed. */
	public RevealOutcome confirmReveal(UUID playerId) {
		if (session == null || session.phase() != GamePhase.REVEAL) {
			return RevealOutcome.NOT_IN_REVEAL;
		}
		Optional<SessionPlayer> player = session.player(playerId);
		if (player.isEmpty()) {
			return RevealOutcome.NOT_A_PLAYER;
		}
		if (clock.elapsedMillis() < session.settings().revealMinimumMillis()) {
			return RevealOutcome.TOO_EARLY;
		}
		if (!player.get().revealConfirmed()) {
			session.update(player.get().withRevealConfirmed());
			revision++;
		}
		if (session.players().stream().allMatch(SessionPlayer::revealConfirmed) && !clock.paused()) {
			next(0);
		}
		return RevealOutcome.CONFIRMED;
	}

	/** GAME_FLOW §4: a host can skip the public introduction. */
	public boolean skipIntroduction() {
		if (session == null || session.phase() != GamePhase.INTRODUCTION || clock.paused()) {
			return false;
		}
		next(0);
		return true;
	}

	/** GAME_FLOW §12: host only; during announcements the pause waits for their end. */
	public PauseOutcome pause() {
		if (session == null) {
			return PauseOutcome.NO_GAME;
		}
		if (clock.paused() || pauseRequested) {
			return PauseOutcome.ALREADY_PAUSED;
		}
		if (session.phase() == GamePhase.FINISHED) {
			return PauseOutcome.NO_GAME;
		}
		if (session.phase() == GamePhase.ANNOUNCEMENTS) {
			pauseRequested = true;
			return PauseOutcome.DEFERRED;
		}
		notify(roleActions.cancelAll("pause"));
		notify(phone.dropAll("pause"));
		clock.pause();
		post(new GamePausedEvent(session.id()));
		return PauseOutcome.PAUSED;
	}

	public boolean resume() {
		if (session == null) {
			return false;
		}
		if (pauseRequested) {
			pauseRequested = false;
			return true;
		}
		if (!clock.paused()) {
			return false;
		}
		clock.resume();
		post(new GameResumedEvent(session.id()));
		if (session.phase() == GamePhase.REVEAL && session.players().stream().allMatch(SessionPlayer::revealConfirmed)) {
			next(0);
		}
		return true;
	}

	/** Ends the game without a winner (host stop). Victories arrive in phase 4. */
	public boolean stop(String reason) {
		if (session == null) {
			return false;
		}
		UUID id = session.id();
		LOGGER.info("Game {} finished: {}", id, reason);
		post(new GameFinishedEvent(id, reason));
		session = null;
		rules = null;
		roleActions = null;
		phone = null;
		pauseRequested = false;
		if (clock.paused()) {
			clock.resume();
		}
		return true;
	}

	/**
	 * A player connects while a game runs. Participants keep everything (GAMEPLAY_SYSTEMS §4);
	 * anyone else becomes a spectator.
	 */
	public ConnectionOutcome onPlayerConnected(UUID playerId) {
		if (session == null) {
			return ConnectionOutcome.NO_GAME;
		}
		Optional<SessionPlayer> player = session.player(playerId);
		if (player.isEmpty()) {
			session.addSpectator(playerId);
			post(new PlayerBecameSpectatorEvent(session.id(), playerId));
			return ConnectionOutcome.SPECTATOR;
		}
		boolean wasDisconnected = !player.get().connected();
		session.update(player.get().withConnection(ConnectionState.CONNECTED));
		post(new PlayerConnectedEvent(session.id(), playerId));
		if (wasDisconnected) {
			post(new PlayerReconnectedEvent(session.id(), playerId));
		}
		// VOICE_AND_COMMUNICATION §6: messages received while offline are delivered now.
		notify(phone.deliverPending(playerId));
		return player.get().alive() ? ConnectionOutcome.PLAYER : ConnectionOutcome.SPECTATOR;
	}

	/** The player stays in the simulation: alive, targetable, nothing redistributed. */
	public void onPlayerDisconnected(UUID playerId) {
		if (session == null) {
			return;
		}
		session.player(playerId).ifPresent(player -> {
			session.update(player.withConnection(ConnectionState.DISCONNECTED));
			notify(phone.drop(playerId, "déconnexion"));
			post(new PlayerDisconnectedEvent(session.id(), playerId));
		});
	}

	public enum RevealOutcome {
		CONFIRMED,
		TOO_EARLY,
		NOT_IN_REVEAL,
		NOT_A_PLAYER
	}

	public enum PauseOutcome {
		PAUSED,
		DEFERRED,
		ALREADY_PAUSED,
		NO_GAME
	}

	public enum ConnectionOutcome {
		NO_GAME,
		PLAYER,
		SPECTATOR
	}
}

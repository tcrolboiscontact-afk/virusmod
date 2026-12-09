package com.virus.lobby;

import com.virus.config.ConfigLimits;
import com.virus.config.ConfigService;
import com.virus.config.ValidationIssue;
import com.virus.config.ValidationReport;
import com.virus.config.VirusConfig;
import com.virus.game.GameEngine;
import com.virus.game.GameSettings;
import com.virus.map.MapService;
import com.virus.map.WorldInspector;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * Pre-launch validation and manual launch (LOBBY_SPECIFICATION §3 and §4): validation, lobby
 * lock, bedrooms, then the {@link GameEngine} creates the session, roles and numbers.
 */
public final class LaunchService {
	private static final String LOBBY = "lobby";

	private final LobbyService lobby;
	private final ConfigService config;
	private final MapService map;
	private final BedroomAssignmentService bedrooms;
	private final BooleanSupplier voiceChatPresent;
	private final GameEngine engine;

	public LaunchService(LobbyService lobby, ConfigService config, MapService map, BedroomAssignmentService bedrooms,
			BooleanSupplier voiceChatPresent, GameEngine engine) {
		this.engine = engine;
		this.lobby = lobby;
		this.config = config;
		this.map = map;
		this.bedrooms = bedrooms;
		this.voiceChatPresent = voiceChatPresent;
	}

	/** Every launch check, without changing anything. */
	public ValidationReport check(WorldInspector world) {
		List<ValidationIssue> issues = new ArrayList<>();
		VirusConfig.DevelopmentConfig development = config.current().server().development();
		int present = lobby.members().size();
		int participants = Math.min(present, ConfigLimits.MAX_PLAYERS);

		if (lobby.isLocked() || engine.isRunning()) {
			issues.add(ValidationIssue.error(LOBBY, "", "une partie est déjà lancée (une seule partie active)"));
		}
		if (present < ConfigLimits.MIN_PLAYERS) {
			String message = "joueurs insuffisants : " + present + " (minimum " + ConfigLimits.MIN_PLAYERS + ")";
			if (development.allowLaunchBelowMinPlayers() && present > 0) {
				issues.add(ValidationIssue.warning(LOBBY, "", message + ", option de test active"));
			} else {
				issues.add(ValidationIssue.error(LOBBY, "", message));
			}
		}
		if (present > ConfigLimits.MAX_PLAYERS) {
			issues.add(ValidationIssue.warning(LOBBY, "", (present - ConfigLimits.MAX_PLAYERS)
					+ " joueur(s) en surnombre deviendront spectateurs"));
		}
		long notReady = lobby.members().stream().filter(member -> !member.ready()).count();
		if (notReady > 0) {
			issues.add(ValidationIssue.warning(LOBBY, "", notReady + " joueur(s) pas prêt(s)"));
		}
		if (!voiceChatPresent.getAsBoolean()) {
			if (development.allowLaunchWithoutVoiceChat()) {
				issues.add(ValidationIssue.warning(LOBBY, "", "Simple Voice Chat absent, option de test active"));
			} else {
				issues.add(ValidationIssue.error(LOBBY, "", "Simple Voice Chat absent : obligatoire pour une partie"));
			}
		}
		if (map.isDirty()) {
			issues.add(ValidationIssue.warning(LOBBY, "", "carte modifiée mais non sauvegardée"));
		}
		int bedroomCount = map.current().bedrooms().size();
		if (participants > 0 && bedroomCount < participants) {
			issues.add(ValidationIssue.error(LOBBY, "", "chambres insuffisantes : " + bedroomCount + " pour " + participants + " joueur(s)"));
		}

		ValidationReport report = new ValidationReport(issues);
		report = report.merge(config.lastReport());
		report = report.merge(map.validate(world));
		return report;
	}

	/** Validates, then locks the lobby and assigns bedrooms. Nothing changes when an error is found. */
	public LaunchOutcome launch(WorldInspector world) {
		ValidationReport report = check(world);
		if (report.hasErrors()) {
			return new LaunchOutcome(null, report);
		}
		List<LobbyMember> members = lobby.members();
		List<LobbyMember> participants = members.subList(0, Math.min(members.size(), ConfigLimits.MAX_PLAYERS));
		List<LobbyMember> spectators = members.subList(participants.size(), members.size());
		LaunchPlan plan = new LaunchPlan(participants, spectators, bedrooms.assign(participants, map.current()));
		lobby.lock(plan);
		engine.start(plan, GameSettings.from(config.current().gameplay()));
		return new LaunchOutcome(plan, report);
	}

	/** @param plan null when the launch was refused */
	public record LaunchOutcome(LaunchPlan plan, ValidationReport report) {
		public boolean launched() {
			return plan != null;
		}
	}
}

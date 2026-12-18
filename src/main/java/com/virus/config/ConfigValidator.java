package com.virus.config;

import static com.virus.config.ConfigLimits.*;

import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Checks bounds, fixed values and consistency of a typed configuration
 * (GAME_CONFIGURATION §8 and §9). Checks that need the running server (world, map resources,
 * Simple Voice Chat) belong to the diagnostics and pre-launch validation, not here.
 */
public final class ConfigValidator {

	public ValidationReport validate(VirusConfig config) {
		List<ValidationIssue> issues = new ArrayList<>();
		validateServer(config.server(), issues);
		validateGameplay(config.gameplay(), issues);
		validateCommunication(config.communication(), issues);
		validatePersistence(config.persistence(), issues);
		validateSkins(config.skins(), issues);
		return new ValidationReport(issues);
	}

	private static void validateServer(VirusConfig.ServerConfig server, List<ValidationIssue> issues) {
		String file = ConfigFile.SERVER.fileName();
		requireFixed(issues, file, "server.max_active_sessions", server.maxActiveSessions(), MAX_ACTIVE_SESSIONS,
				"une seule partie active par serveur (ADR-004)");
		requireFixed(issues, file, "server.min_players", server.minPlayers(), MIN_PLAYERS,
				"limite de joueurs non modifiable");
		requireFixed(issues, file, "server.max_players", server.maxPlayers(), MAX_PLAYERS,
				"limite de joueurs non modifiable");
		if (server.language() == null || server.language().isBlank()) {
			issues.add(ValidationIssue.error(file, "server.language", "langue obligatoire (ex. fr_FR)"));
		}
		if (!com.virus.map.MapIds.isValid(server.map())) {
			issues.add(ValidationIssue.error(file, "server.map", "identifiant de carte invalide : " + com.virus.map.MapIds.RULE));
		}
		if (server.development().anyEnabled()) {
			issues.add(ValidationIssue.warning(file, "server.development",
					"options de test activées : réservées au développement, à désactiver pour une vraie partie"));
		}
	}

	private static void validateGameplay(VirusConfig.GameplayConfig gameplay, List<ValidationIssue> issues) {
		String file = ConfigFile.GAMEPLAY.fileName();
		requireRange(issues, file, "gameplay.day_duration_seconds", gameplay.dayDurationSeconds(),
				DAY_MIN_SECONDS, DAY_MAX_SECONDS);
		requireRange(issues, file, "gameplay.night_duration_seconds", gameplay.nightDurationSeconds(),
				NIGHT_MIN_SECONDS, NIGHT_MAX_SECONDS);
		requireFixed(issues, file, "gameplay.announcement_duration_seconds", gameplay.announcementDurationSeconds(),
				ANNOUNCEMENT_SECONDS, "durée des annonces fixe");
		if (gameplay.publicIntroductionSeconds() < 0) {
			issues.add(ValidationIssue.error(file, "gameplay.public_introduction_seconds",
					"doit être positive ou nulle (0 = introduction passée)"));
		}
		VirusConfig.RoleRevealConfig reveal = gameplay.roleReveal();
		requireRange(issues, file, "gameplay.role_reveal.confirmation_timeout_seconds",
				reveal.confirmationTimeoutSeconds(), REVEAL_CONFIRMATION_MIN_SECONDS, REVEAL_CONFIRMATION_MAX_SECONDS);
		if (reveal.minimumSeconds() <= 0) {
			issues.add(ValidationIssue.error(file, "gameplay.role_reveal.minimum_seconds", "doit être strictement positive"));
		} else if (reveal.minimumSeconds() > reveal.confirmationTimeoutSeconds()) {
			issues.add(ValidationIssue.error(file, "gameplay.role_reveal.minimum_seconds",
					"ne peut pas dépasser confirmation_timeout_seconds (" + reveal.confirmationTimeoutSeconds() + ")"));
		}
	}

	private static void validateCommunication(VirusConfig.CommunicationConfig communication, List<ValidationIssue> issues) {
		String file = ConfigFile.COMMUNICATION.fileName();
		requireFixed(issues, file, "communication.proximity_voice.default_range_blocks",
				communication.proximityVoice().defaultRangeBlocks(), PROXIMITY_RANGE_BLOCKS, "portée vocale fixe");
		if (!communication.phone().individualCallsOnly()) {
			issues.add(ValidationIssue.error(file, "communication.phone.individual_calls_only",
					"les appels sont individuels (ADR-006) : doit valoir true"));
		}
		if (communication.phone().messageNotificationSeconds() <= 0) {
			issues.add(ValidationIssue.error(file, "communication.phone.message_notification_seconds",
					"doit être strictement positive"));
		}
		if (!communication.spectators().separateVoiceChannel()) {
			issues.add(ValidationIssue.error(file, "communication.spectators.separate_voice_channel",
					"les spectateurs ont un canal séparé (ADR-006) : doit valoir true"));
		}
		if (!communication.spectators().separateTextChannel()) {
			issues.add(ValidationIssue.error(file, "communication.spectators.separate_text_channel",
					"les spectateurs ont un canal séparé (ADR-006) : doit valoir true"));
		}
	}

	private static void validatePersistence(VirusConfig.PersistenceConfig persistence, List<ValidationIssue> issues) {
		String file = ConfigFile.PERSISTENCE.fileName();
		VirusConfig.SqliteConfig sqlite = persistence.sqlite();
		if (persistence.provider() == PersistenceProviderType.SQLITE) {
			validateSqliteFile(sqlite.file(), file, issues);
		}
		if (sqlite.snapshotIntervalSeconds() <= 0) {
			issues.add(ValidationIssue.error(file, "persistence.sqlite.snapshot_interval_seconds",
					"doit être strictement positive"));
		} else if (sqlite.snapshotIntervalSeconds() != DECIDED_SNAPSHOT_INTERVAL_SECONDS) {
			issues.add(ValidationIssue.warning(file, "persistence.sqlite.snapshot_interval_seconds",
					"valeur décidée : " + DECIDED_SNAPSHOT_INTERVAL_SECONDS + " s"));
		}
	}

	private static void validateSkins(VirusConfig.SkinsConfig skins, List<ValidationIssue> issues) {
		String file = ConfigFile.SKINS.fileName();
		if (!skins.enabled()) {
			return;
		}
		if (skins.list().isEmpty()) {
			issues.add(ValidationIssue.error(file, "skins.list", "au moins un skin est obligatoire quand enabled vaut true"));
			return;
		}
		if (skins.list().size() > SKIN_COUNT) {
			issues.add(ValidationIssue.warning(file, "skins.list",
					skins.list().size() + " skins listés : seuls les " + SKIN_COUNT + " premiers sont utilisés"));
		} else if (skins.list().size() < SKIN_COUNT) {
			issues.add(ValidationIssue.warning(file, "skins.list",
					"moins de " + SKIN_COUNT + " skins : des joueurs partageront un même skin dans une partie à 12"));
		}
		java.util.Set<String> ids = new java.util.HashSet<>();
		for (int index = 0; index < skins.list().size(); index++) {
			VirusConfig.SkinEntry entry = skins.list().get(index);
			String key = "skins.list[" + index + "]";
			if (!isResourceName(entry.id())) {
				issues.add(ValidationIssue.error(file, key + ".id", "identifiant invalide (a-z, 0-9, _ ; 1 à 64 caractères)"));
			} else if (!ids.add(entry.id())) {
				issues.add(ValidationIssue.error(file, key + ".id", "identifiant en double : " + entry.id()));
			}
			if (!isResourceName(entry.texture())) {
				issues.add(ValidationIssue.error(file, key + ".texture",
						"nom de texture invalide (a-z, 0-9, _ ; sans .png ni dossier)"));
			}
		}
	}

	/** Lower-case resource name usable in an {@code Identifier} path segment. */
	static boolean isResourceName(String value) {
		return value != null && value.matches("[a-z0-9_]{1,64}");
	}

	private static void validateSqliteFile(String value, String file, List<ValidationIssue> issues) {
		String key = "persistence.sqlite.file";
		if (value == null || value.isBlank()) {
			issues.add(ValidationIssue.error(file, key, "chemin du fichier SQLite obligatoire"));
			return;
		}
		try {
			Path path = Path.of(value);
			boolean escapes = path.isAbsolute() || path.normalize().startsWith("..")
					|| value.startsWith("/") || value.startsWith("\\");
			if (escapes) {
				issues.add(ValidationIssue.error(file, key,
						"chemin relatif au dossier du serveur attendu, sans « .. »"));
			}
		} catch (InvalidPathException exception) {
			issues.add(ValidationIssue.error(file, key, "chemin invalide : " + value));
		}
	}

	private static void requireRange(List<ValidationIssue> issues, String file, String key, int value, int min, int max) {
		if (value < min || value > max) {
			issues.add(ValidationIssue.error(file, key,
					"doit être comprise entre " + min + " et " + max + " (reçu : " + value + ")"));
		}
	}

	private static void requireFixed(List<ValidationIssue> issues, String file, String key, int value, int expected, String reason) {
		if (value != expected) {
			issues.add(ValidationIssue.error(file, key,
					reason + " : doit valoir " + expected + " (reçu : " + value + ")"));
		}
	}
}

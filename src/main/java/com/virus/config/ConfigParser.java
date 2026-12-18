package com.virus.config;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.snakeyaml.engine.v2.api.Load;
import org.snakeyaml.engine.v2.api.LoadSettings;
import org.snakeyaml.engine.v2.exceptions.YamlEngineException;

/**
 * Turns the raw YAML text of each configuration file into a typed {@link VirusConfig}, then runs
 * the {@link ConfigValidator}. Never throws on bad input: every problem becomes a
 * {@link ValidationIssue} and the default value is kept for the faulty part.
 */
public final class ConfigParser {
	/** Configuration files are small; anything bigger is rejected. */
	private static final int MAX_FILE_CODE_POINTS = 256 * 1024;

	private final ConfigValidator validator;

	public ConfigParser(ConfigValidator validator) {
		this.validator = validator;
	}

	public ConfigParser() {
		this(new ConfigValidator());
	}

	/**
	 * @param sources YAML text by file; a missing entry means the file does not exist
	 */
	public ConfigLoadResult parse(Map<ConfigFile, String> sources) {
		List<ValidationIssue> issues = new ArrayList<>();
		VirusConfig defaults = VirusConfig.defaults();

		VirusConfig.ServerConfig server = defaults.server();
		VirusConfig.GameplayConfig gameplay = defaults.gameplay();
		VirusConfig.LobbyConfig lobby = defaults.lobby();
		VirusConfig.CommunicationConfig communication = defaults.communication();
		VirusConfig.PersistenceConfig persistence = defaults.persistence();
		VirusConfig.WorldConfig world = defaults.world();
		VirusConfig.SkinsConfig skins = defaults.skins();

		for (ConfigFile file : ConfigFile.values()) {
			ConfigNode node = openRoot(file, sources.get(file), issues);
			if (node == null) {
				continue;
			}
			switch (file) {
				case SERVER -> server = parseServer(node, defaults.server());
				case GAMEPLAY -> gameplay = parseGameplay(node, defaults.gameplay());
				case LOBBY -> lobby = parseLobby(node, defaults.lobby());
				case COMMUNICATION -> communication = parseCommunication(node, defaults.communication());
				case PERSISTENCE -> persistence = parsePersistence(node, defaults.persistence());
				case WORLD -> world = parseWorld(node, defaults.world());
				case SKINS -> skins = parseSkins(node, defaults.skins());
			}
			node.reportUnknownKeys();
		}

		VirusConfig config = new VirusConfig(server, gameplay, lobby, communication, persistence, world, skins);
		ValidationReport report = new ValidationReport(issues).merge(validator.validate(config));
		return new ConfigLoadResult(config, report);
	}

	private static ConfigNode openRoot(ConfigFile file, String text, List<ValidationIssue> issues) {
		String name = file.fileName();
		if (text == null) {
			issues.add(ValidationIssue.error(name, "", "fichier obligatoire absent"));
			return null;
		}
		Object document;
		try {
			LoadSettings settings = LoadSettings.builder()
					.setLabel(name)
					.setAllowDuplicateKeys(false)
					.setMaxAliasesForCollections(10)
					.setCodePointLimit(MAX_FILE_CODE_POINTS)
					.build();
			document = new Load(settings).loadFromString(text);
		} catch (YamlEngineException exception) {
			issues.add(ValidationIssue.error(name, "", "syntaxe YAML invalide : " + firstLine(exception.getMessage())));
			return null;
		}
		Map<String, Object> top = ConfigNode.asMap(document);
		if (top == null) {
			issues.add(ValidationIssue.error(name, "", "le fichier doit contenir la section « " + file.rootKey() + " »"));
			return null;
		}
		for (String key : top.keySet()) {
			if (!key.equals(file.rootKey())) {
				issues.add(ValidationIssue.warning(name, key, "clé inconnue, ignorée"));
			}
		}
		Map<String, Object> section = ConfigNode.asMap(top.get(file.rootKey()));
		if (section == null) {
			issues.add(ValidationIssue.error(name, file.rootKey(), "section obligatoire absente ou invalide"));
			return null;
		}
		return ConfigNode.root(name, file.rootKey(), section, issues);
	}

	private static String firstLine(String message) {
		if (message == null) {
			return "erreur inconnue";
		}
		int newline = message.indexOf('\n');
		return newline < 0 ? message : message.substring(0, newline);
	}

	private static VirusConfig.ServerConfig parseServer(ConfigNode node, VirusConfig.ServerConfig d) {
		ConfigNode development = node.child("development");
		return new VirusConfig.ServerConfig(
				node.enumValue("hosting_mode", HostingMode.class, d.hostingMode()),
				node.intValue("max_active_sessions", d.maxActiveSessions()),
				node.intValue("min_players", d.minPlayers()),
				node.intValue("max_players", d.maxPlayers()),
				node.stringValue("language", d.language()),
				node.stringValue("map", d.map()),
				new VirusConfig.DevelopmentConfig(
						development.booleanValue("allow_launch_without_voice_chat", d.development().allowLaunchWithoutVoiceChat()),
						development.booleanValue("allow_launch_below_min_players", d.development().allowLaunchBelowMinPlayers())));
	}

	private static VirusConfig.GameplayConfig parseGameplay(ConfigNode node, VirusConfig.GameplayConfig d) {
		ConfigNode reveal = node.child("role_reveal");
		return new VirusConfig.GameplayConfig(
				node.intValue("day_duration_seconds", d.dayDurationSeconds()),
				node.intValue("night_duration_seconds", d.nightDurationSeconds()),
				node.intValue("announcement_duration_seconds", d.announcementDurationSeconds()),
				node.intValue("public_introduction_seconds", d.publicIntroductionSeconds()),
				new VirusConfig.RoleRevealConfig(
						reveal.intValue("minimum_seconds", d.roleReveal().minimumSeconds()),
						reveal.intValue("confirmation_timeout_seconds", d.roleReveal().confirmationTimeoutSeconds())));
	}

	private static VirusConfig.LobbyConfig parseLobby(ConfigNode node, VirusConfig.LobbyConfig d) {
		return new VirusConfig.LobbyConfig(
				node.booleanValue("host_can_edit_allowed_settings", d.hostCanEditAllowedSettings()));
	}

	private static VirusConfig.CommunicationConfig parseCommunication(ConfigNode node, VirusConfig.CommunicationConfig d) {
		ConfigNode voice = node.child("proximity_voice");
		ConfigNode phone = node.child("phone");
		ConfigNode spectators = node.child("spectators");
		VirusConfig.ProximityVoiceConfig dv = d.proximityVoice();
		VirusConfig.PhoneConfig dp = d.phone();
		VirusConfig.SpectatorsConfig ds = d.spectators();
		return new VirusConfig.CommunicationConfig(
				new VirusConfig.ProximityVoiceConfig(
						voice.intValue("default_range_blocks", dv.defaultRangeBlocks()),
						voice.booleanValue("enabled_during_day", dv.enabledDuringDay()),
						voice.booleanValue("enabled_during_night", dv.enabledDuringNight()),
						voice.booleanValue("enabled_during_announcements", dv.enabledDuringAnnouncements()),
						voice.booleanValue("wall_occlusion", dv.wallOcclusion())),
				new VirusConfig.PhoneConfig(
						phone.booleanValue("individual_calls_only", dp.individualCallsOnly()),
						phone.intValue("message_notification_seconds", dp.messageNotificationSeconds()),
						phone.booleanValue("active_call_restored_after_crash", dp.activeCallRestoredAfterCrash())),
				new VirusConfig.SpectatorsConfig(
						spectators.booleanValue("separate_voice_channel", ds.separateVoiceChannel()),
						spectators.booleanValue("separate_text_channel", ds.separateTextChannel())));
	}

	private static VirusConfig.PersistenceConfig parsePersistence(ConfigNode node, VirusConfig.PersistenceConfig d) {
		PersistenceProviderType provider = node.enumValue("provider", PersistenceProviderType.class, d.provider());
		ConfigNode sqlite = node.child("sqlite");
		ConfigNode memory = node.child("memory");
		return new VirusConfig.PersistenceConfig(
				provider,
				new VirusConfig.SqliteConfig(
						sqlite.stringValue("file", d.sqlite().file()),
						sqlite.intValue("snapshot_interval_seconds", d.sqlite().snapshotIntervalSeconds())),
				new VirusConfig.MemoryConfig(
						memory.booleanValue("warn_host_on_start", d.memory().warnHostOnStart())));
	}

	private static VirusConfig.WorldConfig parseWorld(ConfigNode node, VirusConfig.WorldConfig d) {
		return new VirusConfig.WorldConfig(
				node.booleanValue("hide_name_tags", d.hideNameTags()),
				node.booleanValue("disable_mob_spawning", d.disableMobSpawning()),
				node.booleanValue("protect_world", d.protectWorld()),
				node.booleanValue("allow_doors", d.allowDoors()));
	}

	private static VirusConfig.SkinsConfig parseSkins(ConfigNode node, VirusConfig.SkinsConfig d) {
		boolean enabled = node.booleanValue("enabled", d.enabled());
		java.util.List<VirusConfig.SkinEntry> entries = new java.util.ArrayList<>();
		for (ConfigNode entry : node.mapList("list")) {
			String id = entry.stringValue("id", "");
			entries.add(new VirusConfig.SkinEntry(
					id,
					entry.stringValue("name", id),
					entry.stringValue("texture", id),
					entry.enumValue("model", VirusConfig.SkinModel.class, VirusConfig.SkinModel.WIDE)));
		}
		return new VirusConfig.SkinsConfig(enabled, entries);
	}
}

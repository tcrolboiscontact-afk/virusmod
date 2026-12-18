package com.virus.config;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.util.EnumMap;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ConfigParserTest {
	private final ConfigParser parser = new ConfigParser();
	private Map<ConfigFile, String> sources;

	@BeforeEach
	void loadDefaults() throws IOException {
		sources = new EnumMap<>(ConfigFileStore.readBundledDefaults());
	}

	private ConfigLoadResult parseWith(ConfigFile file, String yaml) {
		sources.put(file, yaml);
		return parser.parse(sources);
	}

	private static boolean hasIssue(ConfigLoadResult result, Severity severity, String path) {
		return result.report().issues().stream()
				.anyMatch(issue -> issue.severity() == severity && issue.path().equals(path));
	}

	@Test
	void bundledDefaultsMatchCodeDefaultsWithoutIssues() {
		ConfigLoadResult result = parser.parse(sources);
		assertEquals(VirusConfig.defaults(), result.config());
		assertEquals(0, result.report().issues().size(), () -> result.report().issues().toString());
	}

	@Test
	void missingFileIsBlocking() {
		sources.remove(ConfigFile.GAMEPLAY);
		ConfigLoadResult result = parser.parse(sources);
		assertTrue(result.report().hasErrors());
		assertEquals(VirusConfig.defaults().gameplay(), result.config().gameplay());
	}

	@Test
	void invalidYamlSyntaxIsBlocking() {
		ConfigLoadResult result = parseWith(ConfigFile.SERVER, "server:\n  hosting_mode: [unclosed\n");
		assertTrue(result.report().errors().stream().anyMatch(issue -> issue.file().equals("server.yml")));
	}

	@Test
	void duplicateKeyIsBlocking() {
		ConfigLoadResult result = parseWith(ConfigFile.LOBBY,
				"lobby:\n  host_can_edit_allowed_settings: true\n  host_can_edit_allowed_settings: false\n");
		assertTrue(result.report().hasErrors());
	}

	@Test
	void missingRootSectionIsBlocking() {
		ConfigLoadResult result = parseWith(ConfigFile.LOBBY, "something_else: 1\n");
		assertTrue(hasIssue(result, Severity.ERROR, "lobby"));
	}

	@Test
	void wrongTypeIsBlockingAndKeepsDefault() {
		ConfigLoadResult result = parseWith(ConfigFile.GAMEPLAY, """
				gameplay:
				  day_duration_seconds: "long"
				  night_duration_seconds: 60
				  announcement_duration_seconds: 15
				  public_introduction_seconds: 30
				  role_reveal:
				    minimum_seconds: 10
				    confirmation_timeout_seconds: 60
				""");
		assertTrue(hasIssue(result, Severity.ERROR, "gameplay.day_duration_seconds"));
		assertEquals(360, result.config().gameplay().dayDurationSeconds());
	}

	@Test
	void unknownEnumValueIsBlocking() {
		ConfigLoadResult result = parseWith(ConfigFile.SERVER, """
				server:
				  hosting_mode: CLOUD
				  max_active_sessions: 1
				  min_players: 8
				  max_players: 12
				  language: fr_FR
				""");
		assertTrue(hasIssue(result, Severity.ERROR, "server.hosting_mode"));
	}

	@Test
	void hostAdjustableValuesWithinBoundsAreAccepted() {
		ConfigLoadResult result = parseWith(ConfigFile.GAMEPLAY, """
				gameplay:
				  day_duration_seconds: 420
				  night_duration_seconds: 30
				  announcement_duration_seconds: 15
				  public_introduction_seconds: 0
				  role_reveal:
				    minimum_seconds: 10
				    confirmation_timeout_seconds: 120
				""");
		assertFalse(result.report().hasErrors(), () -> result.report().issues().toString());
		assertEquals(420, result.config().gameplay().dayDurationSeconds());
		assertEquals(0, result.config().gameplay().publicIntroductionSeconds());
	}

	@Test
	void outOfBoundsDurationsAreBlocking() {
		ConfigLoadResult result = parseWith(ConfigFile.GAMEPLAY, """
				gameplay:
				  day_duration_seconds: 299
				  night_duration_seconds: 181
				  announcement_duration_seconds: 15
				  public_introduction_seconds: -1
				  role_reveal:
				    minimum_seconds: 10
				    confirmation_timeout_seconds: 29
				""");
		assertTrue(hasIssue(result, Severity.ERROR, "gameplay.day_duration_seconds"));
		assertTrue(hasIssue(result, Severity.ERROR, "gameplay.night_duration_seconds"));
		assertTrue(hasIssue(result, Severity.ERROR, "gameplay.public_introduction_seconds"));
		assertTrue(hasIssue(result, Severity.ERROR, "gameplay.role_reveal.confirmation_timeout_seconds"));
	}

	@Test
	void revealMinimumCannotExceedTimeout() {
		ConfigLoadResult result = parseWith(ConfigFile.GAMEPLAY, """
				gameplay:
				  day_duration_seconds: 360
				  night_duration_seconds: 60
				  announcement_duration_seconds: 15
				  public_introduction_seconds: 30
				  role_reveal:
				    minimum_seconds: 90
				    confirmation_timeout_seconds: 60
				""");
		assertTrue(hasIssue(result, Severity.ERROR, "gameplay.role_reveal.minimum_seconds"));
	}

	@Test
	void fixedRulesCannotBeChanged() {
		ConfigLoadResult server = parseWith(ConfigFile.SERVER, """
				server:
				  hosting_mode: LOCAL_DEDICATED_SERVER
				  max_active_sessions: 2
				  min_players: 6
				  max_players: 16
				  language: fr_FR
				""");
		assertTrue(hasIssue(server, Severity.ERROR, "server.max_active_sessions"));
		assertTrue(hasIssue(server, Severity.ERROR, "server.min_players"));
		assertTrue(hasIssue(server, Severity.ERROR, "server.max_players"));

		ConfigLoadResult communication = parseWith(ConfigFile.COMMUNICATION, """
				communication:
				  proximity_voice:
				    default_range_blocks: 32
				    enabled_during_day: true
				    enabled_during_night: false
				    enabled_during_announcements: false
				    wall_occlusion: false
				  phone:
				    individual_calls_only: false
				    message_notification_seconds: 8
				    active_call_restored_after_crash: false
				  spectators:
				    separate_voice_channel: false
				    separate_text_channel: true
				""");
		assertTrue(hasIssue(communication, Severity.ERROR, "communication.proximity_voice.default_range_blocks"));
		assertTrue(hasIssue(communication, Severity.ERROR, "communication.phone.individual_calls_only"));
		assertTrue(hasIssue(communication, Severity.ERROR, "communication.spectators.separate_voice_channel"));
	}

	@Test
	void missingKeyWarnsAndUsesDefault() {
		ConfigLoadResult result = parseWith(ConfigFile.LOBBY, "lobby: {}\n");
		assertFalse(result.report().hasErrors());
		assertTrue(hasIssue(result, Severity.WARNING, "lobby.host_can_edit_allowed_settings"));
		assertEquals(VirusConfig.defaults().lobby(), result.config().lobby());
	}

	@Test
	void unknownKeyWarns() {
		ConfigLoadResult result = parseWith(ConfigFile.LOBBY,
				"lobby:\n  host_can_edit_allowed_settings: true\n  hots_typo: 3\n");
		assertFalse(result.report().hasErrors());
		assertTrue(hasIssue(result, Severity.WARNING, "lobby.hots_typo"));
	}

	@Test
	void unknownNestedKeyWarns() {
		ConfigLoadResult result = parseWith(ConfigFile.PERSISTENCE, """
				persistence:
				  provider: MEMORY
				  sqlite:
				    file: "virus/virus.db"
				    snapshot_interval_seconds: 30
				    extra: true
				  memory:
				    warn_host_on_start: true
				""");
		assertTrue(hasIssue(result, Severity.WARNING, "persistence.sqlite.extra"));
	}

	@Test
	void sqlitePathMustStayInsideServerDirectory() {
		for (String path : new String[] {"/etc/virus.db", "../outside.db", "virus/../../x.db", ""}) {
			ConfigLoadResult result = parseWith(ConfigFile.PERSISTENCE, """
					persistence:
					  provider: SQLITE
					  sqlite:
					    file: "%s"
					    snapshot_interval_seconds: 30
					  memory:
					    warn_host_on_start: true
					""".formatted(path));
			assertTrue(hasIssue(result, Severity.ERROR, "persistence.sqlite.file"), path);
		}
	}

	@Test
	void snapshotIntervalDifferentFromDecisionWarns() {
		ConfigLoadResult result = parseWith(ConfigFile.PERSISTENCE, """
				persistence:
				  provider: MEMORY
				  sqlite:
				    file: "virus/virus.db"
				    snapshot_interval_seconds: 10
				  memory:
				    warn_host_on_start: true
				""");
		assertFalse(result.report().hasErrors());
		assertTrue(hasIssue(result, Severity.WARNING, "persistence.sqlite.snapshot_interval_seconds"));
	}

	@Test
	void skinListIsParsedWithModels() {
		ConfigLoadResult result = parseWith(ConfigFile.SKINS, """
				skins:
				  enabled: true
				  list:
				    - id: medecin
				      name: "Médecin"
				      texture: medecin
				      model: SLIM
				""");
		assertFalse(result.report().hasErrors(), () -> result.report().issues().toString());
		VirusConfig.SkinEntry entry = result.config().skins().list().get(0);
		assertEquals(new VirusConfig.SkinEntry("medecin", "Médecin", "medecin", VirusConfig.SkinModel.SLIM), entry);
		assertTrue(hasIssue(result, Severity.WARNING, "skins.list"), "fewer than 12 skins should warn");
	}

	@Test
	void invalidSkinEntriesAreBlocking() {
		ConfigLoadResult result = parseWith(ConfigFile.SKINS, """
				skins:
				  enabled: true
				  list:
				    - id: a
				      name: "A"
				      texture: "../evil.png"
				      model: WIDE
				    - id: a
				      name: "B"
				      texture: b
				      model: WIDE
				""");
		assertTrue(hasIssue(result, Severity.ERROR, "skins.list[0].texture"));
		assertTrue(hasIssue(result, Severity.ERROR, "skins.list[1].id"));
	}

	@Test
	void enabledSkinsNeedAtLeastOneEntry() {
		ConfigLoadResult result = parseWith(ConfigFile.SKINS, "skins:\n  enabled: true\n  list: []\n");
		assertTrue(hasIssue(result, Severity.ERROR, "skins.list"));
		ConfigLoadResult disabled = parseWith(ConfigFile.SKINS, "skins:\n  enabled: false\n  list: []\n");
		assertFalse(disabled.report().hasErrors());
	}

	@Test
	void worldProtectionsCanBeTurnedOff() {
		ConfigLoadResult result = parseWith(ConfigFile.WORLD, """
				world:
				  hide_name_tags: false
				  disable_mob_spawning: false
				  protect_world: false
				  allow_doors: false
				""");
		assertFalse(result.report().hasErrors());
		assertEquals(new VirusConfig.WorldConfig(false, false, false, false), result.config().world());
	}
}

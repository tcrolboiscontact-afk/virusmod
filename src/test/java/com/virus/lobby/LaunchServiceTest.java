package com.virus.lobby;

import static org.junit.jupiter.api.Assertions.*;

import com.virus.config.ConfigFile;
import com.virus.config.ConfigFileStore;
import com.virus.config.ConfigParser;
import com.virus.config.ConfigService;
import com.virus.config.ValidationReport;
import com.virus.core.event.EventBus;
import com.virus.game.rules.RulesEngine;
import com.virus.game.GameEngine;
import com.virus.game.RoleAssignmentService;
import com.virus.map.MapDefinition;
import com.virus.map.MapService;
import com.virus.map.MapValidationService;
import com.virus.map.TestMaps;
import com.virus.map.config.MapConfigurationRepository;
import com.virus.map.config.MapYamlCodec;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LaunchServiceTest {
	@TempDir
	Path directory;

	private final LobbyService lobby = new LobbyService();
	private final AtomicBoolean voiceChat = new AtomicBoolean(true);
	private MapDefinition map = TestMaps.valid(12);

	private LaunchService service(String serverYmlOverride) throws IOException {
		ConfigFileStore store = new ConfigFileStore(directory.resolve("config"));
		store.installMissingDefaults();
		if (serverYmlOverride != null) {
			Files.writeString(directory.resolve("config").resolve(ConfigFile.SERVER.fileName()), serverYmlOverride);
		}
		ConfigService config = new ConfigService(store, new ConfigParser(), lobby::isLocked);
		config.loadInitial();
		MapConfigurationRepository repository = new MapConfigurationRepository(directory.resolve("maps"), new MapYamlCodec(), Clock.systemUTC());
		repository.save(map);
		MapService mapService = new MapService(repository, new MapValidationService(), lobby::isLocked, "mansion");
		mapService.loadInitial();
		return new LaunchService(lobby, config, mapService, new BedroomAssignmentService(new Random(42)), voiceChat::get,
				new GameEngine(new EventBus(), () -> 0L, new RoleAssignmentService(new Random(42)), new Random(42), RulesEngine.ReinfectionPolicy.IGNORE_WHILE_ACTIVE));
	}

	private void addPlayers(int count) {
		for (int i = 0; i < count; i++) {
			lobby.onPlayerConnected(UUID.randomUUID(), "player" + i);
		}
	}

	private static boolean mentions(List<?> issues, String text) {
		return issues.stream().anyMatch(issue -> issue.toString().contains(text));
	}

	private static String devServerYml(boolean withoutVoiceChat, boolean belowMin) {
		return """
				server:
				  hosting_mode: LOCAL_DEDICATED_SERVER
				  max_active_sessions: 1
				  min_players: 8
				  max_players: 12
				  language: fr_FR
				  map: mansion
				  development:
				    allow_launch_without_voice_chat: %s
				    allow_launch_below_min_players: %s
				""".formatted(withoutVoiceChat, belowMin);
	}

	@Test
	void launchWithEightPlayersLocksTheLobbyAndAssignsDistinctBedrooms() throws IOException {
		LaunchService launch = service(null);
		addPlayers(8);
		LaunchService.LaunchOutcome outcome = launch.launch(TestMaps.world(map));
		assertTrue(outcome.launched(), () -> outcome.report().errors().toString());
		assertTrue(lobby.isLocked());
		assertEquals(8, outcome.plan().participants().size());
		assertEquals(8, new HashSet<>(outcome.plan().bedrooms().values()).size());
		assertTrue(mentions(outcome.report().warnings(), "pas prêt"));
	}

	@Test
	void tooFewPlayersBlocksTheLaunch() throws IOException {
		LaunchService launch = service(null);
		addPlayers(7);
		LaunchService.LaunchOutcome outcome = launch.launch(TestMaps.world(map));
		assertFalse(outcome.launched());
		assertFalse(lobby.isLocked());
		assertTrue(mentions(outcome.report().errors(), "joueurs insuffisants"));
	}

	@Test
	void developmentOptionAllowsSoloTests() throws IOException {
		LaunchService launch = service(devServerYml(false, true));
		addPlayers(1);
		LaunchService.LaunchOutcome outcome = launch.launch(TestMaps.world(map));
		assertTrue(outcome.launched(), () -> outcome.report().errors().toString());
		assertTrue(mentions(outcome.report().warnings(), "option de test"));
	}

	@Test
	void missingVoiceChatBlocksUnlessDevelopmentOption() throws IOException {
		voiceChat.set(false);
		LaunchService launch = service(null);
		addPlayers(8);
		assertTrue(mentions(launch.check(TestMaps.world(map)).errors(), "Simple Voice Chat"));

		LaunchService devLaunch = service(devServerYml(true, false));
		ValidationReport report = devLaunch.check(TestMaps.world(map));
		assertFalse(report.hasErrors(), () -> report.errors().toString());
	}

	@Test
	void playersBeyondTwelveBecomeSpectatorsInArrivalOrder() throws IOException {
		LaunchService launch = service(null);
		addPlayers(14);
		LaunchService.LaunchOutcome outcome = launch.launch(TestMaps.world(map));
		assertTrue(outcome.launched());
		assertEquals(12, outcome.plan().participants().size());
		assertEquals(List.of("player12", "player13"), outcome.plan().spectators().stream().map(LobbyMember::name).toList());
		assertTrue(mentions(outcome.report().warnings(), "surnombre"));
	}

	@Test
	void notEnoughBedroomsForThePlayersPresentBlocks() throws IOException {
		map = TestMaps.valid(9);
		LaunchService launch = service(null);
		addPlayers(10);
		assertTrue(mentions(launch.check(TestMaps.world(map)).errors(), "9 pour 10"));
	}

	@Test
	void invalidMapBlocksTheLaunch() throws IOException {
		map = TestMaps.valid(12).withGatheringPoint(null);
		LaunchService launch = service(null);
		addPlayers(8);
		assertFalse(launch.launch(TestMaps.world(map)).launched());
	}

	@Test
	void onlyOneGameAtATime() throws IOException {
		LaunchService launch = service(null);
		addPlayers(8);
		assertTrue(launch.launch(TestMaps.world(map)).launched());
		assertFalse(launch.launch(TestMaps.world(map)).launched());
	}
}

package com.virus.config;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConfigServiceTest {
	@TempDir
	Path directory;

	private final AtomicBoolean gameActive = new AtomicBoolean(false);
	private ConfigFileStore store;
	private ConfigService service;

	@BeforeEach
	void setUp() throws IOException {
		store = new ConfigFileStore(directory);
		store.installMissingDefaults();
		service = new ConfigService(store, new ConfigParser(), gameActive::get);
	}

	private void write(ConfigFile file, String yaml) throws IOException {
		Files.writeString(directory.resolve(file.fileName()), yaml);
	}

	@Test
	void installsEveryMandatoryFile() {
		for (ConfigFile file : ConfigFile.values()) {
			assertTrue(Files.isRegularFile(directory.resolve(file.fileName())), file.fileName());
		}
	}

	@Test
	void neverOverwritesHostFiles() throws IOException {
		write(ConfigFile.LOBBY, "lobby:\n  host_can_edit_allowed_settings: false\n");
		store.installMissingDefaults();
		assertTrue(Files.readString(directory.resolve("lobby.yml")).contains("false"));
	}

	@Test
	void initialLoadOfDefaultsIsLaunchable() {
		ValidationReport report = service.loadInitial();
		assertFalse(report.hasErrors());
		assertTrue(service.isLaunchable());
		assertEquals(VirusConfig.defaults(), service.current());
	}

	@Test
	void initialLoadKeepsStartingWithInvalidConfigButBlocksLaunch() throws IOException {
		write(ConfigFile.SERVER, "server: [");
		service.loadInitial();
		assertFalse(service.isLaunchable());
	}

	@Test
	void validReloadIsApplied() throws IOException {
		service.loadInitial();
		write(ConfigFile.GAMEPLAY, """
				gameplay:
				  day_duration_seconds: 300
				  night_duration_seconds: 90
				  announcement_duration_seconds: 15
				  public_introduction_seconds: 30
				  role_reveal:
				    minimum_seconds: 10
				    confirmation_timeout_seconds: 60
				""");
		ConfigService.ReloadOutcome outcome = service.reload();
		assertEquals(ConfigService.ReloadOutcome.Status.APPLIED, outcome.status());
		assertEquals(300, service.current().gameplay().dayDurationSeconds());
		assertEquals(90, service.current().gameplay().nightDurationSeconds());
	}

	@Test
	void invalidReloadKeepsPreviousConfig() throws IOException {
		service.loadInitial();
		write(ConfigFile.GAMEPLAY, "gameplay:\n  day_duration_seconds: 9999\n");
		ConfigService.ReloadOutcome outcome = service.reload();
		assertEquals(ConfigService.ReloadOutcome.Status.REJECTED_INVALID, outcome.status());
		assertEquals(VirusConfig.defaults(), service.current());
		assertTrue(service.isLaunchable());
	}

	@Test
	void reloadIsRefusedDuringAGame() throws IOException {
		service.loadInitial();
		write(ConfigFile.GAMEPLAY, "gameplay:\n  day_duration_seconds: 300\n");
		gameActive.set(true);
		ConfigService.ReloadOutcome outcome = service.reload();
		assertEquals(ConfigService.ReloadOutcome.Status.REFUSED_GAME_ACTIVE, outcome.status());
		assertEquals(360, service.current().gameplay().dayDurationSeconds());
	}

	@Test
	void validateDoesNotApply() throws IOException {
		service.loadInitial();
		write(ConfigFile.SERVER, "server: [");
		assertTrue(service.validateFiles().hasErrors());
		assertTrue(service.isLaunchable());
	}
}

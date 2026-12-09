package com.virus.core.diagnostics;

import static org.junit.jupiter.api.Assertions.*;

import com.virus.TestPlatforms;
import com.virus.bootstrap.PlatformInfo;
import com.virus.config.ConfigFileStore;
import com.virus.config.ConfigParser;
import com.virus.config.ConfigService;
import com.virus.config.HostingMode;
import com.virus.persistence.PersistenceProviders;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DiagnosticsServiceTest {
	@TempDir
	Path directory;

	private DiagnosticsService service(PlatformInfo platform) throws IOException {
		ConfigFileStore store = new ConfigFileStore(directory);
		store.installMissingDefaults();
		ConfigService config = new ConfigService(store, new ConfigParser(), () -> false);
		config.loadInitial();
		PersistenceProviders.Selection selection = PersistenceProviders.create(config.current().persistence(), directory);
		return new DiagnosticsService(platform, config, () -> selection);
	}

	@Test
	void reportsVersionsAndIsHealthyWithDefaults() throws IOException {
		DiagnosticReport report = service(TestPlatforms.withVoiceChat()).report(Optional.empty());
		assertTrue(report.healthy());
		assertTrue(report.entries().stream().anyMatch(entry -> entry.label().equals("Minecraft") && entry.value().equals("26.2")));
	}

	@Test
	void warnsWhenVoiceChatIsMissing() throws IOException {
		DiagnosticReport report = service(TestPlatforms.withoutVoiceChat()).report(Optional.empty());
		assertTrue(report.warnings().stream().anyMatch(line -> line.contains("Simple Voice Chat")));
	}

	@Test
	void surfacesConfigurationErrors() throws IOException {
		new ConfigFileStore(directory).installMissingDefaults();
		Files.writeString(directory.resolve("server.yml"), "server: [");
		DiagnosticReport report = service(TestPlatforms.withVoiceChat()).report(Optional.empty());
		assertFalse(report.healthy());
		assertTrue(report.errors().stream().anyMatch(line -> line.contains("server.yml")));
	}

	@Test
	void detectsHostingModeMismatch() {
		assertTrue(DiagnosticsService.checkHostingMode(HostingMode.INTEGRATED_SERVER, new ServerRuntime(true, 0)).isPresent());
		assertTrue(DiagnosticsService.checkHostingMode(HostingMode.REMOTE_DEDICATED_SERVER, new ServerRuntime(false, 1)).isPresent());
		assertTrue(DiagnosticsService.checkHostingMode(HostingMode.LOCAL_DEDICATED_SERVER, new ServerRuntime(true, 3)).isEmpty());
		assertTrue(DiagnosticsService.checkHostingMode(HostingMode.INTEGRATED_SERVER, new ServerRuntime(false, 1)).isEmpty());
	}

	@Test
	void runtimeFactsAreListedWhenAServerRuns() throws IOException {
		DiagnosticReport report = service(TestPlatforms.withVoiceChat())
				.report(Optional.of(new ServerRuntime(true, 5)));
		assertTrue(report.entries().stream().anyMatch(entry -> entry.label().equals("Joueurs connectés") && entry.value().equals("5")));
	}
}

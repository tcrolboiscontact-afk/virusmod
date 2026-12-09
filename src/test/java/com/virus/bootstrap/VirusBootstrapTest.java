package com.virus.bootstrap;

import static org.junit.jupiter.api.Assertions.*;

import com.virus.TestPlatforms;
import com.virus.config.VirusConfig;
import com.virus.core.VirusContext;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class VirusBootstrapTest {
	@TempDir
	Path directory;

	@Test
	void firstStartCreatesConfigurationAndWiresServices() {
		Path configDir = directory.resolve("config").resolve("virus");
		VirusContext context = VirusBootstrap.start(TestPlatforms.withVoiceChat(), configDir);
		assertTrue(Files.isRegularFile(configDir.resolve("server.yml")));
		assertEquals(VirusConfig.defaults(), context.config().current());
		assertTrue(context.config().isLaunchable());
		assertNotNull(context.diagnostics());
		context.close();
	}

	@Test
	void startsEvenWhenTheConfigurationDirectoryCannotBeCreated() throws Exception {
		Path blocker = directory.resolve("blocker");
		Files.writeString(blocker, "not a directory");
		VirusContext context = VirusBootstrap.start(TestPlatforms.withoutVoiceChat(), blocker.resolve("virus"));
		assertFalse(context.config().isLaunchable());
	}
}

package com.virus.persistence;

import static org.junit.jupiter.api.Assertions.*;

import com.virus.config.PersistenceProviderType;
import com.virus.config.VirusConfig;
import com.virus.persistence.repository.Repository;
import com.virus.persistence.repository.RepositoryKey;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PersistenceTest {
	@TempDir
	Path directory;

	private static final RepositoryKey<String, String> NAMES = new RepositoryKey<>("names", String.class, String.class);

	@Test
	void memoryProviderReturnsTheSameRepositoryForTheSameKey() {
		try (MemoryPersistenceProvider provider = new MemoryPersistenceProvider()) {
			Repository<String, String> first = provider.repository(NAMES);
			first.save("1", "one");
			assertSame(first, provider.repository(NAMES));
			assertFalse(provider.isDurable());
		}
	}

	@Test
	void memoryProviderRejectsTypeConflicts() {
		try (MemoryPersistenceProvider provider = new MemoryPersistenceProvider()) {
			provider.repository(NAMES);
			assertThrows(IllegalArgumentException.class,
					() -> provider.repository(new RepositoryKey<>("names", Integer.class, String.class)));
		}
	}

	@Test
	void closingTheMemoryProviderDropsData() {
		MemoryPersistenceProvider provider = new MemoryPersistenceProvider();
		Repository<String, String> repository = provider.repository(NAMES);
		repository.save("1", "one");
		provider.close();
		assertEquals(0, repository.count());
	}

	@Test
	void sqliteIsDurableAndCreatedInTheServerDirectory() {
		PersistenceProviders.Selection selection = PersistenceProviders.create(VirusConfig.defaults().persistence(), directory);
		try (PersistenceProvider provider = selection.provider()) {
			assertEquals(PersistenceProviderType.SQLITE, provider.type());
			assertTrue(provider.isDurable());
			assertFalse(selection.isFallback());
			assertNull(selection.notice());
			assertTrue(Files.isRegularFile(directory.resolve("virus").resolve("virus.db")));
		}
	}

	@Test
	void unusableSqliteFileFallsBackToMemoryWithANotice() throws Exception {
		Files.writeString(directory.resolve("blocker"), "not a directory");
		VirusConfig.PersistenceConfig config = new VirusConfig.PersistenceConfig(PersistenceProviderType.SQLITE,
				new VirusConfig.SqliteConfig("blocker/virus.db", 30), new VirusConfig.MemoryConfig(true));
		PersistenceProviders.Selection selection = PersistenceProviders.create(config, directory);
		assertEquals(PersistenceProviderType.MEMORY, selection.provider().type());
		assertTrue(selection.isFallback());
		assertNotNull(selection.notice());
	}

	@Test
	void memoryModeWarnsHostOnlyWhenConfigured() {
		VirusConfig.PersistenceConfig warn = new VirusConfig.PersistenceConfig(PersistenceProviderType.MEMORY,
				new VirusConfig.SqliteConfig("virus/virus.db", 30), new VirusConfig.MemoryConfig(true));
		VirusConfig.PersistenceConfig silent = new VirusConfig.PersistenceConfig(PersistenceProviderType.MEMORY,
				new VirusConfig.SqliteConfig("virus/virus.db", 30), new VirusConfig.MemoryConfig(false));
		assertNotNull(PersistenceProviders.create(warn, directory).notice());
		assertNull(PersistenceProviders.create(silent, directory).notice());
		assertFalse(PersistenceProviders.create(warn, directory).isFallback());
	}
}

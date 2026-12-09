package com.virus.persistence.sqlite;

import static org.junit.jupiter.api.Assertions.*;

import com.virus.persistence.game.GameStore;
import com.virus.persistence.game.SavedGame;
import com.virus.persistence.repository.Repository;
import com.virus.persistence.repository.RepositoryContractTest;
import com.virus.persistence.repository.RepositoryKey;
import java.nio.file.Path;
import java.sql.Statement;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SqliteTest {
	@TempDir
	Path directory;

	private static SavedGame game(UUID id, String phase, String state) {
		return new SavedGame(id, phase, 2, "minecraft:overworld", 1, state, 100, 200);
	}

	@Test
	void savedGameSurvivesAReopen() {
		Path file = directory.resolve("virus/virus.db");
		UUID id = UUID.randomUUID();
		try (SqlitePersistenceProvider provider = SqlitePersistenceProvider.open(file)) {
			assertTrue(provider.isDurable());
			assertTrue(provider.games().load().isEmpty());
			provider.games().save(game(id, "NIGHT", "{a: 1}"));
			provider.games().save(game(id, "DAY", "{a: 2}"));
		}
		try (SqlitePersistenceProvider provider = SqlitePersistenceProvider.open(file)) {
			SavedGame loaded = provider.games().load().orElseThrow();
			assertEquals(id, loaded.sessionId());
			assertEquals("DAY", loaded.phase());
			assertEquals("{a: 2}", loaded.state());
			assertEquals(100, loaded.createdAt());
			assertFalse(loaded.toString().contains("{a: 2}"), "the state must never be printed");
			provider.games().clear();
			assertTrue(provider.games().load().isEmpty());
		}
	}

	@Test
	void onlyOneGameIsKept() {
		try (SqlitePersistenceProvider provider = SqlitePersistenceProvider.open(directory.resolve("one.db"))) {
			provider.games().save(game(UUID.randomUUID(), "DAY", "{}"));
			UUID second = UUID.randomUUID();
			provider.games().save(game(second, "NIGHT", "{}"));
			assertEquals(second, provider.games().load().orElseThrow().sessionId());
		}
	}

	@Test
	void migrationsAreRecordedAndANewerSchemaIsRefused() throws Exception {
		Path file = directory.resolve("schema.db");
		try (SqliteDatabase database = SqliteDatabase.open(file)) {
			assertEquals(SqliteDatabase.SCHEMA_VERSION, database.schemaVersion());
			try (Statement statement = database.connection().createStatement()) {
				statement.executeUpdate("INSERT INTO schema_version (version, applied_at) VALUES (999, 0)");
			}
		}
		assertThrows(GameStore.GameStoreException.class, () -> SqliteDatabase.open(file));
	}

	@Test
	void repositoriesStoreTextOnly() {
		try (SqlitePersistenceProvider provider = SqlitePersistenceProvider.open(directory.resolve("kv.db"))) {
			assertThrows(IllegalArgumentException.class,
					() -> provider.repository(new RepositoryKey<>("numbers", Integer.class, String.class)));
			Repository<String, String> names = provider.repository(new RepositoryKey<>("names", String.class, String.class));
			Repository<String, String> others = provider.repository(new RepositoryKey<>("others", String.class, String.class));
			names.save("1", "one");
			assertEquals(0, others.count());
		}
	}

	@Nested
	class SqliteRepositoryContract extends RepositoryContractTest {
		@Override
		protected Repository<String, String> createRepository() {
			return SqlitePersistenceProvider.open(directory.resolve("contract-" + UUID.randomUUID() + ".db"))
					.repository(new RepositoryKey<>("contract", String.class, String.class));
		}
	}
}

package com.virus.persistence.sqlite;

import com.virus.core.VirusLog;
import com.virus.persistence.game.GameStore.GameStoreException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import org.slf4j.Logger;

/**
 * SQLite file of the mod: one connection, versioned migrations (DATABASE_SCHEMA §2). Server thread
 * only. A file written by a newer version of the mod is refused (incompatible save).
 */
public final class SqliteDatabase implements AutoCloseable {
	private static final Logger LOGGER = VirusLog.get("persistence");

	/** Migrations in order: index 0 brings the schema to version 1, and so on. */
	static final List<List<String>> MIGRATIONS = List.of(List.of(
			"CREATE TABLE game_session ("
					+ "session_id TEXT PRIMARY KEY, status TEXT NOT NULL, phase TEXT NOT NULL, day_number INTEGER NOT NULL, "
					+ "world_id TEXT, state_version INTEGER NOT NULL, state_snapshot TEXT NOT NULL, "
					+ "created_at INTEGER NOT NULL, updated_at INTEGER NOT NULL)",
			"CREATE TABLE key_value (repository TEXT NOT NULL, item_key TEXT NOT NULL, item_value TEXT NOT NULL, "
					+ "PRIMARY KEY (repository, item_key))"));

	public static final int SCHEMA_VERSION = MIGRATIONS.size();

	private final Connection connection;

	private SqliteDatabase(Connection connection) {
		this.connection = connection;
	}

	/** Opens (and creates or migrates) the database file. */
	public static SqliteDatabase open(Path file) {
		try {
			Path parent = file.toAbsolutePath().getParent();
			if (parent != null) {
				Files.createDirectories(parent);
			}
			Connection connection = DriverManager.getConnection("jdbc:sqlite:" + file.toAbsolutePath());
			SqliteDatabase database = new SqliteDatabase(connection);
			try {
				database.migrate();
			} catch (RuntimeException exception) {
				database.close();
				throw exception;
			}
			return database;
		} catch (SQLException | java.io.IOException exception) {
			throw new GameStoreException("Cannot open SQLite database " + file, exception);
		}
	}

	Connection connection() {
		return connection;
	}

	public int schemaVersion() {
		try (Statement statement = connection.createStatement();
				ResultSet result = statement.executeQuery("SELECT COALESCE(MAX(version), 0) FROM schema_version")) {
			return result.next() ? result.getInt(1) : 0;
		} catch (SQLException exception) {
			throw new GameStoreException("Cannot read schema version", exception);
		}
	}

	private void migrate() throws SQLException {
		try (Statement statement = connection.createStatement()) {
			statement.execute("PRAGMA journal_mode=WAL");
			statement.execute("PRAGMA synchronous=FULL");
			statement.execute("CREATE TABLE IF NOT EXISTS schema_version (version INTEGER PRIMARY KEY, applied_at INTEGER NOT NULL)");
		}
		int current = schemaVersion();
		if (current > SCHEMA_VERSION) {
			throw new GameStoreException("Database schema " + current + " is newer than supported " + SCHEMA_VERSION);
		}
		for (int version = current + 1; version <= SCHEMA_VERSION; version++) {
			int target = version;
			inTransaction(() -> {
				try (Statement statement = connection.createStatement()) {
					for (String sql : MIGRATIONS.get(target - 1)) {
						statement.execute(sql);
					}
				}
				try (PreparedStatement insert = connection.prepareStatement("INSERT INTO schema_version (version, applied_at) VALUES (?, ?)")) {
					insert.setInt(1, target);
					insert.setLong(2, System.currentTimeMillis());
					insert.executeUpdate();
				}
			});
			LOGGER.info("SQLite schema migrated to version {}", version);
		}
	}

	interface SqlWork {
		void run() throws SQLException;
	}

	/** Runs {@code work} in one transaction: all or nothing. */
	void inTransaction(SqlWork work) {
		try {
			boolean previous = connection.getAutoCommit();
			connection.setAutoCommit(false);
			try {
				work.run();
				connection.commit();
			} catch (SQLException | RuntimeException exception) {
				connection.rollback();
				throw exception;
			} finally {
				connection.setAutoCommit(previous);
			}
		} catch (SQLException exception) {
			throw new GameStoreException("SQLite transaction failed", exception);
		}
	}

	@Override
	public void close() {
		try {
			connection.close();
		} catch (SQLException exception) {
			LOGGER.warn("Cannot close SQLite database", exception);
		}
	}
}

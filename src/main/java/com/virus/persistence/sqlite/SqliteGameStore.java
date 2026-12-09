package com.virus.persistence.sqlite;

import com.virus.persistence.game.GameStore;
import com.virus.persistence.game.SavedGame;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Optional;
import java.util.UUID;

/** The saved game in the {@code game_session} table: at most one row, replaced in one transaction. */
public final class SqliteGameStore implements GameStore {
	private final SqliteDatabase database;

	public SqliteGameStore(SqliteDatabase database) {
		this.database = database;
	}

	@Override
	public Optional<SavedGame> load() {
		String sql = "SELECT session_id, phase, day_number, world_id, state_version, state_snapshot, created_at, updated_at "
				+ "FROM game_session WHERE status = 'RUNNING' ORDER BY updated_at DESC LIMIT 1";
		try (Statement statement = database.connection().createStatement(); ResultSet row = statement.executeQuery(sql)) {
			if (!row.next()) {
				return Optional.empty();
			}
			UUID id;
			try {
				id = UUID.fromString(row.getString(1));
			} catch (IllegalArgumentException exception) {
				throw new GameStoreException("Corrupt saved game id", exception);
			}
			return Optional.of(new SavedGame(id, row.getString(2), row.getInt(3), row.getString(4), row.getInt(5), row.getString(6),
					row.getLong(7), row.getLong(8)));
		} catch (SQLException exception) {
			throw new GameStoreException("Cannot read the saved game", exception);
		}
	}

	@Override
	public void save(SavedGame game) {
		database.inTransaction(() -> {
			try (PreparedStatement delete = database.connection().prepareStatement("DELETE FROM game_session WHERE session_id <> ?")) {
				delete.setString(1, game.sessionId().toString());
				delete.executeUpdate();
			}
			String sql = "INSERT INTO game_session (session_id, status, phase, day_number, world_id, state_version, state_snapshot, "
					+ "created_at, updated_at) VALUES (?, 'RUNNING', ?, ?, ?, ?, ?, ?, ?) ON CONFLICT(session_id) DO UPDATE SET "
					+ "status = excluded.status, phase = excluded.phase, day_number = excluded.day_number, world_id = excluded.world_id, "
					+ "state_version = excluded.state_version, state_snapshot = excluded.state_snapshot, updated_at = excluded.updated_at";
			try (PreparedStatement upsert = database.connection().prepareStatement(sql)) {
				upsert.setString(1, game.sessionId().toString());
				upsert.setString(2, game.phase());
				upsert.setInt(3, game.day());
				upsert.setString(4, game.worldId());
				upsert.setInt(5, game.version());
				upsert.setString(6, game.state());
				upsert.setLong(7, game.createdAt());
				upsert.setLong(8, game.updatedAt());
				upsert.executeUpdate();
			}
		});
	}

	@Override
	public void clear() {
		database.inTransaction(() -> {
			try (Statement statement = database.connection().createStatement()) {
				statement.executeUpdate("DELETE FROM game_session");
			}
		});
	}
}

package com.virus.persistence.sqlite;

import com.virus.persistence.game.GameStore.GameStoreException;
import com.virus.persistence.repository.Repository;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Text key/value repository in the {@code key_value} table; same contract as the memory repository. */
final class SqliteRepository implements Repository<String, String> {
	private final SqliteDatabase database;
	private final String name;

	SqliteRepository(SqliteDatabase database, String name) {
		this.database = database;
		this.name = name;
	}

	@Override
	public Optional<String> find(String id) {
		Objects.requireNonNull(id, "id");
		return query("SELECT item_value FROM key_value WHERE repository = ? AND item_key = ?", id).stream().findFirst();
	}

	@Override
	public Collection<String> findAll() {
		return query("SELECT item_value FROM key_value WHERE repository = ? ORDER BY item_key", null);
	}

	@Override
	public void save(String id, String value) {
		Objects.requireNonNull(id, "id");
		Objects.requireNonNull(value, "value");
		update("INSERT INTO key_value (repository, item_key, item_value) VALUES (?, ?, ?) "
				+ "ON CONFLICT(repository, item_key) DO UPDATE SET item_value = excluded.item_value", id, value);
	}

	@Override
	public boolean delete(String id) {
		Objects.requireNonNull(id, "id");
		return update("DELETE FROM key_value WHERE repository = ? AND item_key = ?", id, null) > 0;
	}

	@Override
	public void clear() {
		update("DELETE FROM key_value WHERE repository = ?", null, null);
	}

	@Override
	public int count() {
		return findAll().size();
	}

	private List<String> query(String sql, String key) {
		try (PreparedStatement statement = database.connection().prepareStatement(sql)) {
			statement.setString(1, name);
			if (key != null) {
				statement.setString(2, key);
			}
			List<String> values = new ArrayList<>();
			try (ResultSet result = statement.executeQuery()) {
				while (result.next()) {
					values.add(result.getString(1));
				}
			}
			return values;
		} catch (SQLException exception) {
			throw new GameStoreException("SQLite read failed", exception);
		}
	}

	private int update(String sql, String key, String value) {
		try (PreparedStatement statement = database.connection().prepareStatement(sql)) {
			statement.setString(1, name);
			if (key != null) {
				statement.setString(2, key);
			}
			if (value != null) {
				statement.setString(3, value);
			}
			return statement.executeUpdate();
		} catch (SQLException exception) {
			throw new GameStoreException("SQLite write failed", exception);
		}
	}
}

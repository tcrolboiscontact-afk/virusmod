package com.virus.persistence.sqlite;

import com.virus.config.PersistenceProviderType;
import com.virus.persistence.PersistenceProvider;
import com.virus.persistence.game.GameStore;
import com.virus.persistence.repository.Repository;
import com.virus.persistence.repository.RepositoryKey;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Durable provider (ADR-002): data survives a stop or a crash of the server. */
public final class SqlitePersistenceProvider implements PersistenceProvider {
	private final SqliteDatabase database;
	private final SqliteGameStore games;
	private final Map<String, SqliteRepository> repositories = new ConcurrentHashMap<>();

	private SqlitePersistenceProvider(SqliteDatabase database) {
		this.database = database;
		this.games = new SqliteGameStore(database);
	}

	/** @throws GameStore.GameStoreException when the file cannot be opened or is from a newer version */
	public static SqlitePersistenceProvider open(Path file) {
		return new SqlitePersistenceProvider(SqliteDatabase.open(file));
	}

	@Override
	public PersistenceProviderType type() {
		return PersistenceProviderType.SQLITE;
	}

	@Override
	public boolean isDurable() {
		return true;
	}

	@Override
	public GameStore games() {
		return games;
	}

	/** Only text keys and values are stored in SQLite. */
	@Override
	@SuppressWarnings("unchecked")
	public <K, V> Repository<K, V> repository(RepositoryKey<K, V> key) {
		if (key.idType() != String.class || key.valueType() != String.class) {
			throw new IllegalArgumentException("SQLite repositories store text keys and values only: " + key.name());
		}
		return (Repository<K, V>) repositories.computeIfAbsent(key.name(), name -> new SqliteRepository(database, name));
	}

	@Override
	public void close() {
		database.close();
	}
}

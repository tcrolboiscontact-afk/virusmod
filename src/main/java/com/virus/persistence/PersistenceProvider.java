package com.virus.persistence;

import com.virus.config.PersistenceProviderType;
import com.virus.persistence.game.GameStore;
import com.virus.persistence.repository.Repository;
import com.virus.persistence.repository.RepositoryKey;

/**
 * Persistence abstraction (ADR-002). The game engine only knows this interface, never the
 * concrete provider.
 */
public interface PersistenceProvider extends AutoCloseable {
	PersistenceProviderType type();

	/** True when data survives a server stop or crash. */
	boolean isDurable();

	<K, V> Repository<K, V> repository(RepositoryKey<K, V> key);

	/** The saved running game (phase 8). */
	GameStore games();

	@Override
	void close();
}

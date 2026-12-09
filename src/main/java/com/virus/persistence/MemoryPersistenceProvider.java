package com.virus.persistence;

import com.virus.config.PersistenceProviderType;
import com.virus.persistence.repository.MemoryRepository;
import com.virus.persistence.repository.Repository;
import com.virus.persistence.repository.RepositoryKey;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Provider without database: data is kept while the process runs and lost after a stop or crash. */
public final class MemoryPersistenceProvider implements PersistenceProvider {
	private final Map<String, Registered> repositories = new ConcurrentHashMap<>();

	private record Registered(RepositoryKey<?, ?> key, Repository<?, ?> repository) {
	}

	@Override
	public PersistenceProviderType type() {
		return PersistenceProviderType.MEMORY;
	}

	@Override
	public boolean isDurable() {
		return false;
	}

	@Override
	@SuppressWarnings("unchecked")
	public <K, V> Repository<K, V> repository(RepositoryKey<K, V> key) {
		Registered registered = repositories.computeIfAbsent(key.name(),
				name -> new Registered(key, new MemoryRepository<K, V>()));
		if (!registered.key().equals(key)) {
			throw new IllegalArgumentException("Repository '" + key.name() + "' already exists with other types");
		}
		return (Repository<K, V>) registered.repository();
	}

	@Override
	public void close() {
		repositories.values().forEach(registered -> registered.repository().clear());
		repositories.clear();
	}
}

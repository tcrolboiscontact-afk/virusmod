package com.virus.persistence.repository;

import java.util.Collection;
import java.util.Optional;

/**
 * Data access contract shared by every persistence provider (ADR-002: identical contracts).
 * Implementations must behave the same, which {@code RepositoryContractTest} checks.
 *
 * @param <K> identifier type
 * @param <V> stored model type (immutable)
 */
public interface Repository<K, V> {
	Optional<V> find(K id);

	Collection<V> findAll();

	/** Inserts or replaces the value stored under {@code id}. */
	void save(K id, V value);

	/** @return true when a value was removed */
	boolean delete(K id);

	void clear();

	int count();
}

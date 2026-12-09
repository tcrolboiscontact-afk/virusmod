package com.virus.persistence.repository;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** In-memory repository: data survives disconnections while the process runs, lost on stop or crash. */
public final class MemoryRepository<K, V> implements Repository<K, V> {
	private final Map<K, V> values = new ConcurrentHashMap<>();

	@Override
	public Optional<V> find(K id) {
		return Optional.ofNullable(values.get(Objects.requireNonNull(id, "id")));
	}

	@Override
	public Collection<V> findAll() {
		return List.copyOf(values.values());
	}

	@Override
	public void save(K id, V value) {
		values.put(Objects.requireNonNull(id, "id"), Objects.requireNonNull(value, "value"));
	}

	@Override
	public boolean delete(K id) {
		return values.remove(Objects.requireNonNull(id, "id")) != null;
	}

	@Override
	public void clear() {
		values.clear();
	}

	@Override
	public int count() {
		return values.size();
	}
}

package com.virus.persistence.repository;

import java.util.Objects;

/** Typed name of a repository, so callers get a correctly typed {@link Repository} back. */
public record RepositoryKey<K, V>(String name, Class<K> idType, Class<V> valueType) {
	public RepositoryKey {
		Objects.requireNonNull(name, "name");
		Objects.requireNonNull(idType, "idType");
		Objects.requireNonNull(valueType, "valueType");
		if (name.isBlank()) {
			throw new IllegalArgumentException("Repository name must not be blank");
		}
	}
}

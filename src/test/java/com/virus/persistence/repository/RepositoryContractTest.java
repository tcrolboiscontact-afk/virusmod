package com.virus.persistence.repository;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Behaviour every {@link Repository} implementation must share (ADR-002). Extend it for each
 * provider, e.g. the future SQLite repositories.
 */
public abstract class RepositoryContractTest {
	private Repository<String, String> repository;

	protected abstract Repository<String, String> createRepository();

	@BeforeEach
	void setUp() {
		repository = createRepository();
	}

	@Test
	void startsEmpty() {
		assertEquals(0, repository.count());
		assertTrue(repository.findAll().isEmpty());
		assertTrue(repository.find("a").isEmpty());
	}

	@Test
	void saveThenFind() {
		repository.save("a", "alpha");
		assertEquals("alpha", repository.find("a").orElseThrow());
		assertEquals(1, repository.count());
	}

	@Test
	void saveReplacesExistingValue() {
		repository.save("a", "alpha");
		repository.save("a", "beta");
		assertEquals("beta", repository.find("a").orElseThrow());
		assertEquals(1, repository.count());
	}

	@Test
	void deleteReportsWhetherSomethingWasRemoved() {
		repository.save("a", "alpha");
		assertTrue(repository.delete("a"));
		assertFalse(repository.delete("a"));
		assertTrue(repository.find("a").isEmpty());
	}

	@Test
	void findAllReturnsASnapshot() {
		repository.save("a", "alpha");
		repository.save("b", "beta");
		List<String> all = List.copyOf(repository.findAll());
		repository.clear();
		assertEquals(2, all.size());
		assertEquals(0, repository.count());
	}

	@Test
	void rejectsNulls() {
		assertThrows(NullPointerException.class, () -> repository.save(null, "x"));
		assertThrows(NullPointerException.class, () -> repository.save("x", null));
		assertThrows(NullPointerException.class, () -> repository.find(null));
	}
}

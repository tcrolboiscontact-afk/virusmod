package com.virus.persistence.repository;

class MemoryRepositoryTest extends RepositoryContractTest {
	@Override
	protected Repository<String, String> createRepository() {
		return new MemoryRepository<>();
	}
}

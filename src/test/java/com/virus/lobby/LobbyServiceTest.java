package com.virus.lobby;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class LobbyServiceTest {
	private final LobbyService lobby = new LobbyService();

	@Test
	void playersJoinInArrivalOrderAndLeaveWhileOpen() {
		UUID a = UUID.randomUUID();
		UUID b = UUID.randomUUID();
		assertEquals(LobbyService.JoinOutcome.JOINED, lobby.onPlayerConnected(a, "Alice"));
		lobby.onPlayerConnected(b, "Bob");
		lobby.onPlayerConnected(a, "Alice");
		assertEquals(List.of("Alice", "Bob"), lobby.members().stream().map(LobbyMember::name).toList());
		lobby.onPlayerDisconnected(a);
		assertEquals(List.of("Bob"), lobby.members().stream().map(LobbyMember::name).toList());
	}

	@Test
	void readyIsInformativeAndResetsWhenThePlayerComesBack() {
		UUID a = UUID.randomUUID();
		lobby.onPlayerConnected(a, "Alice");
		assertTrue(lobby.setReady(a, true));
		assertEquals(1, lobby.readyCount());
		lobby.onPlayerDisconnected(a);
		lobby.onPlayerConnected(a, "Alice");
		assertFalse(lobby.member(a).orElseThrow().ready());
		assertFalse(lobby.setReady(UUID.randomUUID(), true));
	}

	@Test
	void lockedLobbyKeepsPlayersAndRefusesNewcomers() {
		UUID a = UUID.randomUUID();
		lobby.onPlayerConnected(a, "Alice");
		LobbyMember alice = lobby.member(a).orElseThrow();
		lobby.lock(new LaunchPlan(List.of(alice), List.of(), Map.of(a, "bedroom_0")));

		lobby.onPlayerDisconnected(a);
		assertEquals(1, lobby.members().size(), "no redistribution after the lock");
		assertEquals(LobbyService.JoinOutcome.ALREADY_IN_GAME, lobby.onPlayerConnected(a, "Alice"));
		assertEquals(LobbyService.JoinOutcome.LATE_ARRIVAL, lobby.onPlayerConnected(UUID.randomUUID(), "Zoe"));
		assertEquals(List.of("Zoe"), List.copyOf(lobby.lateArrivals()));
		assertFalse(lobby.setReady(a, true));
	}

	@Test
	void recoveryLocksTheLobbyWithTheSavedPlayers() {
		UUID newcomer = UUID.randomUUID();
		lobby.onPlayerConnected(newcomer, "Zoe");
		UUID a = UUID.randomUUID();
		lobby.lockForRecovery(new LaunchPlan(List.of(new LobbyMember(a, "Alice", false, 1)), List.of(), Map.of(a, "bedroom_0")));
		assertTrue(lobby.isLocked());
		assertEquals(List.of("Alice"), lobby.members().stream().map(LobbyMember::name).toList());
		assertEquals(LobbyService.JoinOutcome.ALREADY_IN_GAME, lobby.onPlayerConnected(a, "Alice"));
		assertEquals(LobbyService.JoinOutcome.LATE_ARRIVAL, lobby.onPlayerConnected(newcomer, "Zoe"));
	}

	@Test
	void reopenStartsAFreshLobby() {
		UUID a = UUID.randomUUID();
		lobby.onPlayerConnected(a, "Alice");
		lobby.setReady(a, true);
		lobby.lock(new LaunchPlan(lobby.members(), List.of(), Map.of(a, "bedroom_0")));
		UUID z = UUID.randomUUID();
		lobby.onPlayerConnected(z, "Zoe");
		lobby.reopen(List.of(new LobbyMember(a, "Alice", true, 0), new LobbyMember(z, "Zoe", false, 0)));
		assertFalse(lobby.isLocked());
		assertTrue(lobby.plan().isEmpty());
		assertEquals(2, lobby.members().size());
		assertEquals(0, lobby.readyCount());
		assertTrue(lobby.lateArrivals().isEmpty());
	}
}

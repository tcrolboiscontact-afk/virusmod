package com.virus.lobby;

import com.virus.core.VirusLog;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;

/**
 * Lobby membership and READY flags (LOBBY_SPECIFICATION, GAME_FLOW §1). Open to every player
 * connected to the server; locked once a game is launched. Not thread-safe: call from the server
 * thread only.
 */
public final class LobbyService {
	private static final Logger LOGGER = VirusLog.get("lobby");

	private final Map<UUID, LobbyMember> members = new LinkedHashMap<>();
	private final Map<UUID, String> lateArrivals = new LinkedHashMap<>();
	private LobbyState state = LobbyState.OPEN;
	private LaunchPlan plan;
	private long nextJoinOrder;

	public LobbyState state() {
		return state;
	}

	public boolean isLocked() {
		return state == LobbyState.LOCKED;
	}

	/** Players in the lobby, in arrival order. */
	public List<LobbyMember> members() {
		return members.values().stream().sorted(Comparator.comparingLong(LobbyMember::joinOrder)).toList();
	}

	public Optional<LobbyMember> member(UUID id) {
		return Optional.ofNullable(members.get(id));
	}

	public Optional<LaunchPlan> plan() {
		return Optional.ofNullable(plan);
	}

	/** Players who connected after the lock and are not part of the game. */
	public Collection<String> lateArrivals() {
		return List.copyOf(lateArrivals.values());
	}

	/**
	 * Called when a player connects.
	 *
	 * @return the outcome, so the adapter can inform the player
	 */
	public JoinOutcome onPlayerConnected(UUID id, String name) {
		if (state == LobbyState.LOCKED) {
			if (plan != null && (isParticipant(id) || isSpectator(id))) {
				return JoinOutcome.ALREADY_IN_GAME;
			}
			lateArrivals.put(id, name);
			return JoinOutcome.LATE_ARRIVAL;
		}
		if (members.containsKey(id)) {
			return JoinOutcome.JOINED;
		}
		members.put(id, new LobbyMember(id, name, false, nextJoinOrder++));
		LOGGER.info("{} joined the lobby ({} player(s))", name, members.size());
		return JoinOutcome.JOINED;
	}

	/** While open, a player who leaves the server leaves the lobby. After the lock, nothing is redistributed. */
	public void onPlayerDisconnected(UUID id) {
		lateArrivals.remove(id);
		if (state == LobbyState.OPEN) {
			LobbyMember removed = members.remove(id);
			if (removed != null) {
				LOGGER.info("{} left the lobby ({} player(s))", removed.name(), members.size());
			}
		}
	}

	public boolean setReady(UUID id, boolean ready) {
		if (state != LobbyState.OPEN) {
			return false;
		}
		LobbyMember member = members.get(id);
		if (member == null) {
			return false;
		}
		members.put(id, member.withReady(ready));
		return true;
	}

	public long readyCount() {
		return members.values().stream().filter(LobbyMember::ready).count();
	}

	/** Locks the lobby with the given plan. Callers validate first. */
	void lock(LaunchPlan launchPlan) {
		state = LobbyState.LOCKED;
		plan = launchPlan;
		LOGGER.info("Lobby locked: {} participant(s), {} spectator(s)", launchPlan.participants().size(), launchPlan.spectators().size());
	}

	/** A saved game was resumed after a restart (phase 8): the lobby is locked with the saved players. */
	public void lockForRecovery(LaunchPlan launchPlan) {
		members.clear();
		lateArrivals.clear();
		launchPlan.participants().forEach(member -> members.put(member.id(), member));
		lock(launchPlan);
	}

	/** Returns to an open lobby with every currently connected player, READY cleared. */
	public void reopen(Collection<LobbyMember> connectedPlayers) {
		state = LobbyState.OPEN;
		plan = null;
		members.clear();
		lateArrivals.clear();
		for (LobbyMember player : connectedPlayers) {
			members.put(player.id(), new LobbyMember(player.id(), player.name(), false, nextJoinOrder++));
		}
		LOGGER.info("Lobby reopened ({} player(s))", members.size());
	}

	private boolean isParticipant(UUID id) {
		return plan.participants().stream().anyMatch(member -> member.id().equals(id));
	}

	private boolean isSpectator(UUID id) {
		return plan.spectators().stream().anyMatch(member -> member.id().equals(id));
	}

	public enum JoinOutcome {
		JOINED,
		ALREADY_IN_GAME,
		LATE_ARRIVAL
	}
}

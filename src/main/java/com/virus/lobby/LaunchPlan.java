package com.virus.lobby;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Result of a successful launch: who plays, who watches and which bedroom each player received.
 * Role and number assignment come with the session in roadmap phase 3.
 */
public record LaunchPlan(List<LobbyMember> participants, List<LobbyMember> spectators, Map<UUID, String> bedrooms) {
	public LaunchPlan {
		participants = List.copyOf(participants);
		spectators = List.copyOf(spectators);
		bedrooms = Map.copyOf(bedrooms);
	}
}

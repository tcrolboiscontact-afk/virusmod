package com.virus.lobby;

import com.virus.map.MapDefinition;
import com.virus.map.RoomDefinition;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * Automatic bedroom assignment at launch (MAP_SPECIFICATION §6): one bedroom per player, chosen
 * at random among the configured bedrooms. The assignment is kept for the whole game.
 */
public final class BedroomAssignmentService {
	private final Random random;

	public BedroomAssignmentService(Random random) {
		this.random = random;
	}

	/**
	 * @throws IllegalStateException when there are fewer bedrooms than players (launch validation prevents it)
	 */
	public Map<UUID, String> assign(List<LobbyMember> players, MapDefinition map) {
		List<String> bedrooms = new ArrayList<>(map.bedrooms().stream().map(RoomDefinition::id).toList());
		if (bedrooms.size() < players.size()) {
			throw new IllegalStateException("Not enough bedrooms: " + bedrooms.size() + " for " + players.size() + " players");
		}
		Collections.shuffle(bedrooms, random);
		Map<UUID, String> assignment = new LinkedHashMap<>();
		for (int i = 0; i < players.size(); i++) {
			assignment.put(players.get(i).id(), bedrooms.get(i));
		}
		return assignment;
	}
}

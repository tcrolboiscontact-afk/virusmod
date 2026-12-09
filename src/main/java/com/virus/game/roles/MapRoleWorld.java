package com.virus.game.roles;

import com.virus.map.MapDefinition;
import com.virus.map.MapPosition;
import com.virus.map.MarkerDefinition;
import com.virus.map.MarkerType;
import com.virus.map.TerminalType;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/** {@link RoleWorld} built on the current map's markers and rooms and on a {@link PlayerLocator}. */
public final class MapRoleWorld implements RoleWorld {
	private final Supplier<MapDefinition> map;
	private volatile PlayerLocator locator = PlayerLocator.NONE;

	public MapRoleWorld(Supplier<MapDefinition> map) {
		this.map = map;
	}

	/** Set by the platform once the server runs; {@link PlayerLocator#NONE} when it stops. */
	public void setLocator(PlayerLocator newLocator) {
		this.locator = Objects.requireNonNull(newLocator);
	}

	@Override
	public boolean nearTerminal(UUID playerId, TerminalType type) {
		Optional<Point> position = locator.locate(playerId);
		if (position.isEmpty()) {
			return false;
		}
		return map.get().markers().stream()
				.filter(marker -> marker.type() == MarkerType.TERMINAL && marker.terminalType() == type)
				.anyMatch(marker -> position.get().distanceTo(pointOf(marker)) <= RoleSettings.TERMINAL_RANGE);
	}

	@Override
	public boolean nearPlayer(UUID playerId, UUID otherId) {
		Optional<Point> a = locator.locate(playerId);
		Optional<Point> b = locator.locate(otherId);
		return a.isPresent() && b.isPresent() && a.get().distanceTo(b.get()) <= RoleSettings.PLAYER_RANGE;
	}

	@Override
	public boolean inCloningCell(UUID playerId) {
		Optional<Point> position = locator.locate(playerId);
		if (position.isEmpty()) {
			return false;
		}
		MapDefinition current = map.get();
		MapPosition block = new MapPosition((int) Math.floor(position.get().x()), (int) Math.floor(position.get().y()),
				(int) Math.floor(position.get().z()));
		return current.markers().stream()
				.filter(marker -> marker.type() == MarkerType.TERMINAL && marker.terminalType() == TerminalType.CLONING_CELL)
				.map(MarkerDefinition::roomId)
				.filter(Objects::nonNull)
				.flatMap(roomId -> current.room(roomId).stream())
				.anyMatch(room -> room.bounds().contains(block));
	}

	private static Point pointOf(MarkerDefinition marker) {
		return new Point(marker.location().x(), marker.location().y(), marker.location().z());
	}
}

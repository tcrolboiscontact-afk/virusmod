package com.virus.map;

/** Precise location with orientation, used for spawns, teleport destinations and markers. */
public record MapLocation(double x, double y, double z, float yaw, float pitch) {
	public MapPosition blockPosition() {
		return new MapPosition((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z));
	}
}

package com.virus.game.roles;

/** A position in the game world, in blocks. */
public record Point(double x, double y, double z) {
	public double distanceTo(Point other) {
		double dx = x - other.x;
		double dy = y - other.y;
		double dz = z - other.z;
		return Math.sqrt(dx * dx + dy * dy + dz * dz);
	}
}

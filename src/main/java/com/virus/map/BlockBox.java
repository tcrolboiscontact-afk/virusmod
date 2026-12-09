package com.virus.map;

/** Axis-aligned block volume, both corners inclusive. Always normalized (min ≤ max). */
public record BlockBox(MapPosition min, MapPosition max) {
	public BlockBox {
		MapPosition low = new MapPosition(Math.min(min.x(), max.x()), Math.min(min.y(), max.y()), Math.min(min.z(), max.z()));
		MapPosition high = new MapPosition(Math.max(min.x(), max.x()), Math.max(min.y(), max.y()), Math.max(min.z(), max.z()));
		min = low;
		max = high;
	}

	public static BlockBox of(MapPosition a, MapPosition b) {
		return new BlockBox(a, b);
	}

	public boolean contains(MapPosition position) {
		return position.x() >= min.x() && position.x() <= max.x()
				&& position.y() >= min.y() && position.y() <= max.y()
				&& position.z() >= min.z() && position.z() <= max.z();
	}

	public boolean contains(BlockBox other) {
		return contains(other.min) && contains(other.max);
	}

	public boolean intersects(BlockBox other) {
		return min.x() <= other.max.x() && max.x() >= other.min.x()
				&& min.y() <= other.max.y() && max.y() >= other.min.y()
				&& min.z() <= other.max.z() && max.z() >= other.min.z();
	}

	public long volume() {
		return (long) (max.x() - min.x() + 1) * (max.y() - min.y() + 1) * (max.z() - min.z() + 1);
	}
}

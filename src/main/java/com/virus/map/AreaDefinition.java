package com.virus.map;

/** {@code AREA} level of the {@code MAP > AREA > ROOM} hierarchy. */
public record AreaDefinition(String id, String name, BlockBox bounds) {
}

package com.virus.map;

/** Files of {@code config/virus/maps/<id>/} (MAP_SPECIFICATION §7) and their root key. */
public enum MapFile {
	MAP("map.yml", "map"),
	AREAS("areas.yml", "areas"),
	ROOMS("rooms.yml", "rooms"),
	MARKERS("markers.yml", "markers"),
	DOORS("doors.yml", "doors"),
	TELEPORTS("teleports.yml", "teleports");

	private final String fileName;
	private final String rootKey;

	MapFile(String fileName, String rootKey) {
		this.fileName = fileName;
		this.rootKey = rootKey;
	}

	public String fileName() {
		return fileName;
	}

	public String rootKey() {
		return rootKey;
	}
}

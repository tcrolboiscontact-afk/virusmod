package com.virus.config;

/** Mandatory configuration files of {@code config/virus/} and their root key. */
public enum ConfigFile {
	SERVER("server.yml", "server"),
	GAMEPLAY("gameplay.yml", "gameplay"),
	LOBBY("lobby.yml", "lobby"),
	COMMUNICATION("communication.yml", "communication"),
	PERSISTENCE("persistence.yml", "persistence"),
	WORLD("world.yml", "world"),
	SKINS("skins.yml", "skins");

	private final String fileName;
	private final String rootKey;

	ConfigFile(String fileName, String rootKey) {
		this.fileName = fileName;
		this.rootKey = rootKey;
	}

	public String fileName() {
		return fileName;
	}

	public String rootKey() {
		return rootKey;
	}

	/** Classpath location of the bundled default file. */
	public String defaultResource() {
		return "/virus/defaults/" + fileName;
	}
}

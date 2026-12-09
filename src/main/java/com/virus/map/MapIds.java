package com.virus.map;

import java.util.regex.Pattern;

/** Identifier and coordinate rules shared by map files and commands. */
public final class MapIds {
	public static final String RULE = "1 à 32 caractères parmi a-z, 0-9 et _";
	/** Minecraft world border limit. */
	public static final int MAX_HORIZONTAL_COORDINATE = 30_000_000;

	private static final Pattern PATTERN = Pattern.compile("[a-z0-9_]{1,32}");

	private MapIds() {
	}

	public static boolean isValid(String id) {
		return id != null && PATTERN.matcher(id).matches();
	}
}

package com.virus.game.state;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Helpers for the saved state of a game (DATABASE_SCHEMA §5): plain maps, lists, strings, numbers
 * and booleans, independent from any storage. Readers fail with {@link IllegalArgumentException}
 * on a missing or malformed value, so a corrupt save is detected instead of half-restored.
 */
public final class State {
	private State() {
	}

	public static Map<String, Object> map() {
		return new LinkedHashMap<>();
	}

	// ----------------------------------------------------------------- writing

	public static String id(UUID id) {
		return id == null ? null : id.toString();
	}

	public static List<String> ids(Collection<UUID> ids) {
		return ids.stream().map(UUID::toString).sorted().toList();
	}

	public static <V> Map<String, Object> byId(Map<UUID, V> values) {
		Map<String, Object> result = new java.util.TreeMap<>();
		values.forEach((key, value) -> result.put(key.toString(), value));
		return result;
	}

	// ----------------------------------------------------------------- reading

	public static Object require(Map<String, Object> state, String key) {
		Object value = state.get(key);
		if (value == null) {
			throw new IllegalArgumentException("Missing value: " + key);
		}
		return value;
	}

	@SuppressWarnings("unchecked")
	public static Map<String, Object> section(Map<String, Object> state, String key) {
		Object value = require(state, key);
		if (!(value instanceof Map<?, ?>)) {
			throw new IllegalArgumentException("Not a section: " + key);
		}
		return (Map<String, Object>) value;
	}

	@SuppressWarnings("unchecked")
	public static Map<String, Object> asSection(Object value) {
		if (!(value instanceof Map<?, ?>)) {
			throw new IllegalArgumentException("Not a section: " + value);
		}
		return (Map<String, Object>) value;
	}

	public static List<Object> list(Map<String, Object> state, String key) {
		Object value = require(state, key);
		if (!(value instanceof List<?> list)) {
			throw new IllegalArgumentException("Not a list: " + key);
		}
		return new ArrayList<>(list);
	}

	public static List<Map<String, Object>> sections(Map<String, Object> state, String key) {
		return list(state, key).stream().map(State::asSection).toList();
	}

	public static List<String> strings(Map<String, Object> state, String key) {
		return list(state, key).stream().map(String::valueOf).toList();
	}

	public static List<UUID> uuids(Map<String, Object> state, String key) {
		return list(state, key).stream().map(value -> uuid(String.valueOf(value))).toList();
	}

	public static String string(Map<String, Object> state, String key) {
		return String.valueOf(require(state, key));
	}

	public static String optionalString(Map<String, Object> state, String key) {
		Object value = state.get(key);
		return value == null ? null : String.valueOf(value);
	}

	public static UUID uuid(Map<String, Object> state, String key) {
		return uuid(string(state, key));
	}

	public static UUID optionalUuid(Map<String, Object> state, String key) {
		String value = optionalString(state, key);
		return value == null ? null : uuid(value);
	}

	public static UUID uuid(String value) {
		try {
			return UUID.fromString(Objects.requireNonNull(value));
		} catch (RuntimeException exception) {
			throw new IllegalArgumentException("Invalid id: " + value, exception);
		}
	}

	public static int integer(Map<String, Object> state, String key) {
		return Math.toIntExact(number(require(state, key), key));
	}

	public static long longValue(Map<String, Object> state, String key) {
		return number(require(state, key), key);
	}

	public static int integer(Object value) {
		return Math.toIntExact(number(value, String.valueOf(value)));
	}

	private static long number(Object value, String key) {
		if (value instanceof Number number) {
			return number.longValue();
		}
		throw new IllegalArgumentException("Not a number: " + key);
	}

	public static boolean bool(Map<String, Object> state, String key) {
		Object value = require(state, key);
		if (value instanceof Boolean bool) {
			return bool;
		}
		throw new IllegalArgumentException("Not a boolean: " + key);
	}

	public static <E extends Enum<E>> E enumValue(Map<String, Object> state, String key, Class<E> type) {
		try {
			return Enum.valueOf(type, string(state, key));
		} catch (IllegalArgumentException exception) {
			throw new IllegalArgumentException("Invalid " + type.getSimpleName() + ": " + state.get(key), exception);
		}
	}
}

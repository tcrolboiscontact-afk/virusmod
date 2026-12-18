package com.virus.config;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Typed, path-aware view over a parsed YAML mapping. Reading never throws: type errors are
 * recorded as {@link ValidationIssue}s and the supplied fallback is returned. Keys that are never
 * read are reported as unknown (probable typos).
 */
final class ConfigNode {
	private final String file;
	private final String path;
	private final Map<String, Object> values;
	private final List<ValidationIssue> issues;
	private final Set<String> readKeys = new LinkedHashSet<>();
	private final List<ConfigNode> children = new ArrayList<>();

	private ConfigNode(String file, String path, Map<String, Object> values, List<ValidationIssue> issues) {
		this.file = file;
		this.path = path;
		this.values = values;
		this.issues = issues;
	}

	static ConfigNode root(String file, String path, Map<String, Object> values, List<ValidationIssue> issues) {
		return new ConfigNode(file, path, values, issues);
	}

	/** Converts a raw YAML value to a string-keyed map, or returns null when it is not a mapping. */
	static Map<String, Object> asMap(Object raw) {
		if (!(raw instanceof Map<?, ?> map)) {
			return null;
		}
		Map<String, Object> result = new LinkedHashMap<>();
		map.forEach((key, value) -> result.put(String.valueOf(key), value));
		return result;
	}

	private String childPath(String key) {
		return path.isEmpty() ? key : path + "." + key;
	}

	private Object read(String key) {
		readKeys.add(key);
		Object value = values.get(key);
		if (value == null) {
			issues.add(ValidationIssue.warning(file, childPath(key),
					"clé absente, valeur par défaut utilisée"));
		}
		return value;
	}

	int intValue(String key, int fallback) {
		Object value = read(key);
		if (value == null) {
			return fallback;
		}
		if (value instanceof Integer || value instanceof Long || value instanceof Short || value instanceof Byte) {
			long number = ((Number) value).longValue();
			if (number < Integer.MIN_VALUE || number > Integer.MAX_VALUE) {
				issues.add(ValidationIssue.error(file, childPath(key), "nombre hors limites : " + value));
				return fallback;
			}
			return (int) number;
		}
		issues.add(ValidationIssue.error(file, childPath(key), "nombre entier attendu, reçu : " + value));
		return fallback;
	}

	boolean booleanValue(String key, boolean fallback) {
		Object value = read(key);
		if (value == null) {
			return fallback;
		}
		if (value instanceof Boolean bool) {
			return bool;
		}
		issues.add(ValidationIssue.error(file, childPath(key), "true ou false attendu, reçu : " + value));
		return fallback;
	}

	String stringValue(String key, String fallback) {
		Object value = read(key);
		if (value == null) {
			return fallback;
		}
		if (value instanceof String text) {
			return text;
		}
		issues.add(ValidationIssue.error(file, childPath(key), "texte attendu, reçu : " + value));
		return fallback;
	}

	<E extends Enum<E>> E enumValue(String key, Class<E> type, E fallback) {
		Object value = read(key);
		if (value == null) {
			return fallback;
		}
		if (value instanceof String text) {
			for (E constant : type.getEnumConstants()) {
				if (constant.name().equals(text)) {
					return constant;
				}
			}
		}
		StringBuilder allowed = new StringBuilder();
		for (E constant : type.getEnumConstants()) {
			if (!allowed.isEmpty()) {
				allowed.append(", ");
			}
			allowed.append(constant.name());
		}
		issues.add(ValidationIssue.error(file, childPath(key),
				"valeur inconnue « " + value + " », valeurs possibles : " + allowed));
		return fallback;
	}

	/** Returns the child mapping, or an empty node (all keys missing) when absent or invalid. */
	ConfigNode child(String key) {
		Object value = values.get(key);
		readKeys.add(key);
		Map<String, Object> map = asMap(value);
		if (map == null) {
			if (value == null) {
				issues.add(ValidationIssue.warning(file, childPath(key),
						"section absente, valeurs par défaut utilisées"));
			} else {
				issues.add(ValidationIssue.error(file, childPath(key), "section attendue, reçu : " + value));
			}
			map = Map.of();
		}
		ConfigNode child = new ConfigNode(file, childPath(key), map, issues);
		children.add(child);
		return child;
	}

	/**
	 * Returns the entries of a list of mappings. A missing list gives an empty list (with a warning),
	 * an entry that is not a mapping is reported and skipped.
	 */
	List<ConfigNode> mapList(String key) {
		Object value = read(key);
		List<ConfigNode> result = new ArrayList<>();
		if (value == null) {
			return result;
		}
		if (!(value instanceof List<?> list)) {
			issues.add(ValidationIssue.error(file, childPath(key), "liste attendue, reçu : " + value));
			return result;
		}
		for (int index = 0; index < list.size(); index++) {
			Map<String, Object> map = asMap(list.get(index));
			String entryPath = childPath(key) + "[" + index + "]";
			if (map == null) {
				issues.add(ValidationIssue.error(file, entryPath, "section attendue, reçu : " + list.get(index)));
				continue;
			}
			ConfigNode child = new ConfigNode(file, entryPath, map, issues);
			children.add(child);
			result.add(child);
		}
		return result;
	}

	/** Reports keys present in the file but never read by the parser, recursively. Call after reading. */
	void reportUnknownKeys() {
		children.forEach(ConfigNode::reportUnknownKeys);
		for (String key : values.keySet()) {
			if (!readKeys.contains(key)) {
				issues.add(ValidationIssue.warning(file, childPath(key), "clé inconnue, ignorée"));
			}
		}
	}
}

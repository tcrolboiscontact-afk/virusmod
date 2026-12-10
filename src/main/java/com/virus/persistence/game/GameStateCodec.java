package com.virus.persistence.game;

import java.util.List;
import java.util.Map;
import org.snakeyaml.engine.v2.api.Load;
import org.snakeyaml.engine.v2.api.LoadSettings;

/**
 * Text form of a saved game state (plain maps, lists and scalars). Written as JSON by a small writer
 * (fast enough to save at every critical change), read back with the safe YAML 1.2 loader, JSON being a
 * subset of YAML 1.2.
 */
public final class GameStateCodec {
	private static final int MAX_STATE_CHARS = 4 * 1024 * 1024;

	public String encode(Map<String, Object> state) {
		StringBuilder out = new StringBuilder(4096);
		write(out, state);
		return out.toString();
	}

	private static void write(StringBuilder out, Object value) {
		if (value == null) {
			out.append("null");
		} else if (value instanceof String text) {
			string(out, text);
		} else if (value instanceof Boolean || value instanceof Integer || value instanceof Long || value instanceof Short
				|| value instanceof Byte) {
			out.append(value);
		} else if (value instanceof Map<?, ?> map) {
			out.append('{');
			boolean first = true;
			for (Map.Entry<?, ?> entry : map.entrySet()) {
				if (!first) {
					out.append(',');
				}
				first = false;
				string(out, String.valueOf(entry.getKey()));
				out.append(':');
				write(out, entry.getValue());
			}
			out.append('}');
		} else if (value instanceof List<?> list) {
			out.append('[');
			for (int i = 0; i < list.size(); i++) {
				if (i > 0) {
					out.append(',');
				}
				write(out, list.get(i));
			}
			out.append(']');
		} else {
			throw new IllegalArgumentException("Unsupported value in a saved state: " + value.getClass().getName());
		}
	}

	private static void string(StringBuilder out, String text) {
		out.append('"');
		for (int i = 0; i < text.length(); i++) {
			char c = text.charAt(i);
			switch (c) {
				case '"' -> out.append("\\\"");
				case '\\' -> out.append("\\\\");
				case '\n' -> out.append("\\n");
				case '\r' -> out.append("\\r");
				case '\t' -> out.append("\\t");
				default -> {
					// Control and non-ASCII characters are escaped: the text stays plain ASCII.
					if (c < 0x20 || c > 0x7e) {
						out.append(String.format("\\u%04x", (int) c));
					} else {
						out.append(c);
					}
				}
			}
		}
		out.append('"');
	}

	/** @throws IllegalArgumentException when the text is not a valid state */
	@SuppressWarnings("unchecked")
	public Map<String, Object> decode(String text) {
		if (text == null || text.length() > MAX_STATE_CHARS) {
			throw new IllegalArgumentException("Saved state missing or too large");
		}
		Object value;
		try {
			LoadSettings settings = LoadSettings.builder().setCodePointLimit(MAX_STATE_CHARS).setAllowDuplicateKeys(false).build();
			value = new Load(settings).loadFromString(text);
		} catch (RuntimeException exception) {
			throw new IllegalArgumentException("Unreadable saved state", exception);
		}
		if (!(value instanceof Map<?, ?> map)) {
			throw new IllegalArgumentException("Saved state is not a map");
		}
		return (Map<String, Object>) map;
	}
}

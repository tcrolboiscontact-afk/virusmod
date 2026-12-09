package com.virus.persistence.game;

import java.util.Map;
import org.snakeyaml.engine.v2.api.Dump;
import org.snakeyaml.engine.v2.api.DumpSettings;
import org.snakeyaml.engine.v2.api.Load;
import org.snakeyaml.engine.v2.api.LoadSettings;
import org.snakeyaml.engine.v2.common.FlowStyle;

/** Text form of a saved game state (plain maps, lists and scalars), in YAML. */
public final class GameStateCodec {
	private static final int MAX_STATE_CHARS = 4 * 1024 * 1024;

	private final DumpSettings dumpSettings = DumpSettings.builder().setDefaultFlowStyle(FlowStyle.FLOW).setDereferenceAliases(true).build();

	public String encode(Map<String, Object> state) {
		return new Dump(dumpSettings).dumpToString(state);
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

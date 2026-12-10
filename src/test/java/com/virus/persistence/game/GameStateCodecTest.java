package com.virus.persistence.game;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class GameStateCodecTest {
	private final GameStateCodec codec = new GameStateCodec();

	@Test
	void roundTripKeepsEveryValue() {
		Map<String, Object> state = new LinkedHashMap<>();
		state.put("text", "Guillemets \" barre \\ retour\nà la ligne, émojis 😷 et tab\t");
		state.put("number", 42);
		state.put("big", 9_000_000_000L);
		state.put("flag", true);
		state.put("nothing", null);
		state.put("list", Arrays.asList(1, "deux", null, List.of()));
		state.put("map", Map.of("k", "v"));
		Map<String, Object> decoded = codec.decode(codec.encode(state));
		assertEquals(state.get("text"), decoded.get("text"));
		assertEquals(42, ((Number) decoded.get("number")).intValue());
		assertEquals(9_000_000_000L, ((Number) decoded.get("big")).longValue());
		assertEquals(true, decoded.get("flag"));
		assertTrue(decoded.containsKey("nothing"));
		assertNull(decoded.get("nothing"));
		assertEquals(Arrays.asList(1, "deux", null, List.of()), decoded.get("list"));
		assertEquals(Map.of("k", "v"), decoded.get("map"));
	}

	@Test
	void malformedTextIsRejected() {
		assertThrows(IllegalArgumentException.class, () -> codec.decode("{\"a\": ["));
		assertThrows(IllegalArgumentException.class, () -> codec.decode("[1, 2]"));
		assertThrows(IllegalArgumentException.class, () -> codec.decode("{\"a\": 1, \"a\": 2}"));
		assertThrows(IllegalArgumentException.class, () -> codec.encode(Map.of("x", new Object())));
	}
}

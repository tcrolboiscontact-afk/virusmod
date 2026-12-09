package com.virus.map;

import static org.junit.jupiter.api.Assertions.*;

import com.virus.map.config.MapLoadResult;
import com.virus.map.config.MapYamlCodec;
import java.util.EnumMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class MapYamlCodecTest {
	private final MapYamlCodec codec = new MapYamlCodec();

	private static boolean mentions(MapLoadResult result, String text) {
		return result.report().issues().stream().anyMatch(issue -> issue.describe().contains(text));
	}

	@Test
	void serializedMapReadsBackIdentically() {
		MapDefinition map = TestMaps.valid(12);
		MapLoadResult result = codec.parse("mansion", codec.serialize(map));
		assertEquals(map, result.map());
		assertEquals(0, result.report().issues().size(), () -> result.report().issues().toString());
	}

	@Test
	void emptyMapRoundTrips() {
		MapLoadResult result = codec.parse("mansion", codec.serialize(MapDefinition.empty("mansion")));
		assertEquals(MapDefinition.empty("mansion"), result.map());
		assertFalse(result.report().hasErrors());
	}

	@Test
	void missingFilesAreBlocking() {
		Map<MapFile, String> files = new EnumMap<>(codec.serialize(TestMaps.valid(12)));
		files.remove(MapFile.DOORS);
		MapLoadResult result = codec.parse("mansion", files);
		assertTrue(result.report().hasErrors());
		assertTrue(result.map().doors().isEmpty());
	}

	@Test
	void invalidEntriesAreSkippedAndReported() {
		Map<MapFile, String> files = new EnumMap<>(codec.serialize(MapDefinition.empty("mansion")));
		files.put(MapFile.MARKERS, """
				markers:
				  - id: Bad-Id
				    type: CAMERA
				    location: {x: 0, y: 64, z: 0}
				  - id: door_in_markers
				    type: DOOR
				    location: {x: 0, y: 64, z: 0}
				  - id: pc
				    type: TERMINAL
				    location: {x: 0, y: 64, z: 0}
				  - id: cam
				    type: CAMERA
				    location: {x: 1.5, y: 64, z: 2.5, yaw: 90}
				    color: red
				""");
		MapLoadResult result = codec.parse("mansion", files);
		assertEquals(1, result.map().markers().size());
		assertEquals("cam", result.map().markers().get(0).id());
		assertTrue(mentions(result, "identifiant invalide"));
		assertTrue(mentions(result, "doors.yml"));
		assertTrue(mentions(result, "terminal_type"));
		assertTrue(mentions(result, "markers[3].color"));
	}

	@Test
	void mapIdMustMatchFolder() {
		Map<MapFile, String> files = new EnumMap<>(codec.serialize(MapDefinition.empty("mansion")));
		files.put(MapFile.MAP, "map:\n  id: castle\n  world: minecraft:overworld\n");
		assertTrue(codec.parse("mansion", files).report().hasErrors());
	}

	@Test
	void invalidYamlIsBlocking() {
		Map<MapFile, String> files = new EnumMap<>(codec.serialize(MapDefinition.empty("mansion")));
		files.put(MapFile.ROOMS, "rooms: [");
		assertTrue(codec.parse("mansion", files).report().hasErrors());
	}
}

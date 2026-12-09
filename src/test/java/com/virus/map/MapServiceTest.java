package com.virus.map;

import static org.junit.jupiter.api.Assertions.*;

import com.virus.map.config.MapConfigurationRepository;
import com.virus.map.config.MapYamlCodec;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MapServiceTest {
	@TempDir
	Path directory;

	private final AtomicBoolean gameActive = new AtomicBoolean(false);
	private MapService service;
	private MapEditor editor;

	private static final BlockBox HOUSE = BlockBox.of(new MapPosition(0, 60, 0), new MapPosition(100, 80, 100));
	private static final BlockBox ROOM = BlockBox.of(new MapPosition(10, 64, 10), new MapPosition(15, 68, 15));

	@BeforeEach
	void setUp() {
		MutableClock clock = new MutableClock();
		service = new MapService(new MapConfigurationRepository(directory, new MapYamlCodec(), clock),
				new MapValidationService(), gameActive::get, "mansion");
		service.loadInitial();
		editor = new MapEditor(service);
	}

	@Test
	void firstStartCreatesAnEmptyMapFolder() {
		for (MapFile file : MapFile.values()) {
			assertTrue(Files.isRegularFile(directory.resolve("mansion").resolve(file.fileName())), file.fileName());
		}
		assertEquals(MapDefinition.empty("mansion"), service.current());
		assertFalse(service.isDirty());
	}

	@Test
	void editsStayInMemoryUntilSaved() {
		assertTrue(editor.createArea("house", "Maison", HOUSE).success());
		assertTrue(editor.createRoom("bedroom_1", ROOM, true).success());
		assertEquals("house", service.current().room("bedroom_1").orElseThrow().areaId());
		assertTrue(service.isDirty());

		assertTrue(service.save().success());
		assertFalse(service.isDirty());
		service.loadInitial();
		assertEquals("house", service.current().room("bedroom_1").orElseThrow().areaId());
	}

	@Test
	void secondSaveKeepsABackup() throws Exception {
		editor.createArea("house", "Maison", HOUSE);
		service.save();
		editor.createRoom("bedroom_1", ROOM, true);
		service.save();
		try (var backups = Files.list(directory.resolve("mansion").resolve("backups"))) {
			assertTrue(backups.count() >= 1);
		}
	}

	@Test
	void markersAreAttachedToTheRoomContainingThem() {
		editor.createRoom("lab", ROOM, false);
		assertTrue(editor.createMarker(MarkerType.TERMINAL, "lab_pc", TerminalType.LAB, new MapLocation(12, 64, 12, 0, 0), null).success());
		assertTrue(editor.createMarker(MarkerType.DOOR, "lab_door", null, null, new MapPosition(10, 64, 12)).success());
		assertTrue(editor.createMarker(MarkerType.TELEPORT, "outside", null, new MapLocation(50, 64, 50, 0, 0), null).success());
		assertEquals("lab", service.current().marker("lab_pc").orElseThrow().roomId());
		assertEquals("lab", service.current().door("lab_door").orElseThrow().roomId());
		assertNull(service.current().teleport("outside").orElseThrow().roomId());
	}

	@Test
	void invalidEditsAreRefused() {
		editor.createRoom("lab", ROOM, false);
		assertFalse(editor.createRoom("lab", ROOM, false).success());
		assertFalse(editor.createRoom("Bad Id", ROOM, false).success());
		assertFalse(editor.createMarker(MarkerType.TERMINAL, "pc", null, new MapLocation(0, 64, 0, 0, 0), null).success());
		assertFalse(editor.createMarker(MarkerType.CAMERA, "cam", TerminalType.LAB, new MapLocation(0, 64, 0, 0, 0), null).success());
		assertFalse(editor.setMarkerRoom("unknown", "lab").success());
		assertFalse(editor.editRoom("lab", room -> room.withArea("attic"), "").success());
	}

	@Test
	void markersCanBeMovedReattachedAndRemoved() {
		editor.createRoom("lab", ROOM, false);
		editor.createMarker(MarkerType.CAMERA, "cam", null, new MapLocation(0, 64, 0, 0, 0), null);
		assertTrue(editor.moveMarker("cam", new MapLocation(1, 65, 1, 45, 0), null).success());
		assertTrue(editor.setMarkerRoom("cam", "lab").success());
		assertEquals("lab", service.current().marker("cam").orElseThrow().roomId());
		assertTrue(editor.removeMarker("cam").success());
		assertTrue(service.current().marker("cam").isEmpty());
	}

	@Test
	void reloadWithUnsavedChangesNeedsConfirmation() {
		editor.createArea("house", "Maison", HOUSE);
		assertFalse(service.reload(false).success());
		assertTrue(service.reload(true).success());
		assertTrue(service.current().areas().isEmpty());
	}

	@Test
	void mapIsFrozenDuringAGame() {
		gameActive.set(true);
		assertFalse(editor.createArea("house", "Maison", HOUSE).success());
		assertFalse(service.save().success());
		assertFalse(service.reload(true).success());
	}

	@Test
	void destinationsResolveTeleportsRoomsAndGathering() {
		MapDefinition map = TestMaps.valid(8);
		assertEquals(map.gatheringPoint(), map.destinationOf("gathering").orElseThrow());
		assertEquals(map.room("bedroom_0").orElseThrow().spawn(), map.destinationOf("bedroom_0").orElseThrow());
		assertTrue(map.destinationOf("hall").isPresent());
		assertTrue(map.destinationOf("nothing").isEmpty());
	}

	private static final class MutableClock extends Clock {
		private Instant now = Instant.parse("2026-12-09T12:00:00Z");

		@Override
		public ZoneOffset getZone() {
			return ZoneOffset.UTC;
		}

		@Override
		public Clock withZone(java.time.ZoneId zone) {
			return this;
		}

		@Override
		public Instant instant() {
			now = now.plusSeconds(1);
			return now;
		}
	}
}

package com.virus.map;

import static org.junit.jupiter.api.Assertions.*;

import com.virus.config.ValidationReport;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class MapValidationServiceTest {
	private final MapValidationService validator = new MapValidationService();

	private ValidationReport validate(MapDefinition map) {
		return validator.validate(map, TestMaps.world(map));
	}

	private static boolean mentions(List<?> issues, String text) {
		return issues.stream().anyMatch(issue -> issue.toString().contains(text));
	}

	@Test
	void validMapHasNoIssue() {
		ValidationReport report = validate(TestMaps.valid(12));
		assertEquals(List.of(), report.issues());
	}

	@Test
	void fewerThanTwelveBedroomsWarnsAndFewerThanEightBlocks() {
		ValidationReport ten = validate(TestMaps.valid(10));
		assertFalse(ten.hasErrors());
		assertTrue(mentions(ten.warnings(), "10 chambres"));
		assertTrue(mentions(validate(TestMaps.valid(7)).errors(), "chambres insuffisantes"));
	}

	@Test
	void unknownWorldIsBlocking() {
		MapDefinition map = TestMaps.valid(12);
		TestMaps.FakeWorld world = TestMaps.world(map);
		world.exists = false;
		assertTrue(mentions(validator.validate(map, world).errors(), "monde introuvable"));
	}

	@Test
	void missingGatheringPointIsBlocking() {
		assertTrue(mentions(validate(TestMaps.valid(12).withGatheringPoint(null)).errors(), "rassemblement"));
	}

	@Test
	void labAndCloningCellAreMandatory() {
		MapDefinition map = TestMaps.valid(12);
		map = map.withMarkers(map.markers().stream()
				.filter(marker -> marker.terminalType() != TerminalType.LAB && marker.terminalType() != TerminalType.CLONING_CELL).toList());
		ValidationReport report = validate(map);
		assertTrue(mentions(report.errors(), "LAB"));
		assertTrue(mentions(report.errors(), "CLONING_CELL"));
	}

	@Test
	void optionalTerminalsOnlyWarn() {
		MapDefinition map = TestMaps.valid(12);
		map = map.withMarkers(map.markers().stream().filter(marker -> marker.terminalType() != TerminalType.MEDICAL).toList());
		ValidationReport report = validate(map);
		assertFalse(report.hasErrors());
		assertTrue(mentions(report.warnings(), "MEDICAL"));
	}

	@Test
	void duplicateIdsAreBlocking() {
		MapDefinition map = TestMaps.valid(12);
		List<TeleportDefinition> teleports = new ArrayList<>(map.teleports());
		teleports.add(new TeleportDefinition("lab", new MapLocation(0, 64, 0, 0, 0), null));
		assertTrue(mentions(validate(map.withTeleports(teleports)).errors(), "en double : lab"));
	}

	@Test
	void bedroomNeedsSpawnAndControllableDoor() {
		MapDefinition map = TestMaps.valid(12);
		List<RoomDefinition> rooms = new ArrayList<>(map.rooms());
		rooms.set(0, rooms.get(0).withSpawn(null));
		map = map.withRooms(rooms).withDoors(map.doors().stream().filter(door -> !door.id().equals("door_1")).toList());
		TestMaps.FakeWorld world = TestMaps.world(map);
		world.doors.remove(new MapPosition(20, 64, 3)); // door_2 is not a door block
		ValidationReport report = validator.validate(map, world);
		assertTrue(mentions(report.errors(), "bedroom_0.spawn"));
		assertTrue(mentions(report.errors(), "chambre sans porte"));
		assertTrue(mentions(report.errors(), "door_2"));
	}

	@Test
	void unknownReferencesAreBlocking() {
		MapDefinition map = TestMaps.valid(12);
		List<RoomDefinition> rooms = new ArrayList<>(map.rooms());
		rooms.set(0, rooms.get(0).withArea("attic"));
		List<DoorDefinition> doors = new ArrayList<>(map.doors());
		doors.set(1, doors.get(1).withRoom("nowhere"));
		ValidationReport report = validate(map.withRooms(rooms).withDoors(doors));
		assertTrue(mentions(report.errors(), "zone inconnue : attic"));
		assertTrue(mentions(report.errors(), "pièce inconnue : nowhere"));
	}

	@Test
	void coordinatesOutsideWorldHeightAreBlocking() {
		MapDefinition map = TestMaps.valid(12);
		List<TeleportDefinition> teleports = List.of(new TeleportDefinition("sky", new MapLocation(0, 400, 0, 0, 0), null));
		assertTrue(mentions(validate(map.withTeleports(teleports)).errors(), "hors du monde"));
	}

	@Test
	void overlapsAndRoomsWithoutAreaWarn() {
		MapDefinition map = TestMaps.valid(12);
		List<RoomDefinition> rooms = new ArrayList<>(map.rooms());
		rooms.add(new RoomDefinition("closet", "Placard", null,
				BlockBox.of(new MapPosition(1, 64, 1), new MapPosition(2, 65, 2)), false, null));
		ValidationReport report = validate(map.withRooms(rooms));
		assertFalse(report.hasErrors());
		assertTrue(mentions(report.warnings(), "chevauche"));
		assertTrue(mentions(report.warnings(), "pièce sans zone"));
	}
}

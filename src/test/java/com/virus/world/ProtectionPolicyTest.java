package com.virus.world;

import static com.virus.world.ProtectionPolicy.Action.*;
import static com.virus.world.ProtectionPolicy.Target.*;
import static org.junit.jupiter.api.Assertions.*;

import com.virus.config.VirusConfig;
import org.junit.jupiter.api.Test;

class ProtectionPolicyTest {
	private static final VirusConfig.WorldConfig ON = new VirusConfig.WorldConfig(true, true, true, true);
	private static final VirusConfig.WorldConfig NO_DOORS = new VirusConfig.WorldConfig(true, true, true, false);
	private static final VirusConfig.WorldConfig OFF = new VirusConfig.WorldConfig(true, true, false, true);

	@Test
	void blocksCannotBeBrokenOrUsed() {
		assertFalse(ProtectionPolicy.allows(ON, false, BREAK, BLOCK, false));
		assertFalse(ProtectionPolicy.allows(ON, false, BREAK, PASSAGE, false));
		assertFalse(ProtectionPolicy.allows(ON, false, USE, BLOCK, false));
	}

	@Test
	void entitiesOtherThanPlayersAreProtected() {
		assertFalse(ProtectionPolicy.allows(ON, false, USE, ENTITY, false));
		assertFalse(ProtectionPolicy.allows(ON, false, ATTACK, ENTITY, false));
		assertTrue(ProtectionPolicy.allows(ON, false, USE, PLAYER, false));
		assertTrue(ProtectionPolicy.allows(ON, false, ATTACK, PLAYER, false));
	}

	@Test
	void doorsFollowTheSettingAndNeverReceiveABlock() {
		assertTrue(ProtectionPolicy.allows(ON, false, USE, PASSAGE, false));
		assertFalse(ProtectionPolicy.allows(ON, false, USE, PASSAGE, true));
		assertFalse(ProtectionPolicy.allows(NO_DOORS, false, USE, PASSAGE, false));
	}

	@Test
	void onlyRoleItemsAndFoodCanBeUsed() {
		assertTrue(ProtectionPolicy.allows(ON, false, USE, ROLE_ITEM, false));
		assertTrue(ProtectionPolicy.allows(ON, false, USE, FOOD, false));
		assertFalse(ProtectionPolicy.allows(ON, false, USE, ITEM, false));
	}

	@Test
	void exemptPlayersAndDisabledProtectionAllowEverything() {
		for (ProtectionPolicy.Action action : ProtectionPolicy.Action.values()) {
			for (ProtectionPolicy.Target target : ProtectionPolicy.Target.values()) {
				assertTrue(ProtectionPolicy.allows(ON, true, action, target, true));
				assertTrue(ProtectionPolicy.allows(OFF, false, action, target, true));
			}
		}
	}
}

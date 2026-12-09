package com.virus.client;

import com.virus.integration.fabric.network.VirusPayloads;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;

/**
 * Camera view (GAMEPLAY_SYSTEMS §16): the client looks through a local, invisible point of view;
 * the player's body stays at the monitors. The server decides when it starts and stops.
 */
final class CameraView {
	private static ArmorStand eye;

	private CameraView() {
	}

	static boolean active() {
		return eye != null;
	}

	static void apply(VirusPayloads.Camera camera) {
		Minecraft minecraft = Minecraft.getInstance();
		if (!camera.active() || minecraft.level == null) {
			stop();
			return;
		}
		ArmorStand stand = new ArmorStand(EntityType.ARMOR_STAND, minecraft.level);
		stand.setInvisible(true);
		stand.snapTo(camera.x(), camera.y() - stand.getEyeHeight(), camera.z(), camera.yaw(), camera.pitch());
		eye = stand;
		minecraft.setCameraEntity(stand);
	}

	static void stop() {
		Minecraft minecraft = Minecraft.getInstance();
		if (eye != null && minecraft.player != null) {
			minecraft.setCameraEntity(minecraft.player);
		}
		eye = null;
	}
}

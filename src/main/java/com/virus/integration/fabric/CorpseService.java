package com.virus.integration.fabric;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.decoration.Mannequin;
import net.minecraft.world.item.component.ResolvableProfile;

/**
 * Bodies of shot victims (GAMEPLAY_SYSTEMS §15): a mannequin showing the dead player's skin, lying
 * where they fell, without gameplay interaction, removed at the end-of-day announcements.
 */
final class CorpseService {
	private final List<Mannequin> bodies = new ArrayList<>();

	void spawn(ServerPlayer victim) {
		if (!(victim.level() instanceof ServerLevel level)) {
			return;
		}
		EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.withDefaultNamespace("mannequin"));
		Entity created = type.create(level, EntitySpawnReason.TRIGGERED);
		if (!(created instanceof Mannequin body)) {
			return;
		}
		body.setPos(victim.getX(), victim.getY(), victim.getZ());
		body.setYRot(victim.getYRot());
		body.setComponent(DataComponents.PROFILE, ResolvableProfile.createResolved(victim.getGameProfile()));
		body.setPose(Pose.SLEEPING);
		body.setInvulnerable(true);
		body.setSilent(true);
		level.addFreshEntity(body);
		bodies.add(body);
	}

	void removeAll() {
		bodies.forEach(body -> body.discard());
		bodies.clear();
	}
}

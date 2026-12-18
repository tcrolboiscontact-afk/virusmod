package com.virus.integration.fabric;

import com.virus.command.HostPermission;
import com.virus.config.VirusConfig;
import com.virus.map.MapPosition;
import com.virus.core.VirusContext;
import com.virus.world.ProtectionPolicy;
import com.virus.world.ProtectionPolicy.Action;
import com.virus.world.ProtectionPolicy.Target;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionResult;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.TrapDoorBlock;

/**
 * Minecraft side of {@link ProtectionPolicy} (GAMEPLAY_SYSTEMS §18): classifies what the player
 * targets and refuses what the policy forbids. Server side only; the client is resynchronised by
 * the refused action.
 */
public final class WorldProtection {
	private final VirusContext context;

	public WorldProtection(VirusContext context) {
		this.context = context;
	}

	private VirusConfig.WorldConfig config() {
		return context.config().current().world();
	}

	private boolean allows(Player player, Action action, Target target, boolean sneakingWithItem) {
		return ProtectionPolicy.allows(config(), exempt(player), action, target, sneakingWithItem);
	}

	/** Creative mode and operators escape the protection (decision of 2026-12-18). */
	private static boolean exempt(Player player) {
		return player.isCreative() || (player instanceof ServerPlayer serverPlayer && HostPermission.isHost(serverPlayer));
	}

	/** A fence gate is a passage only when it is a door of the map (a bedroom door can be a fence gate). */
	private boolean isMapDoor(BlockPos pos) {
		MapPosition position = new MapPosition(pos.getX(), pos.getY(), pos.getZ());
		return context.map().current().doors().stream().anyMatch(door -> door.position().equals(position));
	}

	/** Breaking a block (and starting to break it). */
	public boolean allowsBreak(Player player, Level level) {
		return level.isClientSide() || allows(player, Action.BREAK, Target.BLOCK, false);
	}

	/** Right click on a block, after the locked doors and the terminals. */
	public InteractionResult onUseBlock(Player player, Level level, BlockPos pos, ItemStack held) {
		if (level.isClientSide()) {
			return InteractionResult.PASS;
		}
		Block block = level.getBlockState(pos).getBlock();
		// Doors and trapdoors to move around; other fence gates are blocked (decision of 2026-12-18).
		boolean passage = block instanceof DoorBlock || block instanceof TrapDoorBlock
				|| (block instanceof FenceGateBlock && isMapDoor(pos));
		boolean sneakingWithItem = player.isSecondaryUseActive() && !held.isEmpty();
		return allows(player, Action.USE, passage ? Target.PASSAGE : Target.BLOCK, sneakingWithItem)
				? InteractionResult.PASS : InteractionResult.FAIL;
	}

	/** Right click on an entity (armor stand, item frame, mannequin, boat…). */
	public InteractionResult onUseEntity(Player player, Level level, Entity entity) {
		if (level.isClientSide()) {
			return InteractionResult.PASS;
		}
		return allows(player, Action.USE, entity instanceof Player ? Target.PLAYER : Target.ENTITY, false)
				? InteractionResult.PASS : InteractionResult.FAIL;
	}

	/** Left click on an entity: item frames, armor stands and paintings cannot be broken. */
	public InteractionResult onAttackEntity(Player player, Level level, Entity entity) {
		if (level.isClientSide()) {
			return InteractionResult.PASS;
		}
		return allows(player, Action.ATTACK, entity instanceof Player ? Target.PLAYER : Target.ENTITY, false)
				? InteractionResult.PASS : InteractionResult.FAIL;
	}

	/** Right click with an item in the air: only role items and food or drinks. */
	public InteractionResult onUseItem(Player player, Level level, ItemStack stack) {
		if (level.isClientSide() || stack.isEmpty()) {
			return InteractionResult.PASS;
		}
		Target target = RoleItems.isRoleItem(stack) ? Target.ROLE_ITEM
				: stack.has(DataComponents.CONSUMABLE) ? Target.FOOD : Target.ITEM;
		return allows(player, Action.USE, target, false) ? InteractionResult.PASS : InteractionResult.FAIL;
	}
}

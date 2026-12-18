package com.virus.integration.fabric;

import com.virus.core.VirusContext;
import com.virus.game.GameEngine;
import com.virus.game.GameSession;
import com.virus.game.Role;
import com.virus.game.SessionPlayer;
import com.virus.game.roles.RoleActions;
import com.virus.game.rules.ActionResult;
import com.virus.game.rules.RulesEngine;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Role resources shown as items (GAMEPLAY_SYSTEMS §8: the inventory is never the source of truth,
 * the game data is). Items are re-synchronised every second and every use is validated by the engine.
 */
public final class RoleItems {
	/** Maximum shooting distance, in blocks, with a clear line of sight. */
	public static final double SHOT_RANGE = 32.0;

	enum Kind {
		PISTOL(Items.IRON_HORSE_ARMOR, "Pistolet"),
		REVOLVER(Items.GOLDEN_HORSE_ARMOR, "Revolver"),
		SYRINGE(Items.BREEZE_ROD, "Seringue (antidote)"),
		VIAL(Items.PRISMARINE_SHARD, "Fiole de prélèvement"),
		SAMPLE(Items.AMETHYST_SHARD, "Échantillon d'ADN");

		final Item item;
		final String label;

		Kind(Item item, String label) {
			this.item = item;
			this.label = label;
		}

		ItemStack stack() {
			ItemStack stack = new ItemStack(item);
			stack.set(DataComponents.CUSTOM_NAME, Component.literal(label).withStyle(ChatFormatting.GOLD));
			return stack;
		}

		static Optional<Kind> of(ItemStack stack) {
			for (Kind kind : values()) {
				if (stack.is(kind.item)) {
					return Optional.of(kind);
				}
			}
			return Optional.empty();
		}
	}

	private final VirusContext context;
	private final GameWorldAdapter world;

	public RoleItems(VirusContext context, GameWorldAdapter world) {
		this.context = context;
		this.world = world;
	}

	/** True for an item standing for a role resource (pistol, revolver, syringe, vial, sample). */
	public static boolean isRoleItem(ItemStack stack) {
		return Kind.of(stack).isPresent();
	}

	private GameEngine engine() {
		return context.engine();
	}

	// ----------------------------------------------------------------- synchronisation

	/** Gives each living player exactly the items matching their remaining resources. */
	void sync() {
		Optional<GameSession> session = engine().session();
		Optional<RulesEngine> rules = engine().rules();
		Optional<RoleActions> roles = engine().roleActions();
		if (session.isEmpty() || rules.isEmpty() || roles.isEmpty()) {
			return;
		}
		for (SessionPlayer player : session.get().players()) {
			if (!player.alive()) {
				continue;
			}
			world.online(player.id()).ifPresent(serverPlayer ->
					apply(serverPlayer, expected(session.get(), player, rules.get(), roles.get())));
		}
	}

	private static Set<Kind> expected(GameSession session, SessionPlayer player, RulesEngine rules, RoleActions roles) {
		Set<Kind> kinds = EnumSet.noneOf(Kind.class);
		int day = Math.max(1, session.day());
		if (player.role() == Role.TERRORIST) {
			if (rules.hasPistolBullet(player.id())) {
				kinds.add(Kind.PISTOL);
			}
			if (rules.hasSyringe(player.id())) {
				kinds.add(Kind.SYRINGE);
			}
		} else if (player.role() == Role.VIGILANTE && rules.hasVigilanteBullet(player.id(), day)) {
			kinds.add(Kind.REVOLVER);
		} else if (player.role() == Role.RESEARCHER) {
			if (roles.samplerOf(day).map(player.id()::equals).orElse(false) && !roles.sampleTakenOn(day)) {
				kinds.add(Kind.VIAL);
			}
			if (roles.sample().map(sample -> sample.holderId().equals(player.id())).orElse(false)) {
				kinds.add(Kind.SAMPLE);
			}
		}
		return kinds;
	}

	private static void apply(ServerPlayer player, Set<Kind> expected) {
		var inventory = player.getInventory();
		Set<Kind> present = EnumSet.noneOf(Kind.class);
		for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
			ItemStack stack = inventory.getItem(slot);
			Optional<Kind> kind = Kind.of(stack);
			if (kind.isEmpty()) {
				continue;
			}
			if (!expected.contains(kind.get()) || present.contains(kind.get())) {
				inventory.setItem(slot, ItemStack.EMPTY);
			} else {
				present.add(kind.get());
			}
		}
		for (Kind kind : expected) {
			if (!present.contains(kind)) {
				inventory.add(kind.stack());
			}
		}
	}

	// ----------------------------------------------------------------- uses

	/** Right click in the air: shots along the view, and self use (sneaking) of syringe and vial. */
	public InteractionResult onUseItem(Player player, ItemStack stack) {
		if (!(player instanceof ServerPlayer serverPlayer) || !engine().isRunning()) {
			return InteractionResult.PASS;
		}
		Optional<Kind> kind = Kind.of(stack);
		if (kind.isEmpty() || engine().session().flatMap(s -> s.player(player.getUUID())).isEmpty()) {
			return InteractionResult.PASS;
		}
		Optional<Integer> self = engine().session().flatMap(s -> s.player(player.getUUID())).map(SessionPlayer::number);
		ActionResult result = switch (kind.get()) {
			case PISTOL, REVOLVER -> aimedTarget(serverPlayer).map(target -> shoot(serverPlayer, target))
					.orElse(ActionResult.refused("Aucune cible dans votre ligne de mire."));
			case SYRINGE -> serverPlayer.isShiftKeyDown() ? engine().inject(player.getUUID(), self.orElse(-1))
					: ActionResult.refused("Utilisez la seringue sur un joueur, ou accroupi sur vous-même.");
			case VIAL -> serverPlayer.isShiftKeyDown() ? engine().takeSample(player.getUUID(), self.orElse(-1))
					: ActionResult.refused("Utilisez la fiole sur un joueur, ou accroupi sur vous-même.");
			case SAMPLE -> ActionResult.refused("Donnez l'échantillon à l'autre chercheur, ou analysez-le au laboratoire.");
		};
		feedback(serverPlayer, result);
		return InteractionResult.SUCCESS;
	}

	/** Right click on a player with a role item. */
	public InteractionResult onUseEntity(Player player, ItemStack stack, Entity entity) {
		if (!(player instanceof ServerPlayer serverPlayer)) {
			// Client: send the interaction to the server and skip the item's own use (no double action).
			return entity instanceof Player && Kind.of(stack).isPresent() ? InteractionResult.SUCCESS : InteractionResult.PASS;
		}
		if (!engine().isRunning() || !(entity instanceof ServerPlayer target)) {
			return InteractionResult.PASS;
		}
		Optional<Kind> kind = Kind.of(stack);
		Optional<Integer> number = engine().session().flatMap(s -> s.player(target.getUUID())).map(SessionPlayer::number);
		if (kind.isEmpty() || number.isEmpty()) {
			return InteractionResult.PASS;
		}
		ActionResult result = switch (kind.get()) {
			case PISTOL, REVOLVER -> shoot(serverPlayer, target);
			case SYRINGE -> engine().inject(player.getUUID(), number.get());
			case VIAL -> engine().takeSample(player.getUUID(), number.get());
			case SAMPLE -> engine().giveSample(player.getUUID());
		};
		feedback(serverPlayer, result);
		return InteractionResult.SUCCESS;
	}

	private ActionResult shoot(ServerPlayer shooter, ServerPlayer target) {
		Optional<Integer> number = engine().session().flatMap(s -> s.player(target.getUUID())).map(SessionPlayer::number);
		if (number.isEmpty()) {
			return ActionResult.refused("Cible invalide.");
		}
		Vec3 from = shooter.getEyePosition();
		Vec3 to = target.getEyePosition();
		ActionResult result = engine().shoot(shooter.getUUID(), number.get());
		if (result.success() && shooter.level() instanceof ServerLevel level) {
			// GAME_RULES: animated shot that cannot miss.
			level.sendParticles(ParticleTypes.SMOKE, from.x, from.y, from.z, 8, 0.1, 0.1, 0.1, 0.01);
			level.sendParticles(ParticleTypes.CRIT, to.x, to.y, to.z, 12, 0.2, 0.3, 0.2, 0.1);
		}
		return result;
	}

	/** Closest game player along the shooter's view, within range and line of sight. */
	private Optional<ServerPlayer> aimedTarget(ServerPlayer shooter) {
		Vec3 eye = shooter.getEyePosition();
		Vec3 end = eye.add(shooter.getLookAngle().scale(SHOT_RANGE));
		ServerPlayer best = null;
		double bestDistance = Double.MAX_VALUE;
		for (ServerPlayer candidate : ((ServerLevel) shooter.level()).getServer().getPlayerList().getPlayers()) {
			if (candidate == shooter || candidate.level() != shooter.level() || candidate.isSpectator()) {
				continue;
			}
			Optional<Vec3> hit = candidate.getBoundingBox().inflate(0.3).clip(eye, end);
			if (hit.isEmpty()) {
				continue;
			}
			double distance = eye.distanceTo(hit.get());
			HitResult blocked = shooter.level().clip(new ClipContext(eye, hit.get(), ClipContext.Block.COLLIDER,
					ClipContext.Fluid.NONE, shooter));
			if (blocked.getType() != HitResult.Type.MISS && eye.distanceTo(blocked.getLocation()) < distance - 0.1) {
				continue;
			}
			if (distance < bestDistance) {
				best = candidate;
				bestDistance = distance;
			}
		}
		return Optional.ofNullable(best);
	}

	private static void feedback(ServerPlayer player, ActionResult result) {
		player.sendSystemMessage(Component.literal("[VIRUS] " + result.message())
				.withStyle(result.success() ? ChatFormatting.GREEN : ChatFormatting.RED));
	}
}

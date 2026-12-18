package com.virus.client.mixin;

import com.mojang.authlib.GameProfile;
import com.virus.client.RoleplaySkins;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Shows the roleplay skin chosen by the server (GAMEPLAY_SYSTEMS §18) wherever the client asks for
 * a player's skin: the player model, first-person arms and the player list. The player list also
 * shows the skin's name instead of the player's name (decision of 2026-12-18: real names only on
 * the phones).
 */
@Mixin(PlayerInfo.class)
abstract class PlayerInfoMixin {
	@Shadow
	public abstract GameProfile getProfile();

	@Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
	private void virus$roleplaySkin(CallbackInfoReturnable<PlayerSkin> callback) {
		RoleplaySkins.of(getProfile().id()).ifPresent(callback::setReturnValue);
	}

	@Inject(method = "getTabListDisplayName", at = @At("RETURN"), cancellable = true)
	private void virus$roleplayName(CallbackInfoReturnable<Component> callback) {
		RoleplaySkins.nameOf(getProfile().id()).ifPresent(name -> callback.setReturnValue(Component.literal(name)));
	}
}

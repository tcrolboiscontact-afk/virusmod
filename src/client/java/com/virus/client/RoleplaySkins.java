package com.virus.client;

import com.virus.integration.fabric.network.VirusPayloads;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;

/**
 * Roleplay skins sent by the server (GAMEPLAY_SYSTEMS §18). Client thread only. A skin whose
 * texture is missing from the resources is ignored: the player keeps their own skin rather than
 * the missing-texture pattern.
 */
public final class RoleplaySkins {
	private static final Map<UUID, PlayerSkin> SKINS = new HashMap<>();
	private static final Map<UUID, String> NAMES = new HashMap<>();
	private static final Map<Identifier, Boolean> TEXTURE_PRESENT = new HashMap<>();

	private RoleplaySkins() {
	}

	static void apply(VirusPayloads.Skins payload) {
		SKINS.clear();
		NAMES.clear();
		for (int i = 0; i < payload.players().size(); i++) {
			// The player list never shows the real name of a player who has a roleplay skin.
			NAMES.put(payload.players().get(i), payload.names().get(i));
			ClientAsset.ResourceTexture texture = new ClientAsset.ResourceTexture(
					Identifier.fromNamespaceAndPath("virus", "entity/skins/" + payload.textures().get(i)));
			if (!exists(texture.texturePath())) {
				continue;
			}
			PlayerModelType model = payload.slim().get(i) ? PlayerModelType.SLIM : PlayerModelType.WIDE;
			// No cape nor elytra: nothing that could give away the real player.
			SKINS.put(payload.players().get(i), PlayerSkin.insecure(texture, null, null, model));
		}
	}

	static void clear() {
		SKINS.clear();
		NAMES.clear();
	}

	/** Roleplay name shown in the player list (Tab) in place of the player's name. */
	public static Optional<String> nameOf(UUID playerId) {
		return Optional.ofNullable(NAMES.get(playerId));
	}

	/** Roleplay skin of a player, if the server gave them one. */
	public static Optional<PlayerSkin> of(UUID playerId) {
		return Optional.ofNullable(SKINS.get(playerId));
	}

	private static boolean exists(Identifier path) {
		return TEXTURE_PRESENT.computeIfAbsent(path, key ->
				Minecraft.getInstance().getResourceManager().getResource(key).isPresent());
	}
}

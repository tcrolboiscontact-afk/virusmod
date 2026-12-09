package com.virus.integration.fabric.network;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Client/server contract (TECHNICAL_ARCHITECTURE §7): typed, bounded payloads. The client only
 * expresses intents; the server validates everything and sends only what the player may know.
 */
public final class VirusPayloads {
	static final int MAX_TEXT = 512;
	static final int MAX_LINES = 64;

	private VirusPayloads() {
	}

	private static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath("virus", path);
	}

	// ----------------------------------------------------------------- codec helpers

	static void writeLines(FriendlyByteBuf buf, List<String> lines) {
		int size = Math.min(lines.size(), MAX_LINES);
		buf.writeVarInt(size);
		for (int i = 0; i < size; i++) {
			buf.writeUtf(clip(lines.get(i)), MAX_TEXT);
		}
	}

	static List<String> readLines(FriendlyByteBuf buf) {
		int size = buf.readVarInt();
		if (size < 0 || size > MAX_LINES) {
			throw new IllegalArgumentException("Too many lines: " + size);
		}
		List<String> lines = new ArrayList<>(size);
		for (int i = 0; i < size; i++) {
			lines.add(buf.readUtf(MAX_TEXT));
		}
		return List.copyOf(lines);
	}

	static void writeInts(FriendlyByteBuf buf, List<Integer> values) {
		int size = Math.min(values.size(), MAX_LINES);
		buf.writeVarInt(size);
		for (int i = 0; i < size; i++) {
			buf.writeVarInt(values.get(i));
		}
	}

	static List<Integer> readInts(FriendlyByteBuf buf) {
		int size = buf.readVarInt();
		if (size < 0 || size > MAX_LINES) {
			throw new IllegalArgumentException("Too many values: " + size);
		}
		List<Integer> values = new ArrayList<>(size);
		for (int i = 0; i < size; i++) {
			values.add(buf.readVarInt());
		}
		return List.copyOf(values);
	}

	static String clip(String text) {
		return text.length() <= MAX_TEXT ? text : text.substring(0, MAX_TEXT);
	}

	// ----------------------------------------------------------------- server → client

	/** HUD state, sent every second during a game; {@code inGame == false} clears every VIRUS screen. */
	public record Hud(boolean inGame, int day, String phase, String time, float progress, int remainingSeconds,
			boolean paused, boolean spectator, boolean phone) implements CustomPacketPayload {
		public static final Type<Hud> TYPE = new Type<>(id("hud"));
		public static final StreamCodec<FriendlyByteBuf, Hud> CODEC = StreamCodec.of((buf, p) -> {
			buf.writeBoolean(p.inGame);
			buf.writeVarInt(p.day);
			buf.writeUtf(clip(p.phase), MAX_TEXT);
			buf.writeUtf(clip(p.time), MAX_TEXT);
			buf.writeFloat(p.progress);
			buf.writeVarInt(p.remainingSeconds);
			buf.writeBoolean(p.paused);
			buf.writeBoolean(p.spectator);
			buf.writeBoolean(p.phone);
		}, buf -> new Hud(buf.readBoolean(), buf.readVarInt(), buf.readUtf(MAX_TEXT), buf.readUtf(MAX_TEXT), buf.readFloat(),
				buf.readVarInt(), buf.readBoolean(), buf.readBoolean(), buf.readBoolean()));

		public static Hud none() {
			return new Hud(false, 0, "", "", 0, 0, false, false, false);
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Private reveal (GAME_FLOW §3), confirmable after {@code minimumSeconds}. */
	public record Reveal(List<String> lines, int minimumSeconds) implements CustomPacketPayload {
		public static final Type<Reveal> TYPE = new Type<>(id("reveal"));
		public static final StreamCodec<FriendlyByteBuf, Reveal> CODEC = StreamCodec.of((buf, p) -> {
			writeLines(buf, p.lines);
			buf.writeVarInt(p.minimumSeconds);
		}, buf -> new Reveal(readLines(buf), buf.readVarInt()));

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Lines shown on screen: public announcements ({@code ANNOUNCEMENT}), private notices ({@code NOTICE}), final screen ({@code FINAL}). */
	public record Lines(String kind, List<String> lines) implements CustomPacketPayload {
		public static final String ANNOUNCEMENT = "announcement";
		public static final String NOTICE = "notice";
		public static final String FINAL = "final";
		public static final String ADMIN = "admin";
		public static final String CONTACTS = "contacts";
		public static final Type<Lines> TYPE = new Type<>(id("lines"));
		public static final StreamCodec<FriendlyByteBuf, Lines> CODEC = StreamCodec.of((buf, p) -> {
			buf.writeUtf(p.kind, 32);
			writeLines(buf, p.lines);
		}, buf -> new Lines(buf.readUtf(32), readLines(buf)));

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** A terminal screen (see {@code com.virus.ui.TerminalView}). */
	public record Terminal(String kind, String title, List<String> lines, List<Integer> optionIds, List<String> optionLabels,
			String actionLabel) implements CustomPacketPayload {
		public static final Type<Terminal> TYPE = new Type<>(id("terminal"));
		public static final StreamCodec<FriendlyByteBuf, Terminal> CODEC = StreamCodec.of((buf, p) -> {
			buf.writeUtf(p.kind, 32);
			buf.writeUtf(clip(p.title), MAX_TEXT);
			writeLines(buf, p.lines);
			writeInts(buf, p.optionIds);
			writeLines(buf, p.optionLabels);
			buf.writeUtf(clip(p.actionLabel), MAX_TEXT);
		}, buf -> new Terminal(buf.readUtf(32), buf.readUtf(MAX_TEXT), readLines(buf), readInts(buf), readLines(buf),
				buf.readUtf(MAX_TEXT)));

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Opens a mini-game. */
	public record MiniGame(UUID token, String title, int targets, int timeLimitMillis) implements CustomPacketPayload {
		public static final Type<MiniGame> TYPE = new Type<>(id("minigame"));
		public static final StreamCodec<FriendlyByteBuf, MiniGame> CODEC = StreamCodec.of((buf, p) -> {
			buf.writeUUID(p.token);
			buf.writeUtf(clip(p.title), MAX_TEXT);
			buf.writeVarInt(p.targets);
			buf.writeVarInt(p.timeLimitMillis);
		}, buf -> new MiniGame(buf.readUUID(), buf.readUtf(MAX_TEXT), buf.readVarInt(), buf.readVarInt()));

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Starts ({@code active}) or stops a camera view from the given point of view. */
	public record Camera(boolean active, double x, double y, double z, float yaw, float pitch) implements CustomPacketPayload {
		public static final Type<Camera> TYPE = new Type<>(id("camera"));
		public static final StreamCodec<FriendlyByteBuf, Camera> CODEC = StreamCodec.of((buf, p) -> {
			buf.writeBoolean(p.active);
			buf.writeDouble(p.x);
			buf.writeDouble(p.y);
			buf.writeDouble(p.z);
			buf.writeFloat(p.yaw);
			buf.writeFloat(p.pitch);
		}, buf -> new Camera(buf.readBoolean(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readFloat(), buf.readFloat()));

		public static Camera off() {
			return new Camera(false, 0, 0, 0, 0, 0);
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	// ----------------------------------------------------------------- client → server

	/** A player's intent: {@code action} with an optional option id ({@code -1} when none). */
	public record Intent(String action, int option) implements CustomPacketPayload {
		public static final String CONFIRM_REVEAL = "confirm_reveal";
		public static final String CAMERA_EXIT = "camera_exit";
		public static final String ADMIN = "admin:";
		public static final Type<Intent> TYPE = new Type<>(id("intent"));
		public static final StreamCodec<FriendlyByteBuf, Intent> CODEC = StreamCodec.of((buf, p) -> {
			buf.writeUtf(p.action, 64);
			buf.writeVarInt(p.option);
		}, buf -> new Intent(buf.readUtf(64), buf.readVarInt()));

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Mini-game result for the issued token. */
	public record MiniGameResult(UUID token, boolean won) implements CustomPacketPayload {
		public static final Type<MiniGameResult> TYPE = new Type<>(id("minigame_result"));
		public static final StreamCodec<FriendlyByteBuf, MiniGameResult> CODEC = StreamCodec.of((buf, p) -> {
			buf.writeUUID(p.token);
			buf.writeBoolean(p.won);
		}, buf -> new MiniGameResult(buf.readUUID(), buf.readBoolean()));

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Called once from the common entrypoint, before any send. */
	public static void register() {
		PayloadTypeRegistry.clientboundPlay().register(Hud.TYPE, Hud.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Reveal.TYPE, Reveal.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Lines.TYPE, Lines.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Terminal.TYPE, Terminal.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(MiniGame.TYPE, MiniGame.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Camera.TYPE, Camera.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Intent.TYPE, Intent.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(MiniGameResult.TYPE, MiniGameResult.CODEC);
	}
}

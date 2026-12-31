package com.projecthero.mod.waypoint;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

/**
 * v0.18.11 (user): "show this place or entity to these players until it is done". The general rule of the mod: whatever sends a
 * player somewhere shows the way with this.
 *
 * <pre>{@code
 * SoftMarks.show(players, level, "myquest:" + id, List.of(SoftMark.on(Icon.BOMB, bomb, name)), step, SoftMarks.UNTIL_DONE);
 * SoftMarks.done("myquest:" + id);
 * }</pre>
 *
 * Every source has one set of marks and one short line of what to do now; showing it again replaces both. Something that ticks
 * can give a time and show it again and again: then nothing stays behind when it stops ticking. World events don't call
 * this themselves, they fill in {@link com.projecthero.mod.event.EventInstance#guide}.
 */
public final class SoftMarks {
	public static final int UNTIL_DONE = 0;
	/** More than this many from one source is no help to anybody. */
	private static final int MOST = 16;

	/** What one source shows one player. {@code step} may be empty. */
	public record Group(String source, Component step, List<SoftMark> marks) {
	}

	private record Shown(ResourceKey<Level> dimension, Group group, long until) {
	}

	/** Server to client: everything there is to show now. */
	public record Payload(List<Group> groups) implements CustomPacketPayload {
		public static final Type<Payload> TYPE = new Type<>(ProjectHeroMod.id("soft_marks"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Payload> CODEC = StreamCodec.of((b, p) -> {
			b.writeVarInt(p.groups.size());
			for (Group g : p.groups) {
				b.writeUtf(g.source);
				ComponentSerialization.TRUSTED_STREAM_CODEC.encode(b, g.step);
				b.writeVarInt(g.marks.size());
				g.marks.forEach(m -> SoftMark.write(b, m));
			}
		}, b -> {
			List<Group> out = new ArrayList<>();
			for (int n = b.readVarInt(); n > 0; n--) {
				String source = b.readUtf();
				Component step = ComponentSerialization.TRUSTED_STREAM_CODEC.decode(b);
				List<SoftMark> marks = new ArrayList<>();
				for (int k = b.readVarInt(); k > 0; k--) {
					marks.add(SoftMark.read(b));
				}
				out.add(new Group(source, step, marks));
			}
			return new Payload(out);
		});

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	private static final Map<UUID, Map<String, Shown>> ALL = new HashMap<>();
	private static final Map<UUID, List<Group>> SENT = new HashMap<>();

	private SoftMarks() {
	}

	static void initialize() {
		PayloadTypeRegistry.playS2C().register(Payload.TYPE, Payload.CODEC);
		ServerPlayConnectionEvents.DISCONNECT.register((h, server) -> {
			ALL.remove(h.player.getUUID());
			SENT.remove(h.player.getUUID());
		});
	}

	static void clearSessionState() {
		ALL.clear();
		SENT.clear();
	}

	/**
	 * @param source who shows it, e.g. {@code "event:<id>"}: one set of marks each
	 * @param step   what to do now in a few words, small on the screen; or empty
	 * @param ticks  how long unless it is shown again, or {@link #UNTIL_DONE}
	 */
	public static void show(Collection<ServerPlayer> players, ServerLevel level, String source, List<SoftMark> marks, Component step, int ticks) {
		long until = ticks <= 0 ? Long.MAX_VALUE : level.getServer().getTickCount() + (long) ticks;
		Shown s = new Shown(level.dimension(), new Group(source, step == null ? Component.empty() : step, List.copyOf(marks.size() > MOST ? marks.subList(0, MOST) : marks)), until);
		for (ServerPlayer p : players) {
			ALL.computeIfAbsent(p.getUUID(), k -> new LinkedHashMap<>()).put(source, s);
		}
	}

	/** Done, for everybody. */
	public static void done(String source) {
		ALL.values().forEach(m -> m.remove(source));
	}

	public static void done(ServerPlayer p, String source) {
		Map<String, Shown> m = ALL.get(p.getUUID());
		if (m != null) {
			m.remove(source);
		}
	}

	/** What this player is shown right now, in the dimension they are in. */
	public static List<Group> shownTo(ServerPlayer p) {
		Map<String, Shown> m = ALL.get(p.getUUID());
		if (m == null || m.isEmpty()) {
			return List.of();
		}
		long now = p.server.getTickCount();
		m.values().removeIf(s -> s.until < now);
		return m.values().stream().filter(s -> s.dimension == p.level().dimension()).map(Shown::group).toList();
	}

	/** Four times a second: whoever has something new to see gets it. */
	static void send(MinecraftServer server) {
		if (ALL.isEmpty()) {
			return;
		}
		for (ServerPlayer p : server.getPlayerList().getPlayers()) {
			List<Group> now = shownTo(p);
			if (!now.equals(SENT.getOrDefault(p.getUUID(), List.of())) && ServerPlayNetworking.canSend(p, Payload.TYPE)) {
				SENT.put(p.getUUID(), now);
				ServerPlayNetworking.send(p, new Payload(now));
			}
		}
	}
}

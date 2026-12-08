package com.projecthero.mod.space.mars.trials;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** v0.18.2 Trials of Ares: the packets. */
public final class TrialsNet {
	private TrialsNet() {
	}

	/**
	 * What the player's HUD and arena show. Sent every 10 ticks and at once when something changes.
	 *
	 * @param phase   {@link TrialTeam.Phase} ordinal, or -1 (not in the Trials)
	 * @param ticks   ticks into that phase (the lift's clock)
	 * @param fight   the match's clock bar, 0..1, or -1 for none
	 * @param lava    blocks of lava over the floor
	 * @param excited 0..1: how wild the crowd is; -1: hushed
	 */
	public record Hud(int phase, int ticks, int slot, int match, Component title, boolean champion, int losses, float crowd, int marks, int online,
			int onLift, int countdown, boolean fallen, float fight, float storm, float lava, boolean collapsed, float excited) implements CustomPacketPayload {
		public static final Type<Hud> TYPE = new Type<>(ProjectHeroMod.id("mars_trials_hud"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Hud> CODEC = StreamCodec.of((b, p) -> {
			b.writeVarInt(p.phase + 1);
			b.writeVarInt(p.ticks);
			b.writeVarInt(p.slot);
			b.writeVarInt(p.match);
			ComponentSerialization.STREAM_CODEC.encode(b, p.title);
			b.writeBoolean(p.champion);
			b.writeVarInt(p.losses);
			b.writeFloat(p.crowd);
			b.writeVarInt(p.marks);
			b.writeVarInt(p.online);
			b.writeVarInt(p.onLift);
			b.writeVarInt(p.countdown);
			b.writeBoolean(p.fallen);
			b.writeFloat(p.fight);
			b.writeFloat(p.storm);
			b.writeFloat(p.lava);
			b.writeBoolean(p.collapsed);
			b.writeFloat(p.excited);
		}, b -> new Hud(b.readVarInt() - 1, b.readVarInt(), b.readVarInt(), b.readVarInt(), ComponentSerialization.STREAM_CODEC.decode(b), b.readBoolean(),
				b.readVarInt(), b.readFloat(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readBoolean(), b.readFloat(), b.readFloat(),
				b.readFloat(), b.readBoolean(), b.readFloat()));

		public static Hud none() {
			return new Hud(-1, 0, 0, 0, Component.empty(), false, 0, 0, 0, 0, 0, 0, false, -1, 0, 0, false, 0);
		}

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** The kidnapping's shared clock: {@code stage} ({@link Abduction.Stage} ordinal, -1 ends it), ticks into it, and who is dragged. */
	public record Scene(int stage, int elapsed, int slot, List<UUID> bodies, int skips, int needed) implements CustomPacketPayload {
		public static final Type<Scene> TYPE = new Type<>(ProjectHeroMod.id("mars_trials_scene"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Scene> CODEC = StreamCodec.of((b, p) -> {
			b.writeVarInt(p.stage + 1);
			b.writeVarInt(p.elapsed);
			b.writeVarInt(p.slot);
			b.writeCollection(p.bodies, (x, u) -> x.writeUUID(u));
			b.writeVarInt(p.skips);
			b.writeVarInt(p.needed);
		}, b -> new Scene(b.readVarInt() - 1, b.readVarInt(), b.readVarInt(), b.readCollection(ArrayList::new, x -> x.readUUID()), b.readVarInt(),
				b.readVarInt()));

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** A black fade: {@code in} ticks to black, {@code hold} black, {@code out} back. Covers every other move between rooms. */
	public record Fade(int in, int hold, int out) implements CustomPacketPayload {
		public static final Type<Fade> TYPE = new Type<>(ProjectHeroMod.id("mars_trials_fade"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Fade> CODEC = StreamCodec.of((b, p) -> {
			b.writeVarInt(p.in);
			b.writeVarInt(p.hold);
			b.writeVarInt(p.out);
		}, b -> new Fade(b.readVarInt(), b.readVarInt(), b.readVarInt()));

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Opens (or refreshes) the quartermaster's and warden's screen. */
	public record Menu(boolean shop, boolean open, int marks, int match, boolean champion, boolean canSkip, int skipVotes, int needed, boolean fighting, boolean leaving,
			List<Line> lines) implements CustomPacketPayload {
		/** One thing on sale: {@code action} is sent back to buy it; price -1: sold out / nothing to do. */
		public record Line(ItemStack icon, Component name, Component note, int price) {
		}

		public static final Type<Menu> TYPE = new Type<>(ProjectHeroMod.id("mars_trials_menu"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Menu> CODEC = StreamCodec.of((b, p) -> {
			b.writeBoolean(p.shop);
			b.writeBoolean(p.open);
			b.writeVarInt(p.marks);
			b.writeVarInt(p.match);
			b.writeBoolean(p.champion);
			b.writeBoolean(p.canSkip);
			b.writeVarInt(p.skipVotes);
			b.writeVarInt(p.needed);
			b.writeBoolean(p.fighting);
			b.writeBoolean(p.leaving);
			b.writeVarInt(p.lines.size());
			for (Line l : p.lines) {
				ItemStack.OPTIONAL_STREAM_CODEC.encode(b, l.icon);
				ComponentSerialization.STREAM_CODEC.encode(b, l.name);
				ComponentSerialization.STREAM_CODEC.encode(b, l.note);
				b.writeVarInt(l.price + 1);
			}
		}, b -> {
			boolean shop = b.readBoolean(), open = b.readBoolean();
			int marks = b.readVarInt(), match = b.readVarInt();
			boolean champion = b.readBoolean(), canSkip = b.readBoolean();
			int votes = b.readVarInt(), needed = b.readVarInt();
			boolean fighting = b.readBoolean(), leaving = b.readBoolean();
			int n = b.readVarInt();
			List<Line> lines = new ArrayList<>();
			for (int i = 0; i < n; i++) {
				lines.add(new Line(ItemStack.OPTIONAL_STREAM_CODEC.decode(b), ComponentSerialization.STREAM_CODEC.decode(b),
						ComponentSerialization.STREAM_CODEC.decode(b), b.readVarInt() - 1));
			}
			return new Menu(shop, open, marks, match, champion, canSkip, votes, needed, fighting, leaving, lines);
		});

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public enum Action {
		/** The client has drawn the new place (hidden behind the black): the group's scene may go on. */
		READY,
		/** Vote to skip the drag. */
		SKIP_SCENE, BUY, SURRENDER, KEEP_FIGHTING, SKIP_MATCH
	}

	public record Act(Action action, int arg) implements CustomPacketPayload {
		public static final Type<Act> TYPE = new Type<>(ProjectHeroMod.id("mars_trials_act"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Act> CODEC = StreamCodec.of((b, p) -> {
			b.writeEnum(p.action);
			b.writeVarInt(p.arg);
		}, b -> new Act(b.readEnum(Action.class), b.readVarInt()));

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	static void initialize() {
		PayloadTypeRegistry.playS2C().register(Hud.TYPE, Hud.CODEC);
		PayloadTypeRegistry.playS2C().register(Scene.TYPE, Scene.CODEC);
		PayloadTypeRegistry.playS2C().register(Fade.TYPE, Fade.CODEC);
		PayloadTypeRegistry.playS2C().register(Menu.TYPE, Menu.CODEC);
		PayloadTypeRegistry.playC2S().register(Act.TYPE, Act.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Act.TYPE, (p, ctx) -> Trials.act(ctx.player(), p.action(), p.arg()));
	}

	static void send(ServerPlayer p, CustomPacketPayload payload) {
		if (p.connection != null && ServerPlayNetworking.canSend(p, payload.type())) {
			ServerPlayNetworking.send(p, payload);
		}
	}
}

package com.projecthero.mod.rogue;

import java.util.List;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.hero.PowerSuppression;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/** v0.18.5 Rogue's packets: meters, the flash, the glimpse glow and the psyche wheel. */
public final class RogueNet {
	private RogueNet() {
	}

	/** To her: one target's Absorb Meter (0..100) and how often she filled it lately (3 = it gives nothing for a while). */
	public record MeterPayload(int entity, float value, int fills) implements CustomPacketPayload {
		public static final Type<MeterPayload> TYPE = new Type<>(ProjectHeroMod.id("rogue_meter"));
		public static final StreamCodec<RegistryFriendlyByteBuf, MeterPayload> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, MeterPayload::entity,
				ByteBufCodecs.FLOAT, MeterPayload::value, ByteBufCodecs.VAR_INT, MeterPayload::fills, MeterPayload::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** To everyone near: the drained body flashes over her ({@code total} = the long Total Drain one). */
	public record FlashPayload(int rogue, int victim, int colour, boolean total) implements CustomPacketPayload {
		public static final Type<FlashPayload> TYPE = new Type<>(ProjectHeroMod.id("rogue_flash"));
		public static final StreamCodec<RegistryFriendlyByteBuf, FlashPayload> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, FlashPayload::rogue,
				ByteBufCodecs.VAR_INT, FlashPayload::victim, ByteBufCodecs.INT, FlashPayload::colour, ByteBufCodecs.BOOL, FlashPayload::total, FlashPayload::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** To her: these glow for her alone for a while (a mob's or boss's memory). */
	public record GlimpsePayload(List<Integer> entities, int ticks) implements CustomPacketPayload {
		public static final Type<GlimpsePayload> TYPE = new Type<>(ProjectHeroMod.id("rogue_glimpse"));
		public static final StreamCodec<RegistryFriendlyByteBuf, GlimpsePayload> CODEC = StreamCodec.composite(
				ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(256)), GlimpsePayload::entities, ByteBufCodecs.VAR_INT, GlimpsePayload::ticks, GlimpsePayload::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** To her: open the psyche wheel (Shift+V, or a Total Drain's choice). */
	public record WheelPayload() implements CustomPacketPayload {
		public static final Type<WheelPayload> TYPE = new Type<>(ProjectHeroMod.id("rogue_wheel"));
		public static final StreamCodec<RegistryFriendlyByteBuf, WheelPayload> CODEC = StreamCodec.unit(new WheelPayload());

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** From her wheel: {@link #SELECT} a move for C, {@link #LET_GO} of a psyche, {@link #KEEP} one a Total Drain offers. */
	public record PsychePayload(int action, String id) implements CustomPacketPayload {
		public static final int SELECT = 0, LET_GO = 1, KEEP = 2;
		public static final Type<PsychePayload> TYPE = new Type<>(ProjectHeroMod.id("rogue_psyche"));
		public static final StreamCodec<RegistryFriendlyByteBuf, PsychePayload> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, PsychePayload::action,
				ByteBufCodecs.STRING_UTF8, PsychePayload::id, PsychePayload::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	static void initialize() {
		PayloadTypeRegistry.playS2C().register(MeterPayload.TYPE, MeterPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(FlashPayload.TYPE, FlashPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(GlimpsePayload.TYPE, GlimpsePayload.CODEC);
		PayloadTypeRegistry.playS2C().register(WheelPayload.TYPE, WheelPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(PsychePayload.TYPE, PsychePayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(PsychePayload.TYPE, (payload, c) -> {
			ServerPlayer p = c.player();
			if (!Rogue.hasPower(p) || PowerSuppression.refuse(p)) {
				return;
			}
			switch (payload.action()) {
				case PsychePayload.SELECT -> RogueSteal.select(p, payload.id());
				case PsychePayload.LET_GO -> RogueSteal.letGo(p, payload.id());
				case PsychePayload.KEEP -> {
					RogueState s = Rogue.peek(p);
					if (s != null && s.offer.contains(payload.id())) {
						if (!RogueSteal.keep(p, payload.id(), s.offerFrom)) {
							Rogue.say(p, "message.projecthero.rogue.psyches_full", net.minecraft.ChatFormatting.GRAY, RogueConfig.PSYCHE_SLOTS);
						}
					}
				}
				default -> {
				}
			}
		});
	}

	static void meter(ServerPlayer p, LivingEntity e, float value, int fills) {
		if (ServerPlayNetworking.canSend(p, MeterPayload.TYPE)) {
			ServerPlayNetworking.send(p, new MeterPayload(e.getId(), value, fills));
		}
	}

	static void flash(ServerPlayer p, LivingEntity victim, int colour, boolean total) {
		FlashPayload f = new FlashPayload(p.getId(), victim.getId(), colour, total);
		for (ServerPlayer o : PlayerLookup.tracking(p)) {
			if (o != p && ServerPlayNetworking.canSend(o, FlashPayload.TYPE)) {
				ServerPlayNetworking.send(o, f);
			}
		}
		if (ServerPlayNetworking.canSend(p, FlashPayload.TYPE)) {
			ServerPlayNetworking.send(p, f);
		}
	}

	static void glimpse(ServerPlayer p, List<Integer> ids, int ticks) {
		if (!ids.isEmpty() && ServerPlayNetworking.canSend(p, GlimpsePayload.TYPE)) {
			ServerPlayNetworking.send(p, new GlimpsePayload(ids.size() > 256 ? ids.subList(0, 256) : ids, ticks));
		}
	}

	static void openWheel(ServerPlayer p) {
		if (ServerPlayNetworking.canSend(p, WheelPayload.TYPE)) {
			ServerPlayNetworking.send(p, new WheelPayload());
		}
	}
}

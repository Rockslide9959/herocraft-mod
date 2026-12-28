package com.projecthero.mod.network;

import java.util.List;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Server &rarr; client: the list of Iron Man suits the player can currently call (spec "changes 9").
 * Sent when the player presses the call-armour key unarmoured; the client opens the selection screen.
 * Each option carries where the suit is ({@link Source}), its live charge / integrity, and how far
 * away it is, so the player can make an informed pick.
 */
public record IronManSuitListPayload(List<Option> options) implements CustomPacketPayload {
	/** 0 = a bound Suit Platform (possibly in an unloaded chunk), 1 = fully in the player's inventory. */
	public record Option(String suitId, int source, float energyFrac, float integrityFrac, int distance, int cost, String from, int way) {
		/** v0.18.11: {@code cost} (percent), {@code from} (dimension) and {@code way} are only used by {@link #SOURCE_ABROAD}. */
		public Option(String suitId, int source, float energyFrac, float integrityFrac, int distance) {
			this(suitId, source, energyFrac, integrityFrac, distance, 0, "", 0);
		}
	}

	public static final int SOURCE_PLATFORM = 0;
	public static final int SOURCE_INVENTORY = 1;
	/** v0.14.27 (Sneak+C picker only): Iron Man pieces carried in the pack -- picking it sends them home to a platform. */
	public static final int SOURCE_SEND_BACK = 2;
	/** v0.17.7 (user, Micro-Repeaters picker only): a suit of yours standing in Sentry Mode -- picking it calls it back. */
	public static final int SOURCE_SENTRY = 3;
	/** v0.18.11 (user; the client's answer only, never listed): right-click on a {@link #SOURCE_SENTRY} card -- it flies home to a Suit Platform. */
	public static final int SOURCE_SEND_HOME = 4;
	/** v0.18.11 (user): the Mk XIII in another dimension. {@code way}: 0 = through the sky, 1 = through a Nether portal, 2 = both. */
	public static final int SOURCE_ABROAD = 5;
	/** v0.18.11 (user): a suit is worn -- this parked one flies here and they change over. */
	public static final int SOURCE_SWAP = 6;

	/** v0.18.11 (user): in a chest or any other container. */
	public static final int SOURCE_STORED = 7;

	public static final CustomPacketPayload.Type<IronManSuitListPayload> TYPE =
			new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(ProjectHeroMod.MOD_ID, "iron_man_suit_list"));

	public static final StreamCodec<RegistryFriendlyByteBuf, IronManSuitListPayload> CODEC =
			StreamCodec.ofMember(IronManSuitListPayload::write, IronManSuitListPayload::read);

	private static void write(IronManSuitListPayload payload, RegistryFriendlyByteBuf buf) {
		buf.writeVarInt(payload.options.size());
		for (Option o : payload.options) {
			buf.writeUtf(o.suitId());
			buf.writeVarInt(o.source());
			buf.writeFloat(o.energyFrac());
			buf.writeFloat(o.integrityFrac());
			buf.writeVarInt(o.distance());
			buf.writeVarInt(o.cost());
			buf.writeUtf(o.from());
			buf.writeVarInt(o.way());
		}
	}

	private static IronManSuitListPayload read(RegistryFriendlyByteBuf buf) {
		int n = buf.readVarInt();
		java.util.ArrayList<Option> out = new java.util.ArrayList<>(n);
		for (int i = 0; i < n; i++) {
			out.add(new Option(buf.readUtf(), buf.readVarInt(), buf.readFloat(), buf.readFloat(), buf.readVarInt(), buf.readVarInt(), buf.readUtf(),
					buf.readVarInt()));
		}
		return new IronManSuitListPayload(out);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}

package com.projecthero.mod.network;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Client -&gt; server Iron Man gestures that are not one of the six universal ability slots:
 * toggling repulsor flight and summoning a suit, both driven by a double-tap of the vanilla jump key
 * (mirroring Thor's flight input, so no new keybind is introduced). Everything is re-validated
 * server-side ({@link com.projecthero.mod.ironman.IronManFlight} /
 * {@link com.projecthero.mod.ironman.suit.IronManSuitCall}).
 */
public record IronManActionPayload(Action action) implements CustomPacketPayload {
	public enum Action {
		TOGGLE_FLIGHT,
		SUMMON_SUIT,
		/** "changes 19": open / close the worn helmet's faceplate (H key). */
		TOGGLE_FACEPLATE,
		/** v0.17.7 round 2 (user): the Mk IV Hydro Boost -- two sprint-key presses while sprint-flying underwater. */
		HYDRO_BOOST,
		/** v0.17.7 (user): the Mk V's hold-H choice -- fold into the attache case / cloak / decloak. */
		MK5_SUITCASE,
		MK5_CLOAK,
		MK5_DECLOAK,
		/** v0.17.7 Mk VI round (user): the Mk VI's hold-H choice -- fold into the attache case / step out into Sentry Mode. */
		MK6_SUITCASE,
		MK6_SENTRY,
		/** v0.18.11 (user): the H key's edges ({@code IronManHKey}): pressed, pressed while sneaking, let go, let go without counting as a tap. */
		H_DOWN,
		H_DOWN_SNEAK,
		H_UP,
		H_CANCEL,
		/** v0.18.11 (user): the Mk XII's hold-H choice, Sentry Mode (its Cloak is the Mk V's: {@link #MK5_CLOAK}, {@link #MK5_DECLOAK}). */
		MK12_SENTRY,
		/** v0.18.11 (user): the Mk XII's third choice, Nanotech: the suit folds into the unit on the chest. */
		MK12_NANOTECH
	}

	public static final CustomPacketPayload.Type<IronManActionPayload> TYPE =
			new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(ProjectHeroMod.MOD_ID, "iron_man_action"));

	public static final StreamCodec<RegistryFriendlyByteBuf, IronManActionPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.idMapper(i -> Action.values()[i], Action::ordinal), IronManActionPayload::action,
			IronManActionPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}

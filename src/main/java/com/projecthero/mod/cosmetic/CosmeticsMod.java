package com.projecthero.mod.cosmetic;

import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.8 (user): the comma menu's Armour and Title pages, server side. Both settings are player attachments: saved with the
 * player, kept through death, synced to the player and everyone tracking them (so other players see the armour faded or hidden
 * and the title on the name tag). Nothing here is a static collection, so {@code ServerStateReset} has nothing to clear.
 */
public final class CosmeticsMod {
	/** How the player's armour looks (see {@link ArmourLook}); absent = drawn as normal. */
	public static final AttachmentType<ArmourLook> ARMOUR_LOOK = AttachmentRegistry.create(ProjectHeroMod.id("armour_look"),
			b -> b.persistent(ArmourLook.CODEC).copyOnDeath().syncWith(ArmourLook.STREAM_CODEC.cast(), AttachmentSyncPredicate.all()));

	/** Client to server: the Armour page's new setting. */
	public record SetArmourLook(ArmourLook look) implements CustomPacketPayload {
		public static final Type<SetArmourLook> TYPE = new Type<>(ProjectHeroMod.id("set_armour_look"));
		public static final StreamCodec<FriendlyByteBuf, SetArmourLook> CODEC = ArmourLook.STREAM_CODEC.map(SetArmourLook::new, SetArmourLook::look);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Client to server: wear this title ("" = None). */
	public record SelectTitle(String id) implements CustomPacketPayload {
		public static final Type<SelectTitle> TYPE = new Type<>(ProjectHeroMod.id("select_title"));
		public static final StreamCodec<FriendlyByteBuf, SelectTitle> CODEC = ByteBufCodecs.stringUtf8(64).map(SelectTitle::new, SelectTitle::id).cast();

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	private CosmeticsMod() {
	}

	public static void initialize() {
		HeroTitles.ALL.size(); // registers the title attachment
		PayloadTypeRegistry.playC2S().register(SetArmourLook.TYPE, SetArmourLook.CODEC);
		PayloadTypeRegistry.playC2S().register(SelectTitle.TYPE, SelectTitle.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(SetArmourLook.TYPE, (payload, ctx) -> setLook(ctx.player(), payload.look()));
		ServerPlayNetworking.registerGlobalReceiver(SelectTitle.TYPE, (payload, ctx) -> HeroTitles.select(ctx.player(), payload.id()));
	}

	public static ArmourLook look(Player p) {
		return p.getAttachedOrElse(ARMOUR_LOOK, ArmourLook.DEFAULT);
	}

	/** Server: store (and so sync) the player's armour look. The default is stored as "nothing attached". */
	public static void setLook(ServerPlayer p, ArmourLook look) {
		if (look.isDefault()) {
			if (p.hasAttached(ARMOUR_LOOK)) {
				p.removeAttached(ARMOUR_LOOK);
			}
		} else if (!look.equals(p.getAttached(ARMOUR_LOOK))) {
			p.setAttached(ARMOUR_LOOK, look);
		}
	}
}

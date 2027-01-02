package com.projecthero.mod.ironman.suit;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ironman.data.StarkSentryRegistry;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.SentryLend;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;

/**
 * v0.18.12: the suits the HUD of somebody in a suit lists: theirs that are in Sentry Mode (user: "only show armours that are in sentry mode"),
 * and theirs that another player wears (user: "i would like to be able to see suits like that in my iron man hud please even if im wearing
 * another armour"), in the same dimension. None that is racked, in a chest, flying home or on a pet, and no Mk I, II or IV left standing.
 * Looked up once a second, and sent to them only.
 */
public record HudSuits(List<Row> rows) {
	/** One suit, and the name of the player who wears it ("" in Sentry Mode). */
	public record Row(String suitId, BlockPos pos, String wearer) {
		static final StreamCodec<RegistryFriendlyByteBuf, Row> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Row::suitId,
				BlockPos.STREAM_CODEC, Row::pos, ByteBufCodecs.STRING_UTF8, Row::wearer, Row::new);
	}

	public static final HudSuits NONE = new HudSuits(List.of());
	public static final StreamCodec<RegistryFriendlyByteBuf, HudSuits> STREAM_CODEC = Row.STREAM_CODEC.apply(ByteBufCodecs.list()).map(HudSuits::new, HudSuits::rows);
	private static final int EVERY = 20;

	/** Every tick, for everybody. */
	public static void tick(ServerPlayer p) {
		if ((p.tickCount + p.getId()) % EVERY != 0) {
			return;
		}
		HudSuits now = p.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof com.projecthero.mod.ironman.item.IronManArmorItem ? find(p) : NONE;
		if (!now.equals(p.getAttachedOrElse(ModAttachments.HUD_SUITS, NONE))) {
			if (now.rows.isEmpty()) {
				p.removeAttached(ModAttachments.HUD_SUITS);
			} else {
				p.setAttached(ModAttachments.HUD_SUITS, now);
			}
		}
	}

	/** Those somebody wears first, then the nearest first. */
	public static HudSuits find(ServerPlayer p) {
		List<Row> rows = new ArrayList<>();
		for (StarkSentryRegistry.Entry e : StarkSentryRegistry.get(p.server).ownedBy(p.getUUID())) {
			if (e.dimension() != p.level().dimension() || IronManSuits.byId(e.suitId()) == null) {
				continue;
			}
			IronManSentryEntity s = p.serverLevel().getEntity(e.sentry()) instanceof IronManSentryEntity x ? x : null;
			if (s != null && s.phase() == IronManSentryEntity.PHASE_LEND) {
				if (s.stepKind() == IronManSentryEntity.STEP_LENT && p.serverLevel().getEntity(s.stepperId()) instanceof ServerPlayer who) {
					rows.add(new Row(e.suitId(), who.blockPosition(), SentryLend.who(who).getString()));
				}
			} else if (e.dock().isEmpty() && (s == null || s.phase() != IronManSentryEntity.PHASE_HOME)) { // (with a dock it is flying home)
				rows.add(new Row(e.suitId(), s == null ? e.pos() : s.blockPosition(), ""));
			}
		}
		rows.sort(Comparator.comparing((Row r) -> r.wearer.isEmpty()).thenComparingDouble(r -> r.pos.distSqr(p.blockPosition())));
		return new HudSuits(List.copyOf(rows));
	}
}

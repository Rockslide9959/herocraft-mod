package com.projecthero.mod.ironman.suit;

import java.util.Objects;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ironman.crate.StandingSuitEntity;
import com.projecthero.mod.ironman.data.StarkPlatformRegistry;
import com.projecthero.mod.ironman.data.StarkSentryRegistry;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.storage.StorageCall;
import com.projecthero.mod.ironman.storage.StoredSuits;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;

/**
 * v0.18.12 (user picked it for the HUD): the nearest other Iron Man suit of somebody in a suit, in the same dimension: one that stands, flies,
 * is racked, or lies in a chest. Not one somebody else wears, and not what they carry. Looked up once a second, and sent to them only.
 */
public record NearestSuit(String suitId, BlockPos pos) {
	public static final StreamCodec<RegistryFriendlyByteBuf, NearestSuit> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, NearestSuit::suitId,
			BlockPos.STREAM_CODEC, NearestSuit::pos, NearestSuit::new);
	private static final int EVERY = 20;
	private static final double STANDING_RANGE = 128.0;

	/** Every tick, for everybody. */
	public static void tick(ServerPlayer p) {
		if ((p.tickCount + p.getId()) % EVERY != 0) {
			return;
		}
		NearestSuit now = p.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof com.projecthero.mod.ironman.item.IronManArmorItem ? find(p) : null;
		if (!Objects.equals(now, p.getAttached(ModAttachments.NEAREST_SUIT))) {
			if (now == null) {
				p.removeAttached(ModAttachments.NEAREST_SUIT);
			} else {
				p.setAttached(ModAttachments.NEAREST_SUIT, now);
			}
		}
	}

	/** The nearest one, or null. */
	public static NearestSuit find(ServerPlayer p) {
		NearestSuit best = null;
		for (StarkSentryRegistry.Entry e : StarkSentryRegistry.get(p.server).ownedBy(p.getUUID())) {
			if (e.dimension() == p.level().dimension()) {
				IronManSentryEntity s = p.serverLevel().getEntity(e.sentry()) instanceof IronManSentryEntity x ? x : null;
				if (s == null || s.phase() != IronManSentryEntity.PHASE_LEND) {
					best = nearer(p, best, e.suitId(), s == null ? e.pos() : s.blockPosition());
				}
			}
		}
		for (StarkPlatformRegistry.Entry e : StarkPlatformRegistry.get(p.server).racksOf(p.getUUID())) {
			if (e.dimension() == p.level().dimension() && e.pieceMask() == 15) {
				best = nearer(p, best, e.suitId(), e.blockPos());
			}
		}
		for (StoredSuits.Note n : StorageCall.in(p, p.serverLevel())) {
			if (n.whole()) {
				best = nearer(p, best, n.suitId(), n.at().pos());
			}
		}
		for (StandingSuitEntity s : p.serverLevel().getEntitiesOfClass(StandingSuitEntity.class, p.getBoundingBox().inflate(STANDING_RANGE),
				s -> p.getUUID().equals(s.ownerId()))) {
			best = nearer(p, best, s.suitId(), s.blockPosition());
		}
		return best;
	}

	private static NearestSuit nearer(ServerPlayer p, NearestSuit best, String suitId, BlockPos at) {
		return IronManSuits.byId(suitId) != null && (best == null || at.distSqr(p.blockPosition()) < best.pos.distSqr(p.blockPosition())) ? new NearestSuit(suitId, at.immutable()) : best;
	}
}

package com.projecthero.mod.shangchi.rings;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.projecthero.mod.shangchi.RingColour;
import com.projecthero.mod.shangchi.ShangChi;
import com.projecthero.mod.shangchi.data.ShangAttachments;
import com.projecthero.mod.shangchi.data.ShangState;

import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Shang-Chi: the heaps of rings lying in a world, whose they are and what colour. Everyone there sees them, also while their owner is
 * far off or in another dimension. Never saved: the heap itself is kept with its owner ({@link ShangState#pileIn}) and is back when he is.
 */
public final class RingHeaps {
	public record Heap(UUID owner, Vec3 at, int colour) {
		static final StreamCodec<RegistryFriendlyByteBuf, Heap> CODEC = StreamCodec.of((buf, h) -> {
			UUIDUtil.STREAM_CODEC.encode(buf, h.owner);
			Ring.vec(buf, h.at);
			buf.writeInt(h.colour);
		}, buf -> new Heap(UUIDUtil.STREAM_CODEC.decode(buf), Ring.vec(buf), buf.readInt()));
	}

	public static final StreamCodec<RegistryFriendlyByteBuf, List<Heap>> CODEC = Heap.CODEC.apply(ByteBufCodecs.list());

	private RingHeaps() {
	}

	public static List<Heap> in(Level level) {
		return level.getAttachedOrElse(ShangAttachments.HEAPS, List.of());
	}

	/** His heap, as his state says it is (none: nothing happens). */
	public static void put(ServerPlayer p) {
		ShangState s = ShangChi.peek(p);
		if (s == null || !s.hasPower || !s.rings || s.pileIn.isEmpty()) {
			return;
		}
		Heap h = new Heap(p.getUUID(), new Vec3(s.pileX, s.pileY, s.pileZ), RingColour.of(p));
		for (ServerLevel l : p.server.getAllLevels()) {
			boolean here = l.dimension().location().toString().equals(s.pileIn);
			change(l, p.getUUID(), here ? h : null);
		}
	}

	public static void remove(ServerPlayer p) {
		for (ServerLevel l : p.server.getAllLevels()) {
			change(l, p.getUUID(), null);
		}
	}

	private static void change(ServerLevel l, UUID owner, Heap h) {
		List<Heap> old = in(l);
		if (h == null && old.stream().noneMatch(o -> o.owner.equals(owner)) || h != null && old.contains(h)) {
			return;
		}
		List<Heap> n = new ArrayList<>(old);
		n.removeIf(o -> o.owner.equals(owner));
		if (h != null) {
			n.add(h);
		}
		l.setAttached(ShangAttachments.HEAPS, List.copyOf(n));
	}
}

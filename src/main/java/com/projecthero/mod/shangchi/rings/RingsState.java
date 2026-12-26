package com.projecthero.mod.shangchi.rings;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

/**
 * v0.18.11 Shang-Chi: where the Ten Rings are. Always ten, each one {@link Ring}: they can't be lost or doubled, because there is nothing
 * to lose (no ring is an entity). Synced to everyone who sees him and never saved: after a log-out or a death they are simply on his arms.
 * Rings 0-4 are the right arm's from the wrist up, 5-9 the left arm's. Only {@link Rings} changes it.
 */
public final class RingsState {
	public static final int COUNT = 10, PER_ARM = 5;
	final Ring[] rings = new Ring[COUNT];
	final List<RingShape> shapes = new ArrayList<>();

	public RingsState() {
		java.util.Arrays.fill(rings, Ring.ON_ARM);
	}

	RingsState copy() {
		RingsState n = new RingsState();
		System.arraycopy(rings, 0, n.rings, 0, COUNT);
		n.shapes.addAll(shapes);
		return n;
	}

	public Ring ring(int i) {
		return rings[i];
	}

	public List<RingShape> shapes() {
		return shapes;
	}

	public RingShape shape(int kind) {
		for (RingShape s : shapes) {
			if (s.kind() == kind) {
				return s;
			}
		}
		return null;
	}

	/** The construct from the Ring Wheel that is out, or null. */
	public RingShape construct() {
		for (RingShape s : shapes) {
			if (RingShape.construct(s.kind())) {
				return s;
			}
		}
		return null;
	}

	public int onArms() {
		int n = 0;
		for (Ring r : rings) {
			n += r.home() ? 1 : 0;
		}
		return n;
	}

	void put(RingShape s) {
		shapes.removeIf(o -> o.kind() == s.kind());
		shapes.add(s);
	}

	public static final StreamCodec<RegistryFriendlyByteBuf, RingsState> CODEC = StreamCodec.of((buf, s) -> {
		for (Ring r : s.rings) {
			r.write(buf);
		}
		buf.writeByte(s.shapes.size());
		s.shapes.forEach(sh -> sh.write(buf));
	}, buf -> {
		RingsState s = new RingsState();
		for (int i = 0; i < COUNT; i++) {
			s.rings[i] = Ring.read(buf);
		}
		int n = buf.readByte();
		for (int i = 0; i < n; i++) {
			s.shapes.add(RingShape.read(buf));
		}
		return s;
	});
}

package com.projecthero.mod.shangchi.rings;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Shang-Chi: something several rings make together (at most one of each kind at a time).
 *
 * @param at    when it began
 * @param until when it ends by itself (0 = when something ends it)
 * @param a     the chain's hook / a cage's, wheel's or saw's middle / a bridge's start
 * @param b     the way it goes (a unit vector, or the wheel's and saw's speed)
 * @param ent   the entity it holds on to (-1 = none)
 * @param val   chain: ticks until the hook lands; bridge: its length; others: a size
 * @param n     how many rings it was made of
 */
public record RingShape(int kind, long at, long until, Vec3 a, Vec3 b, int ent, float val, int n) {
	/** The rings hooked one into the next: the swing, and the grapple that pulls him. */
	public static final int SWING = 1, PULL = 2;
	/** The hook that pulls a creature or an item to him. */
	public static final int REEL = 3;
	public static final int WHIP = 4, CHARGE = 5, SHIELD = 6, STILTS = 7, PLATFORM = 8, CAGE = 9, GIANT = 10, SAW = 11, GAUNTLETS = 12, DRAGON = 13;
	/** Rings that hang in the world ({@link Ring#PLACED}); the shape only says so. */
	public static final int BRIDGE = 14, LADDER = 15, LAUNCHER = 16;

	/** Constructs of the second round: the spinning cone he flies behind, the barrel, the disc swung overhead, the six that shoot, the whirl. */
	public static final int DRILL = 17, CANNON = 18, HAMMER = 19, SENTRIES = 20, STORM = 21;
	/** Moves: fanned out round him, a beam round each forearm, all on his leg, a whip in each hand, five lodged in a creature. */
	public static final int FAN = 22, BEAMS = 23, LEG = 24, SPIN = 25, LODGE = 26;
	/**
	 * All ten up against the other Earth ({@code RingSky}); {@code a}: high over him, where they grow into circles as wide as a village. The only
	 * time they are ever wider than a block (the user's own exception): each client draws those by itself, these ten wait up there unseen.
	 */
	public static final int SKY = 27;

	public RingShape val(float v) {
		return new RingShape(kind, at, until, a, b, ent, v, n);
	}

	/** Made of {@code count} rings from now on. */
	public RingShape rings(int count) {
		return new RingShape(kind, at, until, a, b, ent, val, count);
	}

	public RingShape at(Vec3 na, Vec3 nb) {
		return new RingShape(kind, at, until, na, nb, ent, val, n);
	}

	public static boolean chain(int kind) {
		return kind == SWING || kind == PULL || kind == REEL;
	}

	/** The ones V makes (V again ends them). */
	public static boolean construct(int kind) {
		return kind >= STILTS && kind != DRAGON && kind <= STORM;
	}

	void write(RegistryFriendlyByteBuf buf) {
		buf.writeByte(kind);
		buf.writeVarLong(at);
		buf.writeVarLong(until);
		Ring.vec(buf, a);
		Ring.vec(buf, b);
		buf.writeVarInt(ent + 1);
		buf.writeFloat(val);
		buf.writeByte(n);
	}

	static RingShape read(RegistryFriendlyByteBuf buf) {
		return new RingShape(buf.readByte(), buf.readVarLong(), buf.readVarLong(), Ring.vec(buf), Ring.vec(buf), buf.readVarInt() - 1, buf.readFloat(), buf.readByte());
	}
}

package com.projecthero.mod.symbiote.trial;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * v0.18.11: where a player was when a Symbiote pulled them into their own mind ({@link SymbioteTrial}), and how hungry they were. Saved on
 * the player, so a crash or a log-out in the middle still brings them home.
 */
public record TrialReturn(String dimension, double x, double y, double z, float yRot, float xRot, int food, float saturation) {
	public static final Codec<TrialReturn> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.STRING.fieldOf("dimension").forGetter(TrialReturn::dimension),
			Codec.DOUBLE.fieldOf("x").forGetter(TrialReturn::x),
			Codec.DOUBLE.fieldOf("y").forGetter(TrialReturn::y),
			Codec.DOUBLE.fieldOf("z").forGetter(TrialReturn::z),
			Codec.FLOAT.fieldOf("yRot").forGetter(TrialReturn::yRot),
			Codec.FLOAT.fieldOf("xRot").forGetter(TrialReturn::xRot),
			Codec.INT.optionalFieldOf("food", 20).forGetter(TrialReturn::food),
			Codec.FLOAT.optionalFieldOf("saturation", 5f).forGetter(TrialReturn::saturation)).apply(i, TrialReturn::new));
}

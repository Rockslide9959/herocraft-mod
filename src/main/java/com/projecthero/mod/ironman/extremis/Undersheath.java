package com.projecthero.mod.ironman.extremis;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManIntegrity;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.ability.EraOneMk34Access;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: "he presses N to put on the inner suit"): the inner lining of the Mk XVI, kept in Tony Stark's bones by the virus. It comes out
 * of his skin and goes back in ({@link #progress} is all the look needs), protects him lightly, and is never an item or in an armour slot.
 * R is a weak repulsor and X a boosted jump, whenever no Iron Man suit is over it.
 */
public final class Undersheath {
	/** Ticks out of the skin, back in, and either way in a fight. */
	public static final int OUT_TICKS = 24, IN_TICKS = 20, QUICK_TICKS = 14;
	public static final double ARMOUR = 10;
	/** Resistance level, as in {@code SuitDefence}. */
	public static final int RESISTANCE = 1;
	public static final float BLAST_DAMAGE = 9f;
	public static final double BLAST_RANGE = 24;
	public static final int BLAST_COOLDOWN = 16, JUMP_COOLDOWN = 30;
	public static final double JUMP_UP = 1.15, JUMP_AHEAD = 0.7;
	/** Cooldown keys, stored with the Mk XVI's. */
	public static final String BLAST = "sheath_blast", JUMP = "sheath_jump";

	private static final AttributeModifier PLATING = new AttributeModifier(ProjectHeroMod.id("extremis_undersheath"), ARMOUR, AttributeModifier.Operation.ADD_VALUE);

	/** Out or in, since when (game time), and how long the change takes. */
	public record State(boolean out, long since, int ticks) {
		public static final Codec<State> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.BOOL.fieldOf("out").forGetter(State::out),
				Codec.LONG.fieldOf("since").forGetter(State::since), Codec.INT.fieldOf("ticks").forGetter(State::ticks)).apply(i, State::new));
		public static final StreamCodec<RegistryFriendlyByteBuf, State> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, State::out, ByteBufCodecs.VAR_LONG,
				State::since, ByteBufCodecs.VAR_INT, State::ticks, State::new);
	}

	/** Absent = in. Not kept through death. */
	public static final AttachmentType<State> STATE = AttachmentRegistry.create(ProjectHeroMod.id("extremis_undersheath"),
			b -> b.persistent(State.CODEC).syncWith(State.STREAM_CODEC, AttachmentSyncPredicate.all()));

	private Undersheath() {
	}

	static void initialize() {
	}

	// ------------------------------------------------------------------ either side

	/** 0 = all of it in his bones, 1 = all over him. */
	public static float progress(Player p, float partial) {
		State s = p.getAttached(STATE);
		if (s == null) {
			return 0f;
		}
		float k = Mth.clamp((p.level().getGameTime() - s.since() + partial) / Math.max(1, s.ticks()), 0f, 1f);
		return s.out() ? k : 1f - k;
	}

	/** Out, or on its way out. */
	public static boolean out(Player p) {
		State s = p.getAttached(STATE);
		return s != null && s.out();
	}

	/** All over him: it protects. */
	public static boolean on(Player p) {
		return out(p) && progress(p, 0f) >= 1f;
	}

	/** Are R and X the inner suit's? */
	public static boolean ownsKeys(Player p) {
		return out(p) && TonyStark.hasPower(p) && !IronManArmor.wearingAnyIronMan(p);
	}

	// ------------------------------------------------------------------ server

	/** Out of the skin or back in, from however far it is. */
	public static void set(ServerPlayer p, boolean out) {
		if (out(p) == out) {
			return;
		}
		int ticks = !IronManIntegrity.outOfCombat(p) ? QUICK_TICKS : out ? OUT_TICKS : IN_TICKS;
		float k = progress(p, 0f);
		p.setAttached(STATE, new State(out, p.level().getGameTime() - Math.round((out ? k : 1f - k) * ticks), ticks));
		IronManSounds.play(p, IronManSounds.CASE_UNFOLD, 0.6f, out ? 1.5f : 1.2f);
	}

	/** One tick for this player, from {@link Extremis}. */
	static void tick(ServerPlayer p) {
		State s = p.getAttached(STATE);
		if (s != null) {
			if (!Extremis.has(p)) {
				p.removeAttached(STATE);
			} else if (s.out() && !Extremis.active(p)) {
				set(p, false); // a dampener or an EMP cut the link
			} else if (!s.out() && progress(p, 0f) <= 0f) {
				p.removeAttached(STATE);
			}
		}
		boolean wanted = on(p) && !IronManArmor.wearingAnyIronMan(p);
		AttributeInstance a = p.getAttribute(Attributes.ARMOR);
		if (a != null && a.hasModifier(PLATING.id()) != wanted) {
			if (wanted) {
				a.addTransientModifier(PLATING);
			} else {
				a.removeModifier(PLATING.id());
			}
		}
		if (wanted && p.fallDistance > 3f) {
			p.fallDistance -= Math.min(0.6f, p.fallDistance - 3f); // it takes the edge off a landing: about half of a fall counts
		}
	}

	/** {@code AbilityRouter}: a key while the inner suit is out and nothing over it. False = not one of its own. */
	public static boolean key(ServerPlayer p, AbilitySlot slot, boolean pressed) {
		if (!ownsKeys(p) || slot != AbilitySlot.SLOT_1 && slot != AbilitySlot.SLOT_3) {
			return false;
		}
		String key = slot == AbilitySlot.SLOT_1 ? BLAST : JUMP;
		if (!pressed || !on(p) || TonyStark.abilityCooldownRemaining(p, Extremis.SUIT, key) > 0) {
			return true;
		}
		if (slot == AbilitySlot.SLOT_1) {
			TonyStark.triggerCooldown(p, Extremis.SUIT, key, BLAST_COOLDOWN);
			EraOneMk34Access.repulsor(p, BLAST_DAMAGE, BLAST_RANGE, 0);
		} else {
			TonyStark.triggerCooldown(p, Extremis.SUIT, key, JUMP_COOLDOWN);
			Vec3 look = p.getLookAngle();
			EraOneMk34Access.launch(p, new Vec3(look.x * JUMP_AHEAD, JUMP_UP, look.z * JUMP_AHEAD));
			p.fallDistance = 0f;
			IronManSounds.play(p, IronManSounds.THRUSTER, 0.6f, 1.5f);
		}
		return true;
	}
}

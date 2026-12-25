package com.projecthero.mod.ironman.hulkbuster2;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ironman.HulkbusterParts;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.data.TonyStarkState;
import com.projecthero.mod.ironman.ability.era1.EraThreeHulkbuster;
import com.projecthero.mod.ironman.suit.EraThree;
import com.projecthero.mod.item.ModDataComponents;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Hulkbuster V2: six parts, each with an integrity of its own ({@link #POOL}); together they are the suit's integrity. What a hit
 * takes off the suit comes off the part it struck, what is over goes to the chest and then the rest. The damage per part is kept on the
 * chestplate ({@link ModDataComponents#HULKBUSTER_PARTS}: six amounts and the mask of destroyed parts), and always read against the suit's
 * integrity ({@link #read}), so repairs, Sentry Mode and platforms need to know nothing about it.
 *
 * <p>A destroyed part stays on, wrecked, with the Hulkbuster I's penalties, until Veronica flies in a new one (quick Shift+V): the old
 * part drops off and the new one closes round the limb as it does in the suit-up. The same three charges, a minute each.
 */
public final class HulkbusterPlates {
	public static final String SUIT = EraThree.HULKBUSTER;
	public static final int HEAD = HulkbusterParts.HEAD, TORSO = HulkbusterParts.TORSO, LARM = HulkbusterParts.LARM, RARM = HulkbusterParts.RARM,
			LLEG = HulkbusterParts.LLEG, RLEG = HulkbusterParts.RLEG, COUNT = HulkbusterParts.COUNT;
	/** What each part can take: head, chest, left / right arm, left / right leg (the suit's integrity, shared out). */
	public static final float[] POOL = { 250f, 750f, 400f, 400f, 400f, 400f };
	/** A new part from Veronica comes with this much of its own integrity (she flies the light spares). */
	public static final float SPARE = 0.5f;
	/** A destroyed part works again once repairs have brought it back this far. */
	public static final float WORKS_AT = 0.25f;
	/** Walking speed lost per destroyed leg. */
	public static final float LEG_SLOW = 0.3f;
	private static final ResourceLocation LEG_SLOW_ID = ProjectHeroMod.id("hulkbuster_2_broken_leg");

	private HulkbusterPlates() {
	}

	/** One reading of the six parts. */
	public record State(float[] damage, int broken) {
		/** 0 (gone) .. 1 (whole). */
		public float health(int part) {
			return (broken & 1 << part) != 0 ? 0f : Mth.clamp(1f - damage[part] / POOL[part], 0f, 1f);
		}

		public boolean gone(int part) {
			return (broken & 1 << part) != 0;
		}

		public int arms() {
			return (gone(LARM) ? 0 : 1) + (gone(RARM) ? 0 : 1);
		}

		public int legs() {
			return (gone(LLEG) ? 0 : 1) + (gone(RLEG) ? 0 : 1);
		}
	}

	public static final State WHOLE = new State(new float[COUNT], 0);

	// ------------------------------------------------------------------ reading

	/** The parts of a suit whose chestplate is {@code chest} and which has {@code integrity} left (worn, parked or racked; both sides). */
	public static State read(ItemStack chest, float integrity) {
		float[] d = new float[COUNT];
		int broken = 0;
		List<Float> v = chest == null ? null : chest.get(ModDataComponents.HULKBUSTER_PARTS);
		if (v != null && v.size() > COUNT) {
			for (int i = 0; i < COUNT; i++) {
				d[i] = Mth.clamp(v.get(i), 0f, POOL[i]);
			}
			broken = Math.round(v.get(COUNT));
		}
		float lost = Mth.clamp(IronManEnergy.maxIntegrity(SUIT) - integrity, 0f, sum(POOL)), had = sum(d);
		if (lost > had) {
			spread(d, lost - had);
		} else if (had > 0f) {
			for (int i = 0; i < COUNT; i++) {
				d[i] *= lost / had; // repaired: every part by the same share
			}
		}
		return new State(d, settle(d, broken));
	}

	private static float sum(float[] a) {
		float s = 0f;
		for (float f : a) {
			s += f;
		}
		return s;
	}

	/** {@code amount} over all the parts, by what each has left. */
	private static void spread(float[] d, float amount) {
		float left = sum(POOL) - sum(d);
		if (left <= 0f) {
			return;
		}
		float k = Math.min(1f, amount / left);
		for (int i = 0; i < COUNT; i++) {
			d[i] += (POOL[i] - d[i]) * k;
		}
	}

	private static int settle(float[] d, int broken) {
		for (int i = 0; i < COUNT; i++) {
			if (d[i] >= POOL[i] - 0.05f) {
				broken |= 1 << i;
			} else if (d[i] <= POOL[i] * (1f - WORKS_AT)) {
				broken &= ~(1 << i);
			}
		}
		return broken;
	}

	private static void write(ItemStack chest, State s) {
		if (chest.isEmpty()) {
			return;
		}
		if (s.broken == 0 && sum(s.damage) < 0.05f) {
			chest.remove(ModDataComponents.HULKBUSTER_PARTS);
			return;
		}
		List<Float> v = new ArrayList<>();
		for (float f : s.damage) {
			v.add(f);
		}
		v.add((float) s.broken);
		chest.set(ModDataComponents.HULKBUSTER_PARTS, List.copyOf(v));
	}

	/** Is this player wearing the whole suit? (both sides) */
	public static boolean wearing(Player p) {
		return p != null && IronManArmor.wearingFullSuit(p, SUIT);
	}

	/** The worn suit's parts; {@link #WHOLE} when it isn't worn (both sides). */
	public static State of(Player p) {
		if (!wearing(p)) {
			return WHOLE;
		}
		TonyStarkState s = p.getAttachedOrElse(ModAttachments.TONY_STARK_STATE, null);
		Float v = s == null ? null : s.suitIntegrity.get(SUIT);
		return read(p.getItemBySlot(EquipmentSlot.CHEST), v == null ? IronManEnergy.maxIntegrity(SUIT) : v);
	}

	// ------------------------------------------------------------------ being hit

	/** The worn suit has just lost {@code lost} integrity to {@code source}. */
	public static void onHit(ServerPlayer p, DamageSource source, float lost) {
		if (wearing(p) && lost > 0f) {
			struck(p, HulkbusterParts.route(p, source, p.getRandom()), lost);
		}
	}

	/** The same for a known part (public for the tests). The suit's integrity is already down. */
	public static void struck(ServerPlayer p, int part, float lost) {
		ItemStack chest = p.getItemBySlot(EquipmentSlot.CHEST);
		State was = read(chest, IronManEnergy.integrity(p, SUIT) + lost);
		float[] d = was.damage.clone();
		float rest = lost;
		for (int i : new int[] { part, TORSO }) {
			float take = Math.min(rest, POOL[i] - d[i]);
			d[i] += take;
			rest -= take;
		}
		if (rest > 0f) {
			spread(d, rest);
		}
		State now = new State(d, settle(d, was.broken));
		write(chest, now);
		for (int i = 0; i < COUNT; i++) {
			if (now.gone(i) && !was.gone(i)) {
				destroyed(p, i);
			}
		}
	}

	public static Component name(int part) {
		return Component.translatable("hud.projecthero.ironman.hb_piece." + HulkbusterParts.pieceName(part));
	}

	private static void destroyed(ServerPlayer p, int part) {
		ServerLevel level = p.serverLevel();
		Vec3 at = at(p, part);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 36, 0.4, 0.4, 0.4, 0.3);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y, at.z, 14, 0.4, 0.4, 0.4, 0.04);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.9f, 0.5f);
		level.playSound(null, at.x, at.y, at.z, SoundEvents.ITEM_BREAK, SoundSource.PLAYERS, 1.0f, 0.5f);
		IronManSounds.play(p, IronManSounds.POWER_FAIL, 0.6f, 1.1f);
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.hulkbuster_2.part_gone", name(part)).withStyle(ChatFormatting.RED), true);
	}

	/** Roughly where a part is on the worn suit. */
	public static Vec3 at(Player p, int part) {
		double yaw = Math.toRadians(p.yBodyRot), h = p.getBbHeight();
		Vec3 right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
		double side = part == RARM ? 0.7 : part == LARM ? -0.7 : part == RLEG ? 0.25 : part == LLEG ? -0.25 : 0;
		return p.position().add(right.scale(side)).add(0, h * (part == HEAD ? 0.92 : part == LLEG || part == RLEG ? 0.2 : 0.58), 0);
	}

	// ------------------------------------------------------------------ what it costs

	/** Why {@code moveId} can't be done with these parts ({@code message.projecthero.ironman.hb_part.offline_*}), or null. */
	public static String blockedBy(String moveId, State s) {
		if (moveId == null || s.broken == 0) {
			return null;
		}
		return switch (moveId) {
			case EraThreeHulkbuster.PILE_ID -> s.arms() == 0 ? "arms" : null;
			case EraThreeHulkbuster.BALL_ID -> s.arms() == 0 ? "arms" : s.arms() == 1 ? "arm" : null;
			case EraThreeHulkbuster.TRAIN_ID, EraThreeHulkbuster.FAULT_ID -> s.legs() == 0 ? "legs" : null;
			case EraThreeHulkbuster.C_ID -> s.gone(TORSO) ? "torso" : null;
			default -> null;
		};
	}

	/** Everything the suit deals, by what is left of it. */
	public static float damageFactor(Player p) {
		State s = of(p);
		return (float) (Math.pow(HulkbusterParts.ARM_DAMAGE_FACTOR, 2 - s.arms()) * Math.pow(HulkbusterParts.LEG_DAMAGE_FACTOR, 2 - s.legs())
				* (s.gone(HEAD) ? HulkbusterParts.HEAD_DAMAGE_FACTOR : 1f));
	}

	/** Its flight, by the boots that still burn. */
	public static double flightFactor(Player p) {
		return Math.pow(HulkbusterParts.LEG_FLIGHT_FACTOR, 2 - of(p).legs());
	}

	/** No helmet: no targeting, and the HUD flickers. */
	public static boolean blind(Player p) {
		return of(p).gone(HEAD);
	}

	// ------------------------------------------------------------------ Veronica's spares

	public static HulkbusterSwap swap(Player p) {
		return p.getAttachedOrElse(ModAttachments.HULKBUSTER_2_SWAP, HulkbusterSwap.NONE);
	}

	/** Quick Shift+V: a new part for the first destroyed one that matters (chest, arms, legs, head). False = nothing is destroyed. */
	public static boolean callSpare(ServerPlayer p) {
		State s = of(p);
		if (s.broken == 0 || HulkbusterBuild.of(p).active()) {
			return false;
		}
		if (swap(p).active()) {
			return true; // one at a time
		}
		int part = -1;
		for (int i : new int[] { TORSO, RARM, LARM, RLEG, LLEG, HEAD }) {
			if (s.gone(i)) {
				part = i;
				break;
			}
		}
		ItemStack chest = p.getItemBySlot(EquipmentSlot.CHEST);
		long now = p.level().getGameTime();
		if (HulkbusterParts.podCharges(chest, now) <= 0) { // (spent when the part is on: a log-out, a death or stepping out half way costs nothing)
			int secs = (HulkbusterParts.nextChargeIn(chest, now) + 19) / 20;
			p.displayClientMessage(Component.translatable("message.projecthero.ironman.hulkbuster_2.no_spare", secs).withStyle(ChatFormatting.RED), true);
			return true;
		}
		if (part == HEAD) {
			com.projecthero.mod.ironman.IronManFaceplate.autoClose(p);
		}
		p.setAttached(ModAttachments.HULKBUSTER_2_SWAP, new HulkbusterSwap(part, now));
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.hulkbuster_2.spare", name(part), HulkbusterParts.podCharges(chest, now) - 1)
				.withStyle(ChatFormatting.AQUA), true);
		return true;
	}

	/** The new part has locked on. */
	private static void fitted(ServerPlayer p, int part) {
		ItemStack chest = p.getItemBySlot(EquipmentSlot.CHEST);
		State s = of(p);
		float[] d = s.damage.clone();
		float gained = Math.max(0f, d[part] - POOL[part] * (1f - SPARE));
		d[part] -= gained;
		IronManEnergy.setIntegrity(p, SUIT, IronManEnergy.integrity(p, SUIT) + gained);
		write(chest, new State(d, s.broken & ~(1 << part)));
		HulkbusterParts.spendPodCharge(chest, p.level().getGameTime());
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.hulkbuster_2.fitted", name(part)).withStyle(ChatFormatting.GREEN), true);
	}

	// ------------------------------------------------------------------ every tick

	public static void tick(ServerPlayer p) {
		State s = of(p);
		slow(p, 2 - s.legs());
		HulkbusterSwap swap = swap(p);
		if (swap.active()) {
			boolean on = wearing(p) && p.isAlive() && !HulkbusterBuild.of(p).active() && IronManEnergy.integrity(p, SUIT) > 0f;
			boolean done = p.level().getGameTime() - swap.start() >= swap.ticks();
			if (on && done) {
				fitted(p, swap.part());
			}
			if (!on || done) {
				p.removeAttached(ModAttachments.HULKBUSTER_2_SWAP);
			}
		}
		if (!wearing(p) || p.tickCount % 20 != 0) {
			return;
		}
		ItemStack chest = p.getItemBySlot(EquipmentSlot.CHEST);
		if (chest.get(ModDataComponents.HULKBUSTER_PODS) != null && HulkbusterParts.podCharges(chest, p.level().getGameTime()) >= HulkbusterParts.POD_CHARGES_MAX) {
			chest.remove(ModDataComponents.HULKBUSTER_PODS);
		}
		if (s.gone(TORSO)) {
			IronManEnergy.addEnergy(p, SUIT, -HulkbusterParts.CHEST_REGEN_PER_SECOND);
		}
		// repairs (and losses with nowhere to come from) reach the chestplate once a second
		List<Float> kept = chest.get(ModDataComponents.HULKBUSTER_PARTS);
		float had = 0f;
		for (int i = 0; kept != null && i < Math.min(COUNT, kept.size()); i++) {
			had += kept.get(i);
		}
		if (Math.abs(had - sum(s.damage)) > 0.5f) {
			write(chest, s);
		}
	}

	private static void slow(ServerPlayer p, int legsGone) {
		AttributeInstance speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
		if (speed == null) {
			return;
		}
		AttributeModifier cur = speed.getModifier(LEG_SLOW_ID);
		double want = -LEG_SLOW * legsGone;
		if (cur == null ? want == 0.0 : Math.abs(cur.amount() - want) < 1.0e-6) {
			return;
		}
		speed.removeModifier(LEG_SLOW_ID);
		if (want != 0.0) {
			speed.addTransientModifier(new AttributeModifier(LEG_SLOW_ID, want, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
	}
}

package com.projecthero.mod.ironman;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuits;

import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * The "wearing the suit makes you strong" passives (spec "changes 8": <i>armours need to increase the
 * player's strength by a lot, make it make sense for the armours</i>).
 *
 * <p>Powered servos: a full suit adds its {@code strengthBonus} to {@link Attributes#ATTACK_DAMAGE}
 * (Mark 1 +4 … Mark VII +7), and partial armour adds it pro-rata (one piece = a quarter). Higher
 * marks also add attack knockback, knockback resistance and a bit of reach / mining speed. All are
 * <b>transient</b> fixed-id modifiers reconciled every tick (a no-op unless something changed), like
 * {@code ThorPassives} -- so they never serialise, never stack across relogs, and vanish the instant
 * the suit comes off or the Tony Stark power is removed.
 */
public final class IronManPassives {
	private static final ResourceLocation ATK = com.projecthero.mod.combat.MeleeBonus.register(ProjectHeroMod.id("iron_man_strength"));
	private static final ResourceLocation ATK_KB = ProjectHeroMod.id("iron_man_attack_knockback");
	private static final ResourceLocation KB_RES = ProjectHeroMod.id("iron_man_knockback_resist");
	private static final ResourceLocation REACH = ProjectHeroMod.id("iron_man_block_reach");
	private static final ResourceLocation MINE = ProjectHeroMod.id("iron_man_mining");
	/** Mark 1's "25% bigger than the normal player model" (spec "changes 12"). */
	private static final ResourceLocation SCALE = ProjectHeroMod.id("iron_man_suit_scale");
	/** v0.18.11 Era IV: what a suit short of nanites no longer covers. */
	private static final ResourceLocation NANITE_ARMOUR = ProjectHeroMod.id("iron_man_nanite_armour");
	private static final ResourceLocation NANITE_TOUGHNESS = ProjectHeroMod.id("iron_man_nanite_toughness");
	/** v0.16.1: the Mark 1's 10% slower walk. */
	private static final ResourceLocation WALK = ProjectHeroMod.id("iron_man_walk_speed");
	/** v0.18.12 (user): damaged legs run slower, a damaged arm hits weaker. */
	private static final ResourceLocation PART_LEGS = ProjectHeroMod.id("iron_man_part_legs");
	private static final ResourceLocation PART_ARM = ProjectHeroMod.id("iron_man_part_arm");
	/** v0.16.1: the Hydro armour's underwater swimming. */
	private static final ResourceLocation HYDRO_SWIM = ProjectHeroMod.id("iron_man_hydro_swim");
	/** v0.17.7 (user) Mk IV Hydro: slower walking and lower jumps on land, a faster sprint-swim in water. */
	private static final ResourceLocation HYDRO_LAND_WALK = ProjectHeroMod.id("iron_man_hydro_land_walk");
	private static final ResourceLocation HYDRO_LAND_JUMP = ProjectHeroMod.id("iron_man_hydro_land_jump");
	private static final ResourceLocation HYDRO_SWIM_SPEED = ProjectHeroMod.id("iron_man_hydro_swim_speed");
	/** v0.11.13: how long a per-tick-refreshed suit Resistance effect is granted for (see below). */
	private static final int RESISTANCE_REFRESH_TICKS = 40;

	private IronManPassives() {
	}

	public static void tick(ServerPlayer player) {
		com.projecthero.mod.ironman.suit.NearestSuit.tick(player);
		boolean powered = TonyStark.hasPower(player);
		String suitId = IronManArmor.wornSuitId(player);
		IronManSuit suit = suitId == null ? null : IronManSuits.byId(suitId);

		double frac = 0.0;
		if (powered && suit != null) {
			int pieces = 0;
			for (EquipmentSlot slot : new EquipmentSlot[] {
					EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET }) {
				if (IronManArmor.isPieceWorn(player, slot, suitId)) {
					pieces++;
				}
			}
			frac = pieces / 4.0;
		}

		// v0.17.7 (user): strengthBonus is the suit's melee N under the shared MeleeBonus rule -- a bare punch deals exactly N
		// (the modifier is N - 1 on top of the fist's 1) and a weapon / tool hit its own damage + N (MeleeBonus adds the +1
		// top-up for a weapon in hand). Partial armour gives a share of it, as before.
		double strength = suit == null ? 0 : meleeModifier(suit) * frac;
		double markScale = suit == null ? 0 : suit.techLevel();

		set(player, Attributes.ATTACK_DAMAGE, ATK, strength, AttributeModifier.Operation.ADD_VALUE, strength > 0);
		com.projecthero.mod.combat.MeleeBonus.reconcile(player);
		set(player, Attributes.ATTACK_KNOCKBACK, ATK_KB, 0.3 * markScale * frac,
				AttributeModifier.Operation.ADD_VALUE, frac >= 0.75 && markScale >= 3);
		// v0.18.11 (user): diamond armour, so only the two Hulkbusters stand firm
		set(player, Attributes.KNOCKBACK_RESISTANCE, KB_RES, 0.10 + 0.06 * markScale,
				AttributeModifier.Operation.ADD_VALUE, frac >= 1.0 && suit != null && com.projecthero.mod.ironman.HulkbusterHealth.has(suit.id()));
		set(player, Attributes.BLOCK_INTERACTION_RANGE, REACH, 1.0,
				AttributeModifier.Operation.ADD_VALUE, frac >= 1.0);
		set(player, Attributes.BLOCK_BREAK_SPEED, MINE, 0.5 + 0.4 * markScale,
				AttributeModifier.Operation.ADD_MULTIPLIED_BASE, frac >= 1.0);

		// v0.18.11: the Hulkbuster V2 grows round its pilot only once its suit-up has shut
		// (the Hulkbuster I likewise: only once its pod has let them go)
		double suitScale = suit == null || com.projecthero.mod.ironman.hulkbuster2.HulkbusterAssembly.running(player)
				|| com.projecthero.mod.ironman.entity.HulkbusterPodEntity.building(player) ? 1.0 : suit.scale();
		set(player, Attributes.SCALE, SCALE, suitScale - 1.0,
				AttributeModifier.Operation.ADD_MULTIPLIED_BASE, frac >= 1.0 && suitScale != 1.0);

		// v0.16.1 comic rework: the Mark 1 walks 10% slower; the Hydro armour swims three times as fast underwater
		double walk = suit == null ? 0.0 : suit.walkSpeedBonus();
		set(player, Attributes.MOVEMENT_SPEED, WALK, walk, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, frac >= 1.0 && walk != 0.0);
		float legs = powered && frac >= 1.0 ? PartDamage.legs(player) : 1f, arm = powered && frac > 0.0 ? PartDamage.punch(player) : 1f;
		set(player, Attributes.MOVEMENT_SPEED, PART_LEGS, legs - 1f, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, legs < 1f);
		set(player, Attributes.ATTACK_DAMAGE, PART_ARM, arm - 1f, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, arm < 1f);
		boolean hydro = powered && suit != null && suit.hydro() && frac >= 1.0;
		set(player, Attributes.WATER_MOVEMENT_EFFICIENCY, HYDRO_SWIM, 1.0, AttributeModifier.Operation.ADD_VALUE, hydro);
		if (hydro && player.isInWater()) {
			// clear underwater vision (Conduit Power) + Dolphin's Grace: with the full water-movement efficiency ~3x the swim
			player.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE, RESISTANCE_REFRESH_TICKS, 0, true, false, false));
			if (IronManArmor.hasHelmet(player, suitId)) {
				player.addEffect(new MobEffectInstance(MobEffects.CONDUIT_POWER, RESISTANCE_REFRESH_TICKS, 0, true, false, false));
			}
		}
		// v0.17.7 (user) Mk IV Hydro (replaces the old Slowness I on land): ~25% slower walking and lower jumps on its feet out of
		// the water (flying on land is unchanged); in water it walks like on land (mixin.LivingEntityHydroWalkMixin: lower gravity,
		// higher jumps, a slow fall) and never swims (mixin.PlayerHydroNoSwimMixin) -- flying is its swimming
		boolean mk4 = hydro && com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.SUIT.equals(suit.id());
		boolean land = mk4 && com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.landPenalty(player);
		set(player, Attributes.MOVEMENT_SPEED, HYDRO_LAND_WALK, com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.LAND_WALK_PENALTY,
				AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, land);
		set(player, Attributes.JUMP_STRENGTH, HYDRO_LAND_JUMP, com.projecthero.mod.ironman.ability.era1.EraOneMk4Moves.LAND_JUMP_PENALTY,
				AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, land);
		// round 2 (user): the Mk IV never swims (it walks the seabed and flies) -- the old sprint-swim boost is only ever taken off
		set(player, Attributes.MOVEMENT_SPEED, HYDRO_SWIM_SPEED, 0.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL, false);
		// v0.16.7 (user) Era II: the Mk IX Inferno's wearer never catches fire (the damage itself is stopped in IronManDamage)
		if (powered && suit != null && suit.fireImmune() && frac >= 1.0 && player.isOnFire()) {
			player.clearFire();
		}
		// v0.16.1: the Mark 1 is a heavy cave-built iron shell -- it sinks
		if (powered && suit != null && "mark_1".equals(suit.id()) && frac >= 1.0 && player.isInWater() && !player.getAbilities().flying) {
			player.setDeltaMovement(player.getDeltaMovement().add(0, -0.03, 0));
			player.hurtMarked = true;
		}

		// v0.18.11 (user): the whole suit gives the Resistance SuitDefence says (this player's own level), as an infinite ambient effect:
		// taken off the moment a piece comes off / the suit ejects, swapped when the level changes. A Resistance from elsewhere at
		// least as strong is left alone (only our ambient / hidden / no-icon instance is ever removed or replaced): the higher counts.
		boolean inner = suit == null && com.projecthero.mod.ironman.extremis.Undersheath.on(player) && !IronManArmor.wearingAnyIronMan(player); // the Extremis inner suit
		int resistance = inner ? com.projecthero.mod.ironman.extremis.Undersheath.RESISTANCE - 1 : suit == null ? -1 : com.projecthero.mod.ironman.suit.SuitDefence.resistance(player, suit.id()) - 1;
		boolean wantResistance = resistance >= 0 && (inner || powered && frac >= 1.0);
		// v0.18.11 Era IV: bare limbs protect nobody -- the legs' and feet's armour goes with them, an empty suit has none at all
		int nanites = suit == null ? com.projecthero.mod.ironman.nanite.Nanites.WHOLE : com.projecthero.mod.ironman.nanite.Nanites.stage(player, suit.id());
		com.projecthero.mod.ironman.suit.SuitDefence.Row row = com.projecthero.mod.ironman.suit.SuitDefence.of(suitId);
		int[] plates = row.armour();
		set(player, Attributes.ARMOR, NANITE_ARMOUR, nanites == com.projecthero.mod.ironman.nanite.Nanites.EMPTY ? -(plates[0] + plates[1] + plates[2] + plates[3]) : -(plates[2] + plates[3]),
				AttributeModifier.Operation.ADD_VALUE, frac >= 1.0 && nanites >= com.projecthero.mod.ironman.nanite.Nanites.STRIPPED);
		set(player, Attributes.ARMOR_TOUGHNESS, NANITE_TOUGHNESS, -row.toughness() * (nanites == com.projecthero.mod.ironman.nanite.Nanites.EMPTY ? 4 : 2),
				AttributeModifier.Operation.ADD_VALUE, frac >= 1.0 && nanites >= com.projecthero.mod.ironman.nanite.Nanites.STRIPPED);
		MobEffectInstance res = player.getEffect(MobEffects.DAMAGE_RESISTANCE);
		boolean ours = res != null && res.isAmbient() && !res.isVisible() && !res.showIcon()
				&& (res.isInfiniteDuration() || res.getDuration() <= RESISTANCE_REFRESH_TICKS);
		if (wantResistance) {
			if (res == null || (ours ? res.getAmplifier() != resistance || !res.isInfiniteDuration() : res.getAmplifier() < resistance)) {
				if (ours) {
					player.removeEffect(MobEffects.DAMAGE_RESISTANCE);
				}
				player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, MobEffectInstance.INFINITE_DURATION,
						resistance, true, false, false));
			}
		} else if (ours) {
			player.removeEffect(MobEffects.DAMAGE_RESISTANCE);
		}

		// v0.15.11, explicit user request: a full, powered suit gives Haste -- Haste I in a Mark 1 / 2 / 3, Haste II from
		// the Mark 4 up. Same refresh-every-tick pattern as the Resistance above (no particles, no icon), so it is gone
		// the moment a piece comes off, the suit is stored or the power is removed.
		int haste = powered && suit != null && frac >= 1.0 ? hasteAmplifier(suit) : -1;
		if (haste >= 0) {
			player.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, RESISTANCE_REFRESH_TICKS, haste, true, false, false));
		} else {
			MobEffectInstance eff = player.getEffect(MobEffects.DIG_SPEED);
			if (eff != null && eff.isAmbient() && !eff.isVisible() && !eff.showIcon()
					&& eff.getDuration() <= RESISTANCE_REFRESH_TICKS) {
				player.removeEffect(MobEffects.DIG_SPEED);
			}
		}
	}

	/** v0.15.11: the Haste amplifier a full suit gives -- 0 (Haste I) for the Mark 1-3, 1 (Haste II) for the Mark 4 and up. */
	/** v0.17.7 (user): the suit's melee modifier id (registered with {@code MeleeBonus}) -- gametests read it. */
	public static ResourceLocation meleeModifierId() {
		return ATK;
	}

	/** v0.17.7 (user): the full suit's ATTACK_DAMAGE modifier, N - 1 (the fist's 1 is already there) -- see {@code MeleeBonus}. */
	public static double meleeModifier(IronManSuit suit) {
		return Math.max(0.0, suit.strengthBonus() - 1.0);
	}

	public static int hasteAmplifier(IronManSuit suit) {
		return suit.markNumber() <= 3 ? 0 : 1;
	}

	private static void set(ServerPlayer player, Holder<Attribute> attribute, ResourceLocation id, double amount,
			AttributeModifier.Operation op, boolean wanted) {
		AttributeInstance instance = player.getAttribute(attribute);
		if (instance == null) {
			return;
		}
		AttributeModifier current = instance.getModifier(id);
		if (wanted) {
			if (current == null || current.amount() != amount || current.operation() != op) {
				instance.addOrUpdateTransientModifier(new AttributeModifier(id, amount, op));
			}
		} else if (current != null) {
			instance.removeModifier(id);
		}
	}
}

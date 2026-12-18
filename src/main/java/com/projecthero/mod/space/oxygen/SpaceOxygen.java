package com.projecthero.mod.space.oxygen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.SpaceDimensions;
import com.projecthero.mod.space.SpaceItems;
import com.projecthero.mod.space.item.OxygenTankItem;
import com.projecthero.mod.space.suit.SpaceSuit;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * v0.17.7 space travel (SPACE_DESIGN section 4): the oxygen bar. Every player carries {@link Air} (a synced attachment): their own
 * {@link #LUNG_TICKS} of breath, the Era I suits' reserve, and what is keeping them breathing right now (for the HUD).
 *
 * <ul>
 *   <li>Air thins above Y 1800 on Earth and is gone in space and on every planet ({@link SpaceDimensions#airThinness}).</li>
 *   <li>Life support ({@link SpaceLifeSupport}) never uses air; an Era I suit spends its 60 s reserve first.</li>
 *   <li>A Space Helmet with an Oxygen Tank anywhere in the inventory breathes from the tank (1 tick of air per tick once the air
 *       is properly thin, above about Y 2,370).</li>
 *   <li>A full Space Suit breathes from every tank carried and its own reserve, at a third of the rate ({@link SpaceSuit}).</li>
 *   <li>Otherwise your own breath drains; at zero you take vacuum damage (1 heart every second) and freeze (frost overlay,
 *       Slowness II).</li>
 *   <li>It refills in breathable air in 5 s, or from a tank (right-click it without a helmet).</li>
 * </ul>
 */
public final class SpaceOxygen {
	/** Your own breath at no air: 20 s. */
	public static final int LUNG_TICKS = 20 * 20;
	/** Breath back per tick in normal air (full in 5 s). */
	public static final float REFILL_PER_TICK = 1f / 100f;
	/** Era I reserve back per tick in normal air. */
	public static final float RESERVE_REFILL_PER_TICK = 3f;
	/** A tank feeds you once the air is at least this thin. */
	public static final float TANK_THRESHOLD = 0.25f;

	public static final ResourceKey<DamageType> VACUUM = ResourceKey.create(Registries.DAMAGE_TYPE, ProjectHeroMod.id("vacuum"));

	/** What kept the player breathing this tick (the HUD's label). */
	public enum Supply {
		AIR, LUNGS, TANK, SUIT_RESERVE, SEALED,
		/** v0.18.2: a Moon village's air, a rocket's cabin. */
		SHELTER,
		/** v0.18.2: a full Space Suit, on its tanks and reserve. */
		SPACE_SUIT,
		/** v0.18.8: Rogue, on a vacuum-proof power she has stolen (immune while she holds it). */
		ABSORBED,
		/** v0.18.8: a Zord's or the Megazord's sealed cabin. */
		ZORD_CABIN
	}

	/**
	 * @param lungs   0..1 of your own breath
	 * @param reserve the Era I suit reserve, ticks (0..{@link SpaceLifeSupport#ERA_ONE_RESERVE})
	 * @param supply  {@link Supply} ordinal this tick
	 * @param thin    the air's thinness this tick (0 normal .. 1 none)
	 * @param tank    the best tank's charge in ticks (HUD), or -1 with no helmet + tank; in a full Space Suit all its air
	 * @param tankMax what {@code tank} would be full
	 */
	public record Air(float lungs, float reserve, int supply, float thin, int tank, int tankMax) {
		public Air(float lungs, float reserve, int supply, float thin, int tank) {
			this(lungs, reserve, supply, thin, tank, OxygenTankItem.CAPACITY);
		}

		public static final Air FULL = new Air(1f, SpaceLifeSupport.ERA_ONE_RESERVE, 0, 0f, -1);

		public static final Codec<Air> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.FLOAT.fieldOf("lungs").forGetter(Air::lungs),
				Codec.FLOAT.fieldOf("reserve").forGetter(Air::reserve)).apply(i, (l, r) -> new Air(l, r, 0, 0f, -1)));

		public static final StreamCodec<FriendlyByteBuf, Air> STREAM = StreamCodec.of((buf, a) -> {
			buf.writeFloat(a.lungs);
			buf.writeFloat(a.reserve);
			buf.writeByte(a.supply);
			buf.writeFloat(a.thin);
			buf.writeVarInt(a.tank + 1);
			buf.writeVarInt(a.tankMax);
		}, buf -> new Air(buf.readFloat(), buf.readFloat(), buf.readByte(), buf.readFloat(), buf.readVarInt() - 1, buf.readVarInt()));

		public Supply supplyKind() {
			Supply[] v = Supply.values();
			return supply >= 0 && supply < v.length ? v[supply] : Supply.AIR;
		}
	}

	public static final AttachmentType<Air> AIR = AttachmentRegistry.create(ProjectHeroMod.id("space_air"),
			b -> b.persistent(Air.CODEC).initializer(() -> Air.FULL).syncWith(Air.STREAM, AttachmentSyncPredicate.targetOnly()));

	/** v0.18.2: rooms and vehicles with their own air (a rocket's cabin). Read on the server, once a tick, only where the air is thin. */
	private static final java.util.List<Cabin> CABINS = new java.util.concurrent.CopyOnWriteArrayList<>();

	/** A cabin rule and what the HUD calls it ({@link Supply#SHELTER} "Fresh air", or its own label). */
	private record Cabin(java.util.function.Predicate<ServerPlayer> rule, Supply label) {
	}

	private SpaceOxygen() {
	}

	/** v0.18.2: while {@code rule} holds the player breathes normally, as under a Moon village's Air Veil (the HUD says "Fresh air"). */
	public static void registerCabin(java.util.function.Predicate<ServerPlayer> rule) {
		registerCabin(rule, Supply.SHELTER);
	}

	/** v0.18.8: a cabin with its own HUD label (the Zords' {@link Supply#ZORD_CABIN}). */
	public static void registerCabin(java.util.function.Predicate<ServerPlayer> rule, Supply label) {
		CABINS.add(new Cabin(rule, label));
	}

	/** Whether this spot's air is thin but something gives this player air anyway (a Moon village, a rocket's cabin). */
	public static boolean sheltered(ServerPlayer p) {
		return shelter(p) != null;
	}

	/** v0.18.8: what is giving this player air here ({@link Supply#SHELTER}, {@link Supply#ZORD_CABIN}), or null for nothing. */
	public static Supply shelter(ServerPlayer p) {
		if (com.projecthero.mod.space.village.MoonVillages.hasAir(p.serverLevel(), p.getX(), p.getY(), p.getZ())) {
			return Supply.SHELTER;
		}
		for (Cabin c : CABINS) {
			if (c.rule().test(p)) {
				return c.label();
			}
		}
		return null;
	}

	public static void initialize() {
		// the attachment is registered by the static field above
	}

	// ---------------------------------------------------------------- the pure step (gametested)

	/** One tick's result. {@code tankUse}: ticks of air to take from the tank. */
	public record Step(float lungs, float reserve, int tankUse, Supply supply) {
	}

	/**
	 * One tick of breathing: {@code thin} the air's thinness, {@code kind} the player's life support, {@code helmetAndTank} a Space
	 * Helmet worn with a tank holding {@code tankCharge} ticks.
	 */
	public static Step step(float lungs, float reserve, float thin, SpaceLifeSupport.Kind kind, boolean helmetAndTank, int tankCharge) {
		float refilledLungs = Math.min(1f, lungs + REFILL_PER_TICK);
		if (thin <= 0f) {
			return new Step(refilledLungs, Math.min(SpaceLifeSupport.ERA_ONE_RESERVE, reserve + RESERVE_REFILL_PER_TICK), 0, Supply.AIR);
		}
		if (kind == SpaceLifeSupport.Kind.IMMUNE) {
			return new Step(refilledLungs, reserve, 0, Supply.SEALED);
		}
		if (kind == SpaceLifeSupport.Kind.SUIT_RESERVE && reserve > 0f) {
			return new Step(refilledLungs, Math.max(0f, reserve - thin), 0, Supply.SUIT_RESERVE);
		}
		if (helmetAndTank && tankCharge > 0) {
			int use = thin >= TANK_THRESHOLD ? 1 : 0;
			return new Step(use > 0 ? refilledLungs : Math.max(0f, lungs - thin / LUNG_TICKS), reserve, use, Supply.TANK);
		}
		return new Step(Math.max(0f, lungs - thin / LUNG_TICKS), reserve, 0, Supply.LUNGS);
	}

	/** Seconds of breath left at {@code thin} (the HUD). */
	public static int secondsLeft(float lungs, float thin) {
		if (thin <= 0f) {
			return LUNG_TICKS / 20;
		}
		return (int) Math.ceil(lungs * LUNG_TICKS / thin / 20f);
	}

	// ---------------------------------------------------------------- the server tick

	public static Air get(net.minecraft.world.entity.player.Player p) {
		Air a = p.getAttached(AIR);
		return a == null ? Air.FULL : a;
	}

	public static void tick(ServerPlayer p) {
		Air old = get(p);
		float thin = SpaceDimensions.airThinness(p.level().dimension(), p.getY());
		Supply cabin = thin > 0f ? shelter(p) : null;
		boolean shelter = cabin != null;
		if (shelter) {
			thin = 0f; // v0.18.2: under a Moon village's Air Veil, in a rocket's cabin
		}
		SpaceSuit.tick(p, SpaceSuit.breathable(thin));
		if (!shelter && thin <= 0f && old.lungs() >= 1f && old.reserve() >= SpaceLifeSupport.ERA_ONE_RESERVE && old.supply() == 0) {
			return; // the common case: nothing to do, nothing to sync
		}
		if (p.isCreative() || p.isSpectator()) {
			set(p, old, new Air(1f, SpaceLifeSupport.ERA_ONE_RESERVE, Supply.SEALED.ordinal(), thin, -1));
			return;
		}
		SpaceLifeSupport.Kind kind = SpaceLifeSupport.of(p);
		if (kind == SpaceLifeSupport.Kind.NONE && thin > 0f && SpaceSuit.full(p)) {
			spaceSuit(p, old, thin);
			return;
		}
		ItemStack tank = ItemStack.EMPTY;
		boolean helmet = p.getItemBySlot(EquipmentSlot.HEAD).is(SpaceItems.SPACE_HELMET);
		if (helmet) {
			tank = bestTank(p.getInventory());
		}
		int charge = tank.isEmpty() ? 0 : OxygenTankItem.charge(tank);
		Step s = step(old.lungs(), old.reserve(), thin, kind, helmet && charge > 0, charge);
		if (s.tankUse() > 0 && !tank.isEmpty()) {
			OxygenTankItem.setCharge(tank, charge - s.tankUse());
			charge -= s.tankUse();
		}
		set(p, old, new Air(s.lungs(), s.reserve(), label(p, s.supply(), cabin).ordinal(), thin, helmet && !tank.isEmpty() ? charge : -1));

		if (s.lungs() <= 0f && s.supply() == Supply.LUNGS) {
			suffocate(p);
		}
	}

	/** The HUD's reason: a cabin's own label, or "Absorbed" when only Rogue's stolen power is sealing her. */
	public static Supply label(ServerPlayer p, Supply supply, Supply cabin) {
		if (cabin != null) {
			return cabin;
		}
		if (supply == Supply.SEALED && SpaceLifeSupport.ironMan(p) == SpaceLifeSupport.Kind.NONE && !SpaceLifeSupport.ownImmunePower(p)
				&& SpaceLifeSupport.rogueAbsorbed(p)) {
			return Supply.ABSORBED;
		}
		return supply;
	}

	/** v0.18.2: one tick in a full Space Suit. Its air is all the tanks carried plus the reserve, used at a third of the rate. */
	private static void spaceSuit(ServerPlayer p, Air old, float thin) {
		int air = SpaceSuit.air(p);
		Step s = step(old.lungs(), old.reserve(), thin, SpaceLifeSupport.Kind.NONE, air > 0, air);
		if (s.tankUse() > 0) {
			SpaceSuit.breathe(p);
		}
		// whole seconds: the HUD's clock needs no more, and nothing is sent in between
		set(p, old, new Air(s.lungs(), s.reserve(), (s.supply() == Supply.TANK ? Supply.SPACE_SUIT : s.supply()).ordinal(), thin,
				SpaceSuit.seconds(air) * 20, SpaceSuit.seconds(SpaceSuit.airCapacity(p)) * 20));
		if (s.lungs() <= 0f && s.supply() == Supply.LUNGS) {
			suffocate(p);
		}
	}

	private static void set(ServerPlayer p, Air old, Air now) {
		// only while something changes (a few floats to the owner only; nothing at all in normal air)
		if (!old.equals(now)) {
			p.setAttached(AIR, now);
		}
	}

	/** The fullest Oxygen Tank in the inventory (offhand first), or EMPTY. */
	public static ItemStack bestTank(Inventory inv) {
		ItemStack best = ItemStack.EMPTY;
		int bestCharge = 0;
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack s = inv.getItem(i);
			if (s.is(SpaceItems.OXYGEN_TANK)) {
				int c = OxygenTankItem.charge(s);
				if (c > bestCharge) {
					best = s;
					bestCharge = c;
				}
			}
		}
		return best;
	}

	/** Right-clicking a tank: your own breath topped up from it. Returns the ticks taken. */
	public static int breatheFromTank(ServerPlayer p, ItemStack tank) {
		Air a = get(p);
		int need = Math.round((1f - a.lungs()) * LUNG_TICKS);
		int take = Math.min(need, OxygenTankItem.charge(tank));
		if (take <= 0) {
			return 0;
		}
		OxygenTankItem.setCharge(tank, OxygenTankItem.charge(tank) - take);
		p.setAttached(AIR, new Air(Math.min(1f, a.lungs() + take / (float) LUNG_TICKS), a.reserve(), a.supply(), a.thin(), a.tank(), a.tankMax()));
		return take;
	}

	private static void suffocate(ServerPlayer p) {
		// the cold: the frost overlay builds (vanilla's powder-snow freeze, synced by the entity data) and slows you
		boolean cold = !SpaceSuit.full(p); // v0.18.2: a full Space Suit keeps the cold out even with no air left
		if (cold) {
			p.setTicksFrozen(Math.min(p.getTicksRequiredToFreeze() + 20, p.getTicksFrozen() + 5));
		}
		if (p.tickCount % 20 == 0) {
			if (cold) {
				p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1, false, false, true));
			}
			p.hurt(vacuum(p), 2.0f);
		}
	}

	public static DamageSource vacuum(ServerPlayer p) {
		return new DamageSource(p.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(VACUUM));
	}
}

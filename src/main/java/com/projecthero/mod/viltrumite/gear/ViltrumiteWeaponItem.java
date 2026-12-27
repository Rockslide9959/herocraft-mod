package com.projecthero.mod.viltrumite.gear;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.projecthero.mod.squad.Squads;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * v0.18.11: the Viltrumite weapons. Each one has a single right-click special (no power keys), a cooldown and a cost of 2 durability;
 * none of them ever hits you, your pets or squadmates (unless your squad has friendly fire on), or breaks a block.
 */
public class ViltrumiteWeaponItem extends SwordItem {
	public enum Special {
		/** War Blade: one wide cut at everything in front. */
		CLEAVE(110, 0, 10f, 10f),
		/** Spear: you lunge forward and run through everything in line. */
		THRUST(100, 0, 11f, 11f),
		/** Gauntlet: hold, let go: one heavy punch that sends the target flying. */
		HAYMAKER(120, 24, 10f, 18f),
		/** Thula's Braid Blade: the braid whips round and drags what it cuts to you. */
		LASH(100, 0, 9f, 9f),
		/** Conquest's Gauntlet: the haymaker with a shockwave behind it. */
		WAR_HAYMAKER(120, 24, 13f, 23f);

		public final int cooldown, fullCharge;
		public final float minDamage, maxDamage;

		Special(int cooldown, int fullCharge, float minDamage, float maxDamage) {
			this.cooldown = cooldown;
			this.fullCharge = fullCharge;
			this.minDamage = minDamage;
			this.maxDamage = maxDamage;
		}

		public boolean charged() {
			return fullCharge > 0;
		}
	}

	/** Against a player with the Viltrumite power: his toughness halved, then +50% (three times what any other weapon does). */
	public static final float VERSUS_POWER = 3f;
	/** The least charge (ticks) that throws a haymaker. */
	public static final int MIN_CHARGE = 8;
	private static final DustParticleOptions RED = new DustParticleOptions(new Vector3f(0.95f, 0.15f, 0.15f), 1.1f);

	/**
	 * The last blow one of these weapons struck, a swing or a special. Compared by identity, so a power, a beam or a thrown thing that
	 * lands while the weapon is only held gets nothing (all of those use the same "player attack" kind of damage).
	 */
	private static java.lang.ref.WeakReference<net.minecraft.world.damagesource.DamageSource> blow = new java.lang.ref.WeakReference<>(null);

	private final Special special;

	public ViltrumiteWeaponItem(Special special, Properties properties) {
		super(ViltrumGear.TIER, properties);
		this.special = special;
	}

	public Special special() {
		return special;
	}

	/** Was this blow struck with a Viltrumite weapon? They are made to kill Viltrumites: see {@code ViltrumiteEntity.blowFactor}. */
	public static boolean struck(net.minecraft.world.damagesource.DamageSource source) {
		return source != null && blow.get() == source;
	}

	private static net.minecraft.world.damagesource.DamageSource mark(net.minecraft.world.damagesource.DamageSource source) {
		blow = new java.lang.ref.WeakReference<>(source);
		return source;
	}

	/** Vanilla asks this once in every melee swing, with the source it then hurts the target (and the sweep's) with. */
	@Override
	public float getAttackDamageBonus(Entity target, float damage, net.minecraft.world.damagesource.DamageSource source) {
		mark(source);
		return super.getAttackDamageBonus(target, damage, source);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable(getDescriptionId() + ".hint").withStyle(ChatFormatting.GRAY));
		tooltip.add(Component.translatable(getDescriptionId() + ".special").withStyle(ChatFormatting.GOLD));
		tooltip.add(Component.translatable("item.projecthero.viltrumite_weapon.bonus", Math.round(com.projecthero.mod.viltrumite.ViltrumiteEntity.PLATING_DAMAGE * 100) - 100,
				Math.round(com.projecthero.mod.viltrumite.ViltrumiteEntity.PLATING_DAMAGE_NAMED * 100) - 100).withStyle(ChatFormatting.RED));
	}

	// ---------------------------------------------------------------- right-click

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (hand != InteractionHand.MAIN_HAND) {
			return InteractionResultHolder.pass(stack); // a second weapon in the other hand never doubles the special
		}
		if (special.charged()) {
			player.startUsingItem(hand);
			return InteractionResultHolder.consume(stack);
		}
		if (!level.isClientSide) {
			strike(player, 1f);
			spend(player, stack);
		}
		player.swing(hand, false);
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
	}

	@Override
	public int getUseDuration(ItemStack stack, LivingEntity entity) {
		return special.charged() ? 72000 : 0;
	}

	@Override
	public UseAnim getUseAnimation(ItemStack stack) {
		return special.charged() ? UseAnim.SPEAR : UseAnim.NONE;
	}

	@Override
	public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remaining) {
		int charge = getUseDuration(stack, entity) - remaining;
		if (level instanceof ServerLevel sl && charge >= MIN_CHARGE && charge % 3 == 0) {
			Vec3 h = entity.getEyePosition().add(entity.getLookAngle().scale(0.3)).add(0, 0.35, 0);
			sl.sendParticles(charge >= special.fullCharge ? ParticleTypes.CRIT : ParticleTypes.ELECTRIC_SPARK, h.x, h.y, h.z, 2, 0.15, 0.15, 0.15, 0.05);
		}
		if (!level.isClientSide && charge == special.fullCharge) {
			level.playSound(null, entity.getX(), entity.getY(), entity.getZ(), SoundEvents.ARMOR_EQUIP_NETHERITE.value(), SoundSource.PLAYERS, 1f, 1.5f);
		}
	}

	@Override
	public void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int remaining) {
		int charge = getUseDuration(stack, entity) - remaining;
		if (!(entity instanceof Player player) || charge < MIN_CHARGE) {
			return;
		}
		player.swing(InteractionHand.MAIN_HAND, false);
		if (!level.isClientSide) {
			strike(player, Math.min(1f, (charge - MIN_CHARGE) / (float) (special.fullCharge - MIN_CHARGE)));
			spend(player, stack);
		}
	}

	private void spend(Player player, ItemStack stack) {
		player.getCooldowns().addCooldown(this, special.cooldown);
		stack.hurtAndBreak(2, player, net.minecraft.world.entity.EquipmentSlot.MAINHAND);
	}

	// ---------------------------------------------------------------- the specials (server)

	/** Does this weapon's special for {@code p}; {@code charge} 0..1 only matters for the haymakers. Returns everything it hurt. */
	public List<LivingEntity> strike(Player p, float charge) {
		if (!(p.level() instanceof ServerLevel sl)) {
			return List.of();
		}
		float damage = Mth.lerp(charge, special.minDamage, special.maxDamage);
		return switch (special) {
			case CLEAVE -> cleave(sl, p, damage);
			case THRUST -> thrust(sl, p, damage);
			case LASH -> lash(sl, p, damage);
			case HAYMAKER, WAR_HAYMAKER -> haymaker(sl, p, damage, charge);
		};
	}

	private List<LivingEntity> cleave(ServerLevel sl, Player p, float damage) {
		List<LivingEntity> hit = new ArrayList<>();
		Vec3 look = p.getLookAngle();
		for (LivingEntity e : near(p, 4.5)) {
			if (facing(p, e) > 0.3 && hurt(sl, p, e, damage)) {
				shove(e, look.multiply(1, 0, 1).normalize().scale(0.6).add(0, 0.2, 0));
				hit.add(e);
			}
		}
		Vec3 c = p.getEyePosition().add(0, -0.4, 0);
		for (int i = -8; i <= 8; i++) {
			Vec3 d = look.yRot((float) Math.toRadians(i * 8.5));
			Vec3 at = c.add(d.scale(3.4));
			sl.sendParticles(RED, at.x, at.y, at.z, 2, 0.05, 0.05, 0.05, 0);
			if (i % 4 == 0) {
				sl.sendParticles(ParticleTypes.SWEEP_ATTACK, at.x, at.y, at.z, 1, 0, 0, 0, 0);
			}
		}
		sl.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.4f, 0.6f);
		return hit;
	}

	private List<LivingEntity> thrust(ServerLevel sl, Player p, float damage) {
		List<LivingEntity> hit = new ArrayList<>();
		Vec3 from = p.getEyePosition(), look = p.getLookAngle();
		double reach = clear(sl, p, 7.0);
		Vec3 to = from.add(look.scale(reach));
		for (LivingEntity e : near(p, 8)) {
			AABB box = e.getBoundingBox().inflate(0.6);
			if (facing(p, e) > 0 && (box.contains(from) || box.clip(from, to).isPresent()) && hurt(sl, p, e, damage)) {
				hit.add(e);
			}
		}
		p.setDeltaMovement(look.x * 1.1, Mth.clamp(look.y * 0.8, -0.6, 0.6) + (p.onGround() ? 0.15 : 0), look.z * 1.1);
		p.hurtMarked = true;
		for (double d = 1; d <= reach; d += 0.35) {
			Vec3 at = from.add(look.scale(d)).add(0, -0.3, 0);
			sl.sendParticles(d % 0.7 < 0.35 ? RED : new DustParticleOptions(new Vector3f(0.9f, 0.95f, 1f), 0.8f), at.x, at.y, at.z, 1, 0.02, 0.02, 0.02, 0);
		}
		sl.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.TRIDENT_RIPTIDE_1.value(), SoundSource.PLAYERS, 0.9f, 1.4f);
		return hit;
	}

	private List<LivingEntity> lash(ServerLevel sl, Player p, float damage) {
		List<LivingEntity> hit = new ArrayList<>();
		Vec3 c = p.getEyePosition().add(0, -0.3, 0), look = p.getLookAngle();
		for (LivingEntity e : near(p, 6)) {
			if (facing(p, e) > 0.55 && hurt(sl, p, e, damage)) {
				Vec3 pull = p.position().subtract(e.position());
				double far = pull.horizontalDistance();
				if (far > 1.8) {
					shove(e, pull.normalize().scale(Math.min(1.1, far * 0.2)).add(0, 0.15, 0));
				}
				hit.add(e);
			}
		}
		for (int i = 0; i <= 26; i++) { // the braid's curl: out along the look, waving
			double t = i / 26.0;
			Vec3 at = c.add(look.yRot((float) (Math.sin(t * Math.PI * 1.5) * 0.55 * (1 - t * 0.4))).scale(0.8 + t * 5.0));
			sl.sendParticles(new DustParticleOptions(new Vector3f(0.28f, 0.33f, 0.42f), 1.3f), at.x, at.y, at.z, 2, 0.04, 0.04, 0.04, 0);
			if (i > 23) {
				sl.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 3, 0.1, 0.1, 0.1, 0.1);
			}
		}
		sl.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.FISHING_BOBBER_THROW, SoundSource.PLAYERS, 1.2f, 0.5f);
		sl.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1f, 1.5f);
		return hit;
	}

	private List<LivingEntity> haymaker(ServerLevel sl, Player p, float damage, float charge) {
		List<LivingEntity> hit = new ArrayList<>();
		Vec3 look = p.getLookAngle();
		LivingEntity mark = near(p, 4).stream().filter(e -> facing(p, e) > 0.6).min(Comparator.comparingDouble(p::distanceToSqr)).orElse(null);
		Vec3 at = mark == null ? p.getEyePosition().add(look.scale(2.2)) : mark.getBoundingBox().getCenter();
		if (mark != null && hurt(sl, p, mark, damage)) {
			shove(mark, look.scale(1.0 + 1.1 * charge).add(0, 0.35, 0));
			hit.add(mark);
		}
		if (special == Special.WAR_HAYMAKER) {
			for (LivingEntity e : near(p, 8)) {
				if (e != mark && facing(p, e) > 0 && e.getBoundingBox().getCenter().distanceTo(at) < 3.5 && hurt(sl, p, e, damage * 0.5f)) {
					shove(e, e.position().subtract(at).multiply(1, 0, 1).normalize().scale(0.8).add(0, 0.3, 0));
					hit.add(e);
				}
			}
			for (int i = 0; i < 28; i++) {
				double a = i * Math.PI * 2 / 28;
				sl.sendParticles(ParticleTypes.CLOUD, at.x, at.y, at.z, 0, Math.cos(a), 0.05, Math.sin(a), 0.45);
			}
			sl.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 1, 0, 0, 0, 0);
		}
		if (!hit.isEmpty()) {
			sl.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 18, 0.3, 0.3, 0.3, 0.5);
			sl.sendParticles(ParticleTypes.SONIC_BOOM, at.x, at.y, at.z, 1, 0, 0, 0, 0);
			sl.playSound(null, at.x, at.y, at.z, SoundEvents.MACE_SMASH_GROUND, SoundSource.PLAYERS, 1.3f, special == Special.WAR_HAYMAKER ? 0.6f : 0.85f);
		} else {
			sl.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, 1f, 0.7f);
		}
		return hit;
	}

	// ---------------------------------------------------------------- shared

	/** Everything the special may touch within {@code r} that {@code p} can see. */
	private static List<LivingEntity> near(Player p, double r) {
		return p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(r), e -> mayHit(p, e) && p.distanceTo(e) <= r + e.getBbWidth()
				&& p.hasLineOfSight(e));
	}

	static boolean mayHit(Player p, Entity e) {
		return e != p && e.isAlive() && !e.isSpectator() && !(e instanceof ArmorStand) && !e.isPassengerOfSameVehicle(p) && !Squads.sparesFromHarm(p, e)
				&& !(e.isAlliedTo(p) && !(e instanceof Player)) && !(e instanceof OwnableEntity o && p.getUUID().equals(o.getOwnerUUID()));
	}

	/** How squarely {@code p} faces {@code e}: 1 straight ahead, 0 to the side (1 when it stands on top of them). */
	private static double facing(Player p, LivingEntity e) {
		Vec3 d = e.getBoundingBox().getCenter().subtract(p.getEyePosition());
		return d.lengthSqr() < 1 ? 1 : p.getLookAngle().dot(d.normalize());
	}

	private static double clear(ServerLevel sl, Player p, double max) {
		Vec3 from = p.getEyePosition();
		var hit = sl.clip(new net.minecraft.world.level.ClipContext(from, from.add(p.getLookAngle().scale(max)), net.minecraft.world.level.ClipContext.Block.COLLIDER,
				net.minecraft.world.level.ClipContext.Fluid.NONE, p));
		return Math.min(max, hit.getLocation().distanceTo(from));
	}

	private static boolean hurt(ServerLevel sl, Player p, LivingEntity e, float damage) {
		return e.hurt(mark(sl.damageSources().playerAttack(p)), damage);
	}

	/** Pushes by {@code v}, less for the ones that resist being knocked back (bosses don't move at all). */
	private static void shove(LivingEntity e, Vec3 v) {
		double k = 1 - Mth.clamp(e.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), 0, 1);
		if (k > 0) {
			e.push(v.x * k, v.y * k, v.z * k);
			e.hurtMarked = true;
		}
	}
}

package com.projecthero.mod.hulk.antigamma;

import java.util.List;

import com.projecthero.mod.firearm.Gunfire;
import com.projecthero.mod.hulk.AntiGamma;
import com.projecthero.mod.hulk.HulkConfig;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: "guns and grenade launchers and blasters and stuff"): the anti-gamma weapons used with right-click. The Blaster fires
 * an instant bolt for one Anti-Gamma Round, the Launcher shoots an Anti-Gamma Grenade that bursts where it lands, and the grenade itself
 * can be thrown by hand. No durability; the Hulk's own hands can't use them ({@code HulkDamage.isForbidden}).
 */
public class AntiGammaWeaponItem extends Item {
	public enum Kind { BLASTER, LAUNCHER, GRENADE }

	private final Kind kind;

	public AntiGammaWeaponItem(Kind kind, Properties properties) {
		super(properties);
		this.kind = kind;
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		HulkConfig.AntiGammaRules cfg = HulkConfig.antiGamma();
		if (kind == Kind.GRENADE) {
			player.getCooldowns().addCooldown(this, cfg.grenadeCooldownTicks);
			if (level instanceof ServerLevel server) {
				AntiGammaGrenadeEntity.launch(server, player, false);
				server.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, 0.7f, 0.6f);
			}
			player.awardStat(Stats.ITEM_USED.get(this));
			stack.consume(1, player);
			return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
		}
		Item ammo = kind == Kind.BLASTER ? AntiGammaItems.ROUNDS : AntiGammaItems.GRENADE;
		if (!AntiGamma.hasAmmo(player, ammo)) {
			if (!level.isClientSide()) {
				level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 0.6f, 1.4f);
				player.displayClientMessage(Component.translatable("message.projecthero.anti_gamma.no_ammo", ammo.getDescription())
						.withStyle(ChatFormatting.RED), true);
			}
			return InteractionResultHolder.fail(stack);
		}
		player.getCooldowns().addCooldown(this, kind == Kind.BLASTER ? cfg.blasterCooldownTicks : cfg.launcherCooldownTicks);
		if (level instanceof ServerLevel server && player instanceof ServerPlayer shooter) {
			AntiGamma.useAmmo(player, ammo);
			if (kind == Kind.BLASTER) {
				bolt(server, shooter, hand, cfg);
			} else {
				AntiGammaGrenadeEntity.launch(server, player, true);
				server.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 1.2f,
						0.6f);
				server.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.DISPENSER_LAUNCH, SoundSource.PLAYERS, 1.0f, 0.6f);
			}
			player.awardStat(Stats.ITEM_USED.get(this));
		}
		return InteractionResultHolder.consume(stack);
	}

	private static void bolt(ServerLevel level, ServerPlayer shooter, InteractionHand hand, HulkConfig.AntiGammaRules cfg) {
		Vec3 eye = shooter.getEyePosition();
		Vec3 look = shooter.getLookAngle();
		Vec3 end = level.clip(new ClipContext(eye, eye.add(look.scale(cfg.blasterRange)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
				shooter)).getLocation();
		EntityHitResult hit = ProjectileUtil.getEntityHitResult(level, shooter, eye, end, new AABB(eye, end).inflate(1.0),
				e -> e.isAlive() && e.isPickable() && !e.isSpectator());
		if (hit != null && hit.getType() != HitResult.Type.MISS) {
			// (an entity hit's own location is its feet)
			end = hit.getEntity().getBoundingBox().inflate(hit.getEntity().getPickRadius()).clip(eye, end)
					.orElse(hit.getEntity().getBoundingBox().getCenter());
		}
		level.playSound(null, shooter.getX(), shooter.getY(), shooter.getZ(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.35f, 2.0f);
		level.playSound(null, shooter.getX(), shooter.getY(), shooter.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.9f, 1.8f);
		Vec3 up = Math.abs(look.y) > 0.99 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
		boolean right = (hand == InteractionHand.MAIN_HAND) == (shooter.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT);
		Vec3 muzzle = eye.add(look.scale(0.9)).add(look.cross(up).normalize().scale(right ? 0.35 : -0.35)).subtract(0, 0.25, 0);
		Vec3 path = end.subtract(muzzle);
		int steps = (int) Math.min(120, path.length() / 0.4);
		for (int i = 0; i <= steps; i++) {
			Vec3 p = muzzle.add(path.scale(i / (double) Math.max(1, steps)));
			level.sendParticles(AntiGamma.DUST, p.x, p.y, p.z, 1, 0.0, 0.0, 0.0, 0.0);
		}
		level.sendParticles(ParticleTypes.WITCH, end.x, end.y, end.z, 8, 0.1, 0.1, 0.1, 0.0);
		if (hit != null && hit.getEntity() instanceof LivingEntity target && com.projecthero.mod.combat.HeroTargets.canHarm(shooter, target)) {
			target.invulnerableTime = 0; // like the guns: every bolt lands
			Gunfire.hit(() -> target.hurt(level.damageSources().playerAttack(shooter), cfg.blasterDamage));
			AntiGamma.hit(target, shooter, cfg.blasterDose);
		}
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
		String id = "item.projecthero.anti_gamma_" + kind.name().toLowerCase(java.util.Locale.ROOT);
		lines.add(Component.translatable(id + ".tip").withStyle(ChatFormatting.LIGHT_PURPLE));
		lines.add(Component.translatable(id + ".use").withStyle(ChatFormatting.GRAY));
	}
}

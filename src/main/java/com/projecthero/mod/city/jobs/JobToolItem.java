package com.projecthero.mod.city.jobs;

import java.util.List;

import com.projecthero.mod.city.CityDamageTracker;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** v0.18.11 City v2 part 5: what the City hands out for work. The fire extinguisher works for anybody anywhere; the others do their job on a shift. */
public class JobToolItem extends Item {
	public enum Kind {
		FIRE_EXTINGUISHER, BUILDERS_TROWEL, FIRST_AID_KIT, MAGNIFYING_GLASS, PARCEL;

		public String id() {
			return name().toLowerCase(java.util.Locale.ROOT);
		}
	}

	private static final int AID_TICKS = 40;
	private static final double SPRAY = 7;
	public final Kind kind;

	public JobToolItem(Kind kind, Properties properties) {
		super(properties);
		this.kind = kind;
	}

	private boolean held() {
		return kind == Kind.FIRE_EXTINGUISHER || kind == Kind.FIRST_AID_KIT;
	}

	@Override
	public int getUseDuration(ItemStack stack, LivingEntity user) {
		return kind == Kind.FIRE_EXTINGUISHER ? 72000 : kind == Kind.FIRST_AID_KIT ? AID_TICKS : 0;
	}

	@Override
	public UseAnim getUseAnimation(ItemStack stack) {
		return kind == Kind.FIRST_AID_KIT ? UseAnim.BRUSH : UseAnim.NONE;
	}

	@Override
	public InteractionResult useOn(UseOnContext c) {
		if (kind != Kind.BUILDERS_TROWEL || c.getPlayer() == null) {
			return InteractionResult.PASS;
		}
		if (c.getPlayer() instanceof ServerPlayer p) {
			work(p, c.getItemInHand(), c.getClickedPos());
		}
		return InteractionResult.sidedSuccess(c.getLevel().isClientSide());
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (held()) {
			player.startUsingItem(hand);
			return InteractionResultHolder.consume(stack);
		}
		if (player instanceof ServerPlayer p) {
			HitResult hit = p.pick(5, 1, false);
			work(p, stack, hit.getType() == HitResult.Type.MISS ? p.blockPosition() : BlockPos.containing(hit.getLocation()));
		}
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
	}

	/** One go with a tool that is clicked, not held. */
	private void work(ServerPlayer p, ItemStack stack, BlockPos at) {
		Shift s = CityJobs.shift(p);
		p.getCooldowns().addCooldown(this, kind == Kind.BUILDERS_TROWEL ? 5 : 10);
		if (s == null || s.task == null || !s.task.use(p.serverLevel(), p, kind, at)) {
			p.displayClientMessage(Component.translatable("item.projecthero." + kind.id() + (s == null ? ".off_duty" : ".nothing")).withStyle(ChatFormatting.GRAY), true);
		}
	}

	@Override
	public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
		if (kind == Kind.FIRST_AID_KIT && user instanceof ServerPlayer p) {
			work(p, stack, p.blockPosition());
		}
		return stack;
	}

	@Override
	public void onUseTick(Level level, LivingEntity user, ItemStack stack, int left) {
		if (!(level instanceof ServerLevel sl)) {
			return;
		}
		if (kind == Kind.FIRST_AID_KIT) {
			if (left % 8 == 0) {
				sl.playSound(null, user.blockPosition(), SoundEvents.WOOL_PLACE, SoundSource.PLAYERS, 0.5f, 1.4f);
			}
			return;
		}
		Vec3 eye = user.getEyePosition();
		Vec3 look = user.getLookAngle();
		Vec3 end = sl.clip(new ClipContext(eye, eye.add(look.scale(SPRAY)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, user)).getLocation();
		Vec3 side = look.cross(new Vec3(0, 1, 0)).normalize().scale(user.getUsedItemHand() == InteractionHand.MAIN_HAND ? 0.32 : -0.32);
		Vec3 nozzle = eye.add(side).add(look.scale(0.7)).add(0, -0.28, 0);
		Vec3 way = end.subtract(nozzle).normalize();
		for (int i = 0; i < 5; i++) {
			// (count 0: the offset is the speed)
			double sp = 0.55 + sl.random.nextDouble() * 0.25;
			sl.sendParticles(i % 2 == 0 ? ParticleTypes.CLOUD : ParticleTypes.SNOWFLAKE, nozzle.x, nozzle.y, nozzle.z, 0, way.x + sl.random.nextGaussian() * 0.07,
					way.y + sl.random.nextGaussian() * 0.07, way.z + sl.random.nextGaussian() * 0.07, sp);
		}
		if (left % 4 == 0) {
			sl.playSound(null, user.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.25f, 1.7f);
		}
		if (left % 3 != 0) {
			return;
		}
		int out = 0;
		for (double d = 1; d <= SPRAY && out < 2; d += 0.7) {
			Vec3 at = eye.add(look.scale(d));
			if (at.distanceToSqr(eye) > end.distanceToSqr(eye) + 2.5) {
				break;
			}
			for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(at.add(-0.8, -0.9, -0.8)), BlockPos.containing(at.add(0.8, 0.8, 0.8)))) {
				if (out < 2 && sl.getBlockState(p).getBlock() instanceof BaseFireBlock && !(user instanceof Player pl && !sl.mayInteract(pl, p))) {
					douse(sl, p.immutable());
					out++;
				}
			}
		}
		for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, new AABB(eye, end).inflate(0.8), LivingEntity::isOnFire)) {
			if (e != user) {
				e.clearFire();
			}
		}
		if (user.isOnFire() && look.y < -0.7) {
			user.clearFire(); // (down at your own feet)
		}
	}

	static void douse(ServerLevel level, BlockPos fire) {
		CityDamageTracker.suppressed(() -> level.removeBlock(fire, false));
		level.playSound(null, fire, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.6f, 1.1f);
		level.sendParticles(ParticleTypes.CLOUD, fire.getX() + 0.5, fire.getY() + 0.4, fire.getZ() + 0.5, 8, 0.3, 0.2, 0.3, 0.02);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, fire.getX() + 0.5, fire.getY() + 0.6, fire.getZ() + 0.5, 4, 0.2, 0.2, 0.2, 0.01);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("item.projecthero." + kind.id() + ".desc").withStyle(ChatFormatting.GRAY));
	}
}

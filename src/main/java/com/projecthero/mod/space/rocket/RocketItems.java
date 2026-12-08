package com.projecthero.mod.space.rocket;

import java.util.List;

import com.projecthero.mod.space.SpaceDimensions;
import com.projecthero.mod.space.SpaceTravel;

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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;

/** v0.18.2: the rocket's items: the four parts, the packed-up rocket, its fuel and the Distress Signal. */
public final class RocketItems {
	private RocketItems() {
	}

	private static class Described extends Item {
		Described(Properties p) {
			super(p);
		}

		@Override
		public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
			lines.add(Component.translatable(getDescriptionId() + ".desc").withStyle(ChatFormatting.GRAY));
		}
	}

	/** One of the four parts, fitted on a finished pad in order. */
	public static final class Part extends Described {
		public final int stage;

		Part(Properties p, int stage) {
			super(p);
			this.stage = stage;
		}
	}

	public static final class Fuel extends Described {
		Fuel(Properties p) {
			super(p);
		}
	}

	/** A whole rocket in your pocket: it stands back up on a finished pad, or on any flat open ground. */
	public static final class Packed extends Described {
		Packed(Properties p) {
			super(p);
		}

		@Override
		public InteractionResult useOn(UseOnContext ctx) {
			if (ctx.getPlayer() instanceof ServerPlayer p) {
				Rockets.unpack(p, (ServerLevel) ctx.getLevel(), ctx.getClickedPos().relative(ctx.getClickedFace()), ctx.getItemInHand());
			}
			return InteractionResult.sidedSuccess(ctx.getLevel().isClientSide);
		}

		@Override
		public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
			lines.add(Component.translatable("projecthero.rocket.fuel", stack.getOrDefault(Rockets.FUEL, 0), RocketMath.TANK).withStyle(ChatFormatting.GOLD));
			super.appendHoverText(stack, ctx, lines, flag);
		}
	}

	/** Hold it up under the open sky for 8 seconds on another world, and you are fetched home to Earth. One use. */
	public static final class Distress extends Described {
		static final int HOLD = 160;

		Distress(Properties p) {
			super(p);
		}

		@Override
		public int getUseDuration(ItemStack s, LivingEntity e) {
			return HOLD;
		}

		@Override
		public UseAnim getUseAnimation(ItemStack s) {
			return UseAnim.BOW;
		}

		@Override
		public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
			ItemStack s = p.getItemInHand(hand);
			String no = !SpaceDimensions.isSpaceRelated(level.dimension()) ? "earth" : p.isPassenger() ? "riding"
					: SpaceDimensions.isPlanet(level.dimension()) && p.getEyeY() < level.getHeight(Heightmap.Types.MOTION_BLOCKING, p.getBlockX(), p.getBlockZ()) ? "sky" : null;
			if (no != null) {
				if (!level.isClientSide) {
					p.displayClientMessage(Component.translatable("item.projecthero.distress_signal." + no).withStyle(ChatFormatting.GRAY), true);
				}
				return InteractionResultHolder.fail(s);
			}
			p.startUsingItem(hand);
			return InteractionResultHolder.consume(s);
		}

		@Override
		public void onUseTick(Level level, LivingEntity e, ItemStack s, int left) {
			if (level instanceof ServerLevel sl) {
				int t = HOLD - left;
				for (int i = 0; i < 1 + t / 40; i++) {
					sl.sendParticles(ParticleTypes.FIREWORK, e.getX(), e.getEyeY() + 0.5 + (t * 0.7 + i * 2.3) % (4 + t / 4.0), e.getZ(), 1, 0.05, 0.1, 0.05, 0.01);
				}
				if (t % 20 == 0) {
					level.playSound(null, e.blockPosition(), Rockets.BEEP, SoundSource.PLAYERS, 0.8f, 0.8f + t / 200f);
					if (e instanceof ServerPlayer p) {
						p.displayClientMessage(Component.translatable("item.projecthero.distress_signal.hold", (left + 19) / 20).withStyle(ChatFormatting.AQUA), true);
					}
				}
			}
		}

		@Override
		public ItemStack finishUsingItem(ItemStack s, Level level, LivingEntity e) {
			if (e instanceof ServerPlayer p && SpaceDimensions.isSpaceRelated(level.dimension())) {
				s.consume(1, p);
				((ServerLevel) level).sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 6, p.getZ(), 120, 0.4, 5, 0.4, 0.02);
				level.playSound(null, p.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1, 1.4f);
				home(p);
				p.displayClientMessage(Component.translatable("item.projecthero.distress_signal.home").withStyle(ChatFormatting.AQUA), true);
			}
			return s;
		}

		/** To the player's bed (if it is on Earth), or the world spawn. */
		static void home(ServerPlayer p) {
			ServerLevel earth = p.server.overworld();
			DimensionTransition t = p.findRespawnPositionAndUseSpawnBlock(true, DimensionTransition.DO_NOTHING);
			Vec3 to = t.newLevel() == earth ? t.pos() : null;
			if (to == null) {
				BlockPos s = earth.getSharedSpawnPos();
				earth.getChunk(s);
				to = Vec3.atBottomCenterOf(earth.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, s));
			}
			p.fallDistance = 0;
			SpaceTravel.seamless(p, earth, to, Vec3.ZERO, earth.getGameTime());
		}
	}
}

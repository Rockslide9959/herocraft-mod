package com.projecthero.mod.space.mars.worm;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.space.gear.SpaceGear;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * v0.18.2: the Worm Tooth Blade. Right-click on sand: you dive in and race 14 blocks under it, then burst out, throwing enemies into the
 * air. Anywhere else it is a short dash. The dash itself runs on the player's own client ({@link #DASH}).
 */
public class WormToothBlade extends SwordItem {
	public static final int UNDER = 1, SHORT = 2;
	public static final double SPEED = 1.1;
	/** Set on somebody dashing: {@link #UNDER} the sand (and not drawn), or the {@link #SHORT} one. Seen by everyone. */
	public static final AttachmentType<Integer> DASH = AttachmentRegistry.create(ProjectHeroMod.id("sand_dash"), b -> b.syncWith(ByteBufCodecs.VAR_INT.cast(), AttachmentSyncPredicate.all()));
	private static final ResourceLocation STEP = ProjectHeroMod.id("sand_dash_step");
	/** The last tick of each dash; cleared when the server stops. */
	private static final Map<UUID, Integer> RUNNING = new HashMap<>();

	public WormToothBlade(Properties p) {
		super(SpaceGear.STAR_ALLOY_TIER, p);
	}

	static void clear() {
		RUNNING.clear();
	}

	private static BlockState under(Player p) {
		return p.level().getBlockState(BlockPos.containing(p.getX(), p.getY() - 0.4, p.getZ()));
	}

	private static boolean sand(BlockState s) {
		return s.is(BlockTags.SAND) || WormGround.sand(s);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (player.isPassenger()) {
			return InteractionResultHolder.pass(stack);
		}
		if (player instanceof ServerPlayer p) {
			boolean under = p.onGround() && sand(under(p));
			p.setAttached(DASH, under ? UNDER : SHORT);
			RUNNING.put(p.getUUID(), p.server.getTickCount() + (under ? 13 : 5));
			p.getCooldowns().addCooldown(this, under ? 100 : 60);
			stack.hurtAndBreak(1, p, hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
			if (under) {
				var step = p.getAttribute(Attributes.STEP_HEIGHT);
				if (step != null) {
					step.addOrUpdateTransientModifier(new AttributeModifier(STEP, 1.6, AttributeModifier.Operation.ADD_VALUE));
				}
			}
			level.playSound(null, p.getX(), p.getY(), p.getZ(), under ? SoundEvents.WARDEN_DIG : SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.8f, under ? 1.7f : 0.7f);
		}
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
	}

	static void tick(MinecraftServer server) {
		if (RUNNING.isEmpty()) {
			return;
		}
		RUNNING.entrySet().removeIf(e -> {
			ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
			if (p == null) {
				return true;
			}
			boolean under = p.getAttachedOrElse(DASH, 0) == UNDER;
			BlockState s = under(p);
			if (under && !s.isAir()) {
				p.serverLevel().sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, s), p.getX(), p.getY() + 0.2, p.getZ(), 24, 0.5, 0.2, 0.5, 0.15);
				p.serverLevel().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.SAND_BREAK, SoundSource.PLAYERS, 0.9f, 0.6f);
			}
			p.resetFallDistance();
			if (p.isAlive() && !p.isPassenger() && server.getTickCount() < e.getValue() && (!under || s.isAir() || sand(s))) {
				return false;
			}
			stop(p);
			if (under && p.isAlive()) {
				burst(p, s);
			}
			return true;
		});
	}

	static void stop(ServerPlayer p) {
		p.removeAttached(DASH);
		var step = p.getAttribute(Attributes.STEP_HEIGHT);
		if (step != null) {
			step.removeModifier(STEP);
		}
	}

	/** Out of the sand: everyone within 3.5 blocks it may hurt is cut and thrown up. */
	private static void burst(ServerPlayer p, BlockState s) {
		ServerLevel level = p.serverLevel();
		if (!s.isAir()) {
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, s), p.getX(), p.getY() + 0.3, p.getZ(), 120, 1.4, 0.4, 1.4, 0.3);
			level.sendParticles(new BlockParticleOption(ParticleTypes.DUST_PILLAR, s), p.getX(), p.getY() + 0.1, p.getZ(), 50, 1.2, 0.1, 1.2, 0.4);
		}
		level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.WARDEN_EMERGE, SoundSource.PLAYERS, 0.9f, 1.8f);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(3.5, 2, 3.5), e -> e != p && HeroTargets.canHarm(p, e))) {
			if (e.hurt(p.damageSources().playerAttack(p), 10)) {
				double k = 1 - Mth.clamp(e.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), 0, 1);
				e.setDeltaMovement(e.getDeltaMovement().add(0, 0.85 * k, 0));
				e.hurtMarked = true;
			}
		}
		p.setDeltaMovement(p.getLookAngle().x * 0.4, 0.55, p.getLookAngle().z * 0.4);
		p.hurtMarked = true;
	}

	@Override
	public boolean isValidRepairItem(ItemStack blade, ItemStack with) {
		return with.is(MarsWorm.TOOTH);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
		lines.add(Component.translatable(getDescriptionId() + ".desc").withStyle(ChatFormatting.GRAY));
	}
}

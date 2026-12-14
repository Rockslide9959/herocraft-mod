package com.projecthero.mod.arthur;

import com.mojang.serialization.MapCodec;
import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.Unbreakable;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * v0.18.2 Arthur Pendragon's things: <b>Excalibur</b> (the sword, his alone: {@link Arthur#auditExcalibur}) and <b>the Sword in the
 * Stone</b>, a block that generates rarely on the surface of temperate grassland and woodland biomes. Right-click it with an empty hand
 * and the sword comes out: you become Arthur. The stone stays behind, empty ({@link SwordInStoneBlock#PULLED}).
 */
public final class ArthurItems {
	public static Item EXCALIBUR;
	/** v0.18.7: the Sword in the Stone's sword (the first stage; it shatters at 5 Seals, {@link Arthur#breakCaliburn}). */
	public static Item CALIBURN;
	/** v0.18.7: what is left of Caliburn. Thrown into a lake or the sea, the Lady of the Lake answers ({@link Arthur#lakeCheck}). */
	public static Item CALIBURN_FRAGMENTS;
	/** v0.18.7: the Lady of the Lake's hand, a short scene (visual only, never saved). */
	public static net.minecraft.world.entity.EntityType<LadyHandEntity> LADY_HAND;
	public static Block SWORD_IN_STONE;
	public static Item SWORD_IN_STONE_ITEM;

	public static final ResourceKey<PlacedFeature> STONE_FEATURE = ResourceKey.create(Registries.PLACED_FEATURE,
			ProjectHeroMod.id("sword_in_the_stone"));

	private ArthurItems() {
	}

	public static void initialize() {
		if (EXCALIBUR != null) {
			return;
		}
		// 1 + 4 (netherite) + 7 = 12 attack damage, 1.6 speed
		EXCALIBUR = Registry.register(BuiltInRegistries.ITEM, ProjectHeroMod.id("excalibur"),
				new ExcaliburItem(new Item.Properties().rarity(Rarity.EPIC).fireResistant().stacksTo(1)
						.component(DataComponents.UNBREAKABLE, new Unbreakable(false))
						.attributes(SwordItem.createAttributes(Tiers.NETHERITE, 7, -2.4f))));
		// v0.18.7: 1 + 0 (gold) + 8 = 9 attack damage, 1.6 speed
		CALIBURN = Registry.register(BuiltInRegistries.ITEM, ProjectHeroMod.id("caliburn"),
				new CaliburnItem(new Item.Properties().rarity(Rarity.RARE).fireResistant().stacksTo(1)
						.component(DataComponents.UNBREAKABLE, new Unbreakable(false))
						.attributes(SwordItem.createAttributes(Tiers.GOLD, ArthurConfig.CALIBURN_DAMAGE_BONUS, -2.4f))));
		CALIBURN_FRAGMENTS = Registry.register(BuiltInRegistries.ITEM, ProjectHeroMod.id("caliburn_fragments"),
				new Item(new Item.Properties().rarity(Rarity.RARE).fireResistant().stacksTo(1)) {
					@Override
					public void appendHoverText(ItemStack stack, TooltipContext context, java.util.List<Component> tooltip, TooltipFlag flag) {
						tooltip.add(Component.translatable("item.projecthero.caliburn_fragments.tip").withStyle(ChatFormatting.GOLD));
						tooltip.add(Component.translatable("item.projecthero.caliburn_fragments.tip2").withStyle(ChatFormatting.GRAY));
					}

					@Override
					public boolean isFoil(ItemStack stack) {
						return true;
					}
				});
		LADY_HAND = Registry.register(BuiltInRegistries.ENTITY_TYPE, ProjectHeroMod.id("lady_of_the_lake_hand"),
				net.minecraft.world.entity.EntityType.Builder.<LadyHandEntity>of(LadyHandEntity::new, net.minecraft.world.entity.MobCategory.MISC)
						.sized(0.6f, 2.0f).clientTrackingRange(10).updateInterval(20).noSave().build("lady_of_the_lake_hand"));
		SWORD_IN_STONE = Registry.register(BuiltInRegistries.BLOCK, ProjectHeroMod.id("sword_in_the_stone"),
				new SwordInStoneBlock(BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(-1.0f, 3600000.0f)
						.sound(SoundType.STONE).noOcclusion().lightLevel(s -> s.getValue(SwordInStoneBlock.PULLED) ? 0 : 6)));
		SWORD_IN_STONE_ITEM = Registry.register(BuiltInRegistries.ITEM, ProjectHeroMod.id("sword_in_the_stone"),
				new BlockItem(SWORD_IN_STONE, new Item.Properties().rarity(Rarity.EPIC)) {
					@Override
					public void appendHoverText(ItemStack stack, TooltipContext context, java.util.List<Component> tooltip, TooltipFlag flag) {
						tooltip.add(Component.translatable("block.projecthero.sword_in_the_stone.tip").withStyle(ChatFormatting.GOLD));
					}
				});
		// v0.18.2: while Arthur is held back (ReleaseGate) no Sword in the Stone generates
		java.util.function.Predicate<net.fabricmc.fabric.api.biome.v1.BiomeSelectionContext> biomes = BiomeSelectors.includeByKey(Biomes.PLAINS,
				Biomes.SUNFLOWER_PLAINS, Biomes.MEADOW, Biomes.FOREST, Biomes.FLOWER_FOREST, Biomes.BIRCH_FOREST, Biomes.CHERRY_GROVE);
		BiomeModifications.addFeature(ctx -> stoneGenerates() && biomes.test(ctx), GenerationStep.Decoration.VEGETAL_DECORATION,
				STONE_FEATURE);
	}

	/** v0.18.2: the Sword in the Stone only generates while Arthur is not held back by {@code ReleaseGate} (the gametests check this). */
	public static boolean stoneGenerates() {
		return !com.projecthero.mod.hero.ReleaseGate.hidesHero(Arthur.KEY);
	}

	public static void addToCreativeTab(CreativeModeTab.Output output) {
		output.accept(SWORD_IN_STONE_ITEM);
		output.accept(CALIBURN);
		output.accept(CALIBURN_FRAGMENTS);
		output.accept(EXCALIBUR);
	}

	public static boolean isExcalibur(ItemStack stack) {
		return EXCALIBUR != null && !stack.isEmpty() && stack.is(EXCALIBUR);
	}

	/** v0.18.7 */
	public static boolean isCaliburn(ItemStack stack) {
		return CALIBURN != null && !stack.isEmpty() && stack.is(CALIBURN);
	}

	/** v0.18.7: his sword, either one (the combo, the guard, the moves and the "his alone" rule take both). */
	public static boolean isSword(ItemStack stack) {
		return isExcalibur(stack) || isCaliburn(stack);
	}

	public static boolean isFragments(ItemStack stack) {
		return CALIBURN_FRAGMENTS != null && !stack.isEmpty() && stack.is(CALIBURN_FRAGMENTS);
	}

	/**
	 * {@code player} pulls the sword from the stone at {@code pos}: the power, a pillar of light, a bell; the stone is left empty.
	 * Refused (the sword stays) if they are already Arthur or unique powers stop it. Public for the tests.
	 */
	public static boolean pull(ServerPlayer player, BlockPos pos) {
		ServerLevel level = player.serverLevel();
		BlockState state = level.getBlockState(pos);
		if (!state.is(SWORD_IN_STONE) || state.getValue(SwordInStoneBlock.PULLED)) {
			return false;
		}
		if (Arthur.hasPower(player)) {
			player.displayClientMessage(Component.translatable("message.projecthero.arthur.already").withStyle(ChatFormatting.GRAY), true);
			return false;
		}
		if (!Arthur.grant(player)) {
			player.displayClientMessage(Component.translatable("message.projecthero.arthur.stone_refuses").withStyle(ChatFormatting.GRAY), true);
			return false;
		}
		level.setBlock(pos, state.setValue(SwordInStoneBlock.PULLED, true), Block.UPDATE_ALL);
		Vec3 c = Vec3.atBottomCenterOf(pos).add(0, 1.0, 0);
		for (int i = 0; i < 24; i++) {
			level.sendParticles(ParticleTypes.END_ROD, c.x, c.y + i * 0.6, c.z, 3, 0.15, 0.2, 0.15, 0.0);
		}
		level.sendParticles(Arthur.dust(Arthur.GOLD, 1.6f), c.x, c.y, c.z, 60, 0.7, 0.6, 0.7, 0.0);
		level.playSound(null, pos, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 1.0f, 0.8f);
		level.playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.7f, 1.3f);
		return true;
	}

	/** Excalibur: a sword that only answers its king (the rest is {@link Arthur#auditExcalibur}). */
	public static class ExcaliburItem extends SwordItem {
		public ExcaliburItem(Item.Properties properties) {
			super(Tiers.NETHERITE, properties);
		}

		protected ExcaliburItem(net.minecraft.world.item.Tier tier, Item.Properties properties) {
			super(tier, properties);
		}

		@Override
		public void appendHoverText(ItemStack stack, TooltipContext context, java.util.List<Component> tooltip, TooltipFlag flag) {
			tooltip.add(Component.translatable("item.projecthero.excalibur.tip").withStyle(ChatFormatting.GOLD));
			tooltip.add(Component.translatable("item.projecthero.excalibur.tip2").withStyle(ChatFormatting.GRAY));
		}

		@Override
		public boolean isFoil(ItemStack stack) {
			return false;
		}

		/**
		 * v0.18.5 right click in the Arthur Pendragon form: Knight's Guard (held) -- raising it opens the Instinct Parry window
		 * ({@link ArthurMoves#guardUp}); {@link ArthurDamage} does the rest. Out of the form (or with the guard broken) it does nothing.
		 */
		@Override
		public net.minecraft.world.InteractionResultHolder<ItemStack> use(Level level, Player player, net.minecraft.world.InteractionHand hand) {
			ItemStack stack = player.getItemInHand(hand);
			if (hand != net.minecraft.world.InteractionHand.MAIN_HAND || !Arthur.inForm(player) || Arthur.guardBroken(player)
					|| ArthurMoves.busy(player)) {
				return net.minecraft.world.InteractionResultHolder.pass(stack);
			}
			player.startUsingItem(hand);
			if (player instanceof ServerPlayer sp) {
				ArthurMoves.guardUp(sp);
			}
			return net.minecraft.world.InteractionResultHolder.consume(stack);
		}

		@Override
		public net.minecraft.world.item.UseAnim getUseAnimation(ItemStack stack) {
			return net.minecraft.world.item.UseAnim.BLOCK;
		}

		@Override
		public int getUseDuration(ItemStack stack, net.minecraft.world.entity.LivingEntity entity) {
			return 72000;
		}
	}

	/**
	 * v0.18.7 Caliburn, the Sword of Selection: the sword in the stone. Golden, 9 attack damage, his alone and it comes back like
	 * Excalibur; the combo and the guard work the same. The kit is limited while he holds it ({@link ArthurConfig#CALIBURN_LOCKED}).
	 */
	public static class CaliburnItem extends ExcaliburItem {
		public CaliburnItem(Item.Properties properties) {
			super(Tiers.GOLD, properties);
		}

		@Override
		public void appendHoverText(ItemStack stack, TooltipContext context, java.util.List<Component> tooltip, TooltipFlag flag) {
			tooltip.add(Component.translatable("item.projecthero.caliburn.tip").withStyle(ChatFormatting.GOLD));
			tooltip.add(Component.translatable("item.projecthero.caliburn.tip2").withStyle(ChatFormatting.GRAY));
		}
	}

	/**
	 * v0.18.7: the Lady of the Lake's hand rising from the water with Excalibur ({@link Arthur#ladyOfTheLake}). Visual only: no
	 * collision, never saved, gone after {@link ArthurConfig#LADY_SCENE_TICKS}. The sword itself is handed over by the state
	 * ({@code swordDueAt}), so an unloaded scene never loses it. The look is {@code LadyHandRenderer}.
	 */
	public static class LadyHandEntity extends net.minecraft.world.entity.Entity {
		private static final net.minecraft.network.syncher.EntityDataAccessor<Integer> AGE = net.minecraft.network.syncher.SynchedEntityData
				.defineId(LadyHandEntity.class, net.minecraft.network.syncher.EntityDataSerializers.INT);
		/** The king it rises for (the sword flies toward him). Server side. */
		public java.util.UUID owner;

		public LadyHandEntity(net.minecraft.world.entity.EntityType<? extends LadyHandEntity> type, Level level) {
			super(type, level);
			noPhysics = true;
			setNoGravity(true);
		}

		@Override
		protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
			builder.define(AGE, 0);
		}

		/** Ticks since it began (synced, so a late viewer sees the right moment). */
		public int age() {
			return entityData.get(AGE);
		}

		@Override
		public void tick() {
			super.tick();
			if (level().isClientSide()) {
				return;
			}
			int a = age() + 1;
			entityData.set(AGE, a);
			ServerLevel level = (ServerLevel) level();
			Vec3 c = position();
			if (a <= 40 && a % 2 == 0) {
				level.sendParticles(ParticleTypes.SPLASH, c.x, c.y + 0.05, c.z, 8, 0.4, 0.0, 0.4, 0.1);
				level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, c.x, c.y - 0.4, c.z, 3, 0.3, 0.2, 0.3, 0.05);
			}
			if (a == 1) {
				level.playSound(null, c.x, c.y, c.z, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.PLAYERS, 1.0f, 0.7f);
				level.playSound(null, c.x, c.y, c.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0f, 0.6f);
			}
			if (a == 40) {
				level.playSound(null, c.x, c.y, c.z, SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 1.0f, 1.2f);
				level.sendParticles(ParticleTypes.END_ROD, c.x, c.y + 2.4, c.z, 20, 0.15, 0.6, 0.15, 0.02);
			}
			if (a > 40 && a < ArthurConfig.LADY_GIVE_AT && a % 3 == 0) {
				level.sendParticles(Arthur.dust(Arthur.GOLD, 1.0f), c.x, c.y + 2.6, c.z, 3, 0.1, 0.5, 0.1, 0.0);
			}
			if (a == ArthurConfig.LADY_GIVE_AT) {
				Player king = owner == null ? null : level.getPlayerByUUID(owner);
				Vec3 from = c.add(0, 2.6, 0);
				if (king != null) {
					Vec3 to = king.position().add(0, 1.2, 0);
					for (int i = 0; i <= 24; i++) {
						Vec3 q = from.lerp(to, i / 24.0);
						level.sendParticles(Arthur.dust(Arthur.GOLD, 1.2f), q.x, q.y, q.z, 2, 0.05, 0.05, 0.05, 0.0);
					}
				}
				level.playSound(null, from.x, from.y, from.z, SoundEvents.TRIDENT_RETURN, SoundSource.PLAYERS, 1.0f, 1.0f);
			}
			if (a > 70 && a % 4 == 0) {
				level.sendParticles(ParticleTypes.SPLASH, c.x, c.y + 0.05, c.z, 4, 0.3, 0.0, 0.3, 0.05);
			}
			if (a >= ArthurConfig.LADY_SCENE_TICKS) {
				discard();
			}
		}

		@Override
		protected void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
		}

		@Override
		protected void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
		}

		@Override
		public boolean isPickable() {
			return false;
		}

		@Override
		public boolean hurt(net.minecraft.world.damagesource.DamageSource source, float amount) {
			return false;
		}
	}

	/**
	 * The Sword in the Stone: a mossy stone with the sword standing in it (or, pulled, just the slit). Unbreakable. v0.18.7: right-click
	 * starts the Trial of the Stone ({@link StoneTrial}); {@code rise} shows the sword drawn part way.
	 */
	public static class SwordInStoneBlock extends Block {
		public static final MapCodec<SwordInStoneBlock> CODEC = simpleCodec(SwordInStoneBlock::new);
		public static final BooleanProperty PULLED = BooleanProperty.create("pulled");
		/** v0.18.7: how far the Trial of the Stone has drawn the sword up (0-2; {@link StoneTrial}). */
		public static final net.minecraft.world.level.block.state.properties.IntegerProperty RISE =
				net.minecraft.world.level.block.state.properties.IntegerProperty.create("rise", 0, StoneTrial.STEPS - 1);
		private static final VoxelShape STONE = Block.box(1, 0, 1, 15, 8, 15);
		private static final VoxelShape WITH_SWORD = Shapes.or(STONE, Block.box(7, 8, 7, 9, 24, 9));

		public SwordInStoneBlock(BlockBehaviour.Properties properties) {
			super(properties);
			registerDefaultState(stateDefinition.any().setValue(PULLED, false).setValue(RISE, 0));
		}

		@Override
		protected MapCodec<? extends Block> codec() {
			return CODEC;
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
			builder.add(PULLED, RISE);
		}

		@Override
		protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
			return state.getValue(PULLED) ? STONE : WITH_SWORD;
		}

		@Override
		protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
			return STONE;
		}

		@Override
		protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
			return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), net.minecraft.core.Direction.UP);
		}

		@Override
		protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
			if (state.getValue(PULLED)) {
				if (!level.isClientSide()) {
					player.displayClientMessage(Component.translatable("message.projecthero.arthur.stone_empty").withStyle(ChatFormatting.GRAY), true);
				}
				return InteractionResult.SUCCESS;
			}
			if (level.isClientSide()) {
				return InteractionResult.SUCCESS;
			}
			// v0.18.7 (user): the sword has to be won -- the Trial of the Stone ({@link StoneTrial}) ends in pull()
			StoneTrial.use((ServerPlayer) player, pos);
			return InteractionResult.CONSUME;
		}
	}
}

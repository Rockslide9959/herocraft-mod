package com.projecthero.mod.antman;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.antman.entity.AntEntity;
import com.projecthero.mod.antman.entity.AntManEntityTypes;
import com.projecthero.mod.antman.network.AntManActionPayload;
import com.projecthero.mod.antman.network.AntManShakePayload;
import com.projecthero.mod.antman.worldgen.AnthillFeature;
import com.projecthero.mod.hero.ReleaseGate;

import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;

/**
 * v0.18.11 Ant-Man (a Secondary power from a crafted suit; see {@code docs/ANT_MAN_DESIGN.md}): one entry point called from
 * {@code ProjectHeroMod.onInitialize} -- the blocks and items, the four ants, the anthill worldgen, the H / N payload, the damage
 * rules (tiny: no fall damage and 40% of mob hits miss; giant: no fall damage) and the lifecycle hooks. The per-player tick runs
 * from {@code AbilityRouter.serverTick}; static state is dropped by {@code ServerStateReset} through {@link #clearSessionState}.
 * Held back from public builds by {@code ReleaseGate.ANT_MAN}.
 */
public final class AntManMod {
	public static final ResourceKey<PlacedFeature> ANTHILL_PLACED = ResourceKey.create(Registries.PLACED_FEATURE, ProjectHeroMod.id("anthill"));

	private AntManMod() {
	}

	public static void initialize() {
		AntManEntityTypes.initialize();
		AntManSounds.initialize();
		// v0.18.11: the 1 px tiny form is under vanilla's 0.0625 floor on generic.scale (a floor only: nothing else changes size)
		if (net.minecraft.world.entity.ai.attributes.Attributes.SCALE.value() instanceof net.minecraft.world.entity.ai.attributes.RangedAttribute ranged
				&& ranged.getMinValue() > AntManConfig.SCALE_FLOOR) {
			((com.projecthero.mod.mixin.RangedAttributeAccessor) ranged).projecthero$setMinValue(AntManConfig.SCALE_FLOOR);
		} // v0.18.11: the films' shrink / grow sounds
		AntManItems.initialize();
		Registry.register(BuiltInRegistries.FEATURE, ProjectHeroMod.id("anthill"), new AnthillFeature());
		BiomeModifications.addFeature(BiomeSelectors.includeByKey(Biomes.PLAINS, Biomes.SUNFLOWER_PLAINS, Biomes.MEADOW, Biomes.FOREST,
				Biomes.FLOWER_FOREST, Biomes.BIRCH_FOREST, Biomes.SAVANNA, Biomes.TAIGA, Biomes.OLD_GROWTH_PINE_TAIGA, Biomes.DARK_FOREST),
				GenerationStep.Decoration.VEGETAL_DECORATION, ANTHILL_PLACED);
		PayloadTypeRegistry.playC2S().register(AntManActionPayload.TYPE, AntManActionPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(AntManShakePayload.TYPE, AntManShakePayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(AntManActionPayload.TYPE, (payload, context) -> {
			ServerPlayer p = context.player();
			if (payload.action() == AntManActionPayload.Action.SUIT) {
				if (AntMan.ownsH(p)) {
					AntManSuitUp.pack(p); // packing the suit away is never suppressed: it is taking armour off
				}
				return;
			}
			if (!AntMan.ownsKeys(p) || com.projecthero.mod.hero.PowerSuppression.refuse(p, payload.action())) {
				return;
			}
			switch (payload.action()) {
				case HELMET -> AntMan.toggleHelmet(p);
				case COMMAND -> AntManAbilities.c(p, false);
				case WHEEL -> AntManAbilities.wheel(p, payload.arg());
				default -> {
				}
			}
		});
		ServerLivingEntityEvents.ALLOW_DAMAGE.register(AntManMod::allowDamage);
		ServerPlayerEvents.JOIN.register(AntMan::onPlayerJoin);
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> AntMan.onPlayerJoin(newPlayer));
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof ServerPlayer p && AntMan.peek(p) != null) {
				AntMan.clearTransient(p, true);
			}
		});
		ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, origin, destination) -> AntMan.clearTransient(player, false));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> AntMan.clearTransient(handler.getPlayer(), false));
	}

	public static void clearSessionState() {
		AntMan.clearSessionState();
	}

	/** Tiny or giant: no fall damage. Tiny: 40% of mob melee hits and projectiles miss him. */
	private static boolean allowDamage(LivingEntity entity, DamageSource source, float amount) {
		if (!(entity instanceof ServerPlayer p) || amount <= 0f || !AntMan.hasPower(p)) {
			return true;
		}
		if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return true;
		}
		if (AntManAbilities.dodging(p)) { // v0.18.11: Giant-Man's Shrink Dodge
			ServerLevel level = p.serverLevel();
			level.sendParticles(AntMan.RED, p.getX(), p.getY() + p.getBbHeight() * 0.5, p.getZ(), 8, 0.2, 0.3, 0.2, 0);
			level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PLAYER_ATTACK_NODAMAGE, SoundSource.PLAYERS, 0.6f, 1.4f);
			return false;
		}
		int size = AntMan.size(p);
		if (size == com.projecthero.mod.antman.data.AntManState.SIZE_NORMAL) {
			return true;
		}
		if (source.is(DamageTypeTags.IS_FALL)) {
			p.resetFallDistance();
			return false;
		}
		if (size == com.projecthero.mod.antman.data.AntManState.SIZE_TINY
				&& (source.getDirectEntity() instanceof Mob || source.getDirectEntity() instanceof Projectile)
				&& !(source.getEntity() instanceof net.minecraft.world.entity.player.Player)
				&& p.getRandom().nextFloat() < AntManConfig.TINY_DODGE) {
			ServerLevel level = p.serverLevel();
			level.sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY() + 0.1, p.getZ(), 3, 0.1, 0.05, 0.1, 0.01);
			level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PLAYER_ATTACK_NODAMAGE, SoundSource.PLAYERS, 0.4f, 1.8f);
			return false;
		}
		return true;
	}

	/** The anthill only generates while Ant-Man isn't held back (the feature checks too). */
	public static boolean generates() {
		return !ReleaseGate.hidesFeature(ReleaseGate.ANT_MAN);
	}

	/** Every summoned ant near {@code player} (tests / commands). */
	public static java.util.List<AntEntity> summons(ServerPlayer player) {
		return AntEntity.summonsOf(player, 64);
	}
}

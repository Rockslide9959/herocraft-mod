package com.projecthero.mod.mutant;

import org.joml.Vector3f;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.hero.power.PowerToggles;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 the awakening scene of the X-Gene: the eyes glow, the player doubles over, and at {@link #BURST_AT} the mutation bursts out
 * ({@link Mutants.Mutant#grant} then {@link Mutants.Mutant#burst}). The player is held still and can't be hurt while it plays. It is
 * kept through a relog and a death (/kill, the void), so a used X-Gene always ends in its power.
 */
public final class MutantAwakening {
	/** Ticks: the eyes light up, the player folds, the mutation bursts out, the scene ends. */
	public static final int FOLD_AT = 14, BURST_AT = 72, TOTAL = 112;

	private static final ResourceLocation SPEED_ID = PowerToggles.id("mutant_awakening_speed");
	private static final ResourceLocation JUMP_ID = PowerToggles.id("mutant_awakening_jump");

	/** {@code key}: the Mutant waking up; {@code start}: game time; {@code burst}: the power has been given. */
	public record Scene(String key, long start, boolean burst) {
		static final Codec<Scene> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.STRING.fieldOf("key").forGetter(Scene::key),
				Codec.LONG.fieldOf("start").forGetter(Scene::start),
				Codec.BOOL.optionalFieldOf("burst", false).forGetter(Scene::burst)).apply(i, Scene::new));
	}

	public static final AttachmentType<Scene> SCENE = AttachmentRegistry.create(ProjectHeroMod.id("mutant_awakening"),
			builder -> builder.persistent(Scene.CODEC).copyOnDeath()
					.syncWith(ByteBufCodecs.fromCodecWithRegistries(Scene.CODEC), AttachmentSyncPredicate.all()));

	private MutantAwakening() {
	}

	static void initialize() {
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> !(entity instanceof ServerPlayer p) || !active(p)
				|| source.is(DamageTypeTags.BYPASSES_INVULNERABILITY));
	}

	/** Client-safe. */
	public static boolean active(Player player) {
		return player.getAttachedOrElse(SCENE, null) != null;
	}

	/** Ticks into the scene, or -1. Client-safe. */
	public static int age(Player player) {
		Scene s = player.getAttachedOrElse(SCENE, null);
		return s == null ? -1 : (int) Math.max(0L, player.level().getGameTime() - s.start());
	}

	/** Starts the scene. False if one is already running. */
	public static boolean start(ServerPlayer player, Mutants.Mutant mutant) {
		if (active(player)) {
			return false;
		}
		player.stopRiding();
		player.setAttached(SCENE, new Scene(mutant.key(), player.level().getGameTime(), false));
		hold(player, true);
		sound(player, net.minecraft.sounds.SoundEvents.WARDEN_HEARTBEAT, 1.4f, 0.8f);
		return true;
	}

	/** Every player, every tick (and the tests). */
	public static void tick(ServerPlayer player) {
		Scene s = player.getAttachedOrElse(SCENE, null);
		if (s == null || !player.isAlive()) {
			return;
		}
		Mutants.Mutant mutant = Mutants.byKey(s.key());
		int age = age(player);
		if (mutant == null || age >= TOTAL && s.burst()) {
			player.removeAttached(SCENE);
			hold(player, false);
			return;
		}
		hold(player, true);
		ServerLevel level = (ServerLevel) player.level();
		if (!s.burst()) {
			build(level, player, mutant, age);
			if (age >= BURST_AT) {
				burst(level, player, mutant);
				player.setAttached(SCENE, new Scene(s.key(), level.getGameTime() - BURST_AT, true));
			}
		}
	}

	/** The seconds before the burst: a heartbeat that speeds up, bones creaking, light leaking from the eyes. */
	private static void build(ServerLevel level, ServerPlayer player, Mutants.Mutant mutant, int age) {
		int gap = age < 30 ? 14 : age < 54 ? 9 : 5;
		if (age % gap == 0) {
			sound(player, SoundEvents.WARDEN_HEARTBEAT, 1.2f, 0.8f + age * 0.008f);
		}
		if (age == FOLD_AT) {
			sound(player, SoundEvents.PLAYER_HURT, 0.8f, 0.7f);
		}
		if (age > FOLD_AT && age % 11 == 0) {
			sound(player, SoundEvents.TURTLE_EGG_CRACK, 0.8f, 0.6f);
		}
		if (age % 3 == 0) {
			Vec3 c = player.position().add(0, 1.0, 0);
			level.sendParticles(dust(mutant.colour(), 0.7f), c.x, c.y, c.z, 1 + age / 24, 0.35, 0.5, 0.35, 0.0);
		}
	}

	private static void burst(ServerLevel level, ServerPlayer player, Mutants.Mutant mutant) {
		if (!mutant.grant().test(player)) {
			if (mutant.holds().test(player)) {
				return; // given some other way during the scene
			}
			// someone else took it meanwhile (unique powers): draw again
			Mutants.Mutant other = Mutants.roll(player, player.getRandom());
			if (other == null || !other.grant().test(player)) {
				player.displayClientMessage(Component.translatable("message.projecthero.x_gene.nothing").withStyle(ChatFormatting.GRAY), false);
				return;
			}
			mutant = other;
		}
		sound(player, SoundEvents.GENERIC_EXPLODE.value(), 0.5f, 1.5f);
		Vec3 c = player.position().add(0, 1.0, 0);
		level.sendParticles(dust(mutant.colour(), 1.4f), c.x, c.y, c.z, 40, 0.6, 0.8, 0.6, 0.0);
		level.sendParticles(ParticleTypes.POOF, c.x, player.getY() + 0.1, c.z, 14, 0.5, 0.05, 0.5, 0.06);
		player.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("projecthero.hero_tier." + mutant.key())
				.withStyle(st -> st.withBold(true).withColor(mutantColour(player)))));
		player.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("message.projecthero.x_gene.awakened")
				.withStyle(ChatFormatting.GRAY)));
		mutant.burst().play(level, player);
	}

	/** The colour of the Mutant the player is now (white if none). */
	private static int mutantColour(Player player) {
		for (Mutants.Mutant m : Mutants.all()) {
			if (m.holds().test(player)) {
				return m.colour();
			}
		}
		return 0xFFFFFF;
	}

	private static void hold(ServerPlayer player, boolean on) {
		if (on) {
			PowerToggles.modifier(player, Attributes.MOVEMENT_SPEED, SPEED_ID, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
			PowerToggles.modifier(player, Attributes.JUMP_STRENGTH, JUMP_ID, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
		} else {
			PowerToggles.clearModifier(player, Attributes.MOVEMENT_SPEED, SPEED_ID);
			PowerToggles.clearModifier(player, Attributes.JUMP_STRENGTH, JUMP_ID);
		}
	}

	private static void sound(ServerPlayer player, net.minecraft.sounds.SoundEvent sound, float volume, float pitch) {
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
	}

	public static DustParticleOptions dust(int rgb, float size) {
		return new DustParticleOptions(new Vector3f(((rgb >> 16) & 0xFF) / 255f, ((rgb >> 8) & 0xFF) / 255f, (rgb & 0xFF) / 255f), size);
	}
}

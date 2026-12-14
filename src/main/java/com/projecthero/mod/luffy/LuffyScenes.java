package com.projecthero.mod.luffy;

import com.projecthero.mod.cinematic.CameraKey;
import com.projecthero.mod.cinematic.CinematicScript;
import com.projecthero.mod.cinematic.Cinematics;
import com.projecthero.mod.luffy.network.LuffyFxPayload;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7 Luffy's two scenes on the shared cinematic camera:
 * <ul>
 *   <li>{@link #EAT} (3 s): he bites the fruit, gags at the taste, then the body stretches like rubber -- and he is Luffy.</li>
 *   <li>{@link #AWAKEN} (6 s): the first near-death in Gear 4. The hit is turned aside; a drumbeat builds (vanilla bass drums, an
 *   original rhythm), clouds burst round him, and Gear 5 is his. Cut short, Gear 5 is still given.</li>
 * </ul>
 * Held, flying and unhurt while either plays ({@code Cinematics}); nothing here is static.
 */
public final class LuffyScenes {
	public static final int EAT_TICKS = 60;
	public static final int AWAKEN_TICKS = 120;

	public static final CinematicScript EAT = CinematicScript.register(new CinematicScript("luffy_eat", EAT_TICKS) {
		{
			keys(CameraKey.close(0, 15f), CameraKey.close(22, -10f).shake(0.05f), CameraKey.at(24, 5.0, 1.2, 30f, 1.2).cut(),
					CameraKey.at(EAT_TICKS, 6.5, 1.8, 70f, 1.1));
		}

		@Override
		public Vec3 body(float t, float extra) {
			return Vec3.ZERO;
		}
	});

	public static final CinematicScript AWAKEN = CinematicScript.register(new CinematicScript("luffy_awaken", AWAKEN_TICKS) {
		{
			keys(CameraKey.low(0, 20f).shake(0.1f), CameraKey.close(30, -15f), CameraKey.close(60, 15f).shake(0.2f),
					CameraKey.wide(62, 160f).cut(), CameraKey.at(100, 9.0, 2.5, 200f, 1.6).shake(0.35f), CameraKey.at(AWAKEN_TICKS, 6.0, 1.4, 220f, 1.4));
		}

		@Override
		public Vec3 body(float t, float extra) {
			// lifted a little off the ground as the clouds gather
			return new Vec3(0, 0.6 * CinematicScript.ramp(t, 60f, 100f), 0);
		}
	});

	private LuffyScenes() {
	}

	static void clearSessionState() {
		// the running scenes live in Cinematics (cleared there)
	}

	public static void initialize() {
		// loading the class registers the scripts
	}

	public static boolean playing(ServerPlayer p) {
		String id = Cinematics.scene(p);
		return id != null && id.startsWith("luffy_");
	}

	/** Eating the fruit: the scene, then the power (cut short, the power comes at once). False if no scene could start. */
	public static boolean eat(ServerPlayer p) {
		Vec3 anchor = p.position();
		Cinematics.Director d = new Cinematics.Director() {
			boolean done;

			@Override
			public void tick(ServerPlayer q, int t) {
				ServerLevel level = q.serverLevel();
				Vec3 c = q.position().add(0, 1.4, 0);
				if (t == 2) {
					level.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EAT, SoundSource.PLAYERS, 1.0f, 0.8f);
				}
				if (t == 10) {
					level.playSound(null, c.x, c.y, c.z, SoundEvents.PLAYER_BURP, SoundSource.PLAYERS, 1.0f, 0.6f);
					level.playSound(null, c.x, c.y, c.z, SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 0.8f, 1.5f);
					level.sendParticles(LuffyItemsDust.PURPLE, c.x, c.y, c.z, 20, 0.2, 0.2, 0.2, 0.0);
					q.displayClientMessage(Component.translatable("message.projecthero.luffy.gag").withStyle(ChatFormatting.LIGHT_PURPLE), true);
				}
				if (t == 26) {
					level.playSound(null, c.x, c.y, c.z, SoundEvents.SLIME_SQUISH, SoundSource.PLAYERS, 1.4f, 0.5f);
					for (int limb : new int[] { LuffyFxPayload.RIGHT_ARM, LuffyFxPayload.LEFT_ARM, LuffyFxPayload.RIGHT_LEG, LuffyFxPayload.LEFT_LEG }) {
						sendStretch(q, limb, 3.5f, 30);
					}
				}
				if (t == 40) {
					level.playSound(null, c.x, c.y, c.z, SoundEvents.SLIME_JUMP, SoundSource.PLAYERS, 1.4f, 0.6f);
				}
			}

			@Override
			public void finish(ServerPlayer q) {
				give(q);
			}

			@Override
			public void abort(ServerPlayer q, Cinematics.Reason why) {
				give(q);
			}

			private void give(ServerPlayer q) {
				if (!done) {
					done = true;
					Luffy.grant(q);
				}
			}
		};
		return Cinematics.play(p, EAT, anchor, p.getYRot(), anchor.add(0, 1.4, 0), 0f, null, d);
	}

	static void sendStretch(ServerPlayer p, int limb, float length, int ticks) {
		LuffyFxPayload pay = new LuffyFxPayload(p.getId(), limb, length, 1f, ticks, 0, 0f);
		net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(p, pay);
		for (ServerPlayer v : net.fabricmc.fabric.api.networking.v1.PlayerLookup.tracking(p)) {
			if (v != p) {
				net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(v, pay);
			}
		}
	}

	/** The near-death in Gear 4: the drums. False if it can't start (already in a scene, already awakened). */
	public static boolean awaken(ServerPlayer p) {
		if (Luffy.state(p).gear5 || Cinematics.playing(p)) {
			return false;
		}
		Vec3 anchor = p.position();
		LuffyKit.endAll(p);
		Cinematics.Director d = new Cinematics.Director() {
			boolean done;

			@Override
			public void tick(ServerPlayer q, int t) {
				ServerLevel level = q.serverLevel();
				Vec3 c = q.position().add(0, 1.0, 0);
				// the heartbeat drum: two beats, a rest, faster toward the end
				int period = t < 40 ? 20 : t < 80 ? 12 : 7;
				int phase = t % period;
				if (phase == 0 || phase == period / 3) {
					float pitch = phase == 0 ? 0.6f : 0.75f;
					level.playSound(null, c.x, c.y, c.z, SoundEvents.NOTE_BLOCK_BASEDRUM.value(), SoundSource.PLAYERS, 2.5f, pitch + t * 0.002f);
					level.sendParticles(ParticleTypes.CLOUD, c.x, c.y, c.z, 6 + t / 8, 0.6 + t * 0.01, 0.6, 0.6 + t * 0.01, 0.02);
				}
				if (t > 60 && t % 3 == 0) {
					level.sendParticles(ParticleTypes.WHITE_ASH, c.x, c.y + 0.5, c.z, 20, 1.5, 1.2, 1.5, 0.02);
					level.sendParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, 4, 1.0, 1.0, 1.0, 0.03);
				}
				if (t == 100) {
					level.sendParticles(ParticleTypes.CLOUD, c.x, c.y, c.z, 200, 2.5, 2.0, 2.5, 0.15);
					level.sendParticles(ParticleTypes.FLASH, c.x, c.y, c.z, 1, 0, 0, 0, 0);
					level.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.0f, 1.6f);
					level.playSound(null, c.x, c.y, c.z, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 1.5f, 1.2f);
					for (LivingEntity e : LuffyKit.around(q, c, 10.0)) {
						com.projecthero.mod.hero.power.AbilityHelpers.knockbackFrom(e, c, 2.0);
					}
				}
			}

			@Override
			public void finish(ServerPlayer q) {
				give(q);
			}

			@Override
			public void abort(ServerPlayer q, Cinematics.Reason why) {
				if (why != Cinematics.Reason.LOGOUT && why != Cinematics.Reason.SERVER_STOP) {
					give(q);
				} else {
					Luffy.unlock(q, LuffyGear.GEAR5); // keep it; the change waits for them
				}
			}

			private void give(ServerPlayer q) {
				if (done || !q.isAlive()) {
					return;
				}
				done = true;
				Luffy.unlock(q, LuffyGear.GEAR5);
				Luffy.edit(q, n -> {
					n.stamina = LuffyConfig.STAMINA_MAX;
					n.gear = LuffyGear.GEAR5.ordinal();
					n.gearChangeAt = Luffy.now(q);
				});
				Luffy.reconcile(q);
				q.setHealth(Math.max(q.getHealth(), q.getMaxHealth() * 0.6f));
				q.displayClientMessage(Component.translatable("message.projecthero.luffy.awakened").withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD), false);
			}
		};
		boolean ok = Cinematics.play(p, AWAKEN, anchor, p.getYRot(), anchor.add(0, 1.2, 0), 0f, null, d);
		if (ok) {
			p.displayClientMessage(Component.translatable("message.projecthero.luffy.drums").withStyle(ChatFormatting.WHITE, ChatFormatting.ITALIC), false);
		}
		return ok;
	}

	/** The fruit's purple dust. */
	static final class LuffyItemsDust {
		static final net.minecraft.core.particles.DustParticleOptions PURPLE = Luffy.dust(0x8A3AD0, 1.4f);
	}
}

package com.projecthero.mod.asta;

import java.util.UUID;

import com.projecthero.mod.asta.entity.GrimoireDevil;
import com.projecthero.mod.cinematic.CameraKey;
import com.projecthero.mod.cinematic.CinematicScript;
import com.projecthero.mod.cinematic.Cinematics;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.8 Asta's two unlock cutscenes on the shared cinematic camera ({@link Cinematics}: held, flying and unhurt while they play):
 * <ul>
 *   <li>{@link #AWAKEN} (6 s): the first time he falls under 25% health in a boss fight after his 100 kills. The grimoire at his hip
 *   blackens and bleeds smoke, the devil's arm crawls up his own, and a wing tears out of his back: he stands in the Black Form at half
 *   health. Foes near by are thrown back when it ends. Cut short, the Black Form is still his.</li>
 *   <li>{@link #UNION} (7 s): after he beats the Inner Devil. The Devil stands before him, they reach for each other, the Devil
 *   breaks into black smoke that pours into him, and the black body, horns and feathered wings form: Devil Union, full stamina.</li>
 * </ul>
 * The look of each stage is the form's own model (the change happens mid-scene); the client adds the sky tint and the title
 * ({@code AstaSceneFx}). Nothing here is static: the running scene and its director live in {@link Cinematics}.
 */
public final class AstaScenes {
	public static final int AWAKEN_TICKS = 140;
	/**
	 * The wing tears out (the form changes) at this tick. v0.18.10: the transformation orb closes round him {@code AstaConfig.ORB_TICKS}
	 * before it and its burst is the reveal (the scene adds only the wing's flap), so the scene grew a second for the orb.
	 */
	public static final int AWAKEN_WING = 92;
	public static final int UNION_TICKS = 160;
	/** The Devil breaks into smoke (and the orb closes round Asta, the smoke pouring into it), and the Union body forms, at these ticks. */
	public static final int UNION_MERGE = 70, UNION_FORM = UNION_MERGE + AstaConfig.ORB_TICKS;

	public static final CinematicScript AWAKEN = CinematicScript.register(new CinematicScript("asta_awaken", AWAKEN_TICKS) {
		{
			keys(CameraKey.close(0, 25f).shake(0.15f), // down on one knee, the grimoire at his hip
					CameraKey.at(30, 2.2, 0.4, 70f, 0.8), // close on the book as it turns black
					CameraKey.at(50, 2.0, 1.2, 110f, 1.3).shake(0.2f), // the arm turning black
					CameraKey.at(AWAKEN_WING - 2, 3.2, 1.6, 160f, 1.4).shake(0.35f), // behind him as the wing tears out
					CameraKey.low(AWAKEN_WING + 6, 200f).shake(0.5f).cut(), CameraKey.at(AWAKEN_TICKS, 6.5, 1.8, 215f, 1.5));
		}

		@Override
		public Vec3 body(float t, float extra) {
			// he rises a little as the wing opens
			return new Vec3(0, 0.5 * CinematicScript.ramp(t, AWAKEN_WING, AWAKEN_WING + 20f), 0);
		}
	});

	public static final CinematicScript UNION = CinematicScript.register(new CinematicScript("asta_union", UNION_TICKS) {
		{
			keys(CameraKey.at(0, 7.0, 1.8, 90f, 1.4), // side on: Asta and the Devil face each other
					CameraKey.at(40, 5.0, 1.6, 70f, 1.5), // they reach out
					CameraKey.close(UNION_MERGE, 20f).shake(0.25f), // the smoke pours into him
					CameraKey.close(UNION_FORM - 4, -10f).shake(0.45f),
					CameraKey.low(UNION_FORM + 2, 180f).shake(0.4f).cut(), CameraKey.at(UNION_TICKS, 7.5, 2.0, 200f, 1.6));
		}

		@Override
		public Vec3 body(float t, float extra) {
			return new Vec3(0, 0.4 * CinematicScript.ramp(t, UNION_FORM, UNION_FORM + 20f), 0);
		}
	});

	private AstaScenes() {
	}

	public static void initialize() {
		// loading the class registers the scripts
	}

	public static boolean playing(ServerPlayer p) {
		String id = Cinematics.scene(p);
		return id != null && id.startsWith("asta_");
	}

	/** The awakening: the scene, then the Black Form (cut short, it is still given). False if no scene could start. */
	public static boolean awaken(ServerPlayer p) {
		if (Cinematics.playing(p) || !Asta.hasPower(p)) {
			return false;
		}
		AstaMoves.endAll(p);
		Asta.stopFlight(p);
		if (Asta.form(p) != AstaForm.BASE) {
			Asta.setForm(p, AstaForm.BASE);
		}
		Vec3 anchor = p.position();
		ServerLevel level = p.serverLevel();
		Cinematics.Director d = new Cinematics.Director() {
			boolean done;

			@Override
			public void tick(ServerPlayer q, int t) {
				Vec3 hip = q.position().add(0, 0.8, 0);
				Vec3 c = q.position().add(0, 1.1, 0);
				if (t == 0) {
					Asta.sound(level, c, SoundEvents.WARDEN_HEARTBEAT, 2.0f, 0.5f);
				}
				if (t < 60 && t % 20 == 0) {
					Asta.sound(level, c, SoundEvents.WARDEN_HEARTBEAT, 1.6f, 0.5f + t * 0.004f);
				}
				if (t >= 10 && t < AWAKEN_WING && t % 2 == 0) {
					// the grimoire blackens and bleeds smoke
					level.sendParticles(Asta.dust(Asta.BLACK, 1.4f), hip.x, hip.y, hip.z, 4 + t / 10, 0.2, 0.25, 0.2, 0.0);
					level.sendParticles(ParticleTypes.SMOKE, hip.x, hip.y + 0.2, hip.z, 2, 0.15, 0.2, 0.15, 0.01);
				}
				if (t == 30) {
					Asta.sound(level, hip, SoundEvents.BOOK_PAGE_TURN, 1.5f, 0.4f);
					Asta.sound(level, hip, SoundEvents.WITHER_AMBIENT, 0.7f, 0.6f);
				}
				if (t == AWAKEN_WING - AstaConfig.ORB_TICKS) {
					Asta.startOrb(q, AstaForm.BLACK_PARTIAL); // v0.18.10: the black sphere closes round him
				}
				if (t >= 40 && t < AWAKEN_WING - AstaConfig.ORB_TICKS && t % 3 == 0) {
					// the devil's arm crawls up his own
					Vec3 arm = q.position().add(Vec3.directionFromRotation(0f, q.getYRot() + 90f).scale(-0.35)).add(0, 1.0 + (t - 40) * 0.015, 0);
					level.sendParticles(Asta.dust(Asta.BLACK, 1.1f), arm.x, arm.y, arm.z, 6, 0.06, 0.2, 0.06, 0.0);
					level.sendParticles(ParticleTypes.SQUID_INK, arm.x, arm.y, arm.z, 1, 0.05, 0.1, 0.05, 0.0);
				}
				if (t == 50) {
					Asta.sound(level, c, SoundEvents.WITHER_AMBIENT, 1.0f, 0.4f);
				}
				if (t == AWAKEN_WING) {
					give(q); // the orb's burst is the reveal; the wing's first flap on top
					Asta.sound(level, c, SoundEvents.PHANTOM_FLAP, 2.0f, 0.4f);
					Asta.sound(level, c, SoundEvents.WITHER_SPAWN, 0.6f, 1.2f);
				}
				if (t > AWAKEN_WING && t % 4 == 0) {
					level.sendParticles(Asta.dust(Asta.BLACK, 1.6f), c.x, c.y, c.z, 6, 0.7, 0.9, 0.7, 0.0);
				}
			}

			@Override
			public void finish(ServerPlayer q) {
				give(q);
				for (LivingEntity e : AstaMoves.enemies(q, q.position(), 8.0)) {
					com.projecthero.mod.hero.power.AbilityHelpers.knockbackFrom(e, q.position(), 1.6);
				}
			}

			@Override
			public void abort(ServerPlayer q, Cinematics.Reason why) {
				if (q == null) {
					return;
				}
				if (why == Cinematics.Reason.LOGOUT || why == Cinematics.Reason.SERVER_STOP || why == Cinematics.Reason.DEATH) {
					AstaUnlocks.grant(q, AstaUnlocks.Unlock.BLACK, false); // keep it; the change waits for him
				} else {
					give(q);
				}
			}

			private void give(ServerPlayer q) {
				if (done || !q.isAlive()) {
					return;
				}
				done = true;
				AstaUnlocks.grant(q, AstaUnlocks.Unlock.BLACK, false);
				Asta.setStamina(q, AstaConfig.STAMINA_MAX);
				reveal(q, AstaForm.BLACK_PARTIAL);
				q.setHealth(Math.max(q.getHealth(), q.getMaxHealth() * 0.5f));
				q.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(
						Component.translatable("message.projecthero.asta.awaken.title").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.BOLD)));
				q.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(
						Component.translatable("message.projecthero.asta.awaken.subtitle").withStyle(ChatFormatting.GRAY)));
			}
		};
		boolean ok = Cinematics.play(p, AWAKEN, anchor, p.getYRot(), anchor.add(0, 1.1, 0), 0f, null, d);
		if (ok) {
			p.setHealth(Math.max(1f, p.getHealth()));
			p.displayClientMessage(Component.translatable("message.projecthero.asta.awaken.start").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC), false);
		}
		return ok;
	}

	/** Devil Union is his: the scene, then the form (cut short, both are still given). False if no scene could start. */
	public static boolean union(ServerPlayer p) {
		if (Cinematics.playing(p) || !Asta.hasPower(p)) {
			return false;
		}
		AstaMoves.endAll(p);
		Asta.stopFlight(p);
		if (Asta.form(p) != AstaForm.BASE) {
			Asta.setForm(p, AstaForm.BASE);
		}
		Vec3 anchor = p.position();
		float yaw = p.getYRot();
		ServerLevel level = p.serverLevel();
		Vec3 fwd = Vec3.directionFromRotation(0f, yaw);
		// the Devil stands a few blocks in front of him, a prop: no AI, untouchable
		GrimoireDevil devil = AstaItems.GRIMOIRE_DEVIL.create(level);
		UUID devilId = null;
		if (devil != null) {
			Vec3 at = anchor.add(fwd.scale(3.2));
			devil.moveTo(at.x, anchor.y, at.z, yaw + 180f, 0f);
			devil.setYHeadRot(yaw + 180f);
			devil.setYBodyRot(yaw + 180f);
			devil.finalizeSpawn(level, level.getCurrentDifficultyAt(devil.blockPosition()), MobSpawnType.EVENT, null);
			devil.setNoAi(true);
			devil.setInvulnerable(true);
			devil.setSilent(true);
			level.addFreshEntity(devil);
			devilId = devil.getUUID();
		}
		final UUID prop = devilId;
		Cinematics.Director d = new Cinematics.Director() {
			boolean done, gone;

			@Override
			public void tick(ServerPlayer q, int t) {
				Vec3 c = q.position().add(0, 1.1, 0);
				Entity e = prop == null ? null : level.getEntity(prop);
				if (t == 0) {
					Asta.sound(level, c, SoundEvents.WARDEN_HEARTBEAT, 2.0f, 0.45f);
				}
				if (t < UNION_MERGE && t % 20 == 10) {
					Asta.sound(level, c, SoundEvents.WARDEN_HEARTBEAT, 1.6f, 0.45f + t * 0.004f);
				}
				if (e != null && t < UNION_MERGE && t % 3 == 0) {
					level.sendParticles(Asta.dust(Asta.BLACK, 1.8f), e.getX(), e.getY() + 1.6, e.getZ(), 4, 0.6, 1.0, 0.6, 0.0);
				}
				if (t >= 40 && t < UNION_MERGE && t % 2 == 0) {
					// the two of them reach for each other: a thread of black and red between the hands
					Vec3 hand = c.add(fwd.scale(0.6));
					Vec3 other = e == null ? c.add(fwd.scale(2.6)) : e.position().add(0, 1.6, 0).subtract(fwd.scale(0.8));
					double k = (t - 40) / (double) (UNION_MERGE - 40);
					for (int i = 0; i <= 6; i++) {
						Vec3 pt = hand.lerp(other, i / 6.0 * (0.5 + 0.5 * k));
						level.sendParticles(Asta.dust(i % 2 == 0 ? Asta.BLACK : Asta.RED, 0.9f), pt.x, pt.y, pt.z, 1, 0.02, 0.02, 0.02, 0.0);
					}
				}
				if (t == 40) {
					Asta.sound(level, c, SoundEvents.WITHER_AMBIENT, 0.8f, 0.5f);
				}
				if (t == UNION_MERGE) {
					Asta.startOrb(q, AstaForm.DEVIL_UNION); // v0.18.10: the sphere closes round him and the Devil's smoke pours into it
					if (e != null) {
						Vec3 at = e.position().add(0, 1.6, 0);
						level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y, at.z, 80, 0.8, 1.4, 0.8, 0.05);
						level.sendParticles(Asta.dust(Asta.BLACK, 2.6f), at.x, at.y, at.z, 120, 0.8, 1.4, 0.8, 0.0);
						e.discard();
						gone = true;
					}
					Asta.sound(level, c, SoundEvents.WITHER_SHOOT, 1.0f, 0.4f);
				}
				if (t > UNION_MERGE && t < UNION_FORM) {
					// the smoke pours into him
					Vec3 from = anchor.add(fwd.scale(3.2)).add(0, 1.6, 0);
					double k = (t - UNION_MERGE) / (double) (UNION_FORM - UNION_MERGE);
					for (int i = 0; i < 4; i++) {
						Vec3 pt = from.lerp(c, Math.min(1.0, k + i * 0.08));
						level.sendParticles(Asta.dust(Asta.BLACK, 1.8f), pt.x, pt.y, pt.z, 3, 0.25, 0.25, 0.25, 0.0);
					}
					level.sendParticles(Asta.dust(Asta.RED, 1.0f), c.x, c.y, c.z, 2, 0.4, 0.7, 0.4, 0.0);
				}
				if (t == UNION_FORM) {
					give(q); // the orb's burst is the reveal; the Union's red on top
					level.sendParticles(Asta.dust(Asta.RED, 2.4f), c.x, c.y, c.z, 80, 0.9, 1.1, 0.9, 0.0);
					Asta.sound(level, c, SoundEvents.WITHER_SPAWN, 0.7f, 0.8f);
				}
				if (t > UNION_FORM && t % 3 == 0) {
					level.sendParticles(Asta.dust(t % 2 == 0 ? Asta.RED : Asta.BLACK, 1.4f), c.x, c.y, c.z, 5, 0.7, 0.9, 0.7, 0.0);
				}
			}

			@Override
			public void finish(ServerPlayer q) {
				give(q);
				dropProp();
			}

			@Override
			public void abort(ServerPlayer q, Cinematics.Reason why) {
				dropProp();
				if (q == null) {
					return;
				}
				if (why == Cinematics.Reason.LOGOUT || why == Cinematics.Reason.SERVER_STOP || why == Cinematics.Reason.DEATH) {
					AstaUnlocks.grant(q, AstaUnlocks.Unlock.UNION, false);
				} else {
					give(q);
				}
			}

			private void dropProp() {
				if (gone || prop == null) {
					return;
				}
				gone = true;
				Entity e = level.getEntity(prop);
				if (e != null) {
					e.discard();
				}
			}

			private void give(ServerPlayer q) {
				if (done || !q.isAlive()) {
					return;
				}
				done = true;
				AstaUnlocks.grant(q, AstaUnlocks.Unlock.UNION, false);
				Asta.setStamina(q, AstaConfig.STAMINA_MAX);
				clearUnionWait(q);
				reveal(q, AstaForm.DEVIL_UNION);
				q.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(
						Component.translatable("message.projecthero.asta.heart.win_title").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD)));
			}
		};
		boolean ok = Cinematics.play(p, UNION, anchor, yaw, anchor.add(fwd.scale(1.6)).add(0, 1.3, 0), 0f, devil == null ? null : new int[] { devil.getId() }, d);
		if (!ok && devil != null) {
			devil.discard();
			AstaUnlocks.grant(p, AstaUnlocks.Unlock.UNION, false);
		}
		return ok;
	}

	/** v0.18.10: the scene's reveal -- the orb bursts if it is still closed (the orb's own tick may have burst it this same tick). */
	private static void reveal(ServerPlayer q, AstaForm f) {
		if (Asta.orbing(q)) {
			Asta.finishOrb(q);
		} else if (Asta.form(q) != f) {
			Asta.setForm(q, f);
		}
	}

	/** The Union scene's form change never waits on an old cooldown. */
	private static void clearUnionWait(ServerPlayer q) {
		var n = Asta.state(q).copy();
		n.unionReadyAt = 0L;
		Asta.save(q, n);
	}
}

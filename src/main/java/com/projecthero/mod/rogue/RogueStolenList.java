package com.projecthero.mod.rogue;

import static com.projecthero.mod.rogue.RogueStolenMoves.*;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import com.projecthero.mod.allmight.AllMightShockwave;
import com.projecthero.mod.beamclash.BeamClash;
import com.projecthero.mod.blackpanther.entity.VibraniumDaggerEntity;
import com.projecthero.mod.dinocharge.entity.ZordStrikeEntity;
import com.projecthero.mod.doctorfate.DoctorFateFx;
import com.projecthero.mod.doctorfate.network.FateSpellFxPayload;
import com.projecthero.mod.firearm.GunFx;
import com.projecthero.mod.hero.PowerSuppression;
import com.projecthero.mod.hero.power.AbilityHelpers;
import com.projecthero.mod.hero.power.SafeTeleport;
import com.projecthero.mod.hero.power.p08.PyroBoltEntity;
import com.projecthero.mod.hero.power.p22.ThornProjectile;
import com.projecthero.mod.hero.power.p24.WindBladeEntity;
import com.projecthero.mod.hero.power.p25.TidalWaveEntity;
import com.projecthero.mod.hulk.HulkCombat;
import com.projecthero.mod.maxsteel.entity.TurboCannonBeamEntity;
import com.projecthero.mod.miraculous.carapace.entity.CarapaceEntityTypes;
import com.projecthero.mod.miraculous.carapace.entity.ShieldThrowEntity;
import com.projecthero.mod.miraculous.pegasus.entity.PegasusEntityTypes;
import com.projecthero.mod.miraculous.pegasus.entity.HorseshoeEntity;
import com.projecthero.mod.miraculous.renarouge.entity.RenaRougeEntityTypes;
import com.projecthero.mod.miraculous.renarouge.entity.FluteBoomerangEntity;
import com.projecthero.mod.moonknight.entity.CrescentDartEntity;
import com.projecthero.mod.network.IronManBeamPayload;
import com.projecthero.mod.network.LaserBeamPayload;
import com.projecthero.mod.network.ThorLightningArcPayload;
import com.projecthero.mod.quirk.explosion.ExplosionBlast;
import com.projecthero.mod.quirk.fx.QuirkFx;
import com.projecthero.mod.quirk.zerogravity.ZeroGravityCombat;
import com.projecthero.mod.raven.entity.DarkBoltEntity;
import com.projecthero.mod.saiyan.kit.SaiyanKitFxPayload;
import com.projecthero.mod.sentry.SentryFx;
import com.projecthero.mod.sentry.network.SentryFxPayload;
import com.projecthero.mod.shazam.ShazamFx;
import com.projecthero.mod.speedforce.SpeedForceSpeedster;
import com.projecthero.mod.speedforce.network.SpeedForceFxPayload;
import com.projecthero.mod.spider.SpiderCombat;
import com.projecthero.mod.spin.network.SpinFxPayload;
import com.projecthero.mod.stand.network.StandFxPayload;
import com.projecthero.mod.symbiote.entity.SymbioteTendrilEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.EvokerFangs;
import net.minecraft.world.entity.projectile.ShulkerBullet;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** v0.18.2 everything Rogue can steal, filled into {@link RogueSteal}. The power's own look where it runs without owning the power. */
final class RogueStolenList {
	private static final int S = 20;

	private RogueStolenList() {
	}

	private static void hero(String key, int colour, int seconds, Consumer<ServerPlayer> move) {
		RogueSteal.add("hero/" + key, colour, 1f, -1, seconds * S, move);
	}

	private static void power(String key, int colour, int seconds, Consumer<ServerPlayer> move) {
		RogueSteal.add("power/" + key, colour, 1f, -1, seconds * S, move);
	}

	private static void mob(String trait, int colour, int seconds, Consumer<ServerPlayer> move, String... types) {
		RogueSteal.add("mob/" + trait, colour, trait.equals("strength") ? RogueConfig.STRENGTH_BOOST : 1f, -1, seconds * S, move);
		for (String t : types) {
			RogueSteal.MOBS.put(t, trait);
		}
	}

	/** +25% to all her hits while the minute lasts, and this once. */
	private static void boss(String name, int colour, Consumer<ServerPlayer> move) {
		RogueSteal.add("boss/" + name, colour, RogueConfig.BOSS_BOOST, 1, S, move);
	}

	// ---------------------------------------------------------------- looks

	private static BiConsumer<ServerPlayer, Vec3> shine(int rgb, float size, float pitch) {
		return (p, end) -> {
			light(p, hand(p), end, rgb, size);
			puff(p, end, dust(rgb), 16, 0.3);
			sound(p, SoundEvents.ILLUSIONER_CAST_SPELL, pitch);
		};
	}

	private static Consumer<ServerPlayer> wave(int rgb, float size, ParticleOptions dust) {
		return p -> {
			ring(p, p.position().add(0, 0.2, 0), rgb, size);
			puff(p, p.position().add(0, 0.5, 0), dust, 50, size * 0.4);
			sound(p, SoundEvents.MACE_SMASH_GROUND_HEAVY, 0.8f);
		};
	}

	/** Three slashes, one over the other. */
	private static Consumer<ServerPlayer> swipe(int rgb, ParticleOptions dust) {
		return p -> {
			Vec3 at = p.getEyePosition().add(0, -0.3, 0).add(p.getLookAngle().scale(1.8)), side = p.getLookAngle().cross(new Vec3(0, 1, 0)).scale(1.3);
			for (int i = -1; i <= 1; i++) {
				light(p, at.add(side).add(0, 0.5 + i * 0.28, 0), at.subtract(side).add(0, -0.5 + i * 0.28, 0), rgb, 0.1f);
			}
			puff(p, at, dust, 8, 0.4);
			sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1.1f);
		};
	}

	private static Consumer<ServerPlayer> clap(int rgb, float pitch) {
		return p -> {
			QuirkFx.cone(lvl(p), hand(p).add(p.getLookAngle()), p.getLookAngle()).style(QuirkFx.CONE_DEBRIS).colours(0xFFFFFF, rgb).size(4f).length(8f).life(12).spawn();
			AllMightShockwave.windLine(lvl(p), hand(p), p.getLookAngle(), 9, 4, 3);
			HulkCombat.shake(lvl(p), p.position(), 0.6f, 8, 16);
			sound(p, SoundEvents.GENERIC_EXPLODE.value(), pitch);
		};
	}

	private static Consumer<ServerPlayer> flames(int in, int out, float length) {
		return p -> {
			QuirkFx.cone(lvl(p), hand(p), p.getLookAngle()).style(QuirkFx.CONE_FLAME).colours(in, out).size(3f).length(length).life(14).spawn();
			sound(p, SoundEvents.BLAZE_SHOOT, 0.6f);
		};
	}

	private static BiConsumer<ServerPlayer, Vec3> spikes(int in, int out) {
		return (p, at) -> {
			for (int i = 0; i < 7; i++) {
				double a = i * 0.9;
				QuirkFx.spike(lvl(p), at.add(Math.cos(a) * i * 0.35, 0, Math.sin(a) * i * 0.35), new Vec3(Math.cos(a) * 0.3, 1, Math.sin(a) * 0.3)).colours(in, out)
						.size(0.6f).length(2.2f).life(30).spawn();
			}
			sound(p, SoundEvents.DEEPSLATE_BREAK, 0.6f);
		};
	}

	private static void sonic(ServerPlayer p, Vec3 end) {
		Vec3 from = hand(p), d = end.subtract(from);
		for (int i = 1; i < d.length(); i++) {
			Vec3 at = from.add(d.normalize().scale(i));
			lvl(p).sendParticles(ParticleTypes.SONIC_BOOM, at.x, at.y, at.z, 1, 0, 0, 0, 0);
		}
		sound(p, SoundEvents.WARDEN_SONIC_BOOM, 1.1f);
	}

	// ---------------------------------------------------------------- bigger shapes

	/** Lightning from her hand into the first target, then on to those around it. */
	private static Consumer<ServerPlayer> chain(float first, float next, boolean thor) {
		return p -> {
			LivingEntity at = aimed(p, 32);
			bolt(p, 0, null, at, wall(p, 32), thor);
			sound(p, SoundEvents.LIGHTNING_BOLT_IMPACT, 1.2f);
			if (at == null) {
				return;
			}
			Rogue.hit(p, at, first);
			LivingEntity from = at;
			int slot = 1;
			for (LivingEntity e : AbilityHelpers.hostilesAround(p, at.position(), 7)) {
				if (e != at && slot <= 4 && Rogue.hit(p, e, next)) {
					bolt(p, slot++, from, e, e.position(), thor);
					from = e;
				}
			}
		};
	}

	private static void bolt(ServerPlayer p, int slot, LivingEntity from, LivingEntity to, Vec3 end, boolean thor) {
		if (thor) {
			send(p, new ThorLightningArcPayload(p.getId(), 40 + slot, from == null ? -1 : from.getId(), to == null ? -1 : to.getId(), end.x, end.y, end.z, 6, 8));
		} else {
			ShazamFx.arc(lvl(p), from == null ? hand(p) : from.getBoundingBox().getCenter(), to == null ? end : to.getBoundingBox().getCenter(), 1f);
		}
	}

	/** A held beam, a hit every 5 ticks. It can clash with another beam. */
	private static Consumer<ServerPlayer> beam(int ticks, double range, double width, float each, int rgb, BiConsumer<ServerPlayer, Vec3> look,
			Consumer<ServerPlayer> end) {
		return p -> channel(p, ticks, age -> {
			BeamClash.report(p, hand(p), p.getLookAngle(), range, 1f, rgb);
			if (BeamClash.inClash(p)) {
				return;
			}
			Vec3 stop = wall(p, range);
			look.accept(p, stop);
			if (age % 5 == 0) {
				along(p, stop, width).forEach(e -> Rogue.hit(p, e, each));
			}
		}, () -> end.accept(p));
	}

	private static void kamehameha(ServerPlayer p) {
		int blue = 0x8FD8FF;
		SaiyanKitFxPayload over = new SaiyanKitFxPayload(SaiyanKitFxPayload.BEAM_END, p.getId(), Vec3.ZERO, Vec3.ZERO, 0, 0, 0);
		send(p, new SaiyanKitFxPayload(SaiyanKitFxPayload.BEAM_CHARGE, p.getId(), new Vec3(0.8, 0, 0), Vec3.ZERO, 14, blue, 0));
		sound(p, SoundEvents.BEACON_ACTIVATE, 1.7f);
		channel(p, 14, age -> {
		}, () -> {
			if (!able(p)) {
				send(p, over);
				return;
			}
			send(p, new SaiyanKitFxPayload(SaiyanKitFxPayload.BEAM_FIRE, p.getId(), new Vec3(0.8, 40, 0), Vec3.ZERO, 1f, blue, 25));
			sound(p, SoundEvents.WARDEN_SONIC_BOOM, 1.6f);
			beam(25, 40, 1, 7, blue, (q, end) -> {
			}, q -> send(q, over)).accept(p);
		});
	}

	private static Consumer<ServerPlayer> zord(ZordStrikeEntity.Kind kind) {
		return p -> {
			ZordStrikeEntity.summon(p, kind, false);
			sound(p, SoundEvents.ENDER_DRAGON_GROWL, 1.3f);
		};
	}

	private static void standFx(ServerPlayer p, int kind, Vec3 at, float size) {
		Vec3 d = p.getLookAngle();
		send(p, new StandFxPayload(kind, at.x, at.y, at.z, d.x, d.y, d.z, size));
	}

	private static void blink(ServerPlayer p) {
		puff(p, p.position().add(0, 1, 0), ParticleTypes.PORTAL, 40, 0.5);
		if (SafeTeleport.blink(p, p.getLookAngle(), 24)) {
			p.resetFallDistance();
		}
		puff(p, p.position().add(0, 1, 0), ParticleTypes.PORTAL, 40, 0.5);
		sound(p, SoundEvents.ENDERMAN_TELEPORT, 1f);
	}

	// ---------------------------------------------------------------- the list

	static void fill() {
		marvelAndDc();
		others();
		mutations();
		mobs();
		bosses();
	}

	private static void marvelAndDc() {
		hero("thor", 0x9FD8FF, 5, chain(22, 10, true));
		hero("iron_man", 0x9FE8FF, 5, ray(40, 0.8, true, 22, (p, end) -> {
			send(p, new IronManBeamPayload(hand(p), end, 2));
			sound(p, SoundEvents.BEACON_POWER_SELECT, 1.2f);
			sound(p, SoundEvents.FIREWORK_ROCKET_BLAST, 0.6f);
		}, NOTHING));
		hero("spider_man", 0xE23636, 5, ray(24, 0.6, false, 10, (p, end) -> {
			SpiderCombat.sendStrand(p, 0, (LivingEntity) null, end, 6, 8);
			sound(p, SoundEvents.COBWEB_PLACE, 0.8f);
		}, give(fx(MobEffects.MOVEMENT_SLOWDOWN, 4, 5), fx(MobEffects.DIG_SLOWDOWN, 4, 2))));
		Consumer<ServerPlayer> shot = ray(40, 0.35, false, 3, RogueStolenList::bullet, NOTHING);
		hero("punisher", 0xD8D8D8, 5, p -> channel(p, 16, age -> {
			if (age % 2 == 0) {
				shot.accept(p);
			}
		}));
		hero("wolverine", 0xE8B23A, 5, flurry(4, 4, 6, swipe(0xE8E8F0, ParticleTypes.CRIT)));
		hero("rogue", Rogue.YELLOW, 5, blow(18, 2, clap(0xFFE9A0, 1.2f), NOTHING));
		hero("gambit", 0xFF4FC3, 5, at(32, 2.5, 18, 0.8, (p, at) -> {
			light(p, hand(p), at.add(0, 1, 0), 0xFF4FC3, 0.25f);
			puff(p, at.add(0, 1, 0), dust(0xFF4FC3), 60, 0.9);
			sound(p, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 1.3f);
		}, NOTHING));
		hero("hulk", 0x4CAF50, 6, cone(9, 0.5, 20, 2, clap(0xBFE8BF, 0.7f), NOTHING));
		hero("moon_knight", 0xF4F4FF, 5, p -> {
			for (int i = -1; i <= 1; i++) {
				CrescentDartEntity.throwDart(p, hand(p), p.getLookAngle().yRot(i * 0.14f), 1.8, 8f, true, 24, 0);
			}
			sound(p, SoundEvents.TRIDENT_THROW.value(), 1.4f);
		});
		hero("super_soldier", 0x3A6FD8, 5, lunge(1.2, 8, 18, p -> ring(p, p.position().add(0, 1, 0), 0x3A6FD8, 1f)));
		hero("nova", 0xF2C230, 5, ray(40, 0.7, true, 20, shine(0xF2C230, 0.45f, 1.4f), NOTHING));
		hero("ghost_rider", 0xFF7A1A, 6, cone(9, 0.7, 18, 0.6, flames(0xFFE08A, 0xFF5A10, 9), burn(6)));
		hero("silver_surfer", 0xDCE6F0, 6, ray(48, 0.8, true, 24, shine(0xDCE6F0, 0.5f, 0.8f), NOTHING));
		hero("black_panther", 0x9A5CFF, 4, p -> {
			VibraniumDaggerEntity.shootKnife(p);
			sound(p, SoundEvents.TRIDENT_THROW.value(), 1.6f);
		});
		// v0.18.11: Doom's Armour -- three mystic bolts
		hero("doctor_doom", 0x3CFF6A, 5, p -> {
			var t = com.projecthero.mod.hero.power.AbilityHelpers.raycastEntity(p, 32);
			for (int i = 0; i < 3; i++) {
				com.projecthero.mod.doctordoom.entity.DoomProjectileEntity.shoot(lvl(p), p, com.projecthero.mod.doctordoom.entity.DoomProjectileEntity.BOLT,
						hand(p).add((i - 1) * 0.5, 0.1 * i, (i - 1) * 0.5), t, 1.0, 7f).homing(0.2);
			}
			sound(p, SoundEvents.EVOKER_CAST_SPELL, 1.4f);
		});
		hero("vision", 0xFFD24A, 6, beam(20, 32, 0.6, 6, 0xFFD24A, (p, end) -> {
			if (p.tickCount % 3 == 0) {
				light(p, p.getEyePosition().add(p.getLookAngle().scale(0.6)), end, 0xFFD24A, 0.3f);
				sound(p, SoundEvents.BEACON_AMBIENT, 2f);
			}
		}, p -> {
		}));
		hero("adam_warlock", 0xFFC93A, 5, at(32, 3, 20, 0.6, (p, at) -> {
			light(p, hand(p), at.add(0, 1, 0), 0xFFC93A, 0.4f);
			puff(p, at.add(0, 1, 0), dust(0xFFC93A), 40, 1);
			sound(p, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.8f);
		}, NOTHING));
		hero("sentry", 0xFFD84A, 8, around(7, 24, 1.2, p -> {
			SentryFx.send(lvl(p), SentryFxPayload.FLARE, p.position().add(0, 1, 0), 3f, 16);
			wave(0xFFD84A, 7, ParticleTypes.END_ROD).accept(p);
		}, NOTHING));
		hero("symbiote", 0x202028, 5, ray(16, 0.8, false, 18, (p, end) -> {
			SymbioteTendrilEntity.fromBodyBlack(p, end, null, 14, 3, 0.35f);
			sound(p, SoundEvents.SLIME_ATTACK, 0.6f);
		}, PULL));

		hero("green_lantern", 0x35F075, 6, at(28, 2.5, 22, 1.2, (p, at) -> {
			QuirkFx.blast(lvl(p), at.add(0, 1, 0)).colours(0xE0FFE8, 0x35F075).size(2f).life(14).spawn();
			light(p, hand(p), at.add(0, 1, 0), 0x35F075, 0.5f);
			sound(p, SoundEvents.BEACON_ACTIVATE, 1.4f);
		}, NOTHING));
		hero("kryptonian", 0xFF3030, 6, beam(24, 40, 0.5, 5, 0xFF3030, (p, end) -> {
			Vec3 side = p.getLookAngle().cross(new Vec3(0, 1, 0)).normalize().scale(0.12), eye = p.getEyePosition().add(0, -0.08, 0).add(p.getLookAngle().scale(0.3));
			send(p, new LaserBeamPayload(eye.add(side), end, 6, 2));
			send(p, new LaserBeamPayload(eye.subtract(side), end, 6, 2));
			if (p.tickCount % 4 == 0) {
				puff(p, end, ParticleTypes.FLAME, 4, 0.1);
				sound(p, SoundEvents.FIRE_EXTINGUISH, 1.6f);
			}
		}, p -> {
		}));
		hero("speed_force_speedster", 0xFFD23C, 5, ray(36, 0.8, false, 22, (p, end) -> {
			SpeedForceSpeedster.fx(p, SpeedForceFxPayload.BOLT, hand(p), end);
			sound(p, SoundEvents.LIGHTNING_BOLT_IMPACT, 1.5f);
		}, NOTHING));
		hero("cyborg", 0x66D0FF, 5, ray(20, 1.2, true, 18, RogueStolenList::sonic, (p, e) -> AbilityHelpers.knockbackFrom(e, p.position(), 1)));
		hero("blue_beetle", 0x3FA0FF, 5, at(36, 3, 20, 0.8, (p, at) -> {
			light(p, hand(p), at.add(0, 1, 0), 0x3FA0FF, 0.6f);
			boom(p, at.add(0, 1, 0), 2);
			sound(p, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 0.7f);
		}, NOTHING));
		Consumer<ServerPlayer> starbolt = at(32, 2, 8, 0.3, (p, at) -> {
			light(p, hand(p), at.add(0, 1, 0), 0x5CFF5C, 0.35f);
			puff(p, at.add(0, 1, 0), dust(0x5CFF5C), 20, 0.6);
			sound(p, SoundEvents.FIREWORK_ROCKET_BLAST, 1.2f);
		}, NOTHING);
		hero("starfire", 0x5CFF5C, 5, p -> channel(p, 15, age -> {
			if (age % 5 == 0) {
				starbolt.accept(p);
			}
		}));
		hero("raven", 0x7A5CD0, 4, p -> {
			DarkBoltEntity.fire(p, p.getLookAngle(), 18);
			sound(p, SoundEvents.ENDERMAN_TELEPORT, 0.6f);
		});
		hero("beast_boy", 0x5CD65C, 5, lunge(1.1, 9, 18, p -> puff(p, p.position().add(0, 0.8, 0), dust(0x5CD65C), 6, 0.4)));
		hero("shazam", 0xFFE566, 6, at(40, 3.5, 22, 0.5, (p, at) -> {
			ShazamFx.sky(lvl(p), at, 1.2f);
			ShazamFx.burst(lvl(p), at, 1.5f);
			sound(p, SoundEvents.LIGHTNING_BOLT_THUNDER, 1.2f);
		}, NOTHING));
		hero("doctor_fate", 0xFFD860, 5, ray(36, 0.8, false, 20, (p, end) -> {
			DoctorFateFx.send(lvl(p), FateSpellFxPayload.BOLT, hand(p), end, 1f, 12);
			sound(p, SoundEvents.EVOKER_CAST_SPELL, 1f);
		}, give(fx(MobEffects.MOVEMENT_SLOWDOWN, 3, 3))));
	}

	private static void bullet(ServerPlayer p, Vec3 end) {
		GunFx.tracer(lvl(p), p.getId(), 0, hand(p), end, 0);
		sound(p, SoundEvents.FIREWORK_ROCKET_BLAST, 1.6f);
	}

	private static void others() {
		hero("max_steel", 0x2F8CFF, 5, ray(36, 1, true, 20, (p, end) -> {
			TurboCannonBeamEntity.spawn(lvl(p), hand(p), end, 0.6f, 0.8f);
			sound(p, SoundEvents.BEACON_POWER_SELECT, 1.6f);
		}, NOTHING));
		hero("titan_shifter", 0xD9A066, 8, around(6, 22, 1.4, wave(0xD9A066, 6, ParticleTypes.CAMPFIRE_COSY_SMOKE), up(0.4)));
		hero("all_might", 0xFFE14A, 6, cone(12, 0.75, 24, 2.2, clap(0xFFE14A, 0.9f), NOTHING));
		hero("undead", 0xA01414, 4, ray(32, 0.5, true, 16, (p, end) -> {
			ribbon(p, hand(p), end, QuirkFx.RIBBON_LIGHT, 0xFF6060, 0xA01414, 0.18f);
			sound(p, SoundEvents.CROSSBOW_SHOOT, 0.7f);
		}, NOTHING));
		hero("saiyan", 0x8FD8FF, 12, RogueStolenList::kamehameha);
		hero("spin", 0xFFD860, 5, ray(32, 0.6, false, 20, (p, end) -> {
			send(p, new SpinFxPayload(SpinFxPayload.GOLDEN_LINE, -1, hand(p), end, 10, true, new int[0]));
			sound(p, SoundEvents.CROSSBOW_SHOOT, 1.3f);
		}, up(0.35)));
		hero("viltrumite", 0xD8D2C8, 6, cone(8, 0.7, 20, 2.0, clap(0xD8D2C8, 0.8f), NOTHING)); // v0.18.11
		hero("shang_chi", 0xFF8A2A, 5, ray(24, 0.7, true, 16, (p, end) -> {
			light(p, hand(p), end, 0xFF8A2A, 0.6f);
			sound(p, SoundEvents.CHAIN_BREAK, 1.3f);
		}, up(0.25)));
		hero("arthur", 0xFFE27A, 8, ray(32, 1.4, true, 26, (p, end) -> {
			light(p, hand(p), end, 0xFFE27A, 1.1f);
			sound(p, SoundEvents.TRIDENT_RIPTIDE_3.value(), 0.7f);
			sound(p, SoundEvents.BEACON_ACTIVATE, 1.8f);
		}, NOTHING));
		hero("omnitrix", 0x4CFF6A, 5, p -> {
			PyroBoltEntity.launch(p, p.getLookAngle(), 1.6, 18, false, 1.2f);
			sound(p, SoundEvents.BLAZE_SHOOT, 0.9f);
		});
		hero("stand_star_platinum", 0xA070E0, 7, flurry(12, 2, 2.5f, p -> {
			Vec3 at = p.getEyePosition().add(0, -0.3, 0).add(p.getLookAngle().scale(2.2));
			standFx(p, StandFxPayload.IMPACT, at.offsetRandom(p.getRandom(), 1f), 0.8f);
			sound(p, SoundEvents.PLAYER_ATTACK_STRONG, 1.3f);
		}));
		hero("stand_the_world", 0xF2D230, 14, p -> { // no real time stop (that belongs to the Stand): everyone near slows to a crawl
			standFx(p, StandFxPayload.WORLD, p.position().add(0, 1, 0), 10f);
			sound(p, SoundEvents.BELL_RESONATE, 0.6f);
			AbilityHelpers.enemiesAround(p, p.position(), 10).forEach(e -> give(fx(MobEffects.MOVEMENT_SLOWDOWN, 3, 6), fx(MobEffects.WEAKNESS, 3, 1)).accept(p, e));
		});
		hero("stand_tusk", 0xFF8FC0, 4, ray(32, 0.4, false, 18, (p, end) -> {
			light(p, hand(p), end, 0xFF8FC0, 0.15f);
			standFx(p, StandFxPayload.NAIL_HIT, end, 1f);
			sound(p, SoundEvents.ARROW_SHOOT, 1.6f);
		}, NOTHING));
		hero("stand_mandom", 0xC0A070, 20, p -> { // six seconds undone: the wounds close and her own moves are ready again
			standFx(p, StandFxPayload.CLOCK, p.position().add(0, 1, 0), 1f);
			sound(p, SoundEvents.BELL_BLOCK, 1.6f);
			p.heal(10);
			Rogue.edit(p, n -> n.readyAt.keySet().removeIf(k -> !k.equals(RogueMoves.STOLEN)));
		});

		hero("ladybug", 0xE23636, 5, ray(18, 0.8, false, 16, (p, end) -> {
			ribbon(p, hand(p), end, QuirkFx.RIBBON_CLOTH, 0xFF6060, 0xC01020, 0.12f);
			sound(p, SoundEvents.FISHING_BOBBER_THROW, 0.7f);
		}, PULL));
		hero("cat_noir", 0x40FF60, 12, blow(26, 0.4, swipe(0x40FF60, ParticleTypes.SQUID_INK), give(fx(MobEffects.WITHER, 5, 1))));
		hero("rena_rouge", 0xFF8A20, 5, p -> {
			FluteBoomerangEntity f = new FluteBoomerangEntity(RenaRougeEntityTypes.FLUTE, p.level());
			f.launch(p, hand(p), wall(p, 24), aimed(p, 24));
			p.level().addFreshEntity(f);
			sound(p, SoundEvents.TRIDENT_THROW.value(), 1.2f);
		});
		hero("hawk_moth", 0xB060FF, 6, around(7, 16, 0.6, wave(0xB060FF, 6, ParticleTypes.WITCH), give(fx(MobEffects.BLINDNESS, 3, 0), fx(MobEffects.WEAKNESS, 5, 0))));
		hero("carapace", 0x35B060, 5, p -> {
			ShieldThrowEntity s = new ShieldThrowEntity(CarapaceEntityTypes.SHIELD, p.level());
			s.launch(p, hand(p), wall(p, 28), aimed(p, 28));
			p.level().addFreshEntity(s);
			sound(p, SoundEvents.TRIDENT_THROW.value(), 0.9f);
		});
		hero("pegasus", 0x4AA0FF, 5, p -> {
			for (int i = -1; i <= 1; i++) {
				HorseshoeEntity h = new HorseshoeEntity(PegasusEntityTypes.HORSESHOE, p.level());
				h.launchSmall(p, hand(p), p.getLookAngle().yRot(i * 0.12f));
				p.level().addFreshEntity(h);
			}
			sound(p, SoundEvents.TRIDENT_THROW.value(), 1.4f);
		});
		hero("viperion", 0x3AC0A0, 5, cone(10, 0.6, 16, 0.8, p -> {
			sound(p, SoundEvents.NOTE_BLOCK_HARP.value(), 1.2f);
			sonic(p, hand(p).add(p.getLookAngle().scale(8)));
		}, give(fx(MobEffects.MOVEMENT_SLOWDOWN, 3, 2))));
		hero("multimouse", 0x9A9AA8, 5, flurry(6, 3, 4, swipe(0xC8C8D8, ParticleTypes.POOF)));
		hero("queen_bee", 0xFFD23C, 12, blow(10, 0, swipe(0xFFD23C, ParticleTypes.WAX_ON), give(fx(MobEffects.MOVEMENT_SLOWDOWN, 5, 9), fx(MobEffects.DIG_SLOWDOWN, 5, 4))));
		hero("ryuko", 0xE04040, 5, chain(18, 8, false));
		hero("red_ranger", 0xE02020, 20, zord(ZordStrikeEntity.Kind.TREX));
		hero("black_ranger", 0x505060, 20, zord(ZordStrikeEntity.Kind.PARA));
		hero("blue_ranger", 0x2050E0, 20, zord(ZordStrikeEntity.Kind.STEGO));
		hero("green_ranger", 0x20B040, 20, zord(ZordStrikeEntity.Kind.RAPTOR));
		hero("pink_ranger", 0xFF70B0, 20, zord(ZordStrikeEntity.Kind.TRICERA));

		hero("quirk_hellflame", 0x50A8FF, 6, cone(10, 0.75, 18, 0.4, flames(0xE0F4FF, 0x50A8FF, 10), burn(6)));
		hero("quirk_overhaul", 0xB03030, 6, at(16, 3, 20, 0, spikes(0x8A8480, 0x5A5450), up(0.6)));
		hero("quirk_engine", 0x4A80FF, 5, lunge(1.7, 8, 18, p -> puff(p, p.position().add(0, 0.5, 0), ParticleTypes.FLAME, 8, 0.2)));
		hero("quirk_dark_shadow", 0x7A5CD0, 5, ray(16, 1.4, true, 18, (p, end) -> {
			ribbon(p, p.position().add(0, 1.2, 0), end, QuirkFx.RIBBON_SHADOW, 0x5A40A0, 0x100818, 1.2f);
			sound(p, SoundEvents.PHANTOM_BITE, 0.6f);
		}, NOTHING));
		hero("quirk_erasure", 0xE04040, 12, p -> {
			LivingEntity e = aimed(p, 24);
			if (e != null && !Rogue.isBoss(e)) {
				PowerSuppression.suppress(e, 4 * S);
				ribbon(p, hand(p), e.getBoundingBox().getCenter(), QuirkFx.RIBBON_CLOTH, 0xE8E8E8, 0xA8A8A8, 0.2f);
			}
			sound(p, SoundEvents.ENDERMAN_STARE, 1.6f);
		});
		hero("quirk_explosion", 0xFF8A20, 5, at(8, 4, 20, 1.4, (p, at) -> {
			ExplosionBlast.fx(lvl(p), at.add(0, 0.8, 0), 4, 2);
			sound(p, SoundEvents.GENERIC_EXPLODE.value(), 1.2f);
		}, NOTHING));
		hero("quirk_zero_gravity", 0xFFB0D8, 8, at(8, 4, 12, 0, (p, at) -> {
			ZeroGravityCombat.touchFx(lvl(p), at.add(0, 1, 0));
			sound(p, SoundEvents.SHULKER_SHOOT, 1.4f);
		}, give(fx(MobEffects.LEVITATION, 3, 2))));
		// v0.18.7: Luffy -- a stretching Gum-Gum Pistol (a skin-coloured arm out to the hit)
		hero("luffy", 0xE8B07A, 5, ray(14, 0.8, false, 14, (p, end) -> {
			ribbon(p, hand(p), end, QuirkFx.RIBBON_CLOTH, 0xF0C090, 0xC08050, 0.3f);
			sound(p, SoundEvents.SLIME_JUMP, 0.6f);
		}, up(0.35)));
		// v0.18.7: Asta -- a black anti-magic slash
		hero("asta", 0x202020, 6, ray(12, 1.6, true, 18, (p, end) -> {
			ribbon(p, hand(p), end, QuirkFx.RIBBON_SHADOW, 0x303030, 0x050505, 1.0f);
			sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 0.7f);
		}, NOTHING));
	}

	private static Consumer<ServerPlayer> frost() {
		return cone(8, 0.65, 14, 0.2, p -> {
			for (int i = 1; i < 8; i++) {
				puff(p, hand(p).add(p.getLookAngle().scale(i)), ParticleTypes.SNOWFLAKE, 8, i * 0.15);
			}
			sound(p, SoundEvents.GLASS_BREAK, 0.8f);
		}, (p, e) -> {
			e.setTicksFrozen(e.getTicksRequiredToFreeze() + 100);
			give(fx(MobEffects.MOVEMENT_SLOWDOWN, 4, 2)).accept(p, e);
		});
	}

	private static void mutations() {
		power("power_01_super_strength", 0xD05030, 5, around(5, 18, 1.5, wave(0xD0A080, 5, ParticleTypes.CLOUD), up(0.4)));
		power("power_02_laser_vision", 0xFF3030, 4, ray(40, 0.4, true, 16, (p, end) -> {
			send(p, new LaserBeamPayload(p.getEyePosition().add(0, -0.08, 0).add(p.getLookAngle().scale(0.4)), end, 0, 8));
			sound(p, SoundEvents.BEACON_POWER_SELECT, 1.8f);
		}, burn(3)));
		power("power_03_flight", 0xF4F8FC, 4, lunge(1.6, 8, 14, p -> puff(p, p.position().add(0, 0.8, 0), ParticleTypes.CLOUD, 5, 0.3)));
		power("power_04_super_speed", 0xFFD23C, 4, flurry(8, 2, 2.5f, swipe(0xFFD23C, ParticleTypes.ELECTRIC_SPARK)));
		power("power_05_geokinesis", 0x9A7A50, 5, at(20, 3, 16, 0, spikes(0x9A7A50, 0x6A5030), up(0.6)));
		power("power_06_crystalkinesis", 0xB080FF, 4, at(20, 2.5, 14, 0, spikes(0xE0C8FF, 0xB080FF), NOTHING));
		power("power_07_electrokinesis", 0x8FD8FF, 5, chain(15, 7, false));
		power("power_08_pyrokinesis", 0xFF7A1A, 4, p -> {
			PyroBoltEntity.launch(p, p.getLookAngle(), 1.5, 15, false, 1f);
			sound(p, SoundEvents.BLAZE_SHOOT, 1f);
		});
		power("power_09_cryokinesis", 0xA8E8FF, 5, frost());
		power("power_10_telekinesis", 0xC080FF, 5, at(20, 2.5, 14, 0, (p, at) -> {
			ring(p, at.add(0, 1, 0), 0xC080FF, 2);
			sound(p, SoundEvents.ILLUSIONER_CAST_SPELL, 0.8f);
		}, up(1)));
		power("power_11_teleportation", 0x9A5CFF, 2, RogueStolenList::blink);
		power("power_12_super_regeneration", 0xFF6060, 12, self(8, 0xFF6060, fx(MobEffects.REGENERATION, 6, 1)));
		power("power_14_sonic_scream", 0x66D0FF, 5, ray(16, 1.2, true, 14, RogueStolenList::sonic, NOTHING));
		power("power_15_invisibility_light_manipulation", 0xFFFFE0, 15, self(0, 0xFFFFE0, fx(MobEffects.INVISIBILITY, 8, 0), fx(MobEffects.MOVEMENT_SPEED, 8, 1)));
		power("power_16_spider_climbing_adhesion", 0xE8E8E8, 5, RogueSteal.byId("hero/spider_man").move());
		power("power_17_elasticity", 0xFF9AC0, 4, ray(12, 1, false, 14, (p, end) -> {
			ribbon(p, hand(p), end, QuirkFx.RIBBON_CLOTH, 0xF0C0A0, 0xD09070, 0.35f);
			sound(p, SoundEvents.SLIME_JUMP, 1.4f);
		}, (p, e) -> AbilityHelpers.knockbackFrom(e, p.position(), 1.4)));
		power("power_18_density_manipulation", 0x90A0B0, 15, self(0, 0x90A0B0, fx(MobEffects.DAMAGE_RESISTANCE, 8, 1)));
		power("power_19_shadow_manipulation", 0x7A5CD0, 5, RogueSteal.byId("hero/quirk_dark_shadow").move());
		power("power_20_energy_absorption", 0xFFD860, 6, around(5, 15, 1, wave(0xFFD860, 5, ParticleTypes.ELECTRIC_SPARK), NOTHING));
		power("power_21_shockwave_manipulation", 0xD8E8FF, 5, cone(9, 0.6, 15, 1.8, clap(0xD8E8FF, 1f), NOTHING));
		power("power_22_plant_manipulation_chlorokinesis", 0x5CB050, 4, p -> {
			Vec3 to = wall(p, 24), side = p.getLookAngle().cross(new Vec3(0, 1, 0));
			for (int i = -1; i <= 1; i++) {
				ThornProjectile.fire(lvl(p), p, p, hand(p), to.add(side.scale(i * 0.8)), 6);
			}
			sound(p, SoundEvents.AZALEA_LEAVES_BREAK, 0.8f);
		});
		power("power_23_gravity_manipulation", 0x8060C0, 6, at(20, 4, 14, 0, (p, at) -> {
			ring(p, at.add(0, 0.2, 0), 0x8060C0, 4);
			sound(p, SoundEvents.MACE_SMASH_GROUND, 0.5f);
		}, give(fx(MobEffects.MOVEMENT_SLOWDOWN, 4, 4))));
		power("power_24_wind_manipulation", 0xE0ECF4, 4, p -> {
			p.level().addFreshEntity(new WindBladeEntity(p.level(), p, p.getLookAngle(), 1.4, 24, 14, 1.4f, 0f));
			sound(p, SoundEvents.BREEZE_SHOOT, 1.2f);
		});
		power("power_25_water_manipulation", 0x4A90FF, 12, p -> {
			TidalWaveEntity.roll(p);
			sound(p, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 0.7f);
		});
		power("power_26_magnetic_manipulation", 0xC04060, 5, cone(12, 0.6, 14, 0, p -> {
			ring(p, hand(p).add(p.getLookAngle().scale(2)), 0xC04060, 2);
			sound(p, SoundEvents.ANVIL_LAND, 1.6f);
		}, PULL));
		power("power_27_size_manipulation", 0xE0A040, 6, around(6, 16, 1.2, wave(0xE0A040, 6, ParticleTypes.CLOUD), NOTHING));
	}

	private static void mobs() {
		mob("strength", 0xD05030, 4, blow(12, 1.2, swipe(0xD05030, ParticleTypes.CRIT), NOTHING));
		mob("vigour", 0xFF8AA0, 10, self(6, 0xFF8AA0));
		mob("teleport", 0x9A5CFF, 3, RogueStolenList::blink, "enderman", "endermite");
		mob("fireballs", 0xFF8A20, 4, p -> channel(p, 12, age -> {
			if (age % 4 == 0) {
				PyroBoltEntity.launch(p, p.getLookAngle(), 1.4, 6, false, 0.7f);
				sound(p, SoundEvents.BLAZE_SHOOT, 1.2f);
			}
		}), "blaze");
		mob("ghast", 0xFFF0E0, 6, at(40, 4, 16, 1, (p, at) -> {
			ribbon(p, hand(p), at.add(0, 0.5, 0), QuirkFx.RIBBON_FLAME, 0xFFE08A, 0xFF5A10, 0.6f);
			boom(p, at.add(0, 0.5, 0), 4);
			sound(p, SoundEvents.GHAST_SHOOT, 1f);
			sound(p, SoundEvents.GENERIC_EXPLODE.value(), 1f);
		}, burn(3)), "ghast");
		mob("explosion", 0x5CD65C, 1, around(5, 24, 1.8, p -> {
			boom(p, p.position().add(0, 1, 0), 5);
			sound(p, SoundEvents.GENERIC_EXPLODE.value(), 0.9f);
		}, NOTHING), "creeper");
		mob("arrows", 0xD8D8C8, 4, p -> {
			for (int i = -2; i <= 2; i++) {
				Arrow a = new Arrow(p.level(), p, new ItemStack(Items.ARROW), new ItemStack(Items.BOW));
				Vec3 d = p.getLookAngle().yRot(i * 0.07f);
				a.shoot(d.x, d.y, d.z, 3f, 0.5f);
				a.pickup = AbstractArrow.Pickup.DISALLOWED;
				p.level().addFreshEntity(a);
			}
			sound(p, SoundEvents.SKELETON_SHOOT, 1f);
		}, "skeleton", "stray", "bogged", "pillager", "skeleton_horse");
		mob("bullets", 0xD8D8D8, 4, ray(36, 0.35, false, 10, RogueStolenList::bullet, NOTHING));
		mob("laser", 0xFF5A3C, 4, ray(36, 0.5, true, 12, (p, end) -> {
			send(p, new LaserBeamPayload(hand(p), end, 0, 8));
			sound(p, SoundEvents.GUARDIAN_ATTACK, 1.6f);
		}, NOTHING), "guardian", "elder_guardian");
		mob("venom", 0x80C040, 4, ray(12, 0.6, false, 6, (p, end) -> {
			AbilityHelpers.line(lvl(p), hand(p), end, dust(0x80C040), 3);
			sound(p, SoundEvents.SPIDER_HURT, 0.8f);
		}, give(fx(MobEffects.POISON, 6, 1), fx(MobEffects.MOVEMENT_SLOWDOWN, 4, 2))), "spider", "cave_spider", "bee", "pufferfish");
		mob("ink", 0x8080A0, 6, cone(7, 0.5, 4, 0.2, p -> {
			puff(p, hand(p).add(p.getLookAngle().scale(2)), ParticleTypes.SQUID_INK, 40, 1);
			sound(p, SoundEvents.SQUID_SQUIRT, 1f);
		}, give(fx(MobEffects.BLINDNESS, 5, 0))), "squid", "glow_squid");
		mob("bounce", 0x70D060, 3, p -> {
			AbilityHelpers.launchSelf(p, p.getLookAngle().scale(0.8).add(0, 1.1, 0));
			p.addEffect(fx(MobEffects.SLOW_FALLING, 3, 0));
			puff(p, p.position(), ParticleTypes.ITEM_SLIME, 20, 0.4);
			sound(p, SoundEvents.SLIME_JUMP, 0.8f);
		}, "slime", "magma_cube", "rabbit", "frog");
		mob("fling", 0xE0D8C8, 4, blow(14, 0.3, swipe(0xE0D8C8, ParticleTypes.CRIT), up(0.8)), "iron_golem", "hoglin", "zoglin", "polar_bear");
		mob("charge", 0xB0A090, 5, lunge(1.2, 8, 12, p -> puff(p, p.position(), ParticleTypes.CLOUD, 4, 0.3)), "ravager", "goat", "phantom", "vex", "camel", "wolf");
		mob("levitate", 0xD0A0D0, 5, p -> {
			LivingEntity e = aimed(p, 32);
			if (e != null) {
				ShulkerBullet b = new ShulkerBullet(p.level(), p, e, p.getDirection().getAxis());
				b.setPos(hand(p));
				p.level().addFreshEntity(b);
			}
			sound(p, SoundEvents.SHULKER_SHOOT, 1f);
		}, "shulker");
		mob("fangs", 0xA8B0B8, 5, p -> {
			Vec3 d = Vec3.directionFromRotation(0, p.getYRot());
			for (int i = 1; i <= 12; i++) {
				Vec3 at = p.position().add(d.scale(i * 1.1));
				BlockPos b = BlockPos.containing(at);
				for (int k = 0; k < 4 && p.level().getBlockState(b.below()).getCollisionShape(p.level(), b.below()).isEmpty(); k++) {
					b = b.below();
				}
				p.level().addFreshEntity(new EvokerFangs(p.level(), at.x, b.getY(), at.z, p.getYRot() * ((float) Math.PI / 180f), i, p));
			}
			sound(p, SoundEvents.EVOKER_PREPARE_ATTACK, 1.2f);
		}, "evoker");
		mob("potion", 0xB050C0, 12, self(8, 0xB050C0, fx(MobEffects.FIRE_RESISTANCE, 10, 0), fx(MobEffects.MOVEMENT_SPEED, 10, 0)), "witch");
		mob("wind", 0xC8D8F8, 4, cone(8, 0.5, 8, 2.2, clap(0xC8D8F8, 1.6f), up(0.4)), "breeze");
		mob("frost", 0xA8E8FF, 5, frost(), "snow_golem");
		mob("trident", 0x4AB0A0, 4, ray(28, 0.5, false, 12, (p, end) -> {
			ribbon(p, hand(p), end, QuirkFx.RIBBON_LIGHT, 0xC8FFF0, 0x4AB0A0, 0.15f);
			sound(p, SoundEvents.TRIDENT_THROW.value(), 1f);
		}, NOTHING), "drowned");
		mob("decay", 0x808088, 5, blow(10, 0.4, swipe(0x505050, ParticleTypes.SMOKE), give(fx(MobEffects.WITHER, 6, 1))), "wither_skeleton");
		mob("swiftness", 0xD8B070, 12, self(0, 0xD8B070, fx(MobEffects.MOVEMENT_SPEED, 10, 2), fx(MobEffects.JUMP, 10, 1)), "horse", "donkey", "mule", "zombie_horse",
				"ocelot", "cat", "fox", "silverfish");
		mob("shell", 0x60A060, 15, self(0, 0x60A060, fx(MobEffects.DAMAGE_RESISTANCE, 6, 1)), "turtle", "armadillo");
		mob("swim", 0x80B8E0, 15, self(0, 0x80B8E0, fx(MobEffects.DOLPHINS_GRACE, 12, 0), fx(MobEffects.WATER_BREATHING, 12, 0)), "dolphin", "cod", "salmon",
				"tropical_fish", "tadpole");
		mob("feather", 0xF8F8F8, 12, self(0, 0xF8F8F8, fx(MobEffects.SLOW_FALLING, 12, 0)), "chicken", "parrot", "allay");
		mob("heatproof", 0xE07050, 15, self(0, 0xC04040, fx(MobEffects.FIRE_RESISTANCE, 14, 0)), "strider");
		mob("echo", 0xB09078, 12, p -> {
			for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(24), e -> e != p)) {
				e.addEffect(fx(MobEffects.GLOWING, 6, 0));
			}
			sound(p, SoundEvents.BAT_AMBIENT, 0.8f);
		}, "bat");
		mob("regrowth", 0xFFA0C0, 12, self(2, 0xFFA0C0, fx(MobEffects.REGENERATION, 6, 1)), "axolotl");
	}

	private static void bosses() {
		boss("quake", 0xFFB040, around(9, 40, 2, p -> {
			RogueMoves.impact(p, p.position(), 7);
			wave(0xFFB040, 9, ParticleTypes.LAVA).accept(p);
			HulkCombat.shake(lvl(p), p.position(), 1f, 14, 24);
		}, up(0.5)));
		boss("beam", 0xFF3020, ray(48, 1.4, true, 40, (p, end) -> {
			light(p, hand(p), end, 0xFF3020, 1.2f);
			boom(p, end, 4);
			sound(p, SoundEvents.WARDEN_SONIC_BOOM, 0.7f);
		}, burn(4)));
		boss("frost", 0xA8E8FF, around(10, 36, 0.5, p -> {
			wave(0xA8E8FF, 10, ParticleTypes.SNOWFLAKE).accept(p);
			sound(p, SoundEvents.GLASS_BREAK, 0.5f);
		}, give(fx(MobEffects.MOVEMENT_SLOWDOWN, 6, 4))));
		boss("wither", 0x9090A8, at(40, 6, 40, 1.4, (p, at) -> {
			ribbon(p, hand(p), at.add(0, 1, 0), QuirkFx.RIBBON_SHADOW, 0x505068, 0x101018, 0.8f);
			boom(p, at.add(0, 1, 0), 5);
			sound(p, SoundEvents.WITHER_SHOOT, 0.7f);
			sound(p, SoundEvents.GENERIC_EXPLODE.value(), 0.7f);
		}, give(fx(MobEffects.WITHER, 8, 1))));
		boss("dragon", 0xC050E0, cone(14, 0.6, 40, 0.8, p -> {
			for (int i = 1; i < 14; i++) {
				puff(p, hand(p).add(p.getLookAngle().scale(i)), ParticleTypes.DRAGON_BREATH, 24, i * 0.2);
			}
			sound(p, SoundEvents.ENDER_DRAGON_GROWL, 1.1f);
		}, NOTHING));
		boss("warden", 0x4AA0B0, ray(24, 2, true, 40, RogueStolenList::sonic, (p, e) -> {
			if (!Rogue.isBoss(e)) {
				AbilityHelpers.knockbackFrom(e, p.position(), 2);
			}
		}));
	}

	/** Every trait, for the tests. */
	static List<String> traits() {
		return List.copyOf(RogueSteal.MOBS.values());
	}
}

package com.projecthero.mod.saiyan;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.hero.HeroConfig;
import com.projecthero.mod.saiyan.data.SaiyanState;
import com.projecthero.mod.saiyan.kit.SaiyanKit;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2: the tail and the full moon. A Saiyan with a tail who looks at a full moon for 3 s  becomes a Great Ape (v0.18.5: for 3 minutes,
 * and no ape costs or drains Ki; Golden comes only through the Power Ball). Shift+H while looking
 * resists. The ape's body and moves are behind {@link SaiyanApeBridge}: nothing here starts while that is off, or with
 * {@code saiyanGreatApe} false in the config.
 *
 * <p>v0.18.5 (user): the moon only brings out the Great Ape (from Base), for 3 minutes, and the first one can't be resisted. After
 * it the Great Ape is on the form wheel (the Power Ball minigame and cutscene, {@link SaiyanApeControl}), which is also the only way
 * to Golden (5 Great Apes, Full Power and Super Saiyan 3) and on to Super Saiyan 4 (the 6th Golden change). Every ape fights the
 * beast for control ({@link SaiyanApeControl}).
 */
public final class SaiyanMoon {
	public static final String APE = "ape", GOLDEN_APE = "golden_ape";
	/** Progress: the tail is gone until this time. */
	public static final String TAIL = "tail";
	private static final Map<UUID, Integer> LOOKING = new ConcurrentHashMap<>();
	private static final Map<UUID, Long> RESIST_UNTIL = new ConcurrentHashMap<>();

	private SaiyanMoon() {
	}

	static void clearSessionState() {
		LOOKING.clear();
		RESIST_UNTIL.clear();
	}

	static void forget(UUID id) {
		LOOKING.remove(id);
		RESIST_UNTIL.remove(id);
	}

	/** Looking straight at a full moon in a clear night sky. Client-safe. */
	public static boolean seesMoon(Player p) {
		Level level = p.level();
		// from the sky's own angle: the client has no reliable isNight()
		float a = level.getTimeOfDay(1.0f) * (float) (Math.PI * 2);
		Vec3 moon = new Vec3(Math.sin(a), -Math.cos(a), 0);
		if (!level.dimensionType().hasSkyLight() || level.dimensionType().hasFixedTime() || level.getMoonPhase() != 0 || level.isRaining()
				|| moon.y < 0.1 || p.getLookAngle().dot(moon) < 0.985) {
			return false;
		}
		Vec3 eye = p.getEyePosition();
		return level.clip(new ClipContext(eye, eye.add(moon.scale(120)), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS;
	}

	/** The moon would change this player right now (so Shift+H resists). Client-safe. */
	public static boolean tempted(Player p) {
		return SaiyanApeBridge.enabled() && Saiyan.hasTail(p) && target(p) != null && seesMoon(p);
	}

	/** Which ape the moon would bring out, or null. */
	private static SaiyanForm target(Player p) {
		SaiyanForm f = Saiyan.form(p);
		SaiyanForm to = f == SaiyanForm.BASE ? SaiyanForm.GREAT_APE : null; // v0.18.5: Golden only through the Power Ball
		// v0.18.5 (user): an ape needs no Ki, so neither the Ki bar nor the Ki-out lockout/exhaustion stops the moon; only its cooldown does
		// v0.18.7: but the staged recovery after a top form does (the Great Ape comes back at 2 min)
		return to == null || Saiyan.cooldownRemaining(p, cooldown(to)) > 0 || SaiyanForms.recoveryTicks(p, to) > 0 ? null : to;
	}

	private static String cooldown(SaiyanForm ape) {
		return ape == SaiyanForm.GOLDEN_GREAT_APE ? GOLDEN_APE : APE;
	}

	/** Ticks of ape time left. Client-safe. */
	public static int ticksLeft(Player p) {
		SaiyanForm f = Saiyan.form(p);
		// the clock starts once he has finished growing
		int age = Math.max(0, Saiyan.transformingTicks(p) - com.projecthero.mod.saiyan.ape.ApeConfig.GROW_TICKS);
		return !f.ape() ? 0 : Math.max(0, (f == SaiyanForm.GREAT_APE ? SaiyanConfig.APE_TICKS : SaiyanConfig.GOLDEN_APE_TICKS) - age);
	}

	static void tick(ServerPlayer p) {
		SaiyanState s = Saiyan.state(p);
		long now = p.level().getGameTime();
		if (s.has(TAIL) && now >= s.get(TAIL)) {
			setTail(p, true);
			p.displayClientMessage(Component.translatable("message.projecthero.saiyan.tail_back").withStyle(ChatFormatting.GOLD), true);
		}
		if (s.form.ape()) {
			SaiyanApeBridge.Impl ape = SaiyanApeBridge.get();
			if (ape == null || !ape.isApe(p)) {
				end(p, true, false); // a relog, or the ape's body is gone
			} else if (ticksLeft(p) <= 0) {
				end(p, false, true);
			} else {
				SaiyanApeControl.tick(p);
				ape.tick(p);
			}
			return;
		}
		UUID id = p.getUUID();
		if (!SaiyanApeBridge.enabled() || !HeroConfig.get().saiyanGreatApe || p.isSpectator() || com.projecthero.mod.squad.SquadKnockdown.isKnocked(p) || now < RESIST_UNTIL.getOrDefault(id, 0L) || !tempted(p)) {
			LOOKING.remove(id);
			return;
		}
		int t = LOOKING.merge(id, 1, Integer::sum);
		if (t == 10) {
			p.displayClientMessage(Component.translatable("message.projecthero.saiyan.moon").withStyle(ChatFormatting.RED), true);
		}
		if (t == 10 || t == 30 || t == 45) {
			p.playNotifySound(SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 1.0f, 0.85f + t * 0.006f);
		}
		if (t >= SaiyanConfig.MOON_LOOK) {
			LOOKING.remove(id);
			if (!transform(p, target(p))) {
				RESIST_UNTIL.put(id, now + 100L); // no room here: don't ask again every 3 s
			}
		}
	}

	/** Becomes the ape now (the moon, or the command). False without room, or with the ape switched off. Free: an ape costs no Ki (v0.18.5). */
	public static boolean transform(ServerPlayer p, SaiyanForm to) {
		SaiyanApeBridge.Impl ape = SaiyanApeBridge.get();
		if (com.projecthero.mod.squad.SquadKnockdown.isKnocked(p)) {
			return false; // v0.18.7: no ape while knocked down (the moon, the Power Ball, the command)
		}
		if (to == null || !to.ape() || !SaiyanApeBridge.enabled() || Saiyan.form(p).ape() || SaiyanKit.busy(p) || !ape.canEnter(p)) {
			return false;
		}
		Saiyan.setCharging(p, false);
		SaiyanFlight.stop(p);
		SaiyanKit.cancel(p);
		SaiyanForms.set(p, to);
		ape.enter(p, to == SaiyanForm.GOLDEN_GREAT_APE);
		SaiyanApeControl.began(p, to);
		return true;
	}

	/** Shift+H at the moon. */
	static boolean resist(ServerPlayer p) {
		long now = p.level().getGameTime();
		if (!tempted(p) || now < RESIST_UNTIL.getOrDefault(p.getUUID(), 0L)) {
			return false;
		}
		if (SaiyanForms.clockOf(p, SaiyanForms.APE_N) <= 0L) {
			p.displayClientMessage(Component.translatable("message.projecthero.saiyan.moon_first").withStyle(ChatFormatting.RED), true);
			return true; // v0.18.5 (user): the first full moon forces the change
		}
		RESIST_UNTIL.put(p.getUUID(), now + SaiyanConfig.MOON_RESIST);
		p.displayClientMessage(Component.translatable("message.projecthero.saiyan.moon_resisted").withStyle(ChatFormatting.GRAY), true);
		return true;
	}

	/** Back to Base. {@code survived}: the whole time ran out. */
	static void end(ServerPlayer p, boolean instant, boolean survived) {
		SaiyanForm f = Saiyan.form(p);
		if (!f.ape()) {
			return;
		}
		SaiyanApeBridge.Impl ape = SaiyanApeBridge.get();
		if (ape != null) {
			ape.exit(p, instant);
		}
		Saiyan.startCooldown(p, cooldown(f), f == SaiyanForm.GOLDEN_GREAT_APE ? SaiyanConfig.GOLDEN_APE_COOLDOWN : SaiyanConfig.APE_COOLDOWN);
		SaiyanForms.set(p, SaiyanForm.BASE);
		SaiyanApeControl.ended(p);
		// v0.18.5: after the first, the Great Ape is on the wheel (Super Saiyan 4 comes from the 6th Golden change now, not surviving one)
		SaiyanForms.unlock(p, SaiyanForms.APE_WHEEL, SaiyanForm.GREAT_APE);
	}

	// ---------------------------------------------------------------- the tail

	/** Off: it grows back after a day, and an ape or Super Saiyan 4 ends with it. */
	public static void setTail(ServerPlayer p, boolean on) {
		SaiyanState n = Saiyan.state(p).copy();
		if (on) {
			n.progress.remove(TAIL);
		} else {
			n.progress.put(TAIL, p.level().getGameTime() + SaiyanConfig.TAIL_REGROW);
		}
		Saiyan.save(p, n);
		if (!on && Saiyan.form(p).ape()) {
			end(p, false, false);
		} else if (!on && Saiyan.form(p) == SaiyanForm.SSJ4) {
			SaiyanForms.powerDown(p);
		}
	}
}

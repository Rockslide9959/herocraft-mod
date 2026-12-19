package com.projecthero.mod.dinocharge.zord;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.projecthero.mod.dinocharge.DinoCharge;
import com.projecthero.mod.dinocharge.DinoChargeEntities;
import com.projecthero.mod.dinocharge.Energem;
import com.projecthero.mod.dinocharge.RangerKits;
import com.projecthero.mod.dinocharge.Rangers;
import com.projecthero.mod.dinocharge.data.RangerState;
import com.projecthero.mod.dinocharge.entity.ZordStrikeEntity.Kind;
import com.projecthero.mod.dinocharge.kit.RangerKit;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.squad.Squads;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7: the rideable Zords and the Megazord -- summon, ride, dismiss, cooldowns and the formation.
 *
 * <h2>Keys (morphed)</h2>
 * <ul>
 * <li><b>Shift+Z tap</b> -- on foot the Zord Strike (the kit), riding your Zord its finisher, piloting the Megazord the Final
 * Strike.</li>
 * <li><b>Shift + hold Z</b> ({@link #HOLD_TICKS}, a fill on the HUD's Z box) -- calls your Zord (it bursts out of the ground and you
 * climb on), or sends it home, or splits the Megazord back into Zords.</li>
 * <li>Riding: R / G / C / X are the Zord's moves ({@link ZordActions}); <b>Shift+V</b> climbs off (right-click it to climb back on);
 * <b>hold V</b> calls "Megazord Formation!".</li>
 * </ul>
 *
 * <h2>Cooldowns</h2>
 * {@link #DISMISS_COOLDOWN} (2 min) after sending a Zord home or powering down, {@link #WRECK_COOLDOWN} (5 min) when it is destroyed
 * (a destroyed Megazord puts every Ranger in it on the 5 minutes). Logging out or changing dimension sends it home with no cooldown.
 *
 * <h2>State</h2>
 * All in the Ranger's {@link RangerState} vals (no static maps): {@link #V_READY} when the next Zord may be called,
 * {@link #V_OUT} the Zord's entity id + 1, {@link #V_MZ} the Megazord's entity id + 1, and the two holds.
 */
public final class Zords {
	public static final int HOLD_TICKS = 20;
	public static final int DISMISS_COOLDOWN = 2 * 60 * 20;
	public static final int WRECK_COOLDOWN = 5 * 60 * 20;
	public static final double FORMATION_RANGE = 30.0;
	public static final int FORMATION_MIN = 3;

	public static final String V_READY = "core_zord_ready_at";
	public static final String V_OUT = "core_zord_out";
	public static final String V_MZ = "core_zord_mz";
	public static final String V_ZHOLD = "dc_zhold";
	public static final String V_VHOLD = "dc_vhold";
	public static final String V_ASSIST = "dc_mz_assist_at";
	/** v0.18.8: the formation this Ranger picked with a V tap ({@link MegazordFormation} ordinal). */
	public static final String V_FORM = "dc_mz_form";
	/**
	 * v0.18.7 review: when each Zord move ({@code core_zcd_<i>}) and Megazord move ({@code core_mzcd_<i>}) is ready again. The
	 * cooldowns used to live only on the entities, so a split and a new formation (about 13 s) brought the Final Strike
	 * and every Zord finisher straight back; now they go onto the Ranger when the entity leaves and come back with the next one.
	 */
	public static final String V_ZCD = "core_zcd_";
	public static final String V_MZCD = "core_mzcd_";

	private Zords() {
	}

	// ---------------------------------------------------------------- lookups

	public static @Nullable ZordEntity zordOf(Player player) {
		RangerState s = Rangers.peek(player);
		if (s == null) {
			return null;
		}
		long id = s.val(V_OUT);
		if (id <= 0L) {
			return null;
		}
		Entity e = player.level().getEntity((int) (id - 1));
		return e instanceof ZordEntity z && !z.isRemoved() && z.isOwner(player) ? z : null;
	}

	public static @Nullable MegazordEntity megazordOf(Player player) {
		RangerState s = Rangers.peek(player);
		if (s == null) {
			return null;
		}
		long id = s.val(V_MZ);
		if (id <= 0L) {
			return null;
		}
		Entity e = player.level().getEntity((int) (id - 1));
		return e instanceof MegazordEntity m && !m.isRemoved() && m.isMember(player) ? m : null;
	}

	public static @Nullable ZordEntity riding(Player player) {
		return ZordEntity.ridden(player);
	}

	public static @Nullable MegazordEntity ridingMegazord(Player player) {
		return player.getVehicle() instanceof MegazordEntity m ? m : null;
	}

	/**
	 * v0.18.8: in a sealed cabin -- riding their own Zord, or aboard the Megazord (pilot or crew). The air in space
	 * ({@code SpaceOxygen.registerCabin}, the HUD's "Zord cabin").
	 */
	public static boolean sealedCabin(Player player) {
		return riding(player) != null || ridingMegazord(player) != null;
	}

	/** Ticks until a Zord may be called again (0 = ready). */
	public static int cooldownLeft(Player player) {
		RangerState s = Rangers.peek(player);
		if (s == null) {
			return 0;
		}
		return (int) Math.max(0L, s.val(V_READY) - player.level().getGameTime());
	}

	// ---------------------------------------------------------------- HUD (client-safe)

	private static float hold(Player player, String key) {
		RangerState s = Rangers.peek(player);
		if (s == null) {
			return 0f;
		}
		long at = s.val(key);
		if (at <= 0L) {
			return 0f;
		}
		return Math.min(1f, (player.level().getGameTime() - at) / (float) HOLD_TICKS);
	}

	/** The Shift + hold Z fill (0 when not holding). */
	public static float holdProgress(Player player) {
		return hold(player, V_ZHOLD);
	}

	/** The hold-V "Megazord Formation!" fill. */
	public static float formationHoldProgress(Player player) {
		return hold(player, V_VHOLD);
	}

	public static Component statusLine(Player player) {
		RangerState s = Rangers.peek(player);
		if (s != null && s.val(V_MZ) > 0L) {
			return Component.translatable("hud.projecthero.dinocharge.zord_megazord");
		}
		if (s != null && s.val(V_OUT) > 0L) {
			return Component.translatable(player.getVehicle() instanceof ZordEntity ? "hud.projecthero.dinocharge.zord_riding" : "hud.projecthero.dinocharge.zord_out");
		}
		int cd = cooldownLeft(player);
		if (cd > 0) {
			return Component.translatable("hud.projecthero.dinocharge.zord_cooldown", (cd + 19) / 20);
		}
		return Component.translatable("hud.projecthero.dinocharge.zord_ready");
	}

	public static int statusColour(Player player) {
		RangerState s = Rangers.peek(player);
		if (s != null && (s.val(V_MZ) > 0L || s.val(V_OUT) > 0L)) {
			return 0xFFFFD24A;
		}
		return cooldownLeft(player) > 0 ? 0xFF9A9AA0 : 0xFF7CE08A;
	}

	// ---------------------------------------------------------------- tick

	public static void tick(ServerPlayer player) {
		RangerState s = Rangers.state(player);
		long now = player.level().getGameTime();
		// stale references (the entity went away without telling us: unloaded chunk, /kill)
		if (s.val(V_OUT) > 0L && zordOf(player) == null) {
			Rangers.setVal(player, V_OUT, 0L);
		}
		if (s.val(V_MZ) > 0L && megazordOf(player) == null) {
			Rangers.setVal(player, V_MZ, 0L);
		}
		long zh = s.val(V_ZHOLD);
		if (zh > 0L && now - zh >= HOLD_TICKS) {
			Rangers.setVal(player, V_ZHOLD, -1L); // consumed until Z is let go (auto-repeat looks like a fresh press)
			holdZ(player);
		}
		long vh = s.val(V_VHOLD);
		if (vh > 0L && now - vh >= HOLD_TICKS) {
			Rangers.setVal(player, V_VHOLD, -1L);
			callFormation(player);
		}
	}

	// ---------------------------------------------------------------- keys

	/** A key while morphed: true if a Zord / the Megazord took it (riding, or the Shift + hold Z choice). */
	public static boolean handleKey(ServerPlayer player, AbilitySlot slot, boolean pressed, boolean shift) {
		MegazordEntity mz = ridingMegazord(player);
		ZordEntity z = riding(player);
		RangerState s = Rangers.state(player);
		long now = player.level().getGameTime();

		if (slot == AbilitySlot.SLOT_4) {
			if (pressed && shift) {
				if (s.val(V_ZHOLD) == 0L) {
					Rangers.setVal(player, V_ZHOLD, now);
				}
				return true;
			}
			if (!pressed) {
				long at = s.val(V_ZHOLD);
				if (at != 0L) {
					Rangers.setVal(player, V_ZHOLD, 0L);
					if (at > 0L && now - at < HOLD_TICKS) {
						tapZ(player);
					}
					return true;
				}
			}
			return mz != null || z != null; // plain Z while riding does nothing
		}
		if (mz != null) {
			MegazordActions.handle(player, mz, slot, pressed, shift);
			return true;
		}
		if (z == null) {
			return false;
		}
		if (slot == AbilitySlot.SLOT_5) {
			if (pressed && shift) {
				dismount(player);
			} else if (pressed) {
				if (s.val(V_VHOLD) == 0L) {
					Rangers.setVal(player, V_VHOLD, now);
				}
			} else {
				long at = s.val(V_VHOLD);
				Rangers.setVal(player, V_VHOLD, 0L);
				if (at > 0L && now - at < HOLD_TICKS && z.isActive()) {
					tapV(player, z); // v0.18.8: a tap picks the formation, a hold forms it
				}
			}
			return true;
		}
		if (!pressed) {
			return true;
		}
		int move = switch (slot) {
			case SLOT_1 -> ZordMoves.R;
			case SLOT_2 -> ZordMoves.G;
			case SLOT_6 -> ZordMoves.C;
			case SLOT_3 -> ZordMoves.X;
			default -> -1;
		};
		if (move >= 0) {
			ZordActions.use(player, z, move);
		}
		return true;
	}

	/** Shift+Z let go before the hold filled: a tap. */
	private static void tapZ(ServerPlayer player) {
		MegazordEntity mz = ridingMegazord(player);
		if (mz != null) {
			if (mz.isPilot(player)) {
				MegazordActions.finalStrike(player, mz);
			}
			return;
		}
		ZordEntity z = riding(player);
		if (z != null) {
			ZordActions.use(player, z, ZordMoves.FINISHER);
			return;
		}
		if (RangerKits.of(Rangers.energem(player)) instanceof RangerKit kit) {
			kit.zordStrike(player);
		}
	}

	/** Shift + hold Z filled: summon / dismiss / split. */
	static void holdZ(ServerPlayer player) {
		MegazordEntity mz = megazordOf(player);
		if (mz != null) {
			if (mz.isPilot(player) || mz.pilot() == null) {
				split(mz, true);
			} else {
				Rangers.say(player, "message.projecthero.dinocharge.mz_pilot_only", ChatFormatting.GRAY);
			}
			return;
		}
		ZordEntity z = zordOf(player);
		if (z != null) {
			dismiss(z, true, false);
			return;
		}
		summon(player);
	}

	// ---------------------------------------------------------------- summon / mount / dismiss

	/** Call the Ranger's own Zord. Returns the new Zord, or null (and a message) if it cannot come. */
	public static @Nullable ZordEntity summon(ServerPlayer player) {
		Energem e = Rangers.energem(player);
		if (e == null || !Rangers.canAct(player)) {
			return null;
		}
		if (zordOf(player) != null || megazordOf(player) != null) {
			return null;
		}
		int cd = cooldownLeft(player);
		if (cd > 0) {
			Rangers.say(player, "message.projecthero.dinocharge.zord_wait", ChatFormatting.GRAY, (cd + 19) / 20);
			return null;
		}
		if (player.isPassenger()) {
			Rangers.say(player, "message.projecthero.dinocharge.zord_dismount_first", ChatFormatting.GRAY);
			return null;
		}
		ServerLevel sl = player.serverLevel();
		Vec3 look = player.getLookAngle();
		Vec3 flat = new Vec3(look.x, 0, look.z);
		flat = flat.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : flat.normalize();
		Vec3 at = ground(sl, player.position().add(flat.scale(5.0)), player.getY());
		ZordEntity z = spawn(sl, player, e.zord, at, player.getYRot());
		if (z == null) {
			return null;
		}
		Rangers.setVal(player, V_OUT, z.getId() + 1L);
		restoreCooldowns(player, z);
		sl.getServer().getPlayerList().broadcastSystemMessage(Component.translatable("message.projecthero.dinocharge.zord_call", Rangers.rangerName(e),
				Component.translatable("entity.projecthero.zord." + ZordEntity.modelId(e.zord))).withStyle(ChatFormatting.GOLD), false);
		sl.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.2f, 1.4f);
		return z;
	}

	/** Spawn a Zord (arriving) owned by {@code owner}. Not registered as their Zord (the caller does that). */
	public static @Nullable ZordEntity spawn(ServerLevel sl, ServerPlayer owner, Kind kind, Vec3 at, float yaw) {
		ZordEntity z = DinoChargeEntities.ZORD.create(sl);
		if (z == null) {
			return null;
		}
		z.moveTo(at.x, at.y, at.z, yaw, 0f);
		z.setYBodyRot(yaw);
		z.setYHeadRot(yaw);
		z.setup(owner, kind);
		sl.addFreshEntity(z);
		return z;
	}

	/** A standing spot near {@code at} (the first floor with room above, looking up and down 8 blocks). */
	static Vec3 ground(Level level, Vec3 at, double fallbackY) {
		BlockPos base = BlockPos.containing(at.x, Math.floor(at.y), at.z);
		for (int dy = 0; dy <= 8; dy++) {
			for (int sign : new int[] { 1, -1 }) {
				BlockPos p = base.above(dy * sign);
				if (!level.getBlockState(p.below()).getCollisionShape(level, p.below()).isEmpty()
						&& level.getBlockState(p).getCollisionShape(level, p).isEmpty()) {
					return new Vec3(at.x, p.getY(), at.z);
				}
			}
		}
		return new Vec3(at.x, fallbackY, at.z);
	}

	/** Climb onto your own Zord. */
	public static boolean mount(ServerPlayer player, ZordEntity z) {
		if (zordOf(player) != z || player.isPassenger() || !Rangers.transformed(player)) {
			return false;
		}
		boolean ok = player.startRiding(z, true);
		if (ok) {
			Rangers.say(player, "message.projecthero.dinocharge.zord_mounted", ChatFormatting.GOLD);
		}
		return ok;
	}

	public static void dismount(ServerPlayer player) {
		Entity v = player.getVehicle();
		if (v instanceof ZordEntity || v instanceof MegazordEntity) {
			player.stopRiding();
			Rangers.safeLanding(player);
			Rangers.say(player, "message.projecthero.dinocharge.zord_dismounted", ChatFormatting.GRAY);
		}
	}

	/**
	 * Send a Zord home: {@code cooldown} puts the owner on {@link #DISMISS_COOLDOWN}; {@code instant} removes it at once (logout,
	 * dimension change) instead of the dissolve.
	 */
	public static void dismiss(ZordEntity z, boolean cooldown, boolean instant) {
		ServerPlayer owner = z.ownerPlayer();
		if (owner != null && zordOf(owner) == z) {
			keepCooldowns(owner, z);
			Rangers.setVal(owner, V_OUT, 0L);
			if (cooldown) {
				setReady(owner, DISMISS_COOLDOWN);
				Rangers.say(owner, "message.projecthero.dinocharge.zord_home", ChatFormatting.GRAY, DISMISS_COOLDOWN / 20);
			}
		}
		if (instant) {
			z.ejectPassengers();
			z.discard();
		} else if (z.state() != ZordEntity.STATE_DISMISSING) {
			z.setState(ZordEntity.STATE_DISMISSING);
		}
	}

	/** The Zord ran out of health: it leaves wrecked and the owner waits {@link #WRECK_COOLDOWN}. */
	public static void wreck(ZordEntity z) {
		if (z.state() == ZordEntity.STATE_WRECKED) {
			return;
		}
		z.setHealth(1f);
		ServerPlayer owner = z.ownerPlayer();
		if (owner != null && zordOf(owner) == z) {
			keepCooldowns(owner, z);
			Rangers.setVal(owner, V_OUT, 0L);
			setReady(owner, WRECK_COOLDOWN);
			Rangers.say(owner, "message.projecthero.dinocharge.zord_wrecked", ChatFormatting.RED, WRECK_COOLDOWN / 20);
		}
		z.setState(ZordEntity.STATE_WRECKED);
	}

	static void setReady(ServerPlayer owner, int ticks) {
		long at = owner.level().getGameTime() + ticks;
		Rangers.edit(owner, n -> n.vals.put(V_READY, Math.max(n.val(V_READY), at)));
	}

	/** The Zord is leaving (home, wrecked, into the Megazord): its move cooldowns stay with its Ranger ({@link #V_ZCD}). */
	public static void keepCooldowns(ServerPlayer owner, ZordEntity z) {
		long now = owner.level().getGameTime();
		Rangers.edit(owner, n -> {
			for (int i = 0; i < ZordEntity.moveCount(); i++) {
				long at = z.readyAt(i);
				if (at > now) {
					n.vals.put(V_ZCD + i, at);
				} else {
					n.vals.remove(V_ZCD + i);
				}
			}
		});
	}

	/** The Megazord is going (split, destroyed, its pilot gone): its move cooldowns stay with the pilot ({@link #V_MZCD}). */
	public static void keepCooldowns(ServerPlayer pilot, MegazordEntity mz) {
		long now = pilot.level().getGameTime();
		Rangers.edit(pilot, n -> {
			for (int i = 0; i < MegazordEntity.moveCount(); i++) {
				long at = mz.readyAt(i);
				if (at > now) {
					n.vals.put(V_MZCD + i, at);
				} else {
					n.vals.remove(V_MZCD + i);
				}
			}
		});
	}

	static void restoreCooldowns(ServerPlayer owner, ZordEntity z) {
		RangerState s = Rangers.state(owner);
		long now = owner.level().getGameTime();
		for (int i = 0; i < ZordEntity.moveCount(); i++) {
			long at = s.val(V_ZCD + i);
			if (at > now) {
				z.setReadyAt(i, at);
			}
		}
	}

	static void restoreCooldowns(ServerPlayer pilot, MegazordEntity mz) {
		RangerState s = Rangers.state(pilot);
		long now = pilot.level().getGameTime();
		for (int i = 0; i < MegazordEntity.moveCount(); i++) {
			long at = s.val(V_MZCD + i);
			if (at > now) {
				mz.setReadyAt(i, at);
			}
		}
	}

	// ---------------------------------------------------------------- formation

	/** "Megazord Formation!": needs {@link #FORMATION_MIN} Zords (yours and your squad's) out within {@link #FORMATION_RANGE}. */
	public static void callFormation(ServerPlayer player) {
		if (!Rangers.canAct(player) || megazordOf(player) != null) {
			return;
		}
		ZordEntity mine = zordOf(player);
		if (mine == null || !mine.isActive()) {
			Rangers.say(player, "message.projecthero.dinocharge.mz_need_zord", ChatFormatting.GRAY);
			return;
		}
		List<ZordEntity> near = formationCandidates(player, mine);
		if (near.size() < FORMATION_MIN) {
			Rangers.say(player, "message.projecthero.dinocharge.mz_need_three", ChatFormatting.GRAY, near.size(), FORMATION_MIN);
			return;
		}
		// v0.18.8: always three -- the T-Rex body and two arms, one of the four formations, with your own Zord in it
		MegazordFormation f = MegazordFormation.pick(kindsOf(near), mine.kind(), (int) Rangers.state(player).val(V_FORM));
		if (f == null) {
			Rangers.say(player, kindsOf(near).contains(Kind.TREX) ? "message.projecthero.dinocharge.mz_no_formation" : "message.projecthero.dinocharge.mz_need_trex",
					ChatFormatting.GRAY);
			return;
		}
		List<ZordEntity> team = new ArrayList<>();
		for (ZordEntity z : near) {
			if (f.uses(z.kind())) {
				team.add(z);
			}
		}
		formMegazord(player, team, f);
	}

	private static java.util.EnumSet<Kind> kindsOf(List<ZordEntity> zords) {
		java.util.EnumSet<Kind> k = java.util.EnumSet.noneOf(Kind.class);
		for (ZordEntity z : zords) {
			k.add(z.kind());
		}
		return k;
	}

	/**
	 * v0.18.8: a V tap while riding your Zord picks the next formation the Zords around you can make (the HUD shows it); hold V
	 * forms it. With only one possible, the tap just names it.
	 */
	private static void tapV(ServerPlayer player, ZordEntity mine) {
		List<ZordEntity> near = formationCandidates(player, mine);
		RangerState s = Rangers.state(player);
		MegazordFormation cur = MegazordFormation.pick(kindsOf(near), mine.kind(), (int) s.val(V_FORM));
		MegazordFormation f = cur == null ? null : MegazordFormation.next(kindsOf(near), mine.kind(), cur.ordinal());
		if (f == null) {
			player.displayClientMessage(Component.translatable(kindsOf(near).contains(Kind.TREX) || mine.kind() == Kind.TREX
					? "message.projecthero.dinocharge.mz_no_formation" : "message.projecthero.dinocharge.mz_need_trex").withStyle(ChatFormatting.GRAY), true);
			return;
		}
		Rangers.setVal(player, V_FORM, (long) f.ordinal());
		player.displayClientMessage(Component.translatable("message.projecthero.dinocharge.mz_formation_pick",
				Component.translatable("projecthero.dinocharge.formation." + f.id)).withStyle(ChatFormatting.GOLD), true);
	}

	/** The formation a V hold would form now for this rider (for the HUD), or null. */
	public static @Nullable MegazordFormation plannedFormation(ServerPlayer player) {
		ZordEntity mine = zordOf(player);
		if (mine == null || !mine.isActive()) {
			return null;
		}
		List<ZordEntity> near = formationCandidates(player, mine);
		return near.size() < FORMATION_MIN ? null : MegazordFormation.pick(kindsOf(near), mine.kind(), (int) Rangers.state(player).val(V_FORM));
	}

	/** The Zords that would join: yours first, then your squad's (and your extra demo Zords), nearest first, one per kind. */
	public static List<ZordEntity> formationCandidates(ServerPlayer caller, ZordEntity mine) {
		AABB box = mine.getBoundingBox().inflate(FORMATION_RANGE);
		List<ZordEntity> near = new ArrayList<>(caller.level().getEntitiesOfClass(ZordEntity.class, box, z -> z.isActive()
				&& z.distanceTo(mine) <= FORMATION_RANGE && (z.isOwner(caller) || ownerAllied(caller, z))));
		near.sort(Comparator.comparingDouble(z -> z.distanceToSqr(mine)));
		List<ZordEntity> out = new ArrayList<>();
		out.add(mine);
		java.util.EnumSet<Kind> kinds = java.util.EnumSet.of(mine.kind());
		for (ZordEntity z : near) {
			if (z != mine && kinds.add(z.kind())) {
				out.add(z);
			}
		}
		return out;
	}

	private static boolean ownerAllied(ServerPlayer caller, ZordEntity z) {
		ServerPlayer o = z.ownerPlayer();
		return o != null && Squads.areAllies(caller, o);
	}

	public static @Nullable MegazordEntity formMegazord(ServerPlayer caller, List<ZordEntity> team, MegazordFormation formation) {
		ServerLevel sl = caller.serverLevel();
		Vec3 c = Vec3.ZERO;
		for (ZordEntity z : team) {
			c = c.add(z.position());
		}
		c = c.scale(1.0 / team.size());
		Vec3 at = ground(sl, c, c.y);
		MegazordEntity mz = DinoChargeEntities.MEGAZORD.create(sl);
		if (mz == null) {
			return null;
		}
		float yaw = caller.getYRot();
		mz.moveTo(at.x, at.y, at.z, yaw, 0f);
		mz.setYBodyRot(yaw);
		mz.setYHeadRot(yaw);
		List<MegazordEntity.Member> members = new ArrayList<>();
		for (ZordEntity z : team) {
			ServerPlayer o = z.ownerPlayer();
			boolean primary = o != null && zordOf(o) == z;
			members.add(new MegazordEntity.Member(z.ownerId(), z.kind(), z.getHealth() / z.getMaxHealth(), primary));
		}
		mz.setup(caller, members, formation);
		restoreCooldowns(caller, mz);
		sl.addFreshEntity(mz);
		for (ZordEntity z : team) {
			ServerPlayer o = z.ownerPlayer();
			if (o != null && zordOf(o) == z) {
				keepCooldowns(o, z);
				Rangers.setVal(o, V_OUT, 0L);
				Rangers.setVal(o, V_MZ, mz.getId() + 1L);
			}
			z.ejectPassengers();
			z.mergeTo = at.add(0, 8, 0);
			z.setState(ZordEntity.STATE_MERGING);
		}
		sl.getServer().getPlayerList().broadcastSystemMessage(Component.translatable("message.projecthero.dinocharge.mz_formation", caller.getDisplayName())
				.withStyle(ChatFormatting.GOLD), false);
		return mz;
	}

	/** Split the Megazord back into its Zords (riders back on theirs). {@code byPlayer}: the pilot asked (normal 2 min later). */
	public static void split(MegazordEntity mz, boolean byPlayer) {
		if (mz.state() != MegazordEntity.STATE_ACTIVE && mz.state() != MegazordEntity.STATE_FORMING) {
			return;
		}
		ServerLevel sl = (ServerLevel) mz.level();
		ServerPlayer pilot = mz.pilot();
		if (pilot != null) {
			keepCooldowns(pilot, mz);
		}
		// v0.18.7 review: the Zords come back with the Megazord's damage (a split used to hand back healthy Zords, so splitting
		// a nearly-destroyed Megazord dodged the 5-minute wreck cooldown and healed everyone)
		float mzFrac = Math.max(0f, mz.getHealth() / mz.getMaxHealth());
		List<ServerPlayer> riders = new ArrayList<>();
		for (Entity p : mz.getPassengers()) {
			if (p instanceof ServerPlayer sp) {
				riders.add(sp);
			}
		}
		mz.ejectPassengers();
		int n = mz.members().size();
		int i = 0;
		for (MegazordEntity.Member m : mz.members()) {
			double a = mz.getYRot() * Math.PI / 180.0 + Math.PI * 2 * i / Math.max(1, n);
			i++;
			Vec3 at = ground(sl, mz.position().add(Math.cos(a) * 8.0, 0, Math.sin(a) * 8.0), mz.getY());
			ServerPlayer owner = sl.getServer().getPlayerList().getPlayer(m.owner());
			if (owner == null || !m.primary() || owner.level() != sl || !Rangers.transformed(owner)) {
				ZordFx.burstAt(sl, at.add(0, 3, 0), energemOf(m.kind()), 40, 2.0);
				if (owner != null && m.primary()) {
					Rangers.setVal(owner, V_MZ, 0L);
				}
				continue;
			}
			ZordEntity z = spawn(sl, owner, m.kind(), at, mz.getYRot());
			if (z == null) {
				continue;
			}
			z.setState(ZordEntity.STATE_ACTIVE);
			z.setHealth(Math.max(1f, z.getMaxHealth() * Math.max(0.1f, Math.min(m.healthFraction(), mzFrac))));
			restoreCooldowns(owner, z);
			ZordFx.burst(z, 40);
			Rangers.edit(owner, s -> {
				s.vals.remove(V_MZ);
				s.vals.put(V_OUT, z.getId() + 1L);
			});
			if (riders.contains(owner)) {
				owner.startRiding(z, true);
			}
		}
		mz.setState(MegazordEntity.STATE_SPLITTING);
		sl.playSound(null, mz.getX(), mz.getY(), mz.getZ(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 2.0f, 0.7f);
	}

	/** The Megazord fell: every Ranger in it waits {@link #WRECK_COOLDOWN}. */
	public static void destroyMegazord(MegazordEntity mz) {
		if (mz.state() == MegazordEntity.STATE_DESTROYED) {
			return;
		}
		ServerLevel sl = (ServerLevel) mz.level();
		if (mz.pilot() != null) {
			keepCooldowns(mz.pilot(), mz);
		}
		mz.ejectPassengers();
		for (MegazordEntity.Member m : mz.members()) {
			ServerPlayer owner = sl.getServer().getPlayerList().getPlayer(m.owner());
			if (owner != null && m.primary()) {
				Rangers.setVal(owner, V_MZ, 0L);
				setReady(owner, WRECK_COOLDOWN);
				Rangers.say(owner, "message.projecthero.dinocharge.mz_destroyed", ChatFormatting.RED, WRECK_COOLDOWN / 20);
			}
		}
		mz.setHealth(1f);
		mz.setState(MegazordEntity.STATE_DESTROYED);
	}

	/** Leave the Megazord with nobody losing anything (logout of the pilot, dimension change): no cooldown, Zords not returned. */
	static void dissolveMegazord(MegazordEntity mz) {
		ServerLevel sl = (ServerLevel) mz.level();
		if (mz.pilot() != null) {
			keepCooldowns(mz.pilot(), mz);
		}
		mz.ejectPassengers();
		for (MegazordEntity.Member m : mz.members()) {
			ServerPlayer owner = sl.getServer().getPlayerList().getPlayer(m.owner());
			if (owner != null && m.primary()) {
				Rangers.setVal(owner, V_MZ, 0L);
			}
		}
		mz.discard();
	}

	public static Energem energemOf(Kind k) {
		for (Energem e : Energem.values()) {
			if (e.zord == k) {
				return e;
			}
		}
		return Energem.RED_ENERGEM;
	}

	// ---------------------------------------------------------------- lifecycle

	/** "Power down!" -- the Zord goes home (2 min); a Megazord member leaves it (a pilot splits it). */
	public static void onPowerDown(ServerPlayer player) {
		MegazordEntity mz = megazordOf(player);
		if (mz != null) {
			if (mz.isPilot(player)) {
				split(mz, true);
			} else if (player.getVehicle() == mz) {
				player.stopRiding();
			}
		}
		ZordEntity z = zordOf(player);
		if (z != null) {
			dismiss(z, true, false);
		}
		Rangers.edit(player, s -> {
			s.vals.remove(V_ZHOLD);
			s.vals.remove(V_VHOLD);
		});
	}

	/** The power is gone (revoked, taken off): no Zord, no cooldown left over. */
	public static void onPowerLost(ServerPlayer player) {
		onLeave(player);
		Rangers.edit(player, s -> {
			s.vals.remove(V_READY);
			s.vals.remove(V_OUT);
			s.vals.remove(V_MZ);
		});
	}

	/** Logout / dimension change / death: the Zord goes home at once, no cooldown. */
	public static void onLeave(ServerPlayer player) {
		MegazordEntity mz = megazordOf(player);
		if (mz != null && mz.isPilot(player)) {
			dissolveMegazord(mz);
		} else if (mz != null && player.getVehicle() == mz) {
			player.stopRiding();
		}
		ZordEntity z = zordOf(player);
		if (z != null) {
			dismiss(z, false, true);
		}
		if (Rangers.peek(player) != null) {
			Rangers.edit(player, s -> {
				s.vals.remove(V_OUT);
				s.vals.remove(V_MZ);
				s.vals.remove(V_ZHOLD);
				s.vals.remove(V_VHOLD);
			});
		}
	}

	/** A hit on a Ranger riding a Zord or the Megazord: the vehicle takes it (true = cancel the hit on the Ranger). */
	public static boolean onRiderHurt(ServerPlayer player, DamageSource source, float amount) {
		Entity v = player.getVehicle();
		if (!(v instanceof ZordEntity) && !(v instanceof MegazordEntity)) {
			return false;
		}
		if (source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return false;
		}
		if (source.is(net.minecraft.tags.DamageTypeTags.IS_FALL)) {
			return true;
		}
		Entity attacker = source.getEntity();
		if (attacker == null || attacker == v || attacker.getVehicle() == v) {
			return true; // suffocation in the Zord's own body, drowning, its own blasts
		}
		v.hurt(source, amount);
		return true;
	}

	/** Gametests / debug: spawn your other four Zords (owned by you) beside yours so one player can try the formation. */
	public static int spawnDemoZords(ServerPlayer player) {
		ZordEntity mine = zordOf(player);
		Energem e = Rangers.energem(player);
		if (mine == null || e == null) {
			return 0;
		}
		ServerLevel sl = player.serverLevel();
		int n = 0;
		int i = 0;
		for (Kind k : Kind.values()) {
			if (k == e.zord) {
				continue;
			}
			double a = Math.PI * 2 * i++ / 4;
			Vec3 at = ground(sl, mine.position().add(Math.cos(a) * 10, 0, Math.sin(a) * 10), mine.getY());
			if (spawn(sl, player, k, at, mine.getYRot()) != null) {
				n++;
			}
		}
		return n;
	}

	/** Nothing static to clear: everything lives in the Rangers' state or on the entities. */
	public static void clearSessionState() {
	}

	/** True if this player's damage scale counts Super Charge (shared with the kit). */
	static boolean superOn(ServerPlayer p) {
		return DinoCharge.superCharged(p);
	}
}

package com.projecthero.mod.shangchi.dojo;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.coraltemple.worldgen.TempleCanvas;
import com.projecthero.mod.shangchi.ShangAnim;
import com.projecthero.mod.shangchi.ShangChi;
import com.projecthero.mod.shangchi.data.ShangAttachments;
import com.projecthero.mod.shangchi.temple.KungFuFoe;
import com.projecthero.mod.shangchi.temple.MasterTrial;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Shang-Chi: the <b>Martial Artist</b>, who teaches the kung fu in his dojo. Right-click: he says what the next lesson is; again: it
 * begins. Focus ({@link FocusLesson}), Balance ({@link BalanceLesson}), then a fair fight with him: all powers off, whoever would lose gets
 * their health back and may ask again. Every player learns by themself, how far they are is saved with them. Who has beaten him is Shang-Chi
 * ({@link ShangChi#grant}), without the Ten Rings.
 */
public class MartialArtist extends KungFuFoe {
	public static final double HEALTH = 80;
	public static final float MOST = 8;
	private static final float[] BLOWS = { 4, 4, 6 };
	private static final float KICK = 7, THROWN = 5;
	private static final int LESSONS = 3;

	private enum Act {
		NONE, COMBO, SWEEP, GUARD, TALK
	}

	private final Map<UUID, Lesson> lessons = new LinkedHashMap<>();
	private final Map<UUID, Long> told = new HashMap<>();
	private BlockPos origin;
	private Rotation rot = Rotation.NONE;
	private Act act = Act.NONE;
	private int actTick, step, stepAt, pause, sweepCd, guardCd, show;
	private boolean wind;

	public MartialArtist(EntityType<? extends MartialArtist> type, Level level) {
		super(type, level, BossEvent.BossBarColor.YELLOW);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return PathfinderMob.createMobAttributes().add(Attributes.MAX_HEALTH, HEALTH).add(Attributes.ATTACK_DAMAGE, 4).add(Attributes.MOVEMENT_SPEED, 0.3)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.7).add(Attributes.FOLLOW_RANGE, 24).add(Attributes.STEP_HEIGHT, 1.0).add(Attributes.SAFE_FALL_DISTANCE, 1000);
	}

	@Override
	protected String who() {
		return "martial_artist";
	}

	@Override
	protected float most() {
		return MOST;
	}

	@Override
	protected boolean busy() {
		return act != Act.NONE;
	}

	// ================================================================ his dojo

	public void dojo(BlockPos origin, Rotation rot) {
		this.origin = origin.immutable();
		this.rot = rot;
	}

	/** Local -> world ({@link DojoBuilder}). */
	BlockPos at(BlockPos local) {
		return new TempleCanvas(null, null, origin == null ? home().offset(-DojoBuilder.MASTER.getX(), -DojoBuilder.MASTER.getY(), -DojoBuilder.MASTER.getZ()) : origin, rot, 0)
				.at(local.getX(), local.getY(), local.getZ());
	}

	BlockPos post(int i) {
		return at(DojoBuilder.POSTS[i]);
	}

	/** The posts and poles as they should be, whatever somebody did to them. */
	private void repair() {
		if (origin != null) {
			DojoBuilder.course(DojoPiece.canvas((ServerLevel) level(), DojoPiece.box(origin, rot, 1, 4), origin, rot));
		}
	}

	boolean inYard(Vec3 v) {
		Vec3 m = Vec3.atBottomCenterOf(home());
		return Math.abs(v.x - m.x) < 20 && Math.abs(v.z - m.z) < 20 && v.y > m.y - 5 && v.y < m.y + 12;
	}

	@Override
	public boolean inCourt(Vec3 v) {
		Vec3 m = Vec3.atBottomCenterOf(at(DojoBuilder.RING));
		return v.subtract(m).horizontalDistance() < DojoBuilder.RING_R + 2 && Math.abs(v.y - m.y) < 6;
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		if (origin != null) {
			tag.putLong("Dojo", origin.asLong());
			tag.putInt("Rot", rot.ordinal());
		}
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		if (tag.contains("Dojo")) {
			dojo(BlockPos.of(tag.getLong("Dojo")), Rotation.values()[Math.floorMod(tag.getInt("Rot"), 4)]);
		}
	}

	// ================================================================ the lessons

	/** How many of the lessons {@code p} has behind them, 0..3. */
	public static int learned(ServerPlayer p) {
		return p.getAttachedOrElse(ShangAttachments.LESSONS, 0);
	}

	/** Right-click: what comes next the first time, and it begins the second. */
	@Override
	public void talk(ServerPlayer p) {
		if (MasterTrial.in(p)) {
			return;
		}
		if (p.isCreative() || p.isSpectator()) {
			say(p, "creative");
			return;
		}
		if (mode() == FIGHTING) {
			say(p, "busy");
			return;
		}
		boolean his = ShangChi.hasPower(p);
		int next = his ? 2 : Math.min(learned(p), 2);
		if (!his && (com.projecthero.mod.hero.ReleaseGate.hidesHero(ShangChi.KEY) || com.projecthero.mod.hero.UniquePowers.refuse(p, ShangChi.KEY))) {
			return;
		}
		long now = level().getGameTime();
		Long at = told.get(p.getUUID());
		if (at == null || now - at > 1200) {
			told.put(p.getUUID(), now);
			if (his) {
				say(p, ShangChi.hasRings(p) ? "master" : "temple");
				say(p, "spar_again");
				return;
			}
			if (next == 0) {
				say(p, "greet");
				if (com.projecthero.mod.hero.HeroTiers.HERO_KEYS.stream().anyMatch(k -> com.projecthero.mod.hero.HeroTiers.holdsHero(p, k))) {
					say(p, "replaces");
				}
			}
			say(p, "lesson" + (next + 1));
			say(p, "again");
			play(ShangAnim.BOW);
			show = 40;
			return;
		}
		if (now - at < 10) {
			return;
		}
		if (next == 2 && (!lessons.isEmpty() || mode() == RESTING)) {
			say(p, "busy"); // (the ring is his whole attention)
			return;
		}
		told.remove(p.getUUID());
		begin(p, next);
	}

	/** Public for the tests: lesson 0..2 begins now. */
	public void begin(ServerPlayer p, int lesson) {
		if (lesson == 2) {
			enter(p);
			return;
		}
		com.projecthero.mod.space.mars.trials.TrialsGuard.toBase(p);
		repair();
		Lesson l = lesson == 0 ? new FocusLesson(this, p) : new BalanceLesson(this, p);
		lessons.put(p.getUUID(), l);
		MasterTrial.add(p, l);
	}

	void passed(ServerPlayer p) {
		int n = learned(p) + 1;
		p.setAttached(ShangAttachments.LESSONS, Math.min(LESSONS, n));
		say(p, "passed" + n);
		p.giveExperiencePoints(30);
		told.put(p.getUUID(), level().getGameTime()); // (the next click may begin the next one)
		say(p, "lesson" + (n + 1));
	}

	@Override
	protected void customServerAiStep() {
		lessons.values().removeIf(l -> !l.step());
		super.customServerAiStep();
	}

	@Override
	protected void idle() {
		if (show > 0) {
			show--;
			getNavigation().stop();
			return;
		}
		super.idle();
	}

	@Override
	public void remove(RemovalReason reason) {
		if (level() instanceof ServerLevel) {
			for (Lesson l : List.copyOf(lessons.values())) {
				l.leave(l.p.getUUID(), l.p, null);
			}
			lessons.clear();
		}
		super.remove(reason);
	}

	// ================================================================ the fair fight

	@Override
	protected void begins(ServerPlayer p) {
		act = Act.TALK;
		actTick = 0;
		sweepCd = 100;
		guardCd = 140;
		Vec3 to = Vec3.atBottomCenterOf(at(new BlockPos(0, 1, -6)));
		if (!inCourt(p.position())) {
			p.teleportTo((ServerLevel) level(), to.x, to.y, to.z, (float) Math.toDegrees(Math.atan2(to.x - getX(), getZ() - to.z)), 0);
		}
		play(ShangAnim.BOW);
	}

	@Override
	protected void concede() {
		ServerPlayer p = winner(present());
		stand(RESTING, 100);
		play(ShangAnim.BOW);
		show = 60;
		sound(SoundEvents.BELL_BLOCK, 1.4f, 0.9f);
		if (p == null) {
			return;
		}
		p.heal(p.getMaxHealth());
		if (ShangChi.hasPower(p)) {
			say(p, "good_fight");
			p.giveExperiencePoints(20);
			return;
		}
		p.setAttached(ShangAttachments.LESSONS, LESSONS);
		say(p, "passed3");
		p.giveExperiencePoints(100);
		if (ShangChi.grant(p)) {
			say(p, "temple");
		}
	}

	@Override
	protected float meet(ServerPlayer from, float amount, boolean thrown) {
		if (act == Act.TALK) {
			return 0;
		}
		if (act == Act.GUARD && actTick >= 5) {
			if (!thrown) {
				act = Act.NONE;
				pause = 26;
				guardCd = 220;
				face(from, 180);
				play(ShangAnim.COUNTER);
				sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1, 0.8f);
				blow(from, THROWN);
				shove(from, 0.8, 0.35);
			}
			return 0;
		}
		return super.meet(from, amount, thrown);
	}

	private void start(Act a) {
		act = a;
		actTick = step = stepAt = 0;
		struck.clear();
		getNavigation().stop();
		getMoveControl().strafe(0, 0);
		wind = random.nextBoolean();
	}

	private void done(int rest) {
		act = Act.NONE;
		pause = rest;
	}

	@Override
	protected void fight(LivingEntity t) {
		sweepCd--;
		guardCd--;
		if (act != Act.NONE) {
			run(t);
			actTick++;
			return;
		}
		getLookControl().setLookAt(t, 40, 40);
		double d = distanceTo(t);
		if (pause > 0) {
			pause--;
			if (d < 2.4) {
				getMoveControl().strafe(-0.5f, 0.35f);
			} else if (d > 4.5) {
				getNavigation().moveTo(t, 1);
			} else {
				getNavigation().stop();
				getMoveControl().strafe(0, tickCount / 40 % 2 == 0 ? 0.35f : -0.35f);
			}
		} else if (d < 3) {
			start(guardCd <= 0 && random.nextInt(2) == 0 ? Act.GUARD : sweepCd <= 0 && random.nextInt(2) == 0 ? Act.SWEEP : Act.COMBO);
		} else {
			getNavigation().moveTo(t, 1.15);
		}
	}

	private void run(LivingEntity t) {
		switch (act) {
			case TALK -> {
				face(t, 30);
				if (actTick >= 40) {
					done(6);
				}
			}
			case COMBO -> {
				int id = (wind ? ShangAnim.WIND_1 : ShangAnim.FIST_1) + step;
				if (actTick == stepAt) {
					face(t, 90);
					play(id);
					if (distanceTo(t) > 1.7) {
						Vec3 to = flat(t);
						setDeltaMovement(to.x * 0.36, getDeltaMovement().y, to.z * 0.36);
					}
					sound(SoundEvents.PLAYER_ATTACK_SWEEP, 0.6f, 0.9f + step * 0.1f);
				}
				if (actTick == stepAt + ShangAnim.hit(id) + 1) {
					strike(2.9, 0.5, BLOWS[step], step < 2 ? 0.12 : 0.6);
				}
				if (actTick >= stepAt + ShangAnim.length(id) + 2) {
					stepAt = actTick + 1;
					if (++step >= BLOWS.length) {
						done(34);
					}
				}
			}
			case SWEEP -> { // low, all the way round: jump
				if (actTick == 0) {
					play(ShangAnim.LAND);
					sound(SoundEvents.ARMOR_EQUIP_LEATHER.value(), 1.2f, 0.7f);
				} else if (actTick == 10) {
					play(ShangAnim.SWEEP);
					sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1, 0.6f);
				} else if (actTick == 10 + ShangAnim.hit(ShangAnim.SWEEP)) {
					for (ServerPlayer p : present()) {
						if (p.distanceTo(this) < 3.6 && p.getY() < getY() + 0.5) {
							blow(p, KICK);
							shove(p, 0.35, 0.4);
						}
					}
				} else if (actTick > 28) {
					sweepCd = 150;
					done(30);
				}
			}
			case GUARD -> {
				if (actTick == 0) {
					play(ShangAnim.GUARD);
					sound(SoundEvents.ARMOR_EQUIP_LEATHER.value(), 1.2f, 1);
				}
				face(t, 20);
				if (actTick > 34) {
					guardCd = 200;
					play(ShangAnim.NONE);
					done(16);
				}
			}
			default -> act = Act.NONE;
		}
	}

	@Override
	protected void ends() {
		act = Act.NONE;
		pause = 0;
	}
}

package com.projecthero.mod.gametest;

import com.projecthero.mod.asta.Asta;
import com.projecthero.mod.asta.AstaConfig;
import com.projecthero.mod.asta.AstaDamage;
import com.projecthero.mod.asta.AstaDamageTable;
import com.projecthero.mod.asta.AstaMoves;
import com.projecthero.mod.asta.AstaForm;
import com.projecthero.mod.asta.AstaGrimoire;
import com.projecthero.mod.asta.AstaItems;
import com.projecthero.mod.asta.AstaScenes;
import com.projecthero.mod.asta.AstaSword;
import com.projecthero.mod.asta.AstaUnlocks;
import com.projecthero.mod.asta.AstaUnlocks.Unlock;
import com.projecthero.mod.asta.data.AstaState;
import com.projecthero.mod.cinematic.Cinematics;
import com.projecthero.mod.asta.entity.ArchivistBoss;
import com.projecthero.mod.asta.entity.GrimoireDevil;
import com.projecthero.mod.combat.AntiMagic;
import com.projecthero.mod.hero.guide.HeroPackGuide;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7 Asta: the grimoire refuses a powered player and wakes the Devil for a powerless one; beating the Devil grants the power;
 * anti-magic going through the Archivist's Page Shield; the Guidebook chapter. v0.18.8 revamp: the toughness per form (Base a Super
 * Soldier ... Devil Union the A tier), each unlock's trigger, the save migration, Devil Union's stamina duration and cooldown, the parry's
 * 5 s cooldown, and every move inside its form's damage band, on paper and in play. Mock players aren't ticked, so the tests call the power's pieces directly; mocks are discarded at the end.
 */
public class AstaGameTests implements FabricGameTest {
	private static ServerPlayer mock(GameTestHelper helper, double x, double z) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Vec3 at = helper.absoluteVec(new Vec3(x, 2.0, z));
		p.moveTo(at.x, at.y, at.z, 0f, 0f);
		try { // a fresh mock player is spawn-protected
			java.lang.reflect.Field f = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
			f.setAccessible(true);
			f.setInt(p, 0);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		return p;
	}

	private static ServerPlayer asta(GameTestHelper helper, double x, double z) {
		ServerPlayer p = mock(helper, x, z);
		helper.assertTrue(Asta.grant(p), "the grant works");
		return p;
	}

	/** v0.18.10: the wheel's pick, then the transformation orb burst at once (the orb's own timing has its own test). */
	private static boolean enter(ServerPlayer p, AstaForm f) {
		if (!Asta.pickForm(p, f) || !Asta.orbing(p)) {
			return false;
		}
		Asta.finishOrb(p);
		return Asta.form(p) == f && !Asta.orbing(p);
	}

	private static GrimoireDevil devil(GameTestHelper helper, ServerPlayer challenger, boolean inner) {
		ServerLevel level = helper.getLevel();
		GrimoireDevil d = AstaItems.GRIMOIRE_DEVIL.create(level);
		Vec3 at = helper.absoluteVec(new Vec3(5.5, 2.0, 5.5));
		d.moveTo(at.x, at.y, at.z, 0f, 0f);
		d.finalizeSpawn(level, level.getCurrentDifficultyAt(d.blockPosition()), MobSpawnType.EVENT, null);
		d.bind(challenger.getUUID(), null, inner);
		level.addFreshEntity(d);
		return d;
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void grimoireRefusesPoweredAndWakesTheDevilForPowerless(GameTestHelper helper) {
		ServerPlayer powered = mock(helper, 2, 2);
		com.projecthero.mod.arthur.Arthur.grant(powered);
		helper.assertTrue("message.projecthero.asta.grimoire.powered".equals(AstaGrimoire.refusal(powered)), "a powered player is turned away");
		helper.assertFalse(AstaGrimoire.offer(powered, null), "and can't take it");
		ServerPlayer plain = mock(helper, 4, 4);
		helper.assertTrue(AstaGrimoire.refusal(plain) == null, "a powerless player may take it");
		helper.assertTrue(AstaGrimoire.offer(plain, null), "taking it wakes the Devil");
		var devils = helper.getLevel().getEntitiesOfClass(GrimoireDevil.class, plain.getBoundingBox().inflate(16), d -> plain.getUUID().equals(d.challenger()));
		helper.assertTrue(devils.size() == 1, "one Devil, bound to the challenger");
		helper.assertFalse(Asta.hasPower(plain), "no power until the Devil falls");
		devils.forEach(d -> d.discard());
		com.projecthero.mod.arthur.Arthur.revoke(powered);
		powered.discard();
		plain.discard();
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void beatingTheDevilMakesTheChallengerAsta(GameTestHelper helper) {
		ServerPlayer p = mock(helper, 2, 2);
		GrimoireDevil d = devil(helper, p, false);
		helper.assertTrue(d.getMaxHealth() == GrimoireDevil.NORMAL_HP, "the tower's Devil has its own health");
		d.hurt(helper.getLevel().damageSources().genericKill(), Float.MAX_VALUE);
		helper.assertTrue(Asta.hasPower(p), "the Devil fell: the grimoire opened");
		helper.assertTrue(Asta.form(p) == AstaForm.BASE, "starts in Base");
		helper.assertTrue(Asta.swordCount(p) == 1, "with one sword from the grimoire");
		Asta.revoke(p);
		p.discard();
		helper.succeed();
	}

	/** v0.18.8: Base 30% less (a Super Soldier), Black 45%, evolved 55%, Devil Union 60%; magic 0.2 / 0.15 / 0.15 in the Black forms. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void toughnessClimbsFormToForm(GameTestHelper helper) {
		ServerPlayer p = asta(helper, 2, 2);
		var src = helper.getLevel().damageSources();
		float[][] want = { { 0.7f, 0.7f }, { 0.55f, 0.2f }, { 0.45f, 0.15f }, { 0.4f, 0.15f } };
		AstaUnlocks.grant(p, Unlock.UNION, false);
		for (AstaForm f : AstaForm.values()) {
			Asta.setForm(p, f);
			float all = AstaDamage.factor(p, src.generic()), magic = AstaDamage.factor(p, src.magic());
			helper.assertTrue(Math.abs(all - want[f.ordinal()][0]) < 1.0e-4f, f + " takes " + all + " of a hit, wants " + want[f.ordinal()][0]);
			helper.assertTrue(Math.abs(magic - want[f.ordinal()][1]) < 1.0e-4f, f + " takes " + magic + " of magic, wants " + want[f.ordinal()][1]);
			helper.assertTrue(Math.abs(com.projecthero.mod.combat.HeroToughness.takenFactor(p) - want[f.ordinal()][0]) < 1.0e-4f, f + ": the shared tier cut agrees");
			helper.assertTrue(AstaDamage.factor(p, src.genericKill()) == 1f && AstaDamage.factor(p, src.fellOutOfWorld()) == 1f, f + ": /kill and the void are never cut");
		}
		helper.assertTrue(AstaConfig.BASE_TAKEN == com.projecthero.mod.supersoldier.SuperSoldierConfig.DAMAGE_TAKEN_FACTOR, "Base is as tough as a Super Soldier");
		Asta.setForm(p, AstaForm.BASE);
		p.setHealth(p.getMaxHealth());
		float before = p.getHealth();
		p.hurt(src.generic(), 10f);
		float lost = before - p.getHealth();
		helper.assertTrue(Math.abs(lost - 7f) < 0.05f, "a 10 hit takes 7 in Base (took " + lost + ")");
		helper.assertTrue(com.projecthero.mod.combat.HeroToughness.fallImmune(p), "no fall damage");
		Asta.revoke(p);
		p.discard();
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void antiMagicCutsThroughAMagicShield(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		ArchivistBoss a = AstaItems.ARCHIVIST.create(level);
		Vec3 at = helper.absoluteVec(new Vec3(4.5, 2.0, 4.5));
		a.moveTo(at.x, at.y, at.z, 0f, 0f);
		level.addFreshEntity(a);
		a.raiseShield();
		ServerPlayer other = mock(helper, 2, 4);
		helper.assertFalse(a.hurt(level.damageSources().playerAttack(other), 20f), "the Page Shield turns an ordinary blow aside");
		helper.assertTrue(a.getHealth() == a.getMaxHealth() && a.shielded(), "untouched, still shielded");
		ServerPlayer p = asta(helper, 3, 4);
		Asta.hit(p, a, AstaDamageTable.cast(p, AstaDamageTable.Row.COMBO_1));
		helper.assertFalse(a.shielded(), "anti-magic tore the shield down");
		helper.assertTrue(a.getHealth() < a.getMaxHealth(), "and the hit landed");
		helper.assertFalse(AntiMagic.striking(), "the strike flag is cleared after the hit");
		a.discard();
		Asta.revoke(p);
		p.discard();
		other.discard();
		helper.succeed();
	}

	/** v0.18.8: a fresh Asta has Base and Demon-Slayer only; V never draws a sword he hasn't earned. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void swordsAndFormsStartLocked(GameTestHelper helper) {
		ServerPlayer p = asta(helper, 2, 2);
		for (Unlock u : Unlock.values()) {
			helper.assertFalse(AstaUnlocks.has(p, u), u + " starts locked");
		}
		for (int i = 0; i < 6; i++) {
			helper.assertTrue(Asta.switchSword(p) == AstaSword.SLAYER, "V only has the Demon-Slayer");
		}
		helper.assertFalse(Asta.pickForm(p, AstaForm.BLACK_PARTIAL), "no Black Form yet");
		helper.assertFalse(Asta.pickForm(p, AstaForm.DEVIL_UNION), "no Inner Devil fight yet");
		Asta.nextForm(p);
		helper.assertTrue(Asta.form(p) == AstaForm.BASE, "tapping H stays in Base");
		Asta.revoke(p);
		p.discard();
		helper.succeed();
	}

	/** v0.18.8: Demon-Dweller after 25 magic attacks cancelled with Demon-Slayer drawn (not with another sword). */
	@GameTest(template = EMPTY_STRUCTURE)
	public void dwellerAfterTwentyFiveCancels(GameTestHelper helper) {
		ServerPlayer p = asta(helper, 2, 2);
		for (int i = 0; i < AstaConfig.DWELLER_CANCELS - 1; i++) {
			AstaUnlocks.cancelled(p);
		}
		helper.assertTrue(Asta.state(p).cancels == AstaConfig.DWELLER_CANCELS - 1 && !AstaUnlocks.has(p, Unlock.DWELLER), "24: not yet");
		AstaUnlocks.cancelled(p);
		helper.assertTrue(AstaUnlocks.has(p, Unlock.DWELLER), "the 25th cancel opens the grimoire");
		helper.assertTrue(Asta.sword(p) == AstaSword.DWELLER, "and draws the new blade");
		Asta.revoke(p);
		ServerPlayer q = asta(helper, 3, 3);
		Asta.setSword(q, AstaSword.DESTROYER);
		AstaUnlocks.cancelled(q);
		helper.assertTrue(Asta.state(q).cancels == 0, "only with the Demon-Slayer drawn");
		Asta.revoke(q);
		p.discard();
		q.discard();
		helper.succeed();
	}

	/** v0.18.8: the katana after 200 parries, one per parry window. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void katanaAfterTwoHundredParries(GameTestHelper helper) {
		ServerPlayer p = asta(helper, 2, 2);
		for (int i = 1; i < AstaConfig.KATANA_PARRIES; i++) {
			AstaState n = Asta.state(p).copy();
			n.parryUntil = 1000L + i * 200L;
			p.setAttached(com.projecthero.mod.asta.data.AstaAttachments.STATE, n);
			AstaUnlocks.parried(p);
			AstaUnlocks.parried(p); // a second spell in the same window counts nothing
		}
		helper.assertTrue(Asta.state(p).parries == AstaConfig.KATANA_PARRIES - 1 && !AstaUnlocks.has(p, Unlock.KATANA), "199 windows: not yet");
		AstaState n = Asta.state(p).copy();
		n.parryUntil = 999_999L;
		p.setAttached(com.projecthero.mod.asta.data.AstaAttachments.STATE, n);
		AstaUnlocks.parried(p);
		helper.assertTrue(AstaUnlocks.has(p, Unlock.KATANA) && Asta.swordUnlocked(p, AstaSword.KATANA), "the 200th parry: the katana");
		Asta.revoke(p);
		p.discard();
		helper.succeed();
	}

	/** v0.18.8: Demon-Destroyer when the Archivist falls near him while he is in a Black form (not in Base). */
	@GameTest(template = EMPTY_STRUCTURE)
	public void destroyerFromTheArchivistInBlackForm(GameTestHelper helper) {
		ServerPlayer p = asta(helper, 2, 2);
		AstaUnlocks.archivistDown(p);
		helper.assertFalse(AstaUnlocks.has(p, Unlock.DESTROYER), "not in Base");
		AstaUnlocks.grant(p, Unlock.BLACK, false);
		Asta.setForm(p, AstaForm.BLACK_PARTIAL);
		ServerLevel level = helper.getLevel();
		ArchivistBoss a = AstaItems.ARCHIVIST.create(level);
		Vec3 at = helper.absoluteVec(new Vec3(4.5, 2.0, 4.5));
		a.moveTo(at.x, at.y, at.z, 0f, 0f);
		level.addFreshEntity(a);
		a.hurt(level.damageSources().playerAttack(p), Float.MAX_VALUE);
		a.kill();
		helper.assertTrue(AstaUnlocks.has(p, Unlock.DESTROYER), "the Archivist fell to a Black-form Asta: Demon-Destroyer");
		a.discard();
		Asta.setForm(p, AstaForm.BASE);
		Asta.revoke(p);
		p.discard();
		helper.succeed();
	}

	/** v0.18.8: 100 kills, then a boss hit leaving him under 25% starts the awakening; cut short, the Black Form is still his, at half health. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void blackFormAwakensUnderAQuarterInABossFight(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		level.getServer().setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
		ServerPlayer p = asta(helper, 2.5, 2.5);
		for (int i = 0; i < AstaConfig.BLACK_KILLS - 1; i++) {
			AstaUnlocks.kill(p);
		}
		AstaUnlocks.bossContact(p);
		helper.assertFalse(AstaUnlocks.awakeningDue(p), "99 kills: not yet, even in a boss fight");
		AstaUnlocks.kill(p);
		helper.assertTrue(Asta.state(p).kills == AstaConfig.BLACK_KILLS, "100 kills counted");
		net.minecraft.world.entity.monster.Husk boss = net.minecraft.world.entity.EntityType.HUSK.create(level);
		boss.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200.0);
		boss.setHealth(200f);
		boss.setNoAi(true);
		Vec3 bAt = helper.absoluteVec(new Vec3(4.5, 2.0, 2.5));
		boss.moveTo(bAt.x, bAt.y, bAt.z, 0f, 0f);
		level.addFreshEntity(boss);
		helper.assertTrue(Asta.isBoss(boss), "a 200 HP mob counts as a boss");
		p.setHealth(p.getMaxHealth() * 0.3f);
		p.hurt(level.damageSources().mobAttack(boss), 8f);
		helper.assertTrue("asta_awaken".equals(Cinematics.scene(p)), "the boss's hit under 25% started the awakening (scene " + Cinematics.scene(p)
				+ ", health " + p.getHealth() + " / " + p.getMaxHealth() + ")");
		Cinematics.stop(p);
		helper.assertTrue(AstaUnlocks.has(p, Unlock.BLACK), "cut short, the Black Form is still his");
		helper.assertTrue(Asta.form(p) == AstaForm.BLACK_PARTIAL, "and he stands in it");
		helper.assertTrue(p.getHealth() >= p.getMaxHealth() * 0.5f - 0.01f, "at half health");
		helper.assertFalse(AstaUnlocks.awakeningDue(p), "it happens once");
		boss.discard();
		Asta.setForm(p, AstaForm.BASE);
		Asta.revoke(p);
		p.discard();
		helper.succeed();
	}

	/** v0.18.8: the Black Form clock runs one tick per tick in the Black Form (none in Base); after 20 min, 300 anti-magic hits evolve it. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void evolvedAfterBlackTimeThenAntiMagic(GameTestHelper helper) {
		ServerPlayer p = asta(helper, 2, 2);
		AstaUnlocks.grant(p, Unlock.BLACK, false);
		AstaUnlocks.antiMagic(p);
		helper.assertTrue(Asta.state(p).antiMagic == 0, "anti-magic hits don't count before the 20 minutes");
		AstaState s = Asta.state(p);
		AstaUnlocks.tickClocks(p, s, AstaForm.BASE);
		helper.assertTrue(s.blackTicks == 0, "no Black Form time in Base");
		AstaUnlocks.tickClocks(p, s, AstaForm.BLACK_PARTIAL);
		helper.assertTrue(s.blackTicks == 1, "one tick a tick in the Black Form");
		s.blackTicks = AstaConfig.EVOLVED_BLACK_TICKS - 1;
		AstaUnlocks.tickClocks(p, s, AstaForm.BLACK_PARTIAL);
		AstaUnlocks.tickClocks(p, s, AstaForm.BLACK_PARTIAL);
		helper.assertTrue(s.blackTicks == AstaConfig.EVOLVED_BLACK_TICKS, "the clock stops at 20 minutes");
		AstaUnlocks.antiMagic(p);
		AstaUnlocks.antiMagic(p); // the same tick: only one counts
		helper.assertTrue(Asta.state(p).antiMagic == 1, "now they count, one every few ticks");
		AstaState n = Asta.state(p).copy();
		n.antiMagic = AstaConfig.EVOLVED_ANTI_MAGIC - 1;
		p.setAttached(com.projecthero.mod.asta.data.AstaAttachments.STATE, n);
		helper.runAfterDelay(AstaConfig.ANTI_MAGIC_GAP + 1, () -> {
			AstaUnlocks.antiMagic(p);
			helper.assertTrue(AstaUnlocks.has(p, Unlock.EVOLVED), "the 300th hit evolves the Black Form");
			helper.assertTrue(Asta.orbing(p) && Asta.state(p).orbForm == AstaForm.BLACK_FULL.ordinal(), "it sends him into the orb");
			Asta.finishOrb(p);
			helper.assertTrue(Asta.form(p) == AstaForm.BLACK_FULL, "which bursts into the second wing and flight");
			Asta.setForm(p, AstaForm.BASE);
			Asta.revoke(p);
			p.discard();
			helper.succeed();
		});
	}

	/** v0.18.8: an old save keeps everything: each v0.18.7 training milestone becomes its unlock, and the swords he could draw stay. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void oldSavesKeepTheirUnlocks(GameTestHelper helper) {
		AstaState fresh = old(0, false);
		helper.assertTrue(fresh.dweller && fresh.destroyer, "every old Asta keeps Dweller and Destroyer");
		helper.assertFalse(fresh.black || fresh.katana || fresh.evolved || fresh.devilUnion, "no training: no forms");
		AstaState partial = old(AstaConfig.OLD_PARTIAL, false);
		helper.assertTrue(partial.black && !partial.katana && !partial.evolved, "150: the Black Form");
		AstaState katana = old(AstaConfig.OLD_KATANA, false);
		helper.assertTrue(katana.black && katana.katana && !katana.evolved, "300: and the katana");
		AstaState full = old(AstaConfig.OLD_FULL, false);
		helper.assertTrue(full.evolved && !AstaUnlocks.heartOpen(full), "450: the evolved form, the Inner Devil still shut");
		AstaState devil = old(AstaConfig.OLD_DEVIL, false);
		helper.assertTrue(AstaUnlocks.heartOpen(devil), "700: the Inner Devil fight stays open");
		AstaState union = old(0, true);
		helper.assertTrue(union.devilUnion && union.black && union.evolved, "Devil Union won: everything before it too");
		helper.assertTrue(union.copy().devilUnion && union.copy().dweller, "and it survives a save");
		AstaState nu = new AstaState();
		nu.hasPower = true;
		helper.assertFalse(AstaState.fromTag(nu.toTag()).dweller, "a new save is never migrated");
		net.minecraft.nbt.CompoundTag none = new net.minecraft.nbt.CompoundTag();
		none.putInt("mastery", 999);
		helper.assertFalse(AstaState.fromTag(none).black, "someone who isn't Asta gets nothing");
		helper.succeed();
	}

	private static AstaState old(int mastery, boolean devil) {
		net.minecraft.nbt.CompoundTag t = new net.minecraft.nbt.CompoundTag();
		t.putBoolean("has_power", true);
		t.putInt("mastery", mastery);
		t.putBoolean("katana", mastery >= 300);
		t.putBoolean("devil_union", devil);
		t.putInt("form", 0);
		return AstaState.fromTag(t);
	}

	/** v0.18.8: Devil Union drains 4 stamina a second (0.2 a tick) where Base regains 9 (0.45); empty, it ends with a 90 s cooldown. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void devilUnionLastsAsLongAsHisStamina(GameTestHelper helper) {
		ServerPlayer p = asta(helper, 2, 2);
		AstaUnlocks.grant(p, Unlock.UNION, false);
		Asta.setStamina(p, 50f);
		Asta.tick(p);
		float base = Asta.stamina(p);
		helper.assertTrue(Math.abs(base - 50f - AstaConfig.STAMINA_REGEN / 20f) < 1.0e-3f, "Base regains 0.45 a tick (" + base + ")");
		helper.assertTrue(enter(p, AstaForm.DEVIL_UNION) && Asta.inUnion(p), "Devil Union entered");
		float before = Asta.stamina(p);
		Asta.tick(p);
		float step = before - Asta.stamina(p);
		helper.assertTrue(Math.abs(step - AstaConfig.UNION_DRAIN / 20f) < 1.0e-3f, "Union burns 0.2 a tick (burned " + step + ")");
		helper.assertTrue(Math.abs(AstaConfig.STAMINA_MAX / AstaConfig.UNION_DRAIN - 25f) < 1.0e-3f, "about 25 s from a full bar");
		Asta.setStamina(p, 0.1f);
		Asta.tick(p);
		helper.assertTrue(Asta.form(p) == AstaForm.BASE, "empty: back to Base");
		long wait = Asta.state(p).unionReadyAt - p.level().getGameTime();
		helper.assertTrue(wait == AstaConfig.UNION_COOLDOWN && AstaConfig.UNION_COOLDOWN == 90 * 20, "a 90 s cooldown (" + wait + ")");
		Asta.setStamina(p, 100f);
		helper.assertFalse(Asta.pickForm(p, AstaForm.DEVIL_UNION), "refused while it cools down");
		Asta.revoke(p);
		p.discard();
		helper.succeed();
	}

	/** v0.18.8 (user): the parry has a 5 s cooldown with every sword; the dodge keeps its own short one. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void parryHasAFiveSecondCooldown(GameTestHelper helper) {
		ServerPlayer p = asta(helper, 2, 2);
		AstaUnlocks.grant(p, Unlock.KATANA, false);
		for (AstaSword w : new AstaSword[] { AstaSword.SLAYER, AstaSword.KATANA }) {
			Asta.setSword(p, w);
			Asta.clearCooldowns(p);
			Asta.setStamina(p, 100f);
			AstaMoves.use(p, "parry");
			helper.assertTrue(Asta.cooldownRemaining(p, "parry") == 100, "with " + w + " the parry waits 100 ticks (" + Asta.cooldownRemaining(p, "parry") + ")");
			helper.assertTrue(Asta.cooldownRemaining(p, "dodge") == 0, "the dodge doesn't share it");
			AstaMoves.use(p, "dodge");
			int dodge = Asta.cooldownRemaining(p, "dodge");
			helper.assertTrue(dodge > 0 && dodge <= AstaConfig.CD_DODGE * 1.2f, "the dodge keeps its own short cooldown (" + dodge + ")");
		}
		Asta.revoke(p);
		p.discard();
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void devilUnionWaitsForTheInnerDevil(GameTestHelper helper) {
		ServerPlayer p = asta(helper, 2, 2);
		AstaUnlocks.grant(p, Unlock.EVOLVED, false);
		AstaState s = Asta.state(p);
		s.evolvedTicks = AstaConfig.UNION_EVOLVED_TICKS - 1;
		helper.assertFalse(Asta.pickForm(p, AstaForm.DEVIL_UNION), "a tick short of 30 minutes evolved: nothing happens");
		helper.assertTrue(Asta.form(p) != AstaForm.DEVIL_UNION && !Asta.unlocked(p, AstaForm.DEVIL_UNION), "Devil Union stays locked");
		AstaUnlocks.tickClocks(p, s, AstaForm.BLACK_PARTIAL);
		helper.assertTrue(s.evolvedTicks == AstaConfig.UNION_EVOLVED_TICKS - 1, "only time in the evolved form counts");
		AstaUnlocks.tickClocks(p, s, AstaForm.BLACK_FULL);
		helper.assertTrue(Asta.heartOpen(p), "30 minutes evolved: the Inner Devil fight opens");
		helper.assertFalse(Asta.unlocked(p, AstaForm.DEVIL_UNION), "time alone never unlocks it");
		GrimoireDevil inner = devil(helper, p, true);
		helper.assertTrue(inner.getMaxHealth() == GrimoireDevil.INNER_HP, "the Devil within is far tougher");
		inner.hurt(helper.getLevel().damageSources().genericKill(), Float.MAX_VALUE);
		helper.assertTrue(Asta.unlocked(p, AstaForm.DEVIL_UNION), "beating the Devil within unlocks it");
		helper.assertTrue(enter(p, AstaForm.DEVIL_UNION) && Asta.inUnion(p), "and the wheel enters it");
		Asta.revoke(p);
		p.discard();
		helper.succeed();
	}

	/**
	 * v0.18.10 (user): every change into a Black form or Devil Union is 2 s inside a black orb first -- the form waits, no move works and
	 * no harm lands -- then it bursts and the form is his. Back to Base is instant. Timed by moving the orb's start, not by waiting.
	 */
	@GameTest(template = EMPTY_STRUCTURE)
	public void transformingGoesThroughTheOrb(GameTestHelper helper) {
		ServerPlayer p = asta(helper, 2, 2);
		AstaUnlocks.grant(p, Unlock.EVOLVED, false);
		Asta.setStamina(p, 100f);
		helper.assertTrue(AstaConfig.ORB_TICKS == 40, "the orb lasts 2 s");
		helper.assertTrue(Asta.pickForm(p, AstaForm.BLACK_PARTIAL), "the wheel takes the pick");
		helper.assertTrue(Asta.orbing(p) && Asta.form(p) == AstaForm.BASE, "inside the orb, still in Base");
		helper.assertFalse(Asta.pickForm(p, AstaForm.BLACK_FULL), "no second pick while the orb is closed");
		Asta.clearCooldowns(p);
		AstaMoves.use(p, "parry");
		helper.assertTrue(Asta.cooldownRemaining(p, "parry") == 0, "no move inside the orb");
		float hp = p.getHealth();
		p.hurt(helper.getLevel().damageSources().generic(), 6f);
		helper.assertTrue(p.getHealth() == hp, "no harm inside the orb");
		long now = p.level().getGameTime();
		AstaState s = Asta.state(p);
		s.orbAt = now - (AstaConfig.ORB_TICKS - 1);
		Asta.tick(p);
		helper.assertTrue(Asta.orbing(p) && Asta.form(p) == AstaForm.BASE, "a tick short of 2 s: still closed");
		Asta.state(p).orbAt = now - AstaConfig.ORB_TICKS;
		Asta.tick(p);
		helper.assertTrue(!Asta.orbing(p) && Asta.form(p) == AstaForm.BLACK_PARTIAL, "2 s: it bursts into the Black Form");
		helper.assertTrue(enter(p, AstaForm.BLACK_FULL), "the evolved form goes through it too");
		helper.assertTrue(Asta.pickForm(p, AstaForm.BASE) && !Asta.orbing(p) && Asta.form(p) == AstaForm.BASE, "back to Base at once");
		Asta.revoke(p);
		p.discard();
		helper.succeed();
	}

	/**
	 * v0.18.8 (user: Base like a Super Soldier, Devil Union the A tier): every row sits inside its form's band, for every sword, never past
	 * 60, and every move climbs form to form.
	 */
	@GameTest(template = EMPTY_STRUCTURE)
	public void everyMoveIsInsideItsBand(GameTestHelper helper) {
		for (AstaDamageTable.Row r : AstaDamageTable.Row.values()) {
			boolean any = false;
			float last = 0f;
			for (AstaForm f : AstaForm.values()) {
				if (!r.has(f)) {
					continue;
				}
				any = true;
				float t = r.total(f);
				float lo = r.band.lo(f), max = r.band.max(f);
				helper.assertTrue(t >= lo && t <= max, r + " in " + f + " is " + t + ", outside " + r.band + " " + lo + "-" + max);
				helper.assertTrue(max <= 60f, "nothing past 60");
				helper.assertTrue(t > last, r + " gets stronger form to form (" + f + " " + t + " after " + last + ")");
				last = t;
				for (AstaSword w : AstaSword.values()) {
					float cap = new AstaDamageTable.Cast(r, f, w, 0f).cap;
					helper.assertTrue(cap <= max && cap >= lo * 0.9f - 1.0e-4f, r + " with " + w + " in " + f + " is " + cap);
				}
				helper.assertTrue(new AstaDamageTable.Cast(r, f, AstaSword.DWELLER, 999f).cap <= max, "stored magic never lifts a move out of its band");
			}
			helper.assertTrue(any, r + " belongs to some form");
		}
		// the user's numbers: Base like a Super Soldier, Devil Union today's A-tier column
		helper.assertTrue(AstaDamageTable.Row.COMBO_1.total(AstaForm.BASE) == 6f && AstaDamageTable.Row.COMBO_3.total(AstaForm.BASE) == 10f
				&& AstaDamageTable.Row.THRUST.total(AstaForm.BASE) == 10f && AstaDamageTable.Row.RETURN.total(AstaForm.BASE) == 14f, "Base row");
		helper.assertTrue(AstaDamageTable.Row.COMBO_3.total(AstaForm.BLACK_PARTIAL) == 14f && AstaDamageTable.Row.METEOR_STORM.total(AstaForm.BLACK_PARTIAL) == 35f, "Black row");
		helper.assertTrue(AstaDamageTable.Row.COMBO_3.total(AstaForm.BLACK_FULL) == 18f && AstaDamageTable.Row.METEOR_STORM.total(AstaForm.BLACK_FULL) == 45f, "evolved row");
		helper.assertTrue(AstaDamageTable.Row.COMBO_3.total(AstaForm.DEVIL_UNION) == 24f && AstaDamageTable.Row.ANNIHILATION.total(AstaForm.DEVIL_UNION) == 60f, "Union row");
		AstaForm u = AstaForm.DEVIL_UNION;
		helper.assertTrue(AstaDamageTable.Band.REGULAR.lo(u) == 15f && AstaDamageTable.Band.REGULAR.max(u) == 24f && AstaDamageTable.Band.AOE.lo(u) == 11f
				&& AstaDamageTable.Band.AOE.max(u) == 18f && AstaDamageTable.Band.STRONG.lo(u) == 22f && AstaDamageTable.Band.STRONG.max(u) == 28f
				&& AstaDamageTable.Band.ULTIMATE.max(u) == 60f, "Devil Union keeps the user's A-tier bands");
		helper.succeed();
	}

	private static final String[] PLAYED = { "combo", "combo", "combo", "thrust", "slash", "toss", "dodge", "smash", "cleave", "rush", "blink" };

	/**
	 * Every move, in every form, actually used on a tough dummy: no cast ever deals one target more than its row's number, and the number
	 * is inside the band. The mock player isn't ticked, so the test ticks the power itself.
	 */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 5000)
	public void everyMoveLandsInsideItsBand(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		ServerPlayer p = asta(helper, 2.5, 4.5);
		p.setGameMode(GameType.CREATIVE); // no stamina cost
		for (Unlock u : Unlock.values()) {
			AstaUnlocks.grant(p, u, false);
		}
		net.minecraft.world.entity.monster.Husk dummy = net.minecraft.world.entity.EntityType.HUSK.create(level);
		dummy.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(1000.0);
		dummy.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR).setBaseValue(0.0);
		dummy.setNoAi(true);
		dummy.setHealth(1000f);
		Vec3 dAt = helper.absoluteVec(new Vec3(5.5, 2.0, 4.5));
		dummy.moveTo(dAt.x, dAt.y, dAt.z, 90f, 0f);
		level.addFreshEntity(dummy);
		java.util.Map<AstaDamageTable.Cast, Float> dealt = new java.util.IdentityHashMap<>();
		Asta.hitListener = (cast, amount) -> dealt.merge(cast, amount, Float::sum);
		AstaForm[] forms = AstaForm.values();
		int slot = 100;
		int[] tick = { 0 };
		helper.onEachTick(() -> {
			int t = tick[0]++;
			if (t % slot == 0) {
				int i = t / slot;
				int fi = i / PLAYED.length, mi = i % PLAYED.length;
				if (fi < forms.length) {
					if (mi == 0) {
						Asta.setForm(p, forms[fi]);
					}
					Asta.clearCooldowns(p);
					Vec3 me = helper.absoluteVec(new Vec3(2.5, 2.0, 4.5));
					p.teleportTo(level, me.x, me.y, me.z, -90f, 0f);
					dummy.teleportTo(dAt.x, dAt.y, dAt.z);
					dummy.setHealth(1000f);
					AstaMoves.use(p, PLAYED[mi]);
				}
			}
			Asta.tick(p);
		});
		helper.runAtTickTime(slot * PLAYED.length * forms.length + 20, () -> {
			Asta.hitListener = null;
			helper.assertTrue(dealt.size() >= forms.length * 6, "most of the moves landed on the dummy (" + dealt.size() + " casts)");
			for (var e : dealt.entrySet()) {
				AstaDamageTable.Cast c = e.getKey();
				helper.assertTrue(e.getValue() <= c.cap + 0.01f, c.row + " in " + c.form + " dealt " + e.getValue() + " (cap " + c.cap + ")");
				helper.assertTrue(c.cap <= c.row.band.max(c.form) && c.cap <= 60f, c.row + " cap " + c.cap + " is past its band");
			}
			dummy.discard();
			Asta.setForm(p, AstaForm.BASE);
			Asta.revoke(p);
			p.discard();
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void guidebookHasTheAstaChapter(GameTestHelper helper) {
		var ch = HeroPackGuide.astaChapter();
		helper.assertTrue(ch != null && HeroPackGuide.titleKey(HeroPackGuide.astaChapterIndex()).equals("projecthero.guide.asta"), "the chapter is where its index says");
		helper.assertTrue(ch.lines().size() > 40, "it covers the tower, the swords, the forms and the moves");
		helper.succeed();
	}
}

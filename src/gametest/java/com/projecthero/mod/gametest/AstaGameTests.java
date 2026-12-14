package com.projecthero.mod.gametest;

import com.projecthero.mod.asta.Asta;
import com.projecthero.mod.asta.AstaConfig;
import com.projecthero.mod.asta.AstaDamage;
import com.projecthero.mod.asta.AstaForm;
import com.projecthero.mod.asta.AstaGrimoire;
import com.projecthero.mod.asta.AstaItems;
import com.projecthero.mod.asta.AstaSword;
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
 * the A-tier 60% cut (70% in Devil Union, and the Black forms' extra magic cut, and bypass damage never cut); anti-magic going through the Archivist's
 * Page Shield; the katana and the forms locked until their training milestones; Devil Union locked until the Inner Devil falls; the
 * Guidebook chapter. Mock players aren't ticked, so the tests call the power's pieces directly; mocks are discarded at the end.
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

	@GameTest(template = EMPTY_STRUCTURE)
	public void takesSixtyPercentLessAndSeventyInUnion(GameTestHelper helper) {
		ServerPlayer p = asta(helper, 2, 2);
		var src = helper.getLevel().damageSources();
		helper.assertTrue(Math.abs(AstaDamage.factor(p, src.generic()) - 0.4f) < 1.0e-4f, "A tier: 60% less");
		helper.assertTrue(Math.abs(AstaDamage.factor(p, src.magic()) - 0.4f) < 1.0e-4f, "magic: the same in Base");
		Asta.setForm(p, AstaForm.BLACK_PARTIAL);
		helper.assertTrue(Math.abs(AstaDamage.factor(p, src.magic()) - 0.2f) < 1.0e-4f, "a Black form halves magic again (one factor)");
		helper.assertTrue(Math.abs(AstaDamage.factor(p, src.generic()) - 0.4f) < 1.0e-4f, "but not other damage");
		Asta.setForm(p, AstaForm.BLACK_FULL);
		helper.assertTrue(Math.abs(AstaDamage.factor(p, src.magic()) - 0.15f) < 1.0e-4f, "the evolved two-wing form: stronger anti-magic");
		helper.assertTrue(Math.abs(com.projecthero.mod.combat.HeroToughness.takenFactor(p) - 0.4f) < 1.0e-4f, "the shared tier cut says 0.4");
		Asta.unlockDevilUnion(p);
		Asta.setForm(p, AstaForm.DEVIL_UNION);
		helper.assertTrue(Math.abs(AstaDamage.factor(p, src.generic()) - 0.3f) < 1.0e-4f, "Devil Union: 70% less");
		helper.assertTrue(Math.abs(com.projecthero.mod.combat.HeroToughness.takenFactor(p) - 0.3f) < 1.0e-4f, "the shared tier cut says 0.3");
		helper.assertTrue(AstaDamage.factor(p, src.genericKill()) == 1f, "/kill is never cut");
		helper.assertTrue(AstaDamage.factor(p, src.fellOutOfWorld()) == 1f, "the void is never cut");
		Asta.setForm(p, AstaForm.BASE);
		p.setHealth(p.getMaxHealth());
		float before = p.getHealth();
		p.hurt(src.generic(), 10f);
		float lost = before - p.getHealth();
		helper.assertTrue(Math.abs(lost - 4f) < 0.05f, "a 10 hit takes 4 (took " + lost + ")");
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
		Asta.hit(p, a, 20f);
		helper.assertFalse(a.shielded(), "anti-magic tore the shield down");
		helper.assertTrue(a.getHealth() < a.getMaxHealth(), "and the hit landed");
		helper.assertFalse(AntiMagic.striking(), "the strike flag is cleared after the hit");
		a.discard();
		Asta.revoke(p);
		p.discard();
		other.discard();
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void katanaAndBlackFormsWaitForTraining(GameTestHelper helper) {
		ServerPlayer p = asta(helper, 2, 2);
		helper.assertFalse(Asta.katanaUnlocked(p), "no katana at first");
		for (int i = 0; i < 6; i++) {
			helper.assertTrue(Asta.switchSword(p) != AstaSword.KATANA, "V never draws a locked katana");
		}
		helper.assertFalse(Asta.unlocked(p, AstaForm.BLACK_PARTIAL), "the Black Form waits for training");
		Asta.setMastery(p, AstaConfig.PARTIAL_MASTERY);
		helper.assertTrue(Asta.unlocked(p, AstaForm.BLACK_PARTIAL) && !Asta.unlocked(p, AstaForm.BLACK_FULL), "partial first");
		Asta.setMastery(p, AstaConfig.KATANA_MASTERY);
		helper.assertTrue(Asta.katanaUnlocked(p), "the katana at its milestone");
		boolean drew = false;
		for (int i = 0; i < 6 && !drew; i++) {
			drew = Asta.switchSword(p) == AstaSword.KATANA;
		}
		helper.assertTrue(drew, "and V draws it now");
		Asta.setMastery(p, AstaConfig.FULL_MASTERY);
		helper.assertTrue(Asta.unlocked(p, AstaForm.BLACK_FULL), "the Black Form evolves later");
		Asta.setForm(p, AstaForm.BASE);
		Asta.nextForm(p);
		helper.assertTrue(Asta.form(p) == AstaForm.BLACK_FULL, "once evolved, tapping H goes to the two-wing Black Form");
		Asta.setForm(p, AstaForm.BASE);
		Asta.revoke(p);
		p.discard();
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void devilUnionWaitsForTheInnerDevil(GameTestHelper helper) {
		ServerPlayer p = asta(helper, 2, 2);
		Asta.setMastery(p, AstaConfig.DEVIL_MASTERY - 1);
		helper.assertFalse(Asta.pickForm(p, AstaForm.DEVIL_UNION), "not enough training: nothing happens");
		helper.assertTrue(Asta.form(p) != AstaForm.DEVIL_UNION && !Asta.unlocked(p, AstaForm.DEVIL_UNION), "Devil Union stays locked");
		Asta.setMastery(p, AstaConfig.MASTERY_MAX);
		helper.assertFalse(Asta.unlocked(p, AstaForm.DEVIL_UNION), "training alone never unlocks it");
		GrimoireDevil inner = devil(helper, p, true);
		helper.assertTrue(inner.getMaxHealth() == GrimoireDevil.INNER_HP, "the Devil within is far tougher");
		inner.hurt(helper.getLevel().damageSources().genericKill(), Float.MAX_VALUE);
		helper.assertTrue(Asta.unlocked(p, AstaForm.DEVIL_UNION), "beating the Devil within unlocks it");
		helper.assertTrue(Asta.pickForm(p, AstaForm.DEVIL_UNION) && Asta.inUnion(p), "and the wheel enters it");
		Asta.revoke(p);
		p.discard();
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void guidebookHasTheAstaChapter(GameTestHelper helper) {
		var ch = HeroPackGuide.astaChapter();
		helper.assertTrue(ch != null && HeroPackGuide.titleKey(HeroPackGuide.astaChapterIndex()).equals("projecthero.guide.asta"), "the chapter is where its index says");
		helper.assertTrue(ch.lines().size() > 40, "it covers the tower, the swords, the forms and the moves");
		helper.succeed();
	}
}

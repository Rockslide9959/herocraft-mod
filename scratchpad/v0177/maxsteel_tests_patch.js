// v0.17.7 Max Steel revamp: patches MaxSteelGameTests (wheel instead of mode keys) and appends the revamp tests.
const fs = require('fs');
const p = 'src/gametest/java/com/projecthero/mod/gametest/MaxSteelGameTests.java';
let s = fs.readFileSync(p, 'utf8');
const nl = s.includes('\r\n') ? '\r\n' : '\n';
s = s.replace(/\r\n/g, '\n');
const must = (from, to) => {
	if (!s.includes(from)) throw new Error('not found: ' + from.slice(0, 60));
	s = s.replace(from, to);
};
must(`		MaxSteelAbilityManager.handle(player, AbilitySlot.SLOT_4, true); // Z = Turbo Flight
		MaxSteelAbilityManager.handle(player, AbilitySlot.SLOT_4, false);
		MaxSteelState s = MaxSteel.state(player);
		helper.assertTrue(s.transformDir == MaxSteelState.DIR_SUITING_UP, "Z while unsuited starts the suit forming");`,
`		MaxSteelModes.select(player, MaxSteelMode.FLIGHT); // v0.17.7 revamp: the Turbo Mode wheel (was Z)
		MaxSteelState s = MaxSteel.state(player);
		helper.assertTrue(s.transformDir == MaxSteelState.DIR_SUITING_UP, "picking Flight on the wheel while unsuited starts the suit forming");`);
must('		MaxSteelAbilityManager.handle(player, AbilitySlot.SLOT_2, true); // G = Turbo Strength\n',
	'		MaxSteelModes.select(player, MaxSteelMode.STRENGTH); // v0.17.7 revamp: the Turbo Mode wheel (was G)\n');

const K = 'com.projecthero.mod.maxsteel.MaxSteelKit';
const tests = `
	// ---------------- v0.17.7 revamp: the Turbo Mode wheel and the per-mode kits ----------------

	@GameTest(template = EMPTY_STRUCTURE)
	public void wheelSwitchesBetweenAllEightModes(GameTestHelper helper) {
		ServerPlayer player = suited(helper);
		for (MaxSteelMode mode : MaxSteelMode.WHEEL) {
			if (mode == MaxSteelMode.BASE) {
				continue;
			}
			setEnergy(player, 200f);
			helper.assertTrue(MaxSteelModes.select(player, mode), "the wheel enters " + mode);
			helper.assertTrue(MaxSteel.mode(player) == mode, "now in " + mode);
			helper.assertTrue(MaxSteelEnergy.get(player) < 200f, mode + " costs energy to enter");
			helper.assertFalse(MaxSteelModes.select(player, mode), "picking the mode you are in does nothing");
			helper.assertTrue(MaxSteel.mode(player) == mode, "and does not drop you out of it");
		}
		helper.assertTrue(MaxSteelModes.select(player, MaxSteelMode.BASE), "Base on the wheel");
		helper.assertTrue(MaxSteel.mode(player) == MaxSteelMode.BASE, "back in Base");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void everyNewModeDrainsAndOverloadsToBase(GameTestHelper helper) {
		ServerPlayer player = suited(helper);
		for (MaxSteelMode mode : new MaxSteelMode[] { MaxSteelMode.CANNON, MaxSteelMode.SPIKE, MaxSteelMode.SCUBA }) {
			setEnergy(player, 100f);
			MaxSteelModes.select(player, mode);
			float before = MaxSteel.state(player).turboEnergy;
			com.projecthero.mod.maxsteel.MaxSteelModeRuntime.tick(player);
			helper.assertTrue(MaxSteel.state(player).turboEnergy < before, mode + " drains per tick");
			setEnergy(player, 0f);
			com.projecthero.mod.maxsteel.MaxSteelModeRuntime.tick(player);
			helper.assertTrue(MaxSteel.mode(player) == MaxSteelMode.BASE, mode + " at 0 energy overloads to Base");
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void vTapIsTheUtilityButNotWhenTheWheelOpened(GameTestHelper helper) {
		ServerPlayer player = suited(helper);
		MaxSteelAbilityManager.handle(player, AbilitySlot.SLOT_5, true);
		MaxSteelAbilityManager.modeWheelOpened(player);
		MaxSteelAbilityManager.handle(player, AbilitySlot.SLOT_5, false);
		helper.assertTrue(MaxSteel.cooldownRemaining(player, ${K}.SCAN) == 0, "a V hold that opened the wheel does not fire Steel Scan");
		MaxSteelAbilityManager.handle(player, AbilitySlot.SLOT_5, true);
		MaxSteelAbilityManager.handle(player, AbilitySlot.SLOT_5, false);
		helper.assertTrue(MaxSteel.cooldownRemaining(player, ${K}.SCAN) > 0, "a V tap in Base fires Steel Scan");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void keysFollowTheCurrentMode(GameTestHelper helper) {
		ServerPlayer player = suited(helper);
		MaxSteelAbilityManager.handle(player, AbilitySlot.SLOT_4, true); // Z in Base = Turbo Uppercut
		helper.assertTrue(MaxSteel.cooldownRemaining(player, ${K}.UPPERCUT) > 0, "Z in Base is the uppercut");
		helper.assertTrue(MaxSteel.mode(player) == MaxSteelMode.BASE, "and no longer a mode key");
		setEnergy(player, 100f);
		MaxSteelModes.select(player, MaxSteelMode.STRENGTH);
		MaxSteelAbilityManager.handle(player, AbilitySlot.SLOT_2, true); // G in Strength = Heavy Punch
		helper.assertTrue(MaxSteel.cooldownRemaining(player, com.projecthero.mod.maxsteel.MaxSteelStrength.HEAVY_PUNCH) > 0, "G in Strength is the Heavy Punch");
		MaxSteelAbilityManager.handle(player, AbilitySlot.SLOT_4, true); // Z in Strength = Ground Slam
		helper.assertTrue(MaxSteel.cooldownRemaining(player, com.projecthero.mod.maxsteel.MaxSteelStrength.SLAM) > 0, "Z in Strength is the slam");
		helper.assertTrue(MaxSteel.mode(player) == MaxSteelMode.STRENGTH, "still in Strength");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void braceCutsIncomingDamage(GameTestHelper helper) {
		ServerPlayer player = suited(helper);
		MaxSteelModes.select(player, MaxSteelMode.STRENGTH);
		player.setHealth(player.getMaxHealth());
		player.invulnerableTime = 0;
		player.hurt(player.damageSources().magic(), 6f);
		float open = player.getMaxHealth() - player.getHealth();
		${K}.utility(player); // tap V in Strength = Brace
		helper.assertTrue(${K}.bracing(player), "tap V braces");
		player.setHealth(player.getMaxHealth());
		player.invulnerableTime = 0;
		player.hurt(player.damageSources().magic(), 6f);
		float braced = player.getMaxHealth() - player.getHealth();
		helper.assertTrue(open > 0f && braced <= open * (1f - MaxSteelConfig.BRACE_DAMAGE_REDUCTION) + 0.05f,
				"braced damage " + braced + " vs open " + open);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void attackingInStealthUncloaksButKeepsTheMode(GameTestHelper helper) {
		ServerPlayer player = suited(helper);
		MaxSteelModes.select(player, MaxSteelMode.STEALTH);
		helper.assertTrue(com.projecthero.mod.maxsteel.MaxSteelStealth.isStealthed(player), "cloaked in Stealth");
		com.projecthero.mod.maxsteel.MaxSteelStealth.onOffensiveAction(player);
		helper.assertFalse(com.projecthero.mod.maxsteel.MaxSteelStealth.isStealthed(player), "attacking uncloaks");
		helper.assertTrue(MaxSteel.mode(player) == MaxSteelMode.STEALTH, "but you stay in Stealth Mode");
		${K}.utility(player); // Re-cloak while the cooldown runs
		helper.assertFalse(com.projecthero.mod.maxsteel.MaxSteelStealth.isStealthed(player), "Re-cloak waits for the cooldown");
		MaxSteelState c = MaxSteel.state(player).copy();
		c.abilityReadyAt.remove(com.projecthero.mod.maxsteel.MaxSteelStealth.ABILITY);
		MaxSteel.save(player, c);
		${K}.utility(player);
		helper.assertTrue(com.projecthero.mod.maxsteel.MaxSteelStealth.isStealthed(player), "tap V re-cloaks once it is ready");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void cannonballFlightTakesNoDamage(GameTestHelper helper) {
		ServerPlayer player = suited(helper);
		setEnergy(player, 200f);
		MaxSteelModes.select(player, MaxSteelMode.CANNON);
		float afterSwitch = MaxSteelEnergy.get(player);
		MaxSteelAbilityManager.handle(player, AbilitySlot.SLOT_6, true); // C in Cannon = Turbo Cannonball (hold)
		helper.assertTrue(${K}.chargingCannonball(player), "holding C charges the cannonball");
		MaxSteelAbilityManager.handle(player, AbilitySlot.SLOT_6, false);
		helper.assertTrue(${K}.cannonballing(player), "letting go launches it");
		float hp = player.getHealth();
		player.invulnerableTime = 0;
		player.hurt(player.damageSources().magic(), 8f);
		helper.assertTrue(player.getHealth() >= hp, "no damage in Cannonball flight");
		helper.assertTrue(MaxSteelEnergy.get(player) <= afterSwitch - MaxSteelConfig.CANNONBALL_MIN_COST + 0.01f, "the launch costs energy");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void everyModeHasFiveNamedMoves(GameTestHelper helper) {
		for (MaxSteelMode mode : MaxSteelMode.WHEEL) {
			String[] moves = ${K}.moves(mode);
			helper.assertTrue(moves.length == 5, mode + " has G / X / Z / C / V");
			for (String id : moves) {
				helper.assertTrue(net.minecraft.locale.Language.getInstance().has("projecthero.max_steel.ability." + id), "lang name for " + id);
			}
		}
		helper.succeed();
	}
}
`;
s = s.replace(/\}\s*$/, '') + tests;
fs.writeFileSync(p, s.replace(/\n/g, nl));
console.log('patched');

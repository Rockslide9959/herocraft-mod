// Builds scratchpad/MaxSteelSuitUpHarness.v0177.java.txt from the revamp film harness: films the back-first nanotech suit-up
// (back view, front view, first person), a mode swap, and the power-down retracting into the back. Then install with
// maxsteel_harness.js (it reads MaxSteelFilmHarness.v0177.java.txt, so this writes that name after backing up the original).
const fs = require('fs');
const SRC = 'scratchpad/MaxSteelFilmHarness.v0177.java.txt';
const BAK = 'scratchpad/MaxSteelFilmHarness.moves.v0177.java.txt';
if (!fs.existsSync(BAK)) fs.copyFileSync(SRC, BAK);
let s = fs.readFileSync(BAK, 'utf8').replace(/\r\n/g, '\n');
const must = (a, b) => {
	if (!s.includes(a)) throw new Error('not found: ' + a.slice(0, 60));
	s = s.replace(a, () => b);
};
// stage: bond only, no suit
must('		MaxSteel.bond(p);\n		MaxSteelTransform.beginSuitUp(p, false);\n', '		MaxSteel.bond(p);\n');
const a = s.indexOf('	private static void plan() {');
const b = s.indexOf('	private static void tick(Minecraft mc) {');
const plan = `	private static void suitUp(Minecraft mc) {
		server(mc, p -> System.out.println("[HARNESS] suit up: " + MaxSteelTransform.beginSuitUp(p, false)));
	}

	private static void powerDown(Minecraft mc) {
		server(mc, p -> {
			MaxSteelState c = MaxSteel.state(p).copy();
			c.combatUntil = 0L;
			MaxSteel.save(p, c);
			MaxSteelTransform.toggle(p);
			System.out.println("[HARNESS] power down dir=" + MaxSteel.state(p).transformDir);
		});
	}

	private static void plan() {
		Minecraft mc = Minecraft.getInstance();
		int t = 0;
		// ---- 1. suit-up seen from behind (it starts in the middle of the back)
		at(t, () -> cam3(0f, 3.0f, 1.3f, 0.0f, 1.2f, true)); // camera behind him (he faces +z, the camera sits at -z... angle 0 = +z side)
		at(t + 1, () -> cam3(180f, 3.0f, 1.3f, 0.0f, 1.2f, true));
		at(t + 6, () -> suitUp(mc));
		film(t + 4, t + 52, "film_suitup_back");
		t += 60;
		// ---- 2. power down from behind (it draws back into the back)
		at(t, () -> powerDown(mc));
		film(t, t + 40, "film_powerdown_back");
		t += 48;
		// ---- 3. suit-up from the front, walking forward (no pose: he keeps moving)
		at(t, () -> cam3(25f, 3.6f, 1.3f, 0.0f, 1.1f, true));
		at(t + 4, () -> {
			suitUp(mc);
			mc.options.keyUp.setDown(true);
		});
		film(t + 2, t + 50, "film_suitup_front_walking");
		at(t + 46, () -> mc.options.keyUp.setDown(false));
		t += 58;
		// ---- 4. a mode swap (Base -> Strength), front three-quarter
		at(t, () -> server(mc, p -> {
			MaxSteelState c = MaxSteel.state(p).copy();
			c.turboEnergy = 250f;
			MaxSteel.save(p, c);
			System.out.println("[HARNESS] select strength: " + MaxSteelModes.select(p, MaxSteelMode.STRENGTH));
		}));
		film(t, t + 24, "film_swap_strength");
		t += 30;
		// ---- 5. power down, then suit up in first person (the arms cover)
		at(t, () -> powerDown(mc));
		t += 44;
		at(t, () -> {
			fp();
			facePitch = 35f;
		});
		at(t + 4, () -> suitUp(mc));
		film(t + 2, t + 50, "film_suitup_first_person");
		t += 56;
		at(t, () -> shot(mc, "suited_first_person"));
		final int end = t + 4;
		at(end, () -> {
			System.out.println("[HARNESS] done");
			Runtime.getRuntime().halt(0);
		});
	}

`;
s = s.slice(0, a) + plan + s.slice(b);
s = s.replace('// TEMP-HARNESS copy (v0.17.7 Max Steel revamp: the Turbo Mode wheel and each mode\'s moves).',
	'// TEMP-HARNESS copy (v0.17.7 Max Steel: the back-first nanotech suit-up, swap and power-down; built by make_suitup_harness.js).');
fs.writeFileSync('scratchpad/MaxSteelSuitUpHarness.v0177.java.txt', s);
fs.writeFileSync(SRC, s); // maxsteel_harness.js installs this name
console.log('suit-up harness written');

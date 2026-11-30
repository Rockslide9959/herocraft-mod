// v0.17.7 Mk IV round 2: builds scratchpad/IronManMk4Harness.round2.java.txt from the round-1 harness with the round-2 film plan.
//   node scratchpad/v0177/im_mk4r2_make.js <plan file>
const fs = require('fs');
let s = fs.readFileSync('scratchpad/IronManMk4Harness.v0177.java.txt', 'utf8').replace(/\r\n/g, '\n');
const plan = fs.readFileSync(process.argv[2], 'utf8').replace(/\r\n/g, '\n');
const a = s.indexOf('\tprivate static void plan() {');
const b = s.indexOf('\tprivate static void tick(Minecraft mc) {');
if (a < 0 || b < 0) throw new Error('markers');
s = s.slice(0, a) + plan + '\n' + s.slice(b);
s = s.replace(/"e1mk4_eel_lash", "e1mk4_eel_discharge"/, '"e1mk4_underwater_missile", "e1mk4_whirlpool"');
s = s.replace('\t\tp.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);\n\t\tp.resetFallDistance();',
	'\t\tcom.projecthero.mod.ironman.IronManFlight.setFlying(p, false);\n\t\tp.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);\n\t\tp.resetFallDistance();');
s = s.replace('// TEMP-HARNESS copy (v0.17.7 Iron Man Mk IV Hydro films:', '// TEMP-HARNESS copy (v0.17.7 Iron Man Mk IV Hydro ROUND 2 films -- Eel Field, Underwater Missile, Whirlpool, harpoon hold/reel,\n// seabed walk + jumps, underwater flight cruise / sprint / boost; built by im_mk4r2_make.js from the round-1 harness:');
fs.writeFileSync('scratchpad/IronManMk4Harness.round2.java.txt', s);
console.log('ok', s.includes('channel(') && s.includes('"e1mk4_whirlpool"') && s.includes('IronManFlight.setFlying(p, false)'));

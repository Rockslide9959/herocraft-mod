// Wiring: sounds.json, lang, mixins, init lines, the static reset, the gametest entry. Safe to run twice.
const fs = require('fs');
const edit = (f, fn) => { const a = fs.readFileSync(f, 'utf8'); const b = fn(a, a.includes('\r\n') ? '\r\n' : '\n'); if (a !== b) { fs.writeFileSync(f, b); console.log('edited', f); } };
const A = 'src/main/resources/assets/projecthero/';
const n = (k, p) => Array.from({ length: k }, (_, i) => p + (i + 1));
const S = { // event: [subtitle, files, pitch, volume, range]
	heartbeat: ['Heart pounds', n(4, 'mob/warden/heartbeat_'), 1, 1, 32],
	grow: ['Great Ape swells', n(3, 'mob/ravager/stun'), 0.6, 0.9, 48],
	roar: ['Great Ape roars', n(4, 'mob/ravager/roar'), 0.62, 1, 96],
	roar_low: ['Great Ape roars', n(4, 'mob/enderdragon/growl'), 0.7, 0.8, 96],
	growl: ['Great Ape growls', n(5, 'mob/ravager/idle'), 0.6, 1, 48],
	hurt: ['Great Ape hurts', n(4, 'mob/ravager/hurt'), 0.62, 1, 48],
	step: ['Heavy footsteps', n(4, 'mob/warden/step_'), 0.75, 1, 40],
	stomp: ['Great Ape stomps', n(4, 'item/mace/smash_ground'), 0.65, 1, 48],
	pound: ['Ground shatters', ['item/mace/smash_ground_heavy'], 0.6, 1, 80],
	chest: ['Great Ape beats its chest', n(2, 'mob/warden/attack_impact_'), 0.6, 1, 64],
	blast_charge: ['Energy gathers', n(4, 'mob/warden/sonic_charge'), 0.8, 1, 48],
	blast_fire: ['Mouth Blast', n(4, 'mob/warden/sonic_boom'), 0.65, 1, 96],
	blast_boom: ['Mouth Blast explodes', n(4, 'random/explode'), 0.8, 0.9, 64],
	shrink: ['Great Ape shrinks back', n(3, 'mob/ravager/death'), 0.75, 0.8, 48],
};
const L = {
	'message.projecthero.saiyan.ape.no_room': 'Not enough room to become a Great Ape here',
	'message.projecthero.saiyan.ape.tail_cut': 'Your tail was cut off!',
};
for (const k in S) L[`subtitles.projecthero.saiyan_ape_${k}`] = S[k][0];
const append = (text, nl, obj) => { // before the last brace: nothing else in the file moves
	const have = JSON.parse(text), add = Object.keys(obj).filter(k => !(k in have));
	if (!add.length) return text;
	const body = add.map(k => `  ${JSON.stringify(k)}: ${JSON.stringify(obj[k], null, 2).replace(/\n/g, nl + '  ')}`).join(',' + nl);
	const out = text.replace(/\s*\}\s*$/, () => ',' + nl + body + nl + '}' + nl);
	JSON.parse(out);
	return out;
};
edit(A + 'lang/en_us.json', (t, nl) => append(t, nl, L));
edit(A + 'sounds.json', (t, nl) => append(t, nl, Object.fromEntries(Object.entries(S).map(([k, [, files, pitch, volume, range]]) => [`saiyan_ape_${k}`,
	{ subtitle: `subtitles.projecthero.saiyan_ape_${k}`, sounds: files.map(f => ({ name: 'minecraft:' + f, pitch, volume, attenuation_distance: range })) }]))));
const after = (f, marker, line) => edit(f, (t, nl) => {
	if (t.includes(line.trim())) return t;
	const i = t.indexOf(marker);
	if (i < 0) throw new Error(f + ': ' + marker);
	const e = t.indexOf('\n', i) + 1;
	return t.slice(0, e) + line + nl + t.slice(e);
});
const M = 'src/main/java/com/projecthero/mod/';
after(M + 'ProjectHeroMod.java', 'saiyan.kit.SaiyanKit.initialize()', '\t\tcom.projecthero.mod.saiyan.ape.SaiyanApe.initialize(); // v0.18.2: the Great Ape');
after(M + 'diagnostics/ServerStateReset.java', 'saiyan.SaiyanMod.clearSessionState()', '\t\tcom.projecthero.mod.saiyan.ape.SaiyanApe.clearSessionState(); // v0.18.2: Great Ape runs (players)');
after('src/client/java/com/projecthero/mod/client/ProjectHeroModClient.java', 'saiyan.kit.SaiyanKitClient.initialize()', "\t\tcom.projecthero.mod.client.saiyan.ape.ApeClient.initialize(); // v0.18.2: the Great Ape's Mouth Blast");
for (const m of ['PlayerRendererApeMixin', 'ItemInHandRendererApeMixin', 'AbstractClientPlayerApeFovMixin']) after('src/client/resources/projecthero.client.mixins.json', '"PlayerRendererHulkMixin"', `\t\t"${m}",`);
after('src/gametest/resources/fabric.mod.json', 'gametest.SaiyanGameTests"', '      "com.projecthero.mod.gametest.SaiyanApeGameTests",');

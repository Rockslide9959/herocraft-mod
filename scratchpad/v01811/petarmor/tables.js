// v0.18.11 the Iron Man armour of every pet but the dog: one table of plates per body. make_pet_armor.js turns them into textures and the
// client's PetArmorPlates.java; preview.js draws them on the vanilla models without a client.
//
// All boxes are written the way the animal stands, in model pixels from the bone's own pivot: x (its right is -x), y DOWN, z BACK. `turned`
// bones (the bodies vanilla lays down by 90 degrees) are converted by the generator. A part has the same plates in the same order in every table, the dog's
// (PLATES below), extra ones after them: the climb off a pet and the parts' clock go by that.
'use strict';
const PLATES = {
	HELMET: ['helm', 'crest', 'jaw', 'cheek0', 'ear0', 'cheek1', 'ear1'], FACE: ['face', 'snout'], COLLAR: ['collar'], CHEST: ['chest', 'reactor'],
	BACK_1: ['saddle', 'spine0', 'strap0', 'mane_belly'], SHOULDER_R: ['shoulder', 'shoulder_low'], SHOULDER_L: ['shoulder', 'shoulder_low'],
	BACK_2: ['back2', 'spine2', 'strap2', 'belly1'], BACK_3: ['belly2', 'rump_low', 'back3', 'spine3', 'rump'],
	FLANK_R: ['flank1', 'flank2', 'rib0', 'rib_low'], FLANK_L: ['flank1', 'flank2', 'rib0', 'rib_low'],
	GUARD: ['thigh', 'knee', 'kneecap'], BOOT: ['shin', 'boot'], TAIL: ['tail1', 'tail2', 'tail3'], EMITTER: ['mount', 'pod', 'lens'],
};
const MATERIAL = { helm: 'main', crest: 'trim', jaw: 'main', cheek0: 'trim', cheek1: 'trim', ear0: 'main', ear1: 'main', face: 'face', snout: 'snout', collar: 'collar', chest: 'chest',
	reactor: 'reactor', saddle: 'saddle', spine0: 'trim', strap0: 'dark', mane_belly: 'ribs', shoulder: 'shoulder', shoulder_low: 'dark', back2: 'main', spine2: 'trim', strap2: 'trim',
	belly1: 'ribs', belly2: 'ribs', rump_low: 'dark', back3: 'main', spine3: 'trim', rump: 'main', flank1: 'flank', flank2: 'flank2', rib0: 'ribs', rib_low: 'ribs', thigh: 'thigh', knee: 'dark',
	kneecap: 'trim', shin: 'shin', boot: 'boot', tail1: 'main', tail2: 'trim', tail3: 'main', mount: 'dark', pod: 'main', lens: 'lens' };

/** One body. `o`: tex, texels (a pixel), turned (bones), emitter {bone, at: [x, y, z] of the right one, size}, eyes [from the side, how long, row, rows]. */
function body(o, fill) {
	const B = [];
	const put = (bone, part, name, x, y, z, m, limb) => B.push({ bone, part, name, x0: x[0], x1: x[1], y0: y[0], y1: y[1], z0: z[0], z1: z[1], m: m || MATERIAL[name], limb: limb == null ? -1 : limb });
	const mir = r => [-r[1], -r[0]];
	fill({
		box: (bone, part, name, x, y, z, m) => put(bone, part, name, x, y, z, m),
		// right side, and its mirror image on the left (part_R / part_L)
		both: (bone, part, name, x, y, z, m) => { put(bone, part + '_R', name, x, y, z, m, 0); put(bone, part + '_L', name, mir(x), y, z, m, 1); },
		// a right limb and the left one: pair 0 = front (limbs 0, 1), 1 = hind (2, 3)
		limbs: (bone, part, pair, name, x, y, z, m) => { put(bone, part, name, x, y, z, m, pair * 2); put(bone, part, name, mir(x), y, z, m, pair * 2 + 1); },
		// the two sides of the head
		sides: (bone, part, name, x, y, z, m) => { put(bone, part, name + '0', x, y, z, m || MATERIAL[name + '0']); put(bone, part, name + '1', mir(x), y, z, m || MATERIAL[name + '0']); },
	});
	const k = o.emitter.size;
	const e = (name, x, y, z) => put('EMITTER', 'EMITTER', name, x.map(q => q * k), y.map(q => q * k), z.map(q => q * k));
	e('mount', [-0.55, 0.55], [0, 0.9], [-0.55, 0.55]); e('pod', [-0.7, 0.7], [-1.15, 0.15], [-1.35, 0.95]); e('lens', [-0.45, 0.45], [-0.95, -0.05], [-1.65, -1.25]);
	// the table's order: by part as in PLATES, for each side / limb its plates in PLATES' order, extras after them
	const out = [];
	for (const [part, names] of Object.entries(PLATES)) {
		const of = B.filter(b => b.part === part);
		for (const limb of [...new Set(of.map(b => b.limb))].sort()) {
			const here = of.filter(b => b.limb === limb);
			for (const n of names) { const i = here.findIndex(b => b.name === n); if (i < 0) throw new Error(o.name + ': no ' + part + '/' + n + ' limb ' + limb); out.push(here.splice(i, 1)[0]); }
			out.push(...here);
		}
	}
	for (const b of out) { const c = (o.cx || {})[b.bone] || 0; b.x0 += c; b.x1 += c; } // bones whose boxes aren't round x = 0
	if (out.length !== B.length) throw new Error(o.name + ': a plate of an unknown part');
	return { ...o, plates: out };
}

const CAT = body({ name: 'cat', onSuit: 1.7, tex: 128, texels: 2, turned: ['BODY'], emitter: { bone: 'BODY', at: [-2.35, 0.75, 6.2], size: 0.72 }, eyes: [1, 3, 2, 1] }, ({ box, both, limbs, sides }) => {
	box('HEAD', 'HELMET', 'helm', [-2.95, 2.95], [-2.45, 2.3], [-2.5, 2.3]);
	box('HEAD', 'HELMET', 'crest', [-0.55, 0.55], [-2.95, -2.35], [-3.0, 1.9]);
	box('HEAD', 'HELMET', 'jaw', [-1.45, 1.45], [1.75, 2.4], [-3.75, -2.3]);
	sides('HEAD', 'HELMET', 'cheek', [-3.4, -2.85], [-0.5, 1.8], [-1.9, 0.8]);
	sides('HEAD', 'HELMET', 'ear', [-2.35, -0.75], [-3.3, -2.35], [-0.35, 1.5]);
	sides('HEAD', 'HELMET', 'eartip', [-2.0, -1.1], [-4.15, -3.25], [-0.15, 0.95], 'main');
	box('HEAD', 'FACE', 'face', [-2.65, 2.65], [-2.25, 0.35], [-3.5, -2.45]);
	box('HEAD', 'FACE', 'snout', [-1.75, 1.75], [-0.3, 0.75], [-3.95, -2.9]);
	box('BODY', 'COLLAR', 'collar', [-2.7, 2.7], [1.35, 7.4], [2.3, 4.0]);
	box('BODY', 'CHEST', 'chest', [-2.0, 2.0], [4.6, 8.55], [1.6, 3.4]);
	box('BODY', 'CHEST', 'reactor', [-0.85, 0.85], [5.5, 7.2], [1.2, 1.8]);
	box('BODY', 'BACK_1', 'saddle', [-2.3, 2.3], [1.2, 2.1], [4.1, 8.3]);
	box('BODY', 'BACK_1', 'spine0', [-0.6, 0.6], [0.65, 1.3], [4.3, 8.1]);
	box('BODY', 'BACK_1', 'strap0', [-2.4, 2.4], [7.7, 8.5], [4.2, 5.4]);
	box('BODY', 'BACK_1', 'mane_belly', [-2.2, 2.2], [7.8, 8.4], [5.4, 8.4]);
	both('BODY', 'SHOULDER', 'shoulder', [-3.05, -2.0], [1.8, 5.5], [4.2, 8.2]);
	both('BODY', 'SHOULDER', 'shoulder_low', [-2.85, -2.0], [5.5, 7.5], [4.5, 7.9]);
	box('BODY', 'BACK_2', 'back2', [-2.3, 2.3], [1.2, 2.1], [8.7, 13.0]);
	box('BODY', 'BACK_2', 'spine2', [-0.55, 0.55], [0.7, 1.3], [9.0, 12.7]);
	box('BODY', 'BACK_2', 'strap2', [-2.6, 2.6], [7.3, 8.65], [9.6, 10.7]);
	box('BODY', 'BACK_2', 'belly1', [-2.2, 2.2], [7.8, 8.4], [8.4, 13.0]);
	box('BODY', 'BACK_3', 'belly2', [-2.2, 2.2], [7.8, 8.4], [13.1, 18.7]);
	box('BODY', 'BACK_3', 'rump_low', [-2.2, 2.2], [5.2, 8.2], [18.6, 19.35]);
	box('BODY', 'BACK_3', 'back3', [-2.3, 2.3], [1.2, 2.1], [13.3, 18.6]);
	box('BODY', 'BACK_3', 'spine3', [-0.55, 0.55], [0.7, 1.3], [13.6, 18.2]);
	box('BODY', 'BACK_3', 'rump', [-2.4, 2.4], [1.5, 5.2], [18.6, 19.55]);
	both('BODY', 'FLANK', 'flank1', [-2.85, -2.0], [2.0, 5.9], [8.6, 13.0]);
	both('BODY', 'FLANK', 'flank2', [-2.9, -2.0], [2.0, 5.9], [13.3, 18.8]);
	both('BODY', 'FLANK', 'rib0', [-2.4, -1.98], [2.1, 7.9], [7.9, 8.8]);
	both('BODY', 'FLANK', 'rib_low', [-2.5, -1.98], [5.9, 7.9], [8.6, 18.8]);
	limbs('LEG', 'GUARD', 0, 'sleeve', [-1.15, 1.08], [0.6, 3.5], [-0.2, 2.2], 'ribs'); // seen when it sits
	limbs('LEG', 'GUARD', 0, 'thigh', [-1.4, 1.15], [3.4, 6.4], [-0.45, 2.45]);
	limbs('LEG', 'GUARD', 0, 'knee', [-1.2, 1.1], [6.3, 7.2], [-0.25, 2.25]);
	limbs('LEG', 'GUARD', 0, 'kneecap', [-0.7, 0.7], [6.0, 7.5], [-0.8, -0.2]);
	limbs('LEG', 'BOOT', 0, 'shin', [-1.35, 1.12], [7.1, 8.8], [-0.4, 2.4]);
	limbs('LEG', 'BOOT', 0, 'boot', [-1.45, 1.16], [8.7, 9.88], [-0.95, 2.5]);
	limbs('LEG', 'GUARD', 1, 'thigh', [-1.75, 1.05], [-0.6, 2.8], [0.3, 3.7]);
	limbs('LEG', 'GUARD', 1, 'knee', [-1.25, 1.03], [2.7, 3.5], [0.75, 3.25]);
	limbs('LEG', 'GUARD', 1, 'kneecap', [-0.7, 0.7], [2.3, 3.8], [0.15, 0.8]);
	limbs('LEG', 'BOOT', 1, 'shin', [-1.35, 1.04], [3.4, 4.9], [0.6, 3.4]);
	limbs('LEG', 'BOOT', 1, 'boot', [-1.45, 1.06], [4.8, 5.98], [0.05, 3.5]);
	box('TAIL', 'TAIL', 'tail1', [-0.85, 0.85], [0.7, 2.7], [-0.3, 1.35]);
	box('TAIL', 'TAIL', 'tail2', [-0.8, 0.8], [3.1, 5.0], [-0.25, 1.3]);
	box('TAIL', 'TAIL', 'tail3', [-0.75, 0.75], [5.4, 7.2], [-0.2, 1.25]);
});

const PARROT = body({ name: 'parrot', wings: true, onSuit: 2.6, tex: 256, texels: 4, turned: [], emitter: { bone: 'BODY', at: [-1.35, -0.45, 1.75], size: 0.5 }, eyes: [1, 3, 2, 2] }, ({ box, both, limbs, sides }) => {
	box('HEAD', 'HELMET', 'helm', [-1.4, 1.4], [-2.85, 1.15], [-1.3, 1.45]);
	box('HEAD', 'HELMET', 'crest', [-0.35, 0.35], [-3.2, -2.75], [-3.0, -1.1]);
	// the crest feathers come up out of a slot in the helmet (vanilla's flat plane has holes down there)
	box('HEAD', 'HELMET', 'slot0', [-0.4, 0.4], [-4.6, -2.7], [-1.6, 0.6], 'main');
	box('HEAD', 'HELMET', 'slot1', [-0.4, 0.4], [-4.05, -2.7], [0.5, 2.65], 'main');
	box('HEAD', 'HELMET', 'jaw', [-0.8, 0.8], [0.3, 1.2], [-1.75, -1.2]);
	sides('HEAD', 'HELMET', 'cheek', [-1.7, -1.35], [-1.1, 0.6], [-0.9, 0.7]);
	sides('HEAD', 'HELMET', 'ear', [-1.75, -1.3], [-2.5, -1.4], [-0.1, 1.9]);
	box('HEAD', 'FACE', 'face', [-1.3, 1.3], [-2.75, -1.2], [-3.2, -1.2]);
	box('HEAD', 'FACE', 'snout', [-0.75, 0.75], [-1.3, -0.35], [-3.15, -1.2]);
	box('BODY', 'COLLAR', 'collar', [-1.8, 1.8], [-0.3, 0.6], [-1.8, 1.8]);
	box('BODY', 'CHEST', 'chest', [-1.65, 1.65], [0.6, 3.7], [-2.05, -1.3]);
	box('BODY', 'CHEST', 'reactor', [-0.65, 0.65], [1.2, 2.5], [-2.35, -1.95]);
	box('BODY', 'BACK_1', 'saddle', [-1.35, 1.35], [0.6, 2.3], [1.3, 1.95]);
	box('BODY', 'BACK_1', 'spine0', [-0.35, 0.35], [0.8, 2.2], [1.9, 2.2]);
	box('BODY', 'BACK_1', 'strap0', [-1.58, 1.58], [3.7, 4.2], [-1.9, -1.3]);
	box('BODY', 'BACK_1', 'mane_belly', [-1.45, 1.45], [4.9, 6.1], [-1.8, -1.3]);
	both('LEG', 'SHOULDER', 'shoulder', [0.2, 1.0], [-0.35, 1.6], [-1.6, 1.7]);
	both('LEG', 'SHOULDER', 'shoulder_low', [0.2, 0.8], [1.5, 1.9], [-1.4, 1.5]);
	box('BODY', 'BACK_2', 'back2', [-1.35, 1.35], [2.4, 4.1], [1.3, 1.95]);
	box('BODY', 'BACK_2', 'spine2', [-0.35, 0.35], [2.5, 4.0], [1.9, 2.2]);
	box('BODY', 'BACK_2', 'strap2', [-1.7, 1.7], [4.2, 4.9], [-1.95, 1.7]);
	box('BODY', 'BACK_2', 'belly1', [-1.62, 1.62], [4.9, 5.6], [-1.5, 1.6]);
	box('BODY', 'BACK_3', 'belly2', [-1.4, 1.4], [5.9, 6.3], [-1.5, 1.4]);
	box('BODY', 'BACK_3', 'rump_low', [-1.5, 1.5], [5.6, 6.1], [-1.4, 1.65]);
	box('BODY', 'BACK_3', 'back3', [-1.35, 1.35], [4.2, 5.8], [1.3, 1.95]);
	box('BODY', 'BACK_3', 'spine3', [-0.35, 0.35], [4.3, 5.6], [1.9, 2.2]);
	box('BODY', 'BACK_3', 'rump', [-1.3, 1.3], [5.7, 6.2], [1.0, 1.85]);
	both('BODY', 'FLANK', 'flank1', [-1.8, -1.3], [0.7, 2.6], [-1.4, 1.4]);
	both('BODY', 'FLANK', 'flank2', [-1.8, -1.3], [2.7, 4.2], [-1.4, 1.4]);
	both('BODY', 'FLANK', 'rib0', [-1.7, -1.3], [2.5, 2.8], [-1.35, 1.35]);
	both('BODY', 'FLANK', 'rib_low', [-1.65, -1.3], [4.1, 4.3], [-1.35, 1.35]);
	// the wings are turned round in the model: their outer side is +x on the right one, their front +z
	limbs('LEG', 'GUARD', 0, 'thigh', [0.25, 0.85], [1.8, 3.5], [-1.35, 1.45]);
	limbs('LEG', 'GUARD', 0, 'knee', [0.25, 0.75], [3.4, 3.8], [-1.2, 1.3]);
	limbs('LEG', 'GUARD', 0, 'kneecap', [0.25, 0.95], [2.0, 3.3], [1.2, 1.7]);
	limbs('LEG', 'BOOT', 0, 'shin', [0.25, 0.8], [3.7, 4.6], [-1.3, 1.3]);
	limbs('LEG', 'BOOT', 0, 'boot', [0.25, 0.75], [4.5, 5.15], [-1.2, 0.8], 'trim');
	limbs('LEG', 'GUARD', 1, 'thigh', [-0.8, 0.8], [-0.15, 0.75], [-0.8, 0.8]);
	limbs('LEG', 'GUARD', 1, 'knee', [-0.65, 0.65], [0.7, 1.0], [-0.65, 0.65]);
	limbs('LEG', 'GUARD', 1, 'kneecap', [-0.4, 0.4], [0.5, 1.1], [-0.95, -0.6]);
	limbs('LEG', 'BOOT', 1, 'shin', [-0.75, 0.75], [0.95, 1.6], [-0.75, 0.75]);
	limbs('LEG', 'BOOT', 1, 'boot', [-0.8, 0.8], [1.5, 2.02], [-1.25, 0.8]);
	box('TAIL', 'TAIL', 'tail1', [-1.35, 1.35], [-0.9, 0.4], [-0.15, 0.4]);
	box('TAIL', 'TAIL', 'tail2', [-1.2, 1.2], [0.55, 1.6], [-0.15, 0.35]);
	box('TAIL', 'TAIL', 'tail3', [-1.0, 1.0], [1.75, 2.6], [-0.15, 0.3]);
});

const HORSE = body({ name: 'horse', onSuit: 0.6, tex: 256, texels: 2, turned: [], emitter: { bone: 'BODY', at: [-4.3, -9.6, -12.6], size: 1.55 }, eyes: [0, 2, 2, 2], eyesBeside: true }, ({ box, both, limbs, sides }) => {
	box('HEAD', 'HELMET', 'helm', [-3.5, 3.5], [-11.55, -5.7], [-2.0, 4.6]);
	box('HEAD', 'HELMET', 'crest', [-0.9, 0.9], [-12.2, -11.4], [-6.0, 3.6]);
	box('HEAD', 'HELMET', 'jaw', [-2.4, 2.4], [-6.4, -5.5], [-6.2, -1.6]);
	sides('HEAD', 'HELMET', 'cheek', [-4.0, -3.4], [-9.4, -5.9], [0.4, 4.2]);
	sides('HEAD', 'HELMET', 'ear', [-2.85, -0.35], [-13.0, -11.3], [3.2, 4.1]);
	// what its rider looks at: the back of the ears and of the neck, and a jointed guard over the mane
	sides('HEAD', 'HELMET', 'earback', [-2.75, -0.4], [-13.05, -11.2], [4.85, 5.4], 'main');
	box('HEAD', 'HELMET', 'helmback', [-3.4, 3.4], [-11.35, -5.75], [4.5, 5.45], 'main');
	box('HEAD', 'COLLAR', 'neckback1', [-2.5, 2.5], [-5.6, -2.6], [4.7, 5.4], 'main');
	box('HEAD', 'COLLAR', 'neckback3', [-2.5, 2.5], [-2.5, 0.4], [4.7, 5.4], 'main');
	box('HEAD', 'COLLAR', 'neckback5', [-2.55, 2.55], [0.5, 5.2], [4.7, 5.45], 'main');
	for (let i = 0; i < 6; i++) box('HEAD', 'COLLAR', 'neckguard' + (i + 1), i % 2 ? [-1.2, 1.2] : [-1.45, 1.45], [-11.5 + i * 2.8, -11.5 + (i + 1) * 2.8 + (i % 2 ? 0 : 0.1)], [5.0, i % 2 ? 7.2 : 7.5], i % 2 ? 'dark' : 'trim');
	box('HEAD', 'FACE', 'face', [-3.65, 3.65], [-11.7, -8.3], [-3.0, -0.8]);
	box('HEAD', 'FACE', 'snout', [-2.45, 2.45], [-11.45, -7.6], [-6.1, -2.8]);
	box('HEAD', 'COLLAR', 'collar', [-2.75, 2.75], [3.0, 5.4], [-2.7, 5.2]);
	box('HEAD', 'COLLAR', 'neck1', [-2.6, 2.6], [-5.6, -3.4], [-2.55, 4.75], 'main');
	box('HEAD', 'COLLAR', 'neck2', [-2.4, 2.4], [-3.4, -2.6], [-2.35, 4.6], 'dark');
	box('HEAD', 'COLLAR', 'neck3', [-2.6, 2.6], [-2.6, -0.4], [-2.55, 4.75], 'main');
	box('HEAD', 'COLLAR', 'neck4', [-2.4, 2.4], [-0.4, 0.4], [-2.35, 4.6], 'dark');
	box('HEAD', 'COLLAR', 'neck5', [-2.65, 2.65], [0.4, 2.4], [-2.6, 4.8], 'main');
	box('HEAD', 'COLLAR', 'neck6', [-2.4, 2.4], [2.4, 3.0], [-2.35, 4.6], 'dark');
	box('BODY', 'CHEST', 'chest', [-4.95, 4.95], [-6.6, 2.3], [-17.9, -16.8]);
	box('BODY', 'CHEST', 'reactor', [-1.5, 1.5], [-3.6, -0.6], [-18.5, -17.7]);
	box('BODY', 'BACK_1', 'saddle', [-5.2, 5.2], [-8.85, -7.8], [-16.7, -9.9]);
	box('BODY', 'BACK_1', 'spine0', [-1.0, 1.0], [-9.4, -8.7], [-11.6, -10.0]);
	box('BODY', 'BACK_1', 'strap0', [-4.9, 4.9], [1.9, 2.65], [-16.6, -13.6]);
	box('BODY', 'BACK_1', 'mane_belly', [-4.7, 4.7], [1.9, 2.5], [-13.6, -9.6]);
	both('BODY', 'SHOULDER', 'shoulder', [-6.15, -4.9], [-7.9, -1.0], [-16.7, -9.9]);
	both('BODY', 'SHOULDER', 'shoulder_low', [-5.8, -4.9], [-1.0, 1.9], [-16.4, -10.2]);
	// under the saddle: thin enough to stay beneath it, there when it isn't worn
	box('BODY', 'BACK_2', 'back2', [-5.3, 5.3], [-8.35, -3.5], [-9.4, 0.4]);
	box('BODY', 'BACK_2', 'spine2', [-1.0, 1.0], [-8.47, -8.0], [-9.0, 0.1]);
	box('BODY', 'BACK_2', 'strap2', [-5.4, 5.4], [1.5, 2.8], [-6.4, -4.4]);
	box('BODY', 'BACK_2', 'belly1', [-4.7, 4.7], [1.9, 2.5], [-9.5, -1.0]);
	box('BODY', 'BACK_3', 'belly2', [-4.7, 4.7], [1.9, 2.5], [-0.9, 4.8]);
	box('BODY', 'BACK_3', 'rump_low', [-4.8, 4.8], [-1.4, 2.3], [4.8, 5.6]);
	box('BODY', 'BACK_3', 'back3', [-5.2, 5.2], [-8.85, -7.8], [0.7, 5.0]);
	box('BODY', 'BACK_3', 'spine3', [-1.0, 1.0], [-9.4, -8.7], [1.0, 4.8]);
	box('BODY', 'BACK_3', 'rump', [-5.2, 5.2], [-7.9, -1.4], [4.8, 5.85]);
	both('BODY', 'FLANK', 'flank1', [-6.0, -4.9], [-3.4, 1.0], [-9.2, 0.3]);
	both('BODY', 'FLANK', 'flank2', [-6.1, -4.9], [-7.5, 1.0], [0.7, 5.2]);
	both('BODY', 'FLANK', 'rib0', [-5.42, -4.9], [-7.6, 1.9], [-10.0, -9.2]);
	both('BODY', 'FLANK', 'rib_low', [-5.6, -4.9], [1.0, 2.1], [-9.4, 4.9]);
	limbs('LEG', 'GUARD', 0, 'thigh', [-1.6, 3.3], [-0.7, 4.0], [-2.5, 2.7]);
	limbs('LEG', 'GUARD', 0, 'knee', [-1.25, 3.2], [3.9, 5.4], [-2.2, 2.4]);
	limbs('LEG', 'GUARD', 0, 'kneecap', [0.0, 2.0], [3.5, 5.8], [-3.1, -2.1]);
	limbs('LEG', 'BOOT', 0, 'shin', [-1.45, 3.25], [5.3, 8.1], [-2.4, 2.6]);
	limbs('LEG', 'BOOT', 0, 'boot', [-1.65, 3.4], [7.9, 9.98], [-3.0, 2.8]);
	limbs('LEG', 'GUARD', 1, 'thigh', [-1.75, 3.3], [-0.9, 4.0], [-1.7, 3.8]);
	limbs('LEG', 'GUARD', 1, 'knee', [-1.25, 3.2], [3.9, 5.4], [-1.3, 3.3]);
	limbs('LEG', 'GUARD', 1, 'kneecap', [0.0, 2.0], [3.5, 5.8], [-2.2, -1.2]);
	limbs('LEG', 'BOOT', 1, 'shin', [-1.45, 3.25], [5.3, 8.1], [-1.5, 3.5]);
	limbs('LEG', 'BOOT', 1, 'boot', [-1.65, 3.4], [7.9, 9.98], [-2.1, 3.7]);
	box('TAIL', 'TAIL', 'tail1', [-1.95, 1.95], [0.8, 3.0], [-0.4, 4.4]);
	box('TAIL', 'TAIL', 'tail2', [-1.85, 1.85], [3.6, 5.4], [-0.3, 4.3]);
	box('TAIL', 'TAIL', 'tail3', [-1.8, 1.8], [6.0, 7.6], [-0.25, 4.25]);
});

const FOX = body({ name: 'fox', onSuit: 1.4, tex: 128, texels: 2, turned: ['BODY', 'TAIL'], cx: { HEAD: 1, LEG: 3, TAIL: 4 }, emitter: { bone: 'BODY', at: [-2.8, -3.6, 7.0], size: 0.85 }, eyes: [1, 4, 3, 1] }, ({ box, both, limbs, sides }) => {
	box('HEAD', 'HELMET', 'helm', [-4.45, 4.45], [-2.45, 4.35], [-4.45, 1.4]);
	box('HEAD', 'HELMET', 'crest', [-0.7, 0.7], [-3.0, -2.35], [-5.0, 1.0]);
	box('HEAD', 'HELMET', 'jaw', [-1.9, 1.9], [3.5, 4.45], [-7.6, -4.4]);
	sides('HEAD', 'HELMET', 'cheek', [-4.95, -4.35], [0.1, 3.4], [-3.7, -0.3]);
	sides('HEAD', 'HELMET', 'ear', [-4.3, -1.7], [-3.6, -2.35], [-4.35, -2.6]);
	sides('HEAD', 'HELMET', 'eartip', [-3.7, -2.3], [-4.6, -3.55], [-4.15, -2.95], 'main');
	box('HEAD', 'FACE', 'face', [-4.15, 4.15], [-2.3, 1.7], [-5.5, -4.4]);
	box('HEAD', 'FACE', 'snout', [-2.35, 2.35], [1.55, 3.1], [-7.7, -5.1]);
	box('BODY', 'COLLAR', 'collar', [-3.45, 3.45], [-2.95, 3.6], [4.1, 5.5]);
	box('BODY', 'CHEST', 'chest', [-2.7, 2.7], [1.5, 6.1], [3.5, 4.7]);
	box('BODY', 'CHEST', 'reactor', [-0.95, 0.95], [4.2, 5.9], [3.0, 3.6]);
	box('BODY', 'BACK_1', 'saddle', [-3.3, 3.3], [-3.35, -2.4], [5.7, 8.3]);
	box('BODY', 'BACK_1', 'spine0', [-0.7, 0.7], [-3.9, -3.25], [5.9, 8.1]);
	box('BODY', 'BACK_1', 'strap0', [-3.2, 3.2], [3.3, 4.1], [4.7, 6.0]);
	box('BODY', 'BACK_1', 'mane_belly', [-3.0, 3.0], [3.3, 3.95], [6.0, 8.5]);
	both('BODY', 'SHOULDER', 'shoulder', [-4.05, -2.9], [-2.7, 1.3], [5.4, 8.4]);
	both('BODY', 'SHOULDER', 'shoulder_low', [-3.8, -2.9], [1.3, 3.3], [5.6, 8.2]);
	box('BODY', 'BACK_2', 'back2', [-3.3, 3.3], [-3.35, -2.4], [8.6, 11.5]);
	box('BODY', 'BACK_2', 'spine2', [-0.65, 0.65], [-3.85, -3.25], [8.8, 11.3]);
	box('BODY', 'BACK_2', 'strap2', [-3.55, 3.55], [2.9, 4.2], [9.3, 10.4]);
	box('BODY', 'BACK_2', 'belly1', [-3.0, 3.0], [3.3, 3.95], [8.5, 11.6]);
	box('BODY', 'BACK_3', 'belly2', [-3.0, 3.0], [3.3, 3.95], [11.7, 14.8]);
	box('BODY', 'BACK_3', 'rump_low', [-3.0, 3.0], [1.0, 3.7], [14.7, 15.35]);
	box('BODY', 'BACK_3', 'back3', [-3.3, 3.3], [-3.35, -2.4], [11.8, 14.8]);
	box('BODY', 'BACK_3', 'spine3', [-0.65, 0.65], [-3.85, -3.25], [12.0, 14.5]);
	box('BODY', 'BACK_3', 'rump', [-3.3, 3.3], [-2.7, 1.0], [14.7, 15.6]);
	both('BODY', 'FLANK', 'flank1', [-3.85, -2.9], [-2.4, 1.4], [8.7, 11.5]);
	both('BODY', 'FLANK', 'flank2', [-3.9, -2.9], [-2.4, 1.4], [11.8, 14.9]);
	both('BODY', 'FLANK', 'rib0', [-3.4, -2.9], [-2.3, 3.2], [8.1, 8.9]);
	both('BODY', 'FLANK', 'rib_low', [-3.45, -2.9], [1.4, 3.4], [8.7, 14.9]);
	for (const pair of [0, 1]) {
		limbs('LEG', 'GUARD', pair, 'thigh', [-1.45, 1.2], [0.2, 3.0], [-1.5, 1.5]);
		limbs('LEG', 'GUARD', pair, 'knee', [-1.2, 1.1], [2.9, 3.7], [-1.2, 1.2]);
		limbs('LEG', 'GUARD', pair, 'kneecap', [-0.7, 0.7], [2.6, 4.0], [-1.85, -1.15]);
		limbs('LEG', 'BOOT', pair, 'shin', [-1.35, 1.15], [3.6, 5.2], [-1.4, 1.4]);
		limbs('LEG', 'BOOT', pair, 'boot', [-1.45, 1.2], [5.1, 6.49], [-1.95, 1.5]);
	}
	box('TAIL', 'TAIL', 'tail1', [-2.35, 2.35], [-4.35, 1.35], [0.8, 2.5]);
	box('TAIL', 'TAIL', 'tail2', [-2.25, 2.25], [-4.25, 1.25], [3.0, 4.6]);
	box('TAIL', 'TAIL', 'tail3', [-2.2, 2.2], [-4.2, 1.2], [5.1, 6.5]);
});

const LLAMA = body({ name: 'llama', onSuit: 0.65, tex: 256, texels: 2, turned: ['BODY', 'TAIL'], emitter: { bone: 'BODY', at: [-5.35, -4.75, -6.6], size: 1.45 }, eyes: [1, 3, 2, 1] }, ({ box, both, limbs, sides }) => {
	box('HEAD', 'HELMET', 'helm', [-4.45, 4.45], [-16.5, -9.5], [-6.45, 0.45]);
	box('HEAD', 'HELMET', 'crest', [-0.8, 0.8], [-17.1, -16.4], [-7.0, 0.2]);
	box('HEAD', 'HELMET', 'jaw', [-2.35, 2.35], [-10.6, -9.6], [-9.5, -6.3]);
	sides('HEAD', 'HELMET', 'cheek', [-5.0, -4.35], [-14.2, -10.2], [-4.8, -0.9]);
	sides('HEAD', 'HELMET', 'ear', [-4.3, -0.75], [-18.2, -16.4], [-4.45, -2.3]);
	box('HEAD', 'FACE', 'face', [-4.0, 4.0], [-16.2, -12.0], [-7.2, -6.3]);
	box('HEAD', 'FACE', 'snout', [-2.4, 2.4], [-14.4, -11.6], [-9.4, -6.9]);
	box('HEAD', 'COLLAR', 'collar', [-4.75, 4.75], [-0.6, 2.4], [-6.75, 0.75]);
	box('HEAD', 'COLLAR', 'neck1', [-4.5, 4.5], [-9.3, -7.2], [-6.5, 0.5], 'main');
	box('HEAD', 'COLLAR', 'neck2', [-4.25, 4.25], [-7.2, -6.2], [-6.25, 0.25], 'dark');
	box('HEAD', 'COLLAR', 'neck3', [-4.5, 4.5], [-6.2, -4.0], [-6.5, 0.5], 'main');
	box('HEAD', 'COLLAR', 'neck4', [-4.25, 4.25], [-4.0, -3.0], [-6.25, 0.25], 'dark');
	box('HEAD', 'COLLAR', 'neck5', [-4.5, 4.5], [-3.0, -0.8], [-6.5, 0.5], 'main');
	box('HEAD', 'CHEST', 'chest', [-3.3, 3.3], [-6.4, 2.2], [-7.4, -6.4]);
	box('HEAD', 'CHEST', 'reactor', [-1.45, 1.45], [-3.6, -0.7], [-8.0, -7.3]);
	box('BODY', 'BACK_1', 'saddle', [-6.3, 6.3], [-3.9, -2.8], [-10.2, -4.3]);
	box('BODY', 'BACK_1', 'spine0', [-1.0, 1.0], [-4.45, -3.8], [-7.6, -4.6]);
	box('BODY', 'BACK_1', 'strap0', [-5.9, 5.9], [6.9, 7.6], [-10.0, -7.4]);
	box('BODY', 'BACK_1', 'mane_belly', [-5.7, 5.7], [6.9, 7.45], [-7.4, -4.0]);
	box('BODY', 'BACK_1', 'front', [-6.2, 6.2], [-2.8, 7.2], [-10.7, -9.7], 'main');
	both('BODY', 'SHOULDER', 'shoulder', [-7.25, -5.9], [-2.9, 3.2], [-10.3, -4.2]);
	both('BODY', 'SHOULDER', 'shoulder_low', [-6.9, -5.9], [3.2, 6.8], [-10.0, -4.4]);
	// under the carpet (half a pixel out): thin enough to stay beneath it
	box('BODY', 'BACK_2', 'back2', [-6.35, 6.35], [-3.38, 2.4], [-4.0, 2.7]);
	box('BODY', 'BACK_2', 'spine2', [-1.0, 1.0], [-3.46, -3.0], [-3.7, 2.4]);
	box('BODY', 'BACK_2', 'strap2', [-6.4, 6.4], [6.4, 7.8], [-1.6, 0.2]);
	box('BODY', 'BACK_2', 'belly1', [-5.7, 5.7], [6.9, 7.45], [-4.0, 2.7]);
	box('BODY', 'BACK_3', 'belly2', [-5.7, 5.7], [6.9, 7.45], [2.8, 7.9]);
	box('BODY', 'BACK_3', 'rump_low', [-5.8, 5.8], [3.0, 7.2], [7.8, 8.6]);
	box('BODY', 'BACK_3', 'back3', [-6.3, 6.3], [-3.9, -2.8], [3.0, 8.0]);
	box('BODY', 'BACK_3', 'spine3', [-1.0, 1.0], [-4.45, -3.8], [3.3, 7.8]);
	box('BODY', 'BACK_3', 'rump', [-6.2, 6.2], [-2.8, 3.0], [7.8, 8.9]);
	both('BODY', 'FLANK', 'flank1', [-7.0, -5.9], [2.6, 5.9], [-3.9, 2.7]);
	both('BODY', 'FLANK', 'flank2', [-7.1, -5.9], [-2.6, 5.9], [3.1, 8.2]);
	both('BODY', 'FLANK', 'rib0', [-6.42, -5.9], [-2.6, 6.8], [-4.5, -3.8]);
	both('BODY', 'FLANK', 'rib_low', [-6.5, -5.9], [5.9, 7.0], [-4.2, 8.0]);
	for (const pair of [0, 1]) {
		limbs('LEG', 'GUARD', pair, 'thigh', [-2.6, 2.35], [0.6, 6.2], [-2.55, 2.55]);
		limbs('LEG', 'GUARD', pair, 'knee', [-2.25, 2.2], [6.1, 7.7], [-2.25, 2.25]);
		limbs('LEG', 'GUARD', pair, 'kneecap', [-1.1, 1.1], [5.7, 8.1], [-3.1, -2.2]);
		limbs('LEG', 'BOOT', pair, 'shin', [-2.5, 2.3], [7.6, 11.2], [-2.5, 2.5]);
		limbs('LEG', 'BOOT', pair, 'boot', [-2.65, 2.35], [11.0, 13.98], [-3.1, 2.6]);
	}
	box('TAIL', 'TAIL', 'tail1', [-1.8, 1.8], [-2.2, -0.6], [8.7, 9.6]);
	box('TAIL', 'TAIL', 'tail2', [-1.6, 1.6], [-0.3, 1.1], [8.7, 9.5]);
	box('TAIL', 'TAIL', 'tail3', [-1.4, 1.4], [1.4, 2.6], [8.7, 9.4]);
});

const CAMEL = body({ name: 'camel', onSuit: 0.5, tex: 256, texels: 2, turned: [], emitter: { bone: 'BODY', at: [-6.5, -13.8, -19.6], size: 1.65 }, eyes: [0, 2, 2, 2], eyesBeside: true }, ({ box, both, limbs, sides }) => {
	box('HEAD', 'HELMET', 'helm', [-3.95, 3.95], [-21.5, -15.3], [-15.45, -7.6]);
	box('HEAD', 'HELMET', 'crest', [-0.9, 0.9], [-22.2, -21.4], [-20.0, -8.6]);
	box('HEAD', 'HELMET', 'jaw', [-2.9, 2.9], [-16.7, -15.6], [-20.3, -15.2]);
	sides('HEAD', 'HELMET', 'cheek', [-4.5, -3.85], [-19.2, -15.7], [-13.8, -9.4]);
	sides('HEAD', 'HELMET', 'ear', [-5.7, -3.4], [-21.1, -20.3], [-10.9, -8.1]);
	box('HEAD', 'FACE', 'face', [-4.1, 4.1], [-21.65, -18.0], [-16.4, -14.0]);
	box('HEAD', 'FACE', 'snout', [-2.95, 2.95], [-21.45, -17.8], [-20.2, -16.2]);
	box('HEAD', 'COLLAR', 'collar', [-4.1, 4.1], [-7.6, 1.6], [-3.6, -1.2]);
	box('HEAD', 'COLLAR', 'neck1', [-3.9, 3.9], [-15.1, -12.6], [-15.45, -7.6], 'main');
	box('HEAD', 'COLLAR', 'neck2', [-3.7, 3.7], [-12.6, -11.6], [-15.2, -7.8], 'dark');
	box('HEAD', 'COLLAR', 'neck3', [-3.9, 3.9], [-11.6, -8.8], [-15.45, -7.6], 'main');
	box('HEAD', 'COLLAR', 'neck4', [-3.7, 3.7], [-8.8, -7.4], [-15.2, -7.8], 'dark');
	box('HEAD', 'COLLAR', 'neck5', [-3.95, 3.95], [-7.4, 1.4], [-15.5, -9.6], 'main');
	box('HEAD', 'COLLAR', 'neck6', [-3.7, 3.7], [-7.2, 1.2], [-9.6, -8.4], 'dark');
	box('HEAD', 'COLLAR', 'neck7', [-3.95, 3.95], [-7.4, 1.4], [-8.4, -3.6], 'main');
	box('HEAD', 'CHEST', 'chest', [-3.4, 3.4], [-7.6, 1.3], [-16.3, -15.3]);
	box('HEAD', 'CHEST', 'reactor', [-1.5, 1.5], [-4.8, -1.8], [-16.9, -16.2]);
	box('BODY', 'BACK_1', 'saddle', [-7.8, 7.8], [-12.95, -11.8], [-23.8, -16.2]);
	box('BODY', 'BACK_1', 'spine0', [-1.2, 1.2], [-13.6, -12.8], [-23.2, -16.8]);
	box('BODY', 'BACK_1', 'strap0', [-7.3, 7.3], [-0.1, 0.7], [-23.4, -20.0]);
	box('BODY', 'BACK_1', 'mane_belly', [-7.0, 7.0], [-0.1, 0.55], [-20.0, -16.0]);
	box('BODY', 'BACK_1', 'front', [-7.7, 7.7], [-11.8, 0.3], [-24.3, -23.3], 'main');
	both('BODY', 'SHOULDER', 'shoulder', [-8.8, -7.4], [-11.5, -4.0], [-23.6, -16.4]);
	both('BODY', 'SHOULDER', 'shoulder_low', [-8.4, -7.4], [-4.0, -0.1], [-23.3, -16.7]);
	// round the hump, and low on the sides: the saddle and its blanket stay in sight
	box('BODY', 'BACK_2', 'back2', [-7.75, 7.75], [-12.5, -11.4], [-15.9, -4.1]);
	box('BODY', 'BACK_2', 'spine2', [-1.2, 1.2], [-17.7, -16.8], [-14.8, -5.2]);
	box('BODY', 'BACK_2', 'strap2', [-7.95, 7.95], [-1.4, 0.8], [-11.2, -8.8]);
	box('BODY', 'BACK_2', 'belly1', [-7.0, 7.0], [-0.1, 0.55], [-16.0, -4.0]);
	box('BODY', 'BACK_3', 'belly2', [-7.0, 7.0], [-0.1, 0.55], [-3.9, 3.3]);
	box('BODY', 'BACK_3', 'rump_low', [-7.2, 7.2], [-5.0, 0.3], [3.3, 4.1]);
	box('BODY', 'BACK_3', 'back3', [-7.8, 7.8], [-12.95, -11.8], [-3.8, 3.6]);
	box('BODY', 'BACK_3', 'spine3', [-1.2, 1.2], [-13.6, -12.8], [-3.4, 3.3]);
	box('BODY', 'BACK_3', 'rump', [-7.7, 7.7], [-11.8, -5.0], [3.3, 4.4]);
	both('BODY', 'FLANK', 'flank1', [-8.5, -7.4], [-6.0, -0.9], [-15.9, -4.2]);
	both('BODY', 'FLANK', 'flank2', [-8.7, -7.4], [-11.4, -0.9], [-3.8, 3.7]);
	both('BODY', 'FLANK', 'rib0', [-7.95, -7.4], [-11.4, -0.2], [-16.6, -15.7]);
	both('BODY', 'FLANK', 'rib_low', [-8.1, -7.4], [-0.9, 0.3], [-16.2, 3.5]);
	for (const pair of [0, 1]) {
		limbs('LEG', 'GUARD', pair, 'thigh', [-3.15, 2.9], [2.0, 10.0], [-3.1, 3.1]);
		limbs('LEG', 'GUARD', pair, 'knee', [-2.75, 2.7], [9.9, 12.1], [-2.75, 2.75]);
		limbs('LEG', 'GUARD', pair, 'kneecap', [-1.3, 1.3], [9.3, 12.7], [-3.8, -2.7]);
		limbs('LEG', 'BOOT', pair, 'shin', [-3.0, 2.8], [12.0, 18.8], [-3.0, 3.0]);
		limbs('LEG', 'BOOT', pair, 'boot', [-3.2, 2.95], [18.6, 22.98], [-3.9, 3.1]);
	}
	box('TAIL', 'TAIL', 'tail1', [-1.9, 1.9], [0.6, 3.0], [-0.55, 0.55]);
	box('TAIL', 'TAIL', 'tail2', [-1.8, 1.8], [3.7, 5.7], [-0.5, 0.5]);
	box('TAIL', 'TAIL', 'tail3', [-1.7, 1.7], [6.4, 8.2], [-0.45, 0.45]);
});

const ALLAY = body({ name: 'allay', wings: true, onSuit: 2.4, tex: 128, texels: 3, turned: [], emitter: { bone: 'BODY', at: [-1.75, -0.35, 1.45], size: 0.55 }, eyes: [1, 4, 4, 2] }, ({ box, both, limbs, sides }) => {
	box('HEAD', 'HELMET', 'helm', [-2.85, 2.85], [-5.4, 0.1], [-2.45, 2.85]);
	box('HEAD', 'HELMET', 'crest', [-0.5, 0.5], [-5.85, -5.3], [-2.95, 2.4]);
	box('HEAD', 'HELMET', 'jaw', [-1.6, 1.6], [-0.75, 0.3], [-3.0, -2.35]);
	sides('HEAD', 'HELMET', 'cheek', [-3.2, -2.8], [-3.0, -0.8], [-1.4, 0.9]);
	sides('HEAD', 'HELMET', 'ear', [-3.3, -2.8], [-5.6, -3.5], [0.0, 2.6]);
	box('HEAD', 'FACE', 'face', [-2.75, 2.75], [-5.1, -0.05], [-2.95, -2.4]);
	box('HEAD', 'FACE', 'snout', [-1.1, 1.1], [-1.5, -0.6], [-3.15, -2.5]);
	box('BODY', 'COLLAR', 'collar', [-1.8, 1.8], [-0.1, 0.5], [-1.3, 1.3]);
	box('BODY', 'CHEST', 'chest', [-1.65, 1.65], [0.5, 2.5], [-1.5, -0.9]);
	box('BODY', 'CHEST', 'reactor', [-0.65, 0.65], [0.8, 2.1], [-1.8, -1.4]);
	box('BODY', 'BACK_1', 'saddle', [-1.45, 1.45], [0.5, 1.7], [0.9, 1.35]);
	box('BODY', 'BACK_1', 'spine0', [-0.3, 0.3], [0.6, 1.6], [1.3, 1.55]);
	box('BODY', 'BACK_1', 'strap0', [-1.58, 1.58], [2.5, 2.9], [-1.35, 1.2]);
	box('BODY', 'BACK_1', 'mane_belly', [-1.6, 1.6], [2.9, 3.3], [-1.2, 1.15]);
	both('LEG', 'SHOULDER', 'shoulder', [-1.15, 0.2], [-0.95, 0.8], [-1.35, 1.35]);
	both('LEG', 'SHOULDER', 'shoulder_low', [-0.95, 0.3], [0.8, 1.15], [-1.15, 1.15]);
	box('BODY', 'BACK_2', 'back2', [-1.45, 1.45], [1.8, 2.6], [0.9, 1.35]);
	box('BODY', 'BACK_2', 'spine2', [-0.3, 0.3], [1.9, 2.5], [1.3, 1.55]);
	box('BODY', 'BACK_2', 'strap2', [-1.75, 1.75], [3.2, 3.75], [-1.35, 1.35]);
	box('BODY', 'BACK_2', 'belly1', [-1.6, 1.6], [2.4, 2.6], [-1.15, 1.1]);
	box('BODY', 'BACK_3', 'belly2', [-1.4, 1.4], [3.7, 4.2], [-1.1, 1.1]);
	box('BODY', 'BACK_3', 'rump_low', [-1.2, 1.2], [4.1, 4.5], [-0.95, 0.95]);
	box('BODY', 'BACK_3', 'back3', [-1.4, 1.4], [2.7, 3.2], [0.9, 1.35]);
	box('BODY', 'BACK_3', 'spine3', [-0.3, 0.3], [2.7, 3.2], [1.3, 1.55]);
	box('BODY', 'BACK_3', 'rump', [-1.3, 1.3], [3.7, 4.6], [0.85, 1.2]);
	both('BODY', 'FLANK', 'flank1', [-1.72, -1.4], [0.6, 1.5], [-0.95, 0.95]);
	both('BODY', 'FLANK', 'flank2', [-1.72, -1.4], [1.6, 2.5], [-0.95, 0.95]);
	both('BODY', 'FLANK', 'rib0', [-1.64, -1.4], [1.4, 1.7], [-0.9, 0.9]);
	both('BODY', 'FLANK', 'rib_low', [-1.64, -1.4], [2.4, 2.6], [-0.9, 0.9]);
	limbs('LEG', 'GUARD', 0, 'thigh', [-1.0, 0.42], [1.1, 2.1], [-1.2, 1.2]);
	limbs('LEG', 'GUARD', 0, 'knee', [-0.88, 0.36], [2.0, 2.4], [-1.08, 1.08]);
	limbs('LEG', 'GUARD', 0, 'kneecap', [-1.2, -0.8], [1.6, 2.6], [-0.45, 0.45]);
	limbs('LEG', 'BOOT', 0, 'shin', [-1.0, 0.42], [2.3, 3.0], [-1.2, 1.2]);
	limbs('LEG', 'BOOT', 0, 'boot', [-1.05, 0.45], [2.9, 3.6], [-1.25, 1.25]);
	// no legs: a skirt of plates round the end of its body, and two thrusters under it
	limbs('LEG', 'GUARD', 1, 'thigh', [-1.75, -0.15], [3.7, 4.5], [-1.4, -0.9]);
	limbs('LEG', 'GUARD', 1, 'knee', [-1.65, -1.3], [3.7, 4.4], [-1.0, 1.0]);
	limbs('LEG', 'GUARD', 1, 'kneecap', [-1.2, -0.7], [3.9, 4.7], [-1.6, -1.3]);
	limbs('LEG', 'BOOT', 1, 'shin', [-1.25, -0.2], [4.4, 4.9], [-0.7, 0.7]);
	limbs('LEG', 'BOOT', 1, 'boot', [-1.3, -0.15], [4.8, 5.3], [-0.8, 0.8]);
	box('TAIL', 'TAIL', 'tail1', [-0.9, 0.9], [4.5, 5.0], [0.8, 1.1]);
	box('TAIL', 'TAIL', 'tail2', [-0.7, 0.7], [5.0, 5.4], [0.75, 1.0]);
	box('TAIL', 'TAIL', 'tail3', [-0.45, 0.45], [5.4, 5.8], [0.7, 0.9]);
});

const AXOLOTL = body({ name: 'axolotl', onSuit: 1.3, tex: 128, texels: 2, turned: [], emitter: { bone: 'BODY', at: [-3.3, -3.35, -6.0], size: 0.75 }, eyes: [1, 3, 3, 1], reactorDown: true }, ({ box, both, limbs, sides }) => {
	// the gills stay free: the helmet ends in front of them
	box('HEAD', 'HELMET', 'helm', [-4.45, 4.45], [-3.45, 1.7], [-4.55, -1.3]);
	box('HEAD', 'HELMET', 'crest', [-0.7, 0.7], [-3.95, -3.35], [-5.0, -1.5]);
	box('HEAD', 'HELMET', 'jaw', [-3.1, 3.1], [1.5, 2.45], [-5.2, -1.8]);
	sides('HEAD', 'HELMET', 'cheek', [-4.95, -4.35], [-1.6, 1.1], [-4.0, -1.6]);
	sides('HEAD', 'HELMET', 'ear', [-4.3, -2.7], [-4.0, -3.35], [-4.3, -1.6]);
	box('HEAD', 'FACE', 'face', [-4.1, 4.1], [-3.2, 0.7], [-5.5, -4.45]);
	box('HEAD', 'FACE', 'snout', [-2.3, 2.3], [0.5, 1.5], [-5.75, -4.6]);
	box('BODY', 'COLLAR', 'collar', [-4.4, 4.4], [-2.5, 2.4], [-8.9, -7.6]);
	box('BODY', 'CHEST', 'chest', [-2.8, 2.8], [1.7, 2.65], [-7.5, -4.4]);
	box('BODY', 'CHEST', 'reactor', [-0.95, 0.95], [2.5, 2.95], [-6.9, -5.0]);
	box('BODY', 'BACK_1', 'saddle', [-4.2, 4.2], [-2.7, -1.8], [-7.4, -4.7]);
	box('BODY', 'BACK_1', 'spine0', [-0.55, 0.55], [-2.95, -2.6], [-7.2, -4.9]);
	box('BODY', 'BACK_1', 'strap0', [-4.15, 4.15], [1.4, 2.35], [-7.5, -6.6]);
	box('BODY', 'BACK_1', 'mane_belly', [-3.9, 3.9], [1.8, 2.3], [-6.6, -4.6]);
	both('BODY', 'SHOULDER', 'shoulder', [-4.95, -3.9], [-2.1, 0.9], [-7.6, -4.7]);
	both('BODY', 'SHOULDER', 'shoulder_low', [-4.6, -3.9], [0.9, 1.9], [-7.4, -4.9]);
	box('BODY', 'BACK_2', 'back2', [-4.2, 4.2], [-2.7, -1.8], [-4.4, -1.9]);
	box('BODY', 'BACK_2', 'spine2', [-0.55, 0.55], [-2.95, -2.6], [-4.2, -2.1]);
	box('BODY', 'BACK_2', 'strap2', [-4.5, 4.5], [1.4, 2.5], [-3.7, -2.7]);
	box('BODY', 'BACK_2', 'belly1', [-3.9, 3.9], [1.8, 2.3], [-4.5, -1.8]);
	box('BODY', 'BACK_3', 'belly2', [-3.9, 3.9], [1.8, 2.3], [-1.7, 0.9]);
	box('BODY', 'BACK_3', 'rump_low', [-3.9, 3.9], [0.6, 2.2], [0.9, 1.4]);
	box('BODY', 'BACK_3', 'back3', [-4.2, 4.2], [-2.7, -1.8], [-1.6, 1.0]);
	box('BODY', 'BACK_3', 'spine3', [-0.55, 0.55], [-2.95, -2.6], [-1.4, 0.8]);
	box('BODY', 'BACK_3', 'rump', [-4.1, 4.1], [-2.2, 0.6], [0.9, 1.6]);
	both('BODY', 'FLANK', 'flank1', [-4.7, -3.9], [-1.9, 0.7], [-4.3, -1.9]);
	both('BODY', 'FLANK', 'flank2', [-4.75, -3.9], [-1.9, 0.7], [-1.6, 1.0]);
	both('BODY', 'FLANK', 'rib0', [-4.35, -3.9], [-1.8, 1.8], [-4.8, -4.2]);
	both('BODY', 'FLANK', 'rib_low', [-4.4, -3.9], [0.7, 1.9], [-4.4, 0.9]);
	for (const pair of [0, 1]) { // legs as thin as paper
		limbs('LEG', 'GUARD', pair, 'thigh', [-1.35, 2.3], [-0.3, 1.5], [-0.75, 0.75]);
		limbs('LEG', 'GUARD', pair, 'knee', [-1.15, 2.1], [1.4, 1.9], [-0.5, 0.5]);
		limbs('LEG', 'GUARD', pair, 'kneecap', [-0.2, 1.2], [1.1, 2.2], [-1.1, -0.45]);
		limbs('LEG', 'BOOT', pair, 'shin', [-1.3, 2.25], [1.8, 2.9], [-0.65, 0.65]);
		limbs('LEG', 'BOOT', pair, 'boot', [-1.35, 2.3], [2.8, 3.9], [-0.85, 0.7]);
	}
	box('TAIL', 'TAIL', 'tail1', [-0.6, 0.6], [-3.35, 2.35], [0.9, 2.4]);
	box('TAIL', 'TAIL', 'tail2', [-0.55, 0.55], [-3.3, 2.3], [3.2, 4.5]);
	box('TAIL', 'TAIL', 'tail3', [-0.5, 0.5], [-3.25, 2.25], [5.3, 6.4]);
});

module.exports = { PLATES, body, BODIES: { cat: CAT, parrot: PARROT, horse: HORSE, fox: FOX, llama: LLAMA, camel: CAMEL, allay: ALLAY, axolotl: AXOLOTL } };

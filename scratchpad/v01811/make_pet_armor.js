// v0.18.11 the Iron Man armour of every pet but the dog (that one: make_wolf_armor.js). petarmor/tables.js -> the client's PetArmorPlates.java and
// textures/entity/ironman_pets/<body>/<suit>.png + <suit>_glow.png. Run from the worktree root: node scratchpad/v01811/make_pet_armor.js
'use strict';
const fs = require('fs'), PNG = require('../pnglib.js'), { BODIES } = require('./petarmor/tables.js'), { SUITS, STAGES, pack, paint, plan } = require('./petarmor/paint.js');
const RES = 'src/main/resources/assets/projecthero/textures/entity/ironman_pets', JAVA = 'src/client/java/com/projecthero/mod/client/ironman/PetArmorPlates.java';
const f = n => (Math.round(n * 1000) / 1000) + 'f';
const tables = [];
for (const [name, B] of Object.entries(BODIES)) {
	console.log(name, B.plates.length, 'plates, to row', pack(B), 'of', B.tex);
	fs.mkdirSync(`${RES}/${name}`, { recursive: true });
	for (const id of Object.keys(SUITS)) [0, ...STAGES].forEach((tier, n) => { const { T, px, gl } = paint(B, id, tier), at = `${RES}/${name}/${id}${n ? '_hurt' + n : ''}`; PNG.write(`${at}.png`, T, T, px); PNG.write(`${at}_glow.png`, T, T, gl); });
	{ const { T, px } = plan(B); PNG.write(`${RES}/${name}/plan.png`, T, T, px); } // v0.18.12: for a suit without a look
	const e = B.emitter, turned = B.turned.includes(e.bone), at = turned ? [e.at[0], e.at[2], -e.at[1]] : e.at;
	tables.push(`	private static Table ${name}() {
		return new Table("${name}", ${B.tex}, ${turned}, new float[] { ${[...at, e.size].map(f).join(', ')} }, ${f(B.onSuit)}, List.of(
${B.plates.map(b => `				p(Bone.${b.bone}, "${b.part}", ${b.limb}, ${b.local.map(f).join(', ')}, ${b.u}, ${b.v}, ${b.w}, ${b.h}, ${b.d})`).join(',\n')}));
	}
`);
}
const names = Object.keys(BODIES);
fs.writeFileSync(JAVA, `package com.projecthero.mod.client.ironman;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.projecthero.mod.client.ironman.WolfArmorPlates.Bone;
import com.projecthero.mod.ironman.entity.PetBody;
import com.projecthero.mod.ironman.entity.PetPlates;

/**
 * v0.18.11 the plates of the Iron Man armour of every pet but the dog. WRITTEN BY scratchpad/v01811/make_pet_armor.js (as are its textures):
 * change them in scratchpad/v01811/petarmor/tables.js. Each part starts with the dog's plates in the dog's order.
 */
final class PetArmorPlates {
	/** A plate and the limb it is for (-1 = its part has only one). */
	private record Limbed(int limb, WolfArmorPlates.Plate plate) {
	}

	/** One body: the emitter's place on it (pixels; the left one mirrored) and size, and how much bigger its plates are on the standing suit. */
	record Table(String name, int tex, boolean turned, float[] emitter, float onSuit, Map<PetPlates.Part, List<WolfArmorPlates.Plate>> parts) {
		private Table(String name, int tex, boolean turned, float[] emitter, float onSuit, List<Limbed> all) {
			this(name, tex, turned, emitter, onSuit, byPart(all));
		}

		private static Map<PetPlates.Part, List<WolfArmorPlates.Plate>> byPart(List<Limbed> all) {
			Map<PetPlates.Part, List<WolfArmorPlates.Plate>> m = new HashMap<>();
			for (PetPlates.Part part : PetPlates.PARTS) {
				m.put(part, all.stream().filter(l -> l.plate().part().equals(part.name()) && (l.limb() < 0 || l.limb() == PetArmorLayer.limb(part))).map(Limbed::plate).toList());
			}
			return m;
		}

		List<WolfArmorPlates.Plate> of(PetPlates.Part part) {
			return parts.get(part);
		}
	}

	private static final Map<PetBody, Table> ALL = new EnumMap<>(PetBody.class);

	private PetArmorPlates() {
	}

	static boolean has(PetBody kind) {
		return switch (kind) {
			case ${names.map(n => n.toUpperCase()).join(', ')} -> true;
			default -> false;
		};
	}

	static Table of(PetBody kind) {
		return ALL.computeIfAbsent(kind, k -> switch (k) {
${names.map(n => `			case ${n.toUpperCase()} -> ${n}();`).join('\n')}
			default -> throw new IllegalArgumentException(k + " has a table of its own");
		});
	}

	private static Limbed p(Bone bone, String part, int limb, float x0, float y0, float z0, float x1, float y1, float z1, int u, int v, int w, int h, int d) {
		return new Limbed(limb, new WolfArmorPlates.Plate(bone, part, IronManBoxes.Box.uv(x0, y0, z0, x1, y1, z1, 0f, u, v, w, h, d)));
	}

${tables.join('\n')}}
`.replace(/\n/g, '\r\n'));

// For preview.sh: the parts of PetBody / PetArmorLayer the offline drawing needs, without the game. node stubs.js <out src dir>
'use strict';
const fs = require('fs'), out = process.argv[2], E = 'src/main/java/com/projecthero/mod/ironman/entity/';
const t = fs.readFileSync(E + 'PetBody.java', 'utf8').replace(/\r\n/g, '\n');
const cut = (a, b) => t.slice(t.indexOf(a), t.indexOf(b));
fs.writeFileSync(out + '/PetBody.java', 'package com.projecthero.mod.ironman.entity;\n' + cut('public enum PetBody', '	private static final Map<EntityType') + cut('	private final boolean onBack;', '	/** Its body, or null')
	+ cut('	/** Does a suit get up off its back', '	/** The shoulder emitters of {@code pet}') + '}\n');
fs.writeFileSync(out + '/PetArmorLayer.java', 'package com.projecthero.mod.client.ironman;\nfinal class PetArmorLayer { static int limb(com.projecthero.mod.ironman.entity.PetPlates.Part p) { return p.name().endsWith("_L") ? 1 : p.limb(); } }\n');
const { MODELS } = require('../petarmor/models.js'), sizes = { cat: 0.8, horse: 1.1 };
const tex = { cat: [64, 32], parrot: [32, 32], horse: [64, 64], fox: [48, 32], llama: [128, 64], camel: [128, 128], allay: [32, 32], axolotl: [64, 64], wolf: [64, 32] };
for (const k of Object.keys(MODELS)) { MODELS[k].size = sizes[k] || 1; [MODELS[k].tw, MODELS[k].th] = tex[k]; }
fs.writeFileSync(out + '/models.json', JSON.stringify(MODELS));

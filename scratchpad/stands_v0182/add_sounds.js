// v0.18.2: sounds.json entries for The World, Tusk and Mandom (placeholders: vanilla events, or Star Platinum's non-voice clips).
// The voice slots (muda, wryyy, time_stop "ZA WARUDO", road_roller ...) are where the user's clips go: replace "name" with
// "projecthero:stand/the_world/<file>" (drop "type") once the .ogg files are in assets/projecthero/sounds/stand/the_world/.
const fs = require('fs');
const f = process.argv[2];
let raw = fs.readFileSync(f, 'utf8');
const ev = (name) => ({ name, type: 'event' });
const file = (name, stream) => (stream ? { name, stream: true } : { name });
const S = {
	// The World
	'stand.the_world.summon': ['the_world.summon', file('projecthero:stand/star_platinum/summon')],
	'stand.the_world.dismiss': ['the_world.dismiss', file('projecthero:stand/star_platinum/dismiss')],
	'stand.the_world.menacing': ['menacing', ev('minecraft:entity.warden.heartbeat')],
	'stand.the_world.punch': ['punch', ev('minecraft:entity.player.attack.strong')],
	'stand.the_world.muda': ['the_world.muda', ev('minecraft:entity.player.attack.sweep')],
	'stand.the_world.muda_barrage': ['the_world.muda_barrage', ev('minecraft:entity.player.attack.crit')],
	'stand.the_world.muda_finisher': ['the_world.muda_finisher', ev('minecraft:entity.player.attack.knockback')],
	'stand.the_world.grab': ['grab', ev('minecraft:entity.item_frame.add_item')],
	'stand.the_world.throw': ['throw', ev('minecraft:entity.player.attack.knockback')],
	'stand.the_world.leap': ['leap', ev('minecraft:entity.goat.long_jump')],
	'stand.the_world.breaker_charge': ['breaker_charge', ev('minecraft:block.beacon.ambient')],
	'stand.the_world.wryyy': ['the_world.wryyy', ev('minecraft:entity.generic.explode')],
	'stand.the_world.time_stop': ['the_world.time_stop', ev('minecraft:block.bell.resonate')],
	'stand.the_world.time_resume': ['the_world.time_resume', ev('minecraft:block.beacon.deactivate')],
	'stand.the_world.clock_tick': ['clock_tick', file('projecthero:stand/star_platinum/clock_tick')],
	'stand.the_world.guard': ['guard', ev('minecraft:item.shield.block')],
	'stand.the_world.catch': ['catch', ev('minecraft:entity.item.pickup')],
	'stand.the_world.kick': ['the_world.kick', ev('minecraft:entity.player.attack.knockback')],
	'stand.the_world.knife_throw': ['the_world.knife_throw', ev('minecraft:item.trident.throw')],
	'stand.the_world.road_roller': ['the_world.road_roller', ev('minecraft:entity.iron_golem.damage')],
	'stand.the_world.time_step': ['the_world.time_step', ev('minecraft:entity.enderman.teleport')],
	// Tusk
	'stand.tusk.summon': ['tusk.summon', ev('minecraft:block.amethyst_block.chime')],
	'stand.tusk.nail_shot': ['tusk.nail_shot', ev('minecraft:entity.arrow.shoot')],
	'stand.tusk.golden_nail': ['tusk.golden_nail', ev('minecraft:item.trident.riptide_1')],
	'stand.tusk.hole': ['tusk.hole', ev('minecraft:block.grindstone.use')],
	'stand.tusk.wormhole': ['tusk.wormhole', ev('minecraft:block.portal.trigger')],
	'stand.tusk.infinite_rotation': ['tusk.infinite_rotation', ev('minecraft:item.trident.riptide_3')],
	'stand.tusk.act_change': ['tusk.act_change', ev('minecraft:block.amethyst_block.resonate')],
	'stand.tusk.leap': ['tusk.leap', ev('minecraft:entity.goat.long_jump')],
	'stand.tusk.whistle': ['tusk.whistle', ev('minecraft:entity.horse.ambient')],
	// Mandom
	'stand.mandom.summon': ['mandom.summon', ev('minecraft:block.note_block.chime')],
	'stand.mandom.rewind': ['mandom.rewind', ev('minecraft:block.beacon.activate')],
	'stand.mandom.revolver_shot': ['mandom.revolver_shot', ev('minecraft:entity.firework_rocket.blast')],
	'stand.mandom.reload': ['mandom.reload', ev('minecraft:item.crossbow.loading_end')],
	'stand.mandom.empty_click': ['mandom.empty_click', ev('minecraft:block.stone_button.click_on')],
};
const anchor = '  "stand.star_platinum.awaken": {';
const at = raw.indexOf(anchor);
if (at < 0) throw new Error('anchor missing');
const end = raw.indexOf('  },', at) + 4;
let block = '';
for (const [key, [sub, snd]] of Object.entries(S)) {
	if (raw.includes('"' + key + '"')) continue;
	const body = JSON.stringify({ subtitle: 'subtitles.projecthero.stand.' + sub, sounds: [snd] }, null, 2).split('\n').map((l, i) => (i === 0 ? l : '  ' + l)).join('\n');
	block += '\n  "' + key + '": ' + body + ',';
}
raw = raw.slice(0, end) + block + raw.slice(end);
JSON.parse(raw);
fs.writeFileSync(f, raw);
console.log('added ' + (block.match(/"stand\./g) || []).length);

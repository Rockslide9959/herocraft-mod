'use strict';
const SCENES = {
	test: {
		world() { const w = new World(160, 120, 160); w.fill(0, 0, 0, 159, 27, 159, 'stone'); w.fill(0, 28, 0, 159, 28, 159, 'grass_block'); w.fill(0, 28, 70, 159, 28, 84, 'gray_concrete'); w.fill(0, 28, 68, 159, 28, 69, 'smooth_stone'); w.place('office_skyscraper', 5, 28, 46); w.place('police_precinct', 26, 28, 43); w.place('townhouse_row_4', 58, 28, 44); w.place('city_bank', 90, 28, 45); w.place('daily_bulletin', 115, 28, 49); w.place('brownstone_walkup', 20, 28, 85, 2); w.place('hospital', 60, 28, 85, 2); return w; },
		pictures: {
			test_day(c) { const cam = c.camera([80, 34, 90], [50, 38, 60], 70); for (let i = 0; i < 6; i++) villager(c.d, [70 - i * 2.2, 29, 77 + (i % 2)], i * 1.1, { skin: ['villager:cop', 'villager:builder', 'villager:farmer', 'villager:none', 'villager:librarian', 'villager:butcher'][i], walk: i, arms: i === 1 ? 'work' : 'fold', item: i === 1 ? 'iron_pickaxe' : null }); person(c.d, [72, 29, 80], .5, { skin: 'p:kingpin' });  c.show(cam, envAt(10), { c: [60, 30, 70], r: [40, 200] }); mark(c.x, c.W, c.H, 'Test'); },
			test_close(c) { const cam = c.camera([66, 31, 84], [68, 30, 77], 50); for (let i = 0; i < 6; i++) villager(c.d, [70 - i * 1.6, 29, 77 + (i % 2)], facing(-.2, 1), { skin: ['villager:cop', 'villager:builder', 'villager:farmer', 'villager:none', 'villager:librarian', 'villager:butcher'][i], walk: i, arms: i === 1 ? 'work' : i === 2 ? 'carry' : 'fold', item: i === 1 ? 'iron_pickaxe' : null, block: i === 2 ? 'stone_bricks' : null }); person(c.d, [72, 29, 78], facing(-.3, 1), { skin: 'p:kingpin' }); c.show(cam, envAt(10), { c: [68, 30, 77], r: [20, 200] }); },
			test_night(c) { const cam = c.camera([80, 34, 90], [50, 38, 60], 70); c.show(cam, envAt(21), { c: [60, 30, 70], r: [40, 200] }); },
		},
	},
};
const EV = {};
SCENES.probe = { world() { return buildCity(); }, pictures: {
	probe_top(c) { const e = [352, 420, 354]; c.show({ ...c.camera(e, [352, 40, 352], 60), up: [0, 0, -1] }, envAt(11), { c: [352, 40, 352], r: [330, 420] }, { ortho: 320, clouds: false, fog: 0 }); },
	probe_air(c) { const cam = c.camera([90, 190, 640], [330, 50, 330], 55); crowd(c, 0, { n: 300 }); smoke(c, cam, 3); c.show(cam, envAt(9.5), { c: [300, 50, 380], r: [150, 420] }); },
	probe_air2(c) { const cam = c.camera([640, 150, 120], [400, 50, 330], 55); smoke(c, cam, 3); c.show(cam, envAt(16), { c: [450, 50, 280], r: [150, 420] }); },
	probe_night(c) { const cam = c.camera([200, 110, 560], [350, 60, 330], 55); smoke(c, cam, 3); c.show(cam, envAt(20.5), { c: [330, 50, 380], r: [150, 420] }); },
} };

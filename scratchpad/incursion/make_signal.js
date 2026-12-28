// The Superior Signal's item picture (a small transmitter with his red spider lamp) and model. Usage: node scratchpad/incursion/make_signal.js
const fs = require('fs'), P = require('./pnglib.js');
const A = 'src/main/resources/assets/projecthero/', C = { o: [18, 8, 12], k: [38, 38, 46], g: [62, 64, 74], r: [186, 14, 26], l: [255, 96, 84], w: [236, 240, 248], m: [128, 132, 144] };
const rows = ['...........o....', '..........olo...', '..........omo...', '..oooooooooomo..', '..ogggggggggmo..', '..ogkkkkkkkgmo..', '..ogkrkkkrkgoo..', '..ogkkrlrkkgo...', '..ogkrlwlrkgo...', '..ogkkrlrkkgo...', '..ogkrkkkrkgo...', '..ogkkkkkkkgo...', '..ogmgrrrgmgo...', '..ogggggggggo...', '..ooooooooooo...', '................'];
const px = Buffer.alloc(16 * 16 * 4);
rows.forEach((r, y) => [...r].forEach((q, x) => { if (C[q]) px.set([...C[q].map(v => Math.round(v * (1 - .05 * ((x + y) % 2)))), 255], (y * 16 + x) * 4); }));
P.write(A + 'textures/item/superior_signal.png', 16, 16, px);
fs.writeFileSync(A + 'models/item/superior_signal.json', JSON.stringify({ parent: 'minecraft:item/generated', textures: { layer0: 'projecthero:item/superior_signal' } }, null, 2) + '\n');

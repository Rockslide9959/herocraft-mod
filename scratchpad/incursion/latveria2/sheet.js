// node sheet.js out.png cols width a.png b.png ...  (contact sheet; uses ffmpeg from FFMPEG)
const { execFileSync } = require('child_process'), [out, c, w, ...f] = process.argv.slice(2), n = f.length, W = +w, H = Math.round(W * 9 / 16), C = +c;
const a = []; for (const x of f) a.push('-i', x); const l = f.map((_, i) => `${i % C * W}_${(i / C | 0) * H}`).join('|');
execFileSync(process.env.FFMPEG, ['-y', '-loglevel', 'error', ...a, '-filter_complex', f.map((_, i) => `[${i}]scale=${W}:${H}[s${i}]`).join(';') + (n > 1 ? ';' + f.map((_, i) => `[s${i}]`).join('') + `xstack=inputs=${n}:layout=${l}:fill=black[o]` : ''), '-map', n > 1 ? '[o]' : '[s0]', '-frames:v', '1', out], { stdio: ['ignore', 'inherit', 'inherit'] });

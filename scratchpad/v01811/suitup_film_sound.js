// node scratchpad/v01811/suitup_film_sound.js <harness out dir> <run log> <films dir> [sub=1]  (the same sub as suitup_film.js)
// Lays the exact oggs the game started (the harness's [SND] lines: film frame, file, gain at the camera, pitch) under each <name>.mp4 -> <name>_sound.mp4
const fs = require('fs'), path = require('path'), { execFileSync } = require('child_process');
const ff = 'C:/Users/ethan/AppData/Local/Medal/recorder-2643.3040.1/ffmpeg7.exe', SR = 44100;
const [, , src, log, films, sub = '1'] = process.argv, fps = 20 * sub;
const secs = v => { let e = ''; try { execFileSync(ff, ['-i', v], { stdio: 'pipe' }); } catch (x) { e = String(x.stderr); } const m = e.match(/Duration: (\d+):(\d+):([\d.]+)/); return m[1] * 3600 + m[2] * 60 + +m[3]; };
const by = {}, cache = {};
for (const l of fs.readFileSync(log, 'utf8').split(/\r?\n/)) {
  const m = l.match(/\[SND\] (\S+) (\d+) (\d+) (\S+) (\S+) ([\d.]+) ([\d.]+) at/);
  if (m && m[1] !== '-' && !m[4].includes(':music.')) {
    if (by[m[1]] && +m[2] < by[m[1]].at(-1).f) by[m[1]] = []; // filmed again under the same name: the last take
    (by[m[1]] ??= []).push({ f: +m[2], ev: m[4], id: m[5], g: +m[6], p: +m[7] });
  }
}
const pcm = id => cache[id] ??= (() => { const b = execFileSync(ff, ['-v', 'error', '-i', path.join(src, 'oggs', id + '.ogg'), '-ac', '1', '-ar', SR, '-f', 'f32le', '-'], { maxBuffer: 1 << 28 }); return new Float32Array(b.buffer, b.byteOffset, b.length >> 2); })();
for (const [name, ev] of Object.entries(by)) {
  const v = path.join(films, name + '.mp4'); if (!fs.existsSync(v)) continue;
  const len = secs(v), n = Math.round(len * fps), mix = new Float32Array(Math.ceil((n / fps) * SR) + SR);
  for (const e of ev) {
    if (!fs.existsSync(path.join(src, 'oggs', e.id + '.ogg'))) continue;
    const a = pcm(e.id), at = Math.round(e.f / fps * SR);
    for (let i = 0; i / e.p < 1e9; i++) { const q = i * e.p, k = q | 0; if (k + 1 >= a.length || at + i >= mix.length) break; mix[at + i] += e.g * (a[k] + (a[k + 1] - a[k]) * (q - k)); }
  }
  let peak = 0; for (const x of mix) peak = Math.max(peak, Math.abs(x));
  const g = Math.min(1, 0.95 / (peak || 1)); for (let i = 0; i < mix.length; i++) mix[i] *= g;
  const raw = path.join(src, name + '.f32'); fs.writeFileSync(raw, Buffer.from(mix.buffer));
  execFileSync(ff, ['-y', '-v', 'error', '-i', v, '-f', 'f32le', '-ar', SR, '-ac', '1', '-i', raw, '-map', '0:v', '-map', '1:a', '-c:v', 'copy', '-c:a', 'aac', '-b:a', '160k', '-t', String(n / fps), path.join(films, name + '_sound.mp4')]);
  fs.rmSync(raw);
  const got = secs(path.join(films, name + '_sound.mp4'));
  if (Math.abs(got - len) > 0.15) throw new Error(name + ': ' + got + ' s with sound, ' + len + ' s without');
  console.log(name, ev.length, 'sounds, raw peak', peak.toFixed(2), len + ' s ->', got + ' s');
}
